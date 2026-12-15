import unittest
import io
import urllib.error
from unittest.mock import patch
import paper_smoke
import pathlib
import tempfile
import zipfile
from paper_smoke import choose_build, validate_log, purpur_checksum, prepare_folia_fixture, choose_leaf_build, is_leaf_bootstrap, EXPECTED_REGISTRATION


class PaperSmokeTest(unittest.TestCase):
    def test_transient_download_retries_are_bounded(self):
        def failure(code):
            return urllib.error.HTTPError("https://example.invalid", code, "test", {}, io.BytesIO())
        response = io.BytesIO(b"verified response")
        with patch.object(paper_smoke.urllib.request, "urlopen", side_effect=[failure(530), response]) as request, patch.object(paper_smoke.time, "sleep"):
            self.assertIs(response, paper_smoke.fetch("https://example.invalid"))
            self.assertEqual(2, request.call_count)
        with patch.object(paper_smoke.urllib.request, "urlopen", side_effect=[failure(530) for _ in range(4)]) as request, patch.object(paper_smoke.time, "sleep"):
            with self.assertRaises(urllib.error.HTTPError):
                paper_smoke.fetch("https://example.invalid")
            self.assertEqual(4, request.call_count)
        with patch.object(paper_smoke.urllib.request, "urlopen", side_effect=failure(404)) as request:
            with self.assertRaises(urllib.error.HTTPError):
                paper_smoke.fetch("https://example.invalid")
            self.assertEqual(1, request.call_count)

    def test_leaf_uses_only_reviewed_binary_and_fails_closed_on_checksum(self):
        stream = io.BytesIO()
        with zipfile.ZipFile(stream, "w") as jar:
            jar.writestr("test", b"fixture")
        payload = stream.getvalue()
        import hashlib
        expected = hashlib.sha256(payload).hexdigest()
        with tempfile.TemporaryDirectory() as work:
            directory = pathlib.Path(work)
            with patch.object(paper_smoke, "LEAF_SHA256", expected), patch.object(paper_smoke, "fetch", return_value=io.BytesIO(payload)) as fetch:
                result = paper_smoke.download_leaf(directory, "26.2", 137)
                fetch.assert_called_once_with(paper_smoke.LEAF_URL)
                self.assertEqual(expected, result["server_sha256"])
                self.assertEqual("ALPHA", result["channel"])
            with patch.object(paper_smoke, "fetch", return_value=io.BytesIO(payload)):
                with self.assertRaises(RuntimeError):
                    paper_smoke.download_leaf(directory, "26.2", 137)
            with patch.object(paper_smoke, "fetch") as fetch:
                with self.assertRaises(RuntimeError):
                    paper_smoke.download_leaf(directory, "26.2", 138)
                fetch.assert_not_called()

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

    def test_leaf_selection_requires_exact_official_default_jar(self):
        def build(number):
            name = f"leaf-26.2-{number}.jar"
            return {"id": number, "channel": "BETA", "downloads": {"server:default": {
                "name": name, "url": f"https://dl-data.leafmc.one/leaf/26.2/{number}/{name}",
                "checksums": {"sha256": "f" * 64}}}}
        self.assertEqual(135, choose_leaf_build([build(135), build(134)], "26.2")[0])
        self.assertEqual(134, choose_leaf_build([build(135), build(134)], "26.2", 134)[0])
        for malformed in ([], {}, [build(135), build(135)], [{"id": "135"}]):
            with self.assertRaises(RuntimeError):
                choose_leaf_build(malformed, "26.2")
        with self.assertRaises(RuntimeError):
            choose_leaf_build([build(135)], "26.3")
        with self.assertRaises(RuntimeError):
            choose_leaf_build([build(135)], "26.2", 999)
        for key, value in (("url", "https://example.com/leaf.jar"), ("name", "leaf.jar"),
                           ("checksums", {"sha256": "bad"})):
            candidate = build(135)
            candidate["downloads"]["server:default"][key] = value
            with self.assertRaises(RuntimeError):
                choose_leaf_build([candidate], "26.2")

    def test_leaf_bootstrap_requires_exact_successful_initial_config_exit(self):
        with tempfile.TemporaryDirectory() as work:
            directory = pathlib.Path(work)
            config = directory / "config" / "leaf-loader.yml"
            config.parent.mkdir()
            log = ("[QuantumLeaper]\nCreated " + str(config)
                   + " with the default settings.\nCheck it first, then start the server again.\n")
            self.assertFalse(is_leaf_bootstrap(directory, "first", "leaf", True, 0, log))
            config.write_text("loader: default\n")
            self.assertTrue(is_leaf_bootstrap(directory, "first", "leaf", True, 0, log))
            for label, software, permit, code, content in (
                    ("restart", "leaf", True, 0, log), ("first", "paper", True, 0, log),
                    ("first", "leaf", False, 0, log), ("first", "leaf", True, 1, log),
                    ("first", "leaf", True, 0, log + "Exception"),
                    ("first", "leaf", True, 0, log + "Done ("),
                    ("first", "leaf", True, 0, log + "Enabling Slimefun"),
                    ("first", "leaf", True, 0, "Unrelated startup failure")):
                with self.subTest(label=label, software=software, permit=permit, code=code):
                    self.assertFalse(is_leaf_bootstrap(directory, label, software, permit, code, content))

    def test_folia_fixture_changes_only_descriptor(self):
        with tempfile.TemporaryDirectory() as work:
            source = pathlib.Path(work) / "source.jar"
            target = pathlib.Path(work) / "fixture.jar"
            with zipfile.ZipFile(source, "w", compression=zipfile.ZIP_DEFLATED) as jar:
                jar.writestr("plugin.yml", b"name: UltimateGenerators\n")
                jar.writestr("addon.class", b"test-payload")
                jar.writestr("config.yml", b"option: false\n")
            source_before = source.read_bytes()
            prepare_folia_fixture(source, target)
            self.assertEqual(source_before, source.read_bytes())
            with zipfile.ZipFile(source) as original, zipfile.ZipFile(target) as fixture:
                self.assertNotIn(b"folia-supported", original.read("plugin.yml"))
                self.assertEqual(b"name: UltimateGenerators\nfolia-supported: true\n", fixture.read("plugin.yml"))
                self.assertIsNone(original.testzip())
                self.assertIsNone(fixture.testzip())
                for name in ("addon.class", "config.yml"):
                    self.assertEqual(original.read(name), fixture.read(name))
            with self.assertRaises(RuntimeError):
                prepare_folia_fixture(target, pathlib.Path(work) / "invalid.jar")

    def test_incomplete_or_failed_registration_is_rejected(self):
        healthy = "\n".join(("Done (", "Enabling Slimefun v4.1.83",
                             "Enabling UltimateGenerators v0.1", EXPECTED_REGISTRATION,
                             "Creative Endless Generator production: disabled",
                             "Disabling UltimateGenerators v0.1", "Disabling Slimefun v4.1.83"))
        validate_log(healthy)
        v84 = healthy.replace("4.1.83", "4.1.84")
        validate_log(v84, core_version="4.1.84")
        for invalid in (v84, healthy.replace("4.1.83", "4.1.830"),
                        healthy.replace("Disabling Slimefun v4.1.83", "Disabling Slimefun v4.1.84"),
                        healthy + "\nEnabling Slimefun v4.1.83"):
            with self.assertRaises(RuntimeError):
                validate_log(invalid)
        with self.assertRaises(RuntimeError):
            validate_log(healthy, core_version="4.1.84")
        creative_enabled = healthy.replace("production: disabled", "production: enabled")
        creative_enabled += "\nSFUG_PLATFORM_PROBE paper PASS\nSFUG_NATIVE_PROBE creative-enabled PASS\nSFUG_CREATIVE creative-enabled single PASS"
        validate_log(creative_enabled, "creative-enabled", "paper")
        with self.assertRaises(RuntimeError):
            validate_log(creative_enabled.replace("production: enabled", "production: disabled"),
                         "creative-enabled", "paper")
        with self.assertRaises(RuntimeError):
            validate_log(creative_enabled.replace("SFUG_CREATIVE creative-enabled single PASS", ""),
                         "creative-enabled", "paper")
        with self.assertRaises(RuntimeError):
            validate_log(healthy, "first")
        validate_log(healthy + "\nSFUG_FUEL_CHAIN first PASS\nSFUG_SOLAR_STORAGE first PASS\nSFUG_EXPANDED_FUEL first PASS\nSFUG_MODULAR_CYCLE first PASS\nSFUG_REFINERY_RESTART first PASS\nSFUG_IDLE_FUEL first PASS\nSFUG_EXPANDED_CARGO first PASS\nSFUG_REPLACEMENT first PASS\nSFUG_NETWORK_PROBE PASS\nSFUG_THERMAL_PROBE PASS\nSFUG_NATIVE_PROBE first PASS", "first")
        with self.assertRaises(RuntimeError):
            validate_log(healthy + "\nSFUG_FUEL_CHAIN first PASS\nSFUG_SOLAR_STORAGE first PASS\nSFUG_EXPANDED_FUEL first PASS\nSFUG_MODULAR_CYCLE first PASS\nSFUG_REFINERY_RESTART first PASS\nSFUG_IDLE_FUEL first PASS\nSFUG_EXPANDED_CARGO first PASS\nSFUG_REPLACEMENT first PASS\nSFUG_NETWORK_PROBE PASS\nSFUG_THERMAL_PROBE PASS\nSFUG_NATIVE_PROBE first PASS", "first", "purpur")
        validate_log(healthy + "\nSFUG_PLATFORM_PROBE purpur PASS\nSFUG_FUEL_CHAIN first PASS\nSFUG_SOLAR_STORAGE first PASS\nSFUG_EXPANDED_FUEL first PASS\nSFUG_MODULAR_CYCLE first PASS\nSFUG_REFINERY_RESTART first PASS\nSFUG_IDLE_FUEL first PASS\nSFUG_EXPANDED_CARGO first PASS\nSFUG_REPLACEMENT first PASS\nSFUG_NETWORK_PROBE PASS\nSFUG_THERMAL_PROBE PASS\nSFUG_NATIVE_PROBE first PASS", "first", "purpur")
        with self.assertRaises(RuntimeError):
            validate_log(healthy + "\nSFUG_FUEL_CHAIN first PASS\nSFUG_SOLAR_STORAGE first PASS\nSFUG_EXPANDED_FUEL first PASS\nSFUG_MODULAR_CYCLE first PASS\nSFUG_REFINERY_RESTART first PASS\nSFUG_IDLE_FUEL first PASS\nSFUG_EXPANDED_CARGO first PASS\nSFUG_REPLACEMENT first PASS\nSFUG_NETWORK_PROBE PASS\nSFUG_THERMAL_PROBE PASS\nSFUG_NATIVE_PROBE first PASS\nSFUG_NATIVE_PROBE first FAIL", "first")
        folia = healthy + "\nSFUG_PLATFORM_PROBE folia PASS\nSFUG_NATIVE_PROBE first PASS"
        with self.assertRaises(RuntimeError):
            validate_log(folia, "first", "folia")
        folia_markers = "\n".join(f"SFUG_FOLIA_{category} first {island} PASS"
                                  for category in ("REGION", "NETWORK", "RAINBOW", "THERMAL_PAUSED", "FUEL_CHAIN", "SOLAR_STORAGE", "EXPANDED_FUEL", "MODULAR_CYCLE", "REFINERY_RESTART", "IDLE_FUEL", "EXPANDED_CARGO", "REPLACEMENT")
                                  for island in ("west", "east"))
        validate_log(folia + "\n" + folia_markers, "first", "folia")
        with self.assertRaises(RuntimeError):
            validate_log(folia + "\n" + folia_markers.replace("SFUG_FOLIA_NETWORK first east PASS", ""),
                         "first", "folia")
        with self.assertRaises(RuntimeError):
            validate_log(healthy.replace("48/48 registered", "47/48 registered"))
        with self.assertRaises(RuntimeError):
            validate_log(healthy + "\nError occurred while enabling UltimateGenerators")
        with self.assertRaises(RuntimeError):
            validate_log(healthy.replace("Disabling UltimateGenerators", "Stopped"))
        for failure in (
            "[Slimefun] [SF-BLOCK_STORAGE-Write-Thread #0] Exception thrown while executing write task:",
            "Failed to persist Slimefun block inventory smoke-world;8203:170:8196",
            "Failed to persist Slimefun universal inventory",
            "Caused by: org.sqlite.SQLiteException: [SQLITE_CONSTRAINT_FOREIGNKEY]",
            "One or more database write tasks failed; shutdown is not clean.",
            "Slimefun did not complete a clean database shutdown.",
        ):
            with self.subTest(storage_failure=failure), self.assertRaises(RuntimeError):
                validate_log(healthy + "\n" + failure)


if __name__ == "__main__":
    unittest.main()
