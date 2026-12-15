import copy
import json
import pathlib
import tempfile
import unittest
import zipfile
from unittest.mock import patch

from candidate_core import LOCK
from current_candidate import verify_current_inputs, verify_matrix
from paper_smoke import digest


class CurrentCandidateInputsTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        root = pathlib.Path(self.temp.name)
        self.lock = json.loads(LOCK.read_text())
        self.core = root / self.lock["core"]["name"]
        self.addon = root / "SF_UltimateGenerator3.0.0.jar"
        self.probe_dir = root / "probe"
        self.probe_dir.mkdir()
        self.probe = self.probe_dir / "UltimateGeneratorsRuntimeProbe.jar"
        self.source = "a" * 40
        (self.probe_dir / "source-commit.txt").write_text(self.source + "\n")
        (self.probe_dir / "reproducibility.txt").write_text(
            "PASS: independently rebuilt baseline JAR and probe are byte-identical.\n")
        self.write_jar(self.core, "name: Slimefun\nversion: 4.1.83\n")
        self.write_jar(self.addon, "name: UltimateGenerators\nversion: 3.0.0\n", production=True)
        self.write_jar(self.probe, "name: UltimateGeneratorsRuntimeProbe\n")
        self.lock["core"].update(size=self.core.stat().st_size, sha256=digest(self.core))

    @staticmethod
    def write_jar(path, descriptor, production=False):
        with zipfile.ZipFile(path, "w") as jar:
            jar.writestr("plugin.yml", descriptor)
            if production:
                jar.writestr("com/wickidcow/ultimategenerators/UltimateGenerators.class", b"fixture")

    def verify(self, **changes):
        values = {"lock": self.lock, "core": self.core, "addon": self.addon,
                  "probe_dir": self.probe_dir, "source": self.source,
                  "addon_sha": digest(self.addon), "probe_sha": digest(self.probe)}
        values.update(changes)
        return verify_current_inputs(**values)

    def test_current_addon_does_not_replace_reviewed_baseline(self):
        before = copy.deepcopy(self.lock)
        current, probe = self.verify()
        self.assertEqual(before, self.lock)
        self.assertEqual("diagnostic-only-current-addon-reviewed-core", current["scope"])
        self.assertEqual(self.source, current["addon"]["source"])
        self.assertEqual(digest(self.addon), current["addon"]["sha256"])
        self.assertEqual(digest(self.probe), current["addon"]["probe_sha256"])
        self.assertEqual(self.probe, probe)
        self.assertEqual(before["core"], current["core"])
        self.assertEqual(before["lanes"], current["lanes"])
        self.assertNotIn("verification_sha256", current["addon"])

    def test_refuses_mixed_source_or_artifact_hash(self):
        for changes in ({"source": "b" * 40}, {"addon_sha": "c" * 64}, {"probe_sha": "d" * 64}):
            with self.subTest(changes=changes), self.assertRaises(RuntimeError):
                self.verify(**changes)

    def test_refuses_changed_core_and_missing_reproducibility(self):
        original = self.core.read_bytes()
        self.core.write_bytes(original + b"changed")
        with self.assertRaises(RuntimeError):
            self.verify()
        self.core.write_bytes(original)
        (self.probe_dir / "reproducibility.txt").write_text("not verified")
        with self.assertRaises(RuntimeError):
            self.verify()

    def test_refuses_production_folia_flag_and_wrong_version(self):
        for descriptor in ("name: UltimateGenerators\nversion: 3.0.0\nfolia-supported: true\n",
                           "name: UltimateGenerators\nversion: 3.0.1\n"):
            with self.subTest(descriptor=descriptor):
                self.write_jar(self.addon, descriptor, production=True)
                with self.assertRaises(RuntimeError):
                    self.verify()


    def test_matrix_rejects_missing_lane_and_altered_retained_receipt(self):
        current, _ = self.verify()
        root = pathlib.Path(self.temp.name) / "matrix"
        root.mkdir()
        core = current["core"]
        # Real aggregate file/provenance checks; stub only the existing native
        # log/storage validator to isolate the matrix orchestration contract.
        with self.assertRaises(RuntimeError):
            verify_matrix(current, root)
        provenance = core["provenance"]
        run = {"id": core["run_id"], "name": "Build Slimefun Legacy", "conclusion": "success",
               "event": "pull_request", "head_branch": provenance["branch"],
               "head_sha": provenance["head_source"],
               "repository": {"id": provenance["repository_id"]},
               "head_repository": {"id": provenance["repository_id"]},
               "pull_requests": [{"number": provenance["pull_request"],
                                  "head": {"ref": provenance["branch"],
                                           "repo": {"id": provenance["repository_id"]}},
                                  "base": {"ref": "master",
                                           "repo": {"id": provenance["repository_id"]}}}]}
        checkout = {"sha": core["source"], "tree": {"sha": provenance["tree"]},
                    "parents": [{"sha": provenance["base_source"]},
                                {"sha": provenance["head_source"]}]}
        reviewed_pr = {"number": provenance["pull_request"], "state": "closed", "merged": True,
                       "head": {"ref": provenance["branch"],
                                "repo": {"id": provenance["repository_id"]}},
                       "base": {"ref": "master",
                                "repo": {"id": provenance["repository_id"]}}}
        # GitHub can clear the association on the immutable run after merge.
        run["pull_requests"] = []
        artifacts = {"artifacts": [{"id": core["artifact_id"], "name": core["name"],
                                   "expired": False, "digest": "sha256:" + core["sha256"]}]}

        def fixture_result(pin, lane, work):
            receipt = json.loads((work / "runtime-receipt.json").read_text())
            return {"status": "DIAGNOSTIC_PASS", "scope": pin["scope"], "lane": lane,
                    "core": pin["core"], "addon": pin["addon"], "receipt": receipt}

        for lane, details in current["lanes"].items():
            directory = root / ("current-candidate-" + lane)
            work = directory / "build/current-candidate-smoke"
            work.mkdir(parents=True)
            (directory / "compatibility").mkdir()
            for name, value in (("compatibility/candidate-core-lock.json", self.lock),
                                ("current-core-run.json", run),
                                ("current-core-checkout.json", checkout),
                                ("current-core-pr.json", reviewed_pr),
                                ("current-core-artifacts.json", artifacts)):
                (directory / name).write_text(json.dumps(value))
            receipt = {"server_build": details["build"], "server_sha256": details["sha256"]}
            (work / "runtime-receipt.json").write_text(json.dumps(receipt))
            (work / "current-candidate-verification.json").write_text(
                json.dumps(fixture_result(current, lane, work)))
        with patch("current_candidate.verify_result", side_effect=fixture_result) as validator:
            result = verify_matrix(current, root)
            self.assertEqual("DIAGNOSTIC_MATRIX_PASS", result["status"])
            self.assertEqual(set(current["lanes"]), set(result["lanes"]))
            self.assertEqual(6, validator.call_count)
            target = root / "current-candidate-leaf-26.2/build/current-candidate-smoke"
            saved = target / "current-candidate-verification.json"
            original = saved.read_text()
            saved.write_text(json.dumps(dict(json.loads(original), status="PASS")))
            with self.assertRaises(RuntimeError):
                verify_matrix(current, root)
            saved.write_text(original)
            artifact_path = root / "current-candidate-leaf-26.2/current-core-artifacts.json"
            altered = copy.deepcopy(artifacts)
            altered["artifacts"][0]["digest"] = "sha256:" + "e" * 64
            artifact_path.write_text(json.dumps(altered))
            with self.assertRaises(RuntimeError):
                verify_matrix(current, root)
            artifact_path.write_text(json.dumps(artifacts))
            extra = root / "current-candidate-unknown"
            extra.mkdir()
            with self.assertRaises(RuntimeError):
                verify_matrix(current, root)


if __name__ == "__main__":
    unittest.main()
