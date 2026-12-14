import io
import pathlib
import tempfile
import unittest
from unittest.mock import patch

import paper_smoke
from v84_resume import load_lock


class V84ResumeTest(unittest.TestCase):
    def test_preserves_historical_baseline_and_separate_experimental_pin(self):
        lock = load_lock()
        self.assertEqual(6, len(lock["lanes"]))
        self.assertNotIn("paper-26.4", lock["lanes"])
        self.assertEqual("ALPHA", lock["experimental_paper"]["channel"])

    def test_requires_new_exact_core_and_addon_source(self):
        lock = load_lock()
        self.assertEqual("3cb1302d8965ab8142cd633b852faf8c93bfdbee",
                         lock["core"]["provenance"]["head_source"])
        self.assertEqual("f4898309dc09da438c4d385c77259a923257399e",
                         lock["core"]["source"])
        self.assertEqual("7c06032b21a018cc60c1e48e90f109d7437e7cf6",
                         lock["addon"]["source"])
        self.assertEqual(49204935611, lock["addon"]["run_id"])
        self.assertEqual(133, lock["lanes"]["paper-1.21.11"]["build"])

    def test_rejects_changed_experimental_launcher(self):
        pin = load_lock()["experimental_paper"]
        for key, value in (("build", 65), ("channel", "STABLE"),
                           ("sha256", "a" * 64), ("size", pin["size"] + 1),
                           ("url", "https://example.invalid/other.jar"),
                           ("minecraft", "26.3"), ("pin_source", "unknown")):
            with self.subTest(key=key), self.assertRaises(RuntimeError):
                paper_smoke.validate_reviewed_paper(dict(pin, **{key: value}))

    def test_truncated_launcher_fails_without_fallback(self):
        pin = load_lock()["experimental_paper"]
        with tempfile.TemporaryDirectory() as directory:
            with patch.object(paper_smoke, "fetch", return_value=io.BytesIO(b"short")) as fetch:
                with self.assertRaisesRegex(RuntimeError, "Truncated"):
                    paper_smoke.download_reviewed_paper(pathlib.Path(directory), pin)
                fetch.assert_called_once_with(pin["url"])

    def test_rejects_published_core_26_4_before_any_network_or_disk_use(self):
        args = ["--software", "paper", "--minecraft", "26.4", "--server-build", "64",
                "--core", "not-present.jar", "--addon", "not-present.jar", "--probe", "not-present.jar",
                "--work", "not-present", "--source", "a" * 40]
        with patch.object(paper_smoke, "fetch") as fetch:
            with self.assertRaisesRegex(RuntimeError, "reviewed unpublished v84"):
                paper_smoke.main(args)
            fetch.assert_not_called()


if __name__ == "__main__":
    unittest.main()
