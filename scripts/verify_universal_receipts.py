#!/usr/bin/env python3
"""Aggregate exact-artifact native evidence; never publish or alter a release."""
import argparse
import json
import pathlib
import re
import zipfile

from storage_audit import verify_storage_evidence
from connected_craft import verify_connected_receipt
from paper_smoke import CORE_SHA256, CORE_VERSION, FOLIA_SHA256, LEAF_PIN, LEAF_SHA256, LEAF_URL, RUNTIME_PHASES, digest, validate_log

EXPECTED_LANES = {
    "paper-1.21.11": ("paper", "1.21.11", None),
    "paper-26.2": ("paper", "26.2", None),
    "paper-26.3": ("paper", "26.3", 273),
    "purpur-26.3": ("purpur", "26.3", 2646),
    "folia-26.3": ("folia", "26.3", 3),
    "leaf-26.2": ("leaf", "26.2", LEAF_PIN),
}


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def valid_sha(value):
    return isinstance(value, str) and re.fullmatch(r"[0-9a-f]{64}", value) is not None


def verify_receipts(source, addon, expected_sha, root):
    require(re.fullmatch(r"[0-9a-f]{40}", source) is not None, "Invalid source commit")
    require(re.fullmatch(r"SF_UltimateGenerator3\.0\.[0-9]+\.jar", addon.name) is not None,
            "Invalid distribution name")
    require(valid_sha(expected_sha) and digest(addon) == expected_sha, "Distribution SHA-256 mismatch")
    with zipfile.ZipFile(addon) as jar:
        require(jar.testzip() is None, "Invalid distribution archive")
        require(b"folia-supported:" not in jar.read("plugin.yml"), "Unapproved Folia descriptor in distribution")

    expected_dirs = {"native-smoke-" + name for name in EXPECTED_LANES}
    require({path.name for path in root.iterdir() if path.is_dir()} == expected_dirs,
            "Incomplete or unexpected native runtime evidence")
    lanes = {}
    probe_sha = None
    for lane, (software, minecraft, pin) in EXPECTED_LANES.items():
        directory = root / ("native-smoke-" + lane)
        receipt = json.loads((directory / "runtime-receipt.json").read_text(encoding="utf-8"))
        require(receipt.get("completed") is True, lane + ": missing completed runtime receipt")
        require(receipt.get("source_commit") == source and receipt.get("distribution_name") == addon.name
                and receipt.get("addon_sha256") == expected_sha
                and receipt.get("core_sha256") == CORE_SHA256
                and receipt.get("core_scope") == "published-v4.1.83"
                and receipt.get("core_descriptor_version") == CORE_VERSION
                and "core_candidate" not in receipt, lane + ": source/artifact/published core mismatch")
        require(receipt.get("software") == software and receipt.get("minecraft") == minecraft,
                lane + ": incorrect server")
        build = receipt.get("server_build")
        require(type(build) is int and build > 0 and (pin is None or build == pin),
                lane + ": unexpected server build")
        require(valid_sha(receipt.get("server_sha256")) and valid_sha(receipt.get("probe_sha256")),
                lane + ": missing server/probe checksum")
        if probe_sha is None:
            probe_sha = receipt["probe_sha256"]
        require(receipt["probe_sha256"] == probe_sha, lane + ": different runtime probe")
        if software == "folia":
            require(receipt.get("test_only_folia_descriptor") is True
                    and valid_sha(receipt.get("installed_addon_sha256"))
                    and receipt["installed_addon_sha256"] != expected_sha
                    and receipt["server_sha256"] == FOLIA_SHA256, lane + ": invalid experimental fixture")
        else:
            require(receipt.get("test_only_folia_descriptor") is False
                    and receipt.get("installed_addon_sha256") == expected_sha, lane + ": changed installed addon")
        bootstrap_log = directory / "leaf-loader.bootstrap.console.log"
        bootstrap_sha = receipt.get("leaf_bootstrap_sha256")
        if bootstrap_sha is not None:
            require(software == "leaf" and valid_sha(bootstrap_sha) and bootstrap_log.is_file()
                    and digest(bootstrap_log) == bootstrap_sha, lane + ": invalid loader bootstrap evidence")
        else:
            require(not bootstrap_log.exists(), lane + ": unrecorded loader bootstrap log")
        if software == "leaf":
            require(receipt["server_sha256"] == LEAF_SHA256
                    and receipt.get("server_url") == LEAF_URL
                    and receipt.get("pin_evidence") == "47594154524/15964286003",
                    lane + ": pinned Leaf download identity mismatch")
        require(receipt.get("creative_config_restored") is True, lane + ": creative configuration not restored")
        verify_storage_evidence(directory, receipt, software)
        for phase in RUNTIME_PHASES:
            log = directory / f"{phase}.console.log"
            require(receipt.get(f"{phase}_log_sha256") == digest(log), lane + ": altered console evidence")
            validate_log(log.read_text(encoding="utf-8", errors="replace"), phase, software)
        require((directory / "smoke-result.txt").read_text(encoding="utf-8").startswith(
                f"PASS: four {software} boots,"), lane + ": missing native pass result")
        lanes[lane] = {"server_build": build, "server_sha256": receipt["server_sha256"],
                       "installed_addon_sha256": receipt["installed_addon_sha256"],
                       "test_only_folia_descriptor": receipt["test_only_folia_descriptor"],
                       "creative_opt_in_out_verified": True,
                       "replacement_storage_verified": True}
    return {"status": "PASS", "source_commit": source, "distribution": addon.name,
            "sha256": expected_sha, "core_sha256": CORE_SHA256, "core_descriptor_version": CORE_VERSION,
            "probe_sha256": probe_sha,
            "native_lanes": lanes,
            "limitations": "Folia fixture-only; no production admission, future-version certification or historical migration."}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--addon", type=pathlib.Path, required=True)
    parser.add_argument("--sha256", required=True)
    parser.add_argument("--receipts", type=pathlib.Path, required=True)
    parser.add_argument("--output", type=pathlib.Path, required=True)
    parser.add_argument("--connected", type=pathlib.Path, required=True)
    args = parser.parse_args()
    result = verify_receipts(args.source, args.addon, args.sha256, args.receipts)
    result["connected_player"] = verify_connected_receipt(args.connected, args.source, args.sha256, result["probe_sha256"])
    args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
