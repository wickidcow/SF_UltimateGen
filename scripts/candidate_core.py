#!/usr/bin/env python3
"""Diagnostic-only testing of reviewed raw core and addon CI assets."""
import argparse
import json
import pathlib
import re
import zipfile

import paper_smoke
from paper_smoke import CORE_SHA256, RUNTIME_PHASES, digest, validate_log
from verify_universal_receipts import require
from storage_audit import verify_storage_evidence

LOCK = pathlib.Path(__file__).resolve().parent.parent / "compatibility" / "candidate-core-lock.json"


def checked_file(path, pin, label):
    require(path.is_file() and not path.is_symlink(), label + ": expected regular file")
    require(path.stat().st_size == pin["size"] and digest(path) == pin["sha256"],
            label + ": exact artifact mismatch")
    with zipfile.ZipFile(path) as jar:
        require(jar.testzip() is None and len(jar.namelist()) == len(set(jar.namelist())),
                label + ": invalid JAR")


def verify_inputs(lock, root):
    core, addon = lock["core"], lock["addon"]
    require(core["sha256"] != CORE_SHA256, "Candidate must differ from published core")
    core_jar = root / "core" / core["name"]
    addon_jar = root / "addon" / addon["name"]
    probe = root / "probe" / "UltimateGeneratorsRuntimeProbe.jar"
    verification = root / "verification" / "universal-verification.json"
    checked_file(core_jar, core, "Core")
    checked_file(addon_jar, addon, "Addon")
    require(digest(probe) == addon["probe_sha256"] and zipfile.is_zipfile(probe), "Probe SHA mismatch")
    require((root / "probe" / "source-commit.txt").read_text().strip() == addon["source"],
            "Probe source mismatch")
    require(digest(verification) == addon["verification_sha256"], "Baseline verification SHA mismatch")
    baseline = json.loads(verification.read_text())
    require(baseline["status"] == "PASS" and baseline["source_commit"] == addon["source"]
            and baseline["sha256"] == addon["sha256"] and baseline["core_sha256"] == CORE_SHA256
            and baseline["probe_sha256"] == addon["probe_sha256"], "Baseline verification identity mismatch")
    with zipfile.ZipFile(core_jar) as jar:
        descriptor = jar.read("plugin.yml").decode()
        require(re.search(r"(?m)^name:\s*Slimefun\s*$", descriptor) is not None
                and re.search(r"(?m)^version:\s*['\"]?" + re.escape(core["descriptor_version"]) +
                              r"['\"]?\s*$", descriptor) is not None, "Core descriptor mismatch")
    with zipfile.ZipFile(addon_jar) as jar:
        require(b"folia-supported:" not in jar.read("plugin.yml"), "Unexpected production Folia flag")
    for name, lane in lock["lanes"].items():
        old = baseline["native_lanes"][name]
        require(old["server_build"] == lane["build"] and old["server_sha256"] == lane["sha256"],
                name + ": baseline server mismatch")
    return core_jar, addon_jar, probe


def verify_result(lock, lane_name, work):
    lane = lock["lanes"][lane_name]
    core, addon = lock["core"], lock["addon"]
    receipt = json.loads((work / "runtime-receipt.json").read_text())
    expected = {
        "completed": True, "creative_config_restored": True,
        "core_scope": "unpublished-candidate", "core_candidate": core,
        "core_sha256": core["sha256"], "source_commit": addon["source"],
        "distribution_name": addon["name"], "addon_sha256": addon["sha256"],
        "probe_sha256": addon["probe_sha256"], "software": lane["software"],
        "minecraft": lane["minecraft"], "server_build": lane["build"],
        "server_sha256": lane["sha256"],
        "test_only_folia_descriptor": lane["software"] == "folia",
    }
    for key, value in expected.items():
        require(receipt.get(key) == value, "Candidate receipt mismatch: " + key)
    if lane["software"] == "folia":
        require(receipt["installed_addon_sha256"] != addon["sha256"], "Missing private Folia fixture")
    else:
        require(receipt["installed_addon_sha256"] == addon["sha256"], "Changed installed distribution")
    verify_storage_evidence(work, receipt, lane["software"])
    for phase in RUNTIME_PHASES:
        log = work / f"{phase}.console.log"
        require(digest(log) == receipt[f"{phase}_log_sha256"], "Changed candidate console " + phase)
        validate_log(log.read_text(encoding="utf-8", errors="replace"), phase, lane["software"])
    return {"status": "DIAGNOSTIC_PASS", "scope": lock["scope"], "lane": lane_name,
            "core": core, "addon": addon, "receipt": receipt,
            "limitations": "Current master baseline only. Not a core fix, release approval, or Folia admission."}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--lane", required=True)
    parser.add_argument("--inputs", type=pathlib.Path, required=True)
    parser.add_argument("--work", type=pathlib.Path, required=True)
    args = parser.parse_args()
    lock = json.loads(LOCK.read_text())
    require(lock["scope"] == "diagnostic-only-current-master-not-a-fix", "Unsupported candidate scope")
    require(args.lane in lock["lanes"], "Unreviewed server lane")
    core, addon, probe = verify_inputs(lock, args.inputs)
    lane = lock["lanes"][args.lane]
    paper_smoke.main(["--software", lane["software"], "--minecraft", lane["minecraft"],
                      "--server-build", str(lane["build"]), "--source", lock["addon"]["source"],
                      "--core", str(core), "--addon", str(addon), "--probe", str(probe),
                      "--work", str(args.work)], core_candidate=lock["core"])
    result = verify_result(lock, args.lane, args.work)
    (args.work / "candidate-verification.json").write_text(json.dumps(result, indent=2) + "\n")
    print("DIAGNOSTIC_PASS: exact unpublished core and previously verified universal addon")


if __name__ == "__main__":
    main()
