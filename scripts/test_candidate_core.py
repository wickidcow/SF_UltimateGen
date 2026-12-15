import copy
import json
import unittest
from candidate_core import LOCK, validate_lock, verify_core_provenance
from paper_smoke import CORE_SHA256


class CandidateLockTest(unittest.TestCase):
    def test_current_and_future_exact_version(self):
        original = json.loads(LOCK.read_text())
        validate_lock(original)
        next_review = copy.deepcopy(original)
        next_review["scope"] = "diagnostic-only-reviewed-core"
        next_review["core"].update(descriptor_version="4.1.84", name="Slimefun-Legacy4.1.84.jar")
        # This only tests the manifest shape. Fake fixture metadata never reaches native CI.
        validate_lock(next_review)

    def test_invalid_provenance_is_rejected(self):
        original = json.loads(LOCK.read_text())
        for key, value in (
            ("repository", "someone-else/Slimefun-Legacy"),
            ("source", "master"),
            ("sha256", CORE_SHA256),
            ("sha256", "unknown"),
            ("descriptor_version", "4.1.84"),
            ("name", "../Slimefun-Legacy4.1.83.jar"),
            ("artifact_id", 0),
            ("size", True),
        ):
            with self.subTest(key=key):
                changed = copy.deepcopy(original)
                changed["core"][key] = value
                with self.assertRaises(RuntimeError):
                    validate_lock(changed)
        for lane in original["lanes"]:
            with self.subTest(lane=lane):
                changed = copy.deepcopy(original)
                changed["lanes"].pop(lane)
                with self.assertRaises(RuntimeError):
                    validate_lock(changed)

    def test_reviewed_pr_checkout_and_run_provenance(self):
        lock = json.loads(LOCK.read_text())
        core = lock["core"]
        provenance = core.get("provenance")
        if provenance is None:
            # Synthetic manifest for shape/identity tests, never used by native CI.
            lock["scope"] = "diagnostic-only-reviewed-core"
            provenance = {"event": "pull_request", "branch": "fix/storage-fixture",
                          "pull_request": 123, "head_source": "a" * 40,
                          "base_source": "b" * 40, "tree": "c" * 40,
                          "repository_id": 1309316921}
            core["source"] = "d" * 40
            core["provenance"] = provenance
        run = {"id": core["run_id"], "name": "Build Slimefun Legacy", "conclusion": "success",
               "event": "pull_request", "head_branch": provenance["branch"],
               "head_sha": provenance["head_source"],
               "repository": {"id": provenance["repository_id"]},
               "head_repository": {"id": provenance["repository_id"]},
               "pull_requests": [{"number": provenance["pull_request"],
                                  "head": {"ref": provenance["branch"], "sha": provenance["head_source"],
                                           "repo": {"id": provenance["repository_id"]}},
                                  "base": {"ref": "master", "sha": provenance["base_source"],
                                           "repo": {"id": provenance["repository_id"]}}}]}
        checkout = {"sha": core["source"], "tree": {"sha": provenance["tree"]},
                    "parents": [{"sha": provenance["base_source"]},
                                {"sha": provenance["head_source"]}]}
        pr = {"number": provenance["pull_request"], "state": "open", "merged": False,
              "head": {"ref": provenance["branch"], "repo": {"id": provenance["repository_id"]}},
              "base": {"ref": "master", "repo": {"id": provenance["repository_id"]}}}
        verify_core_provenance(lock, run, checkout, pr)
        # GitHub refreshes the nested PR association after subsequent pushes.
        advanced = copy.deepcopy(run)
        advanced["pull_requests"][0]["head"]["sha"] = "e" * 40
        advanced["pull_requests"][0]["base"]["sha"] = "f" * 40
        verify_core_provenance(lock, advanced, checkout, pr)
        # The historical association may disappear after a verified merge.
        merged = dict(pr, state="closed", merged=True)
        cleared = dict(run, pull_requests=[])
        verify_core_provenance(lock, cleared, checkout, merged)
        for invalid in (dict(pr, state="closed", merged=False),
                        dict(pr, number=provenance["pull_request"] + 1),
                        dict(pr, head={"ref": "other", "repo": {"id": provenance["repository_id"]}}),
                        dict(pr, head={"ref": provenance["branch"], "repo": {"id": 1}})):
            with self.assertRaises(RuntimeError):
                verify_core_provenance(lock, cleared, checkout, invalid)
        with self.assertRaises(RuntimeError):
            verify_core_provenance(lock, run, checkout)
        # A changed historical run head or checkout still fails below.
        for key, value in (("event", "push"), ("head_sha", core["source"]),
                           ("conclusion", "failure"), ("head_repository", {"id": 1})):
            with self.subTest(key=key):
                wrong = dict(run, **{key: value})
                with self.assertRaises(RuntimeError):
                    verify_core_provenance(lock, wrong, checkout, pr)
        wrong_repo = copy.deepcopy(run)
        wrong_repo["pull_requests"][0]["head"]["repo"]["id"] = 1
        with self.assertRaises(RuntimeError):
            verify_core_provenance(lock, wrong_repo, checkout, pr)
        with self.assertRaises(RuntimeError):
            verify_core_provenance(lock, dict(run, pull_requests=[{"number": 999}]), checkout, merged)
        for key, value in (("sha", provenance["head_source"]), ("tree", {"sha": "0" * 40}),
                           ("parents", list(reversed(checkout["parents"])))):
            with self.subTest(key=key):
                wrong = dict(checkout, **{key: value})
                with self.assertRaises(RuntimeError):
                    verify_core_provenance(lock, run, wrong, pr)

    def test_master_build_provenance_still_requires_exact_push(self):
        lock = json.loads(LOCK.read_text())
        lock["scope"] = "diagnostic-only-current-master-not-a-fix"
        core = lock["core"]
        core.pop("provenance", None)
        run = {"id": core["run_id"], "name": "Build Slimefun Legacy", "conclusion": "success",
               "event": "push", "head_branch": "master", "head_sha": core["source"]}
        verify_core_provenance(lock, run)
        with self.assertRaises(RuntimeError):
            verify_core_provenance(lock, dict(run, head_branch="other"))


if __name__ == "__main__":
    unittest.main()
