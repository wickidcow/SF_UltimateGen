import json
import pathlib
import tempfile
import unittest
import zipfile

from paper_smoke import CORE_SHA256, FOLIA_SHA256, LEAF_SHA256, LEAF_URL, EXPECTED_REGISTRATION, RUNTIME_PHASES, digest
from verify_universal_receipts import EXPECTED_LANES, verify_receipts
from storage_audit import expected_rows


class UniversalReceiptTest(unittest.TestCase):
    def test_requires_exact_complete_runtime_matrix(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = pathlib.Path(tmp)
            addon = root / "SF_UltimateGenerator3.0.0.jar"
            with zipfile.ZipFile(addon, "w") as jar:
                jar.writestr("plugin.yml", "name: UltimateGenerators\nversion: '3.0.0'\n")
            sha = digest(addon)
            source = "a" * 40
            receipts = root / "receipts"
            receipts.mkdir()
            for lane, (software, minecraft, pin) in EXPECTED_LANES.items():
                directory = receipts / ("native-smoke-" + lane)
                directory.mkdir()
                folia = software == "folia"
                result = {
                    "source_commit": source, "distribution_name": addon.name,
                    "core_scope": "published-v4.1.83", "core_descriptor_version": "4.1.83",
                    "addon_sha256": sha, "core_sha256": CORE_SHA256, "probe_sha256": "b" * 64,
                    "server_sha256": FOLIA_SHA256 if folia else LEAF_SHA256 if software == "leaf" else "c" * 64,
                    "software": software, "minecraft": minecraft, "server_build": pin or 42,
                    "installed_addon_sha256": "d" * 64 if folia else sha,
                    "test_only_folia_descriptor": folia, "completed": True, "creative_config_restored": True,
                    "server_url": LEAF_URL if software == "leaf" else "https://example.invalid/test",
                    "pin_evidence": "47594154524/15964286003" if software == "leaf" else None,
                }
                for phase in RUNTIME_PHASES:
                    log = directory / f"{phase}.console.log"
                    markers = ["Done (", "Enabling Slimefun v4.1.83",
                               "Enabling UltimateGenerators v3.0.0", EXPECTED_REGISTRATION,
                               "Creative Endless Generator production: " + ("enabled" if phase == "creative-enabled" else "disabled"),
                               "Disabling UltimateGenerators v3.0.0", "Disabling Slimefun v4.1.83",
                               f"SFUG_NATIVE_PROBE {phase} PASS", f"SFUG_PLATFORM_PROBE {software} PASS"]
                    if phase.startswith("creative-"):
                        markers.extend(f"SFUG_CREATIVE {phase} {label} PASS"
                                       for label in (("west", "east") if folia else ("single",)))
                    elif folia:
                        markers.extend(f"SFUG_FOLIA_{category} {phase} {island} PASS"
                                       for category in ("REGION", "NETWORK", "RAINBOW", "THERMAL_PAUSED", "FUEL_CHAIN", "SOLAR_STORAGE", "EXPANDED_FUEL", "MODULAR_CYCLE", "REFINERY_RESTART", "IDLE_FUEL", "EXPANDED_CARGO", "REPLACEMENT")
                                       for island in ("west", "east"))
                    else:
                        markers.extend(("SFUG_NETWORK_PROBE PASS", "SFUG_THERMAL_PROBE PASS", f"SFUG_FUEL_CHAIN {phase} PASS", f"SFUG_SOLAR_STORAGE {phase} PASS", f"SFUG_EXPANDED_FUEL {phase} PASS", f"SFUG_MODULAR_CYCLE {phase} PASS", f"SFUG_REFINERY_RESTART {phase} PASS", f"SFUG_IDLE_FUEL {phase} PASS", f"SFUG_EXPANDED_CARGO {phase} PASS", f"SFUG_REPLACEMENT {phase} PASS"))
                    log.write_text("\n".join(markers))
                    result[f"{phase}_log_sha256"] = digest(log)
                for phase in ("first", "restart"):
                    storage = directory / f"storage-{phase}.json"
                    rows = {
                        loc: {"parent_ids": [row["id"]], "marker": row["marker"],
                              "charge": str(row["charge"]), "inventory": [
                                  {"slot": row["slot"], "bytes": 48, "sha256": "c" * 64, "native_envelope": True}]}
                        for loc, row in expected_rows(software).items()}
                    storage.write_text(json.dumps({
                        "status": "PASS", "phase": phase, "software": software,
                        "clean_shutdown_marker": True, "integrity": ["ok"], "foreign_key_violations": [],
                        "errors": [], "database_files": {"block-storage.db": "a" * 64}, "replacement_rows": rows}))
                    result[f"{phase}_storage_sha256"] = digest(storage)
                (directory / "smoke-result.txt").write_text(f"PASS: four {software} boots, catalogue registration")
                (directory / "runtime-receipt.json").write_text(json.dumps(result))
            self.assertEqual("PASS", verify_receipts(source, addon, sha, receipts)["status"])
            path = receipts / "native-smoke-leaf-26.2" / "runtime-receipt.json"
            original = json.loads(path.read_text())
            for key, value in (("addon_sha256", "e" * 64), ("completed", False),
                               ("source_commit", "f" * 40), ("installed_addon_sha256", "e" * 64),
                               ("creative_config_restored", False), ("creative-enabled_log_sha256", "e" * 64),
                               ("core_scope", "unpublished-candidate"), ("core_candidate", {}),
                               ("core_descriptor_version", "4.1.84"),
                               ("first_storage_sha256", "e" * 64), ("restart_storage_sha256", "e" * 64),
                               ("software", "paper"), ("first_log_sha256", "e" * 64)):
                path.write_text(json.dumps(dict(original, **{key: value})))
                with self.subTest(key=key), self.assertRaises(RuntimeError):
                    verify_receipts(source, addon, sha, receipts)
            path.write_text(json.dumps(original))
            (path.parent / "restart.console.log").write_text("tampered")
            with self.assertRaises(RuntimeError):
                verify_receipts(source, addon, sha, receipts)


if __name__ == "__main__":
    unittest.main()
