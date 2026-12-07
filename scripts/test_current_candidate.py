import copy
import json
import pathlib
import tempfile
import unittest
import zipfile

from candidate_core import LOCK
from current_candidate import verify_current_inputs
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


if __name__ == "__main__":
    unittest.main()
