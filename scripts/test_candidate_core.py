import copy
import json
import unittest
from candidate_core import LOCK, validate_lock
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
        changed = copy.deepcopy(original)
        changed["lanes"].pop("folia-26.3")
        with self.assertRaises(RuntimeError):
            validate_lock(changed)


if __name__ == "__main__":
    unittest.main()
