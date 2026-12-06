import unittest
from paper_smoke import choose_build, validate_log, purpur_checksum, EXPECTED_REGISTRATION


class PaperSmokeTest(unittest.TestCase):
    def test_stable_build_selection_and_pin(self):
        rows = [{"id": 1, "channel": "STABLE"}, {"id": 2, "channel": "STABLE"},
                {"id": 3, "channel": "ALPHA"}]
        self.assertEqual(2, choose_build(rows)["id"])
        self.assertEqual(1, choose_build(rows, 1)["id"])
        with self.assertRaises(RuntimeError):
            choose_build(rows, 3)

    def test_purpur_pin_and_official_checksum(self):
        metadata = {"build": "2646", "version": "26.3", "result": "SUCCESS", "md5": "a" * 32}
        self.assertEqual(("md5", "a" * 32), purpur_checksum(metadata, "26.3", 2646))
        self.assertEqual(("sha256", "b" * 64),
                         purpur_checksum(dict(metadata, sha256="b" * 64), "26.3", 2646))
        for bad in (dict(metadata, build="2647"), dict(metadata, version="26.2"),
                    dict(metadata, result="FAILURE"), dict(metadata, md5=None),
                    dict(metadata, sha256="bad")):
            with self.assertRaises(RuntimeError):
                purpur_checksum(bad, "26.3", 2646)

    def test_incomplete_or_failed_registration_is_rejected(self):
        healthy = "\n".join(("Done (", "Enabling Slimefun v4.1.83",
                             "Enabling UltimateGenerators v0.1", EXPECTED_REGISTRATION,
                             "Creative Endless Generator production: disabled",
                             "Disabling UltimateGenerators v0.1", "Disabling Slimefun v4.1.83"))
        validate_log(healthy)
        with self.assertRaises(RuntimeError):
            validate_log(healthy, "first")
        validate_log(healthy + "\nSFUG_NETWORK_PROBE PASS\nSFUG_NATIVE_PROBE first PASS", "first")
        with self.assertRaises(RuntimeError):
            validate_log(healthy + "\nSFUG_NETWORK_PROBE PASS\nSFUG_NATIVE_PROBE first PASS", "first", "purpur")
        validate_log(healthy + "\nSFUG_PLATFORM_PROBE purpur PASS\nSFUG_NETWORK_PROBE PASS\nSFUG_NATIVE_PROBE first PASS", "first", "purpur")
        with self.assertRaises(RuntimeError):
            validate_log(healthy + "\nSFUG_NETWORK_PROBE PASS\nSFUG_NATIVE_PROBE first PASS\nSFUG_NATIVE_PROBE first FAIL", "first")
        with self.assertRaises(RuntimeError):
            validate_log(healthy.replace("48/48 registered", "47/48 registered"))
        with self.assertRaises(RuntimeError):
            validate_log(healthy + "\nError occurred while enabling UltimateGenerators")
        with self.assertRaises(RuntimeError):
            validate_log(healthy.replace("Disabling UltimateGenerators", "Stopped"))


if __name__ == "__main__":
    unittest.main()
