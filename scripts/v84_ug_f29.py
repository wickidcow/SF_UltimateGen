#!/usr/bin/env python3
"""Diagnostic of exact failed-old-core addon matrix vs separately qualified v84 draft.

The addon run deliberately did NOT succeed overall. Verify known failures,
the independently successful corrected-core cohort and exact bytes before
starting disposable Paper 26.3 / experimental 26.4 server processes.
This program cannot publish a release or waive a failed build.
"""
import argparse
import json
import pathlib
import re
import zipfile

import paper_smoke
from candidate_core import validate_lock, verify_core_provenance, verify_result
from paper_smoke import digest
from verify_universal_receipts import require

LOCK = pathlib.Path(__file__).resolve().parent.parent / "compatibility" / "v84-ug-f29-lock.json"
EXPECTED_ADDON = "f29fc10b56874e262992e5537a96c64a059d2685"
EXPECTED_CORE = "f4898309dc09da438c4d385c77259a923257399e"
EXPECTED_HEAD = "3cb1302d8965ab8142cd633b852faf8c93bfdbee"
EXPECTED_FAILED = {
    "Native runtime (purpur-26.3)",
    "Native runtime (paper-26.3)",
    "Native runtime (leaf-26.2)",
}
CORRECTED = {f"Current addon / corrected core ({lane})" for lane in (
    "paper-1.21.11", "paper-26.2", "paper-26.3",
    "purpur-26.3", "folia-26.3", "leaf-26.2"
)}
OTHER_SUCCESS = {
    "Build one universal addon JAR",
    "Connected player guide and native crafting (Paper 1.21.11)",
    "Native runtime (paper-1.21.11)",
    "Native runtime (paper-26.2)",
    "Native runtime (folia-26.3)",
    "Verify complete corrected-core diagnostic matrix",
}
EXPECTED_SKIPPED = {"Verify universal artifact and all native receipts"}


def load_lock():
    lock = json.loads(LOCK.read_text(encoding="utf-8"))
    validate_lock(lock)
    require(lock["core"]["source"] == EXPECTED_CORE
            and lock["core"]["provenance"]["head_source"] == EXPECTED_HEAD
            and lock["core"]["run_id"] == 49184497179
            and lock["addon"]["source"] == EXPECTED_ADDON
            and lock["addon"]["run_id"] == 49208746259
            and lock["addon"]["verification_artifact_id"] == 16714929512,
            "Unreviewed source/run identity")
    paper_smoke.validate_reviewed_paper(lock["experimental_paper"])
    return lock


def verify_failed_cohort(lock, run, jobs):
    require(run.get("id") == lock["addon"]["run_id"]
            and run.get("event") == "push"
            and run.get("head_sha") == EXPECTED_ADDON
            and run.get("head_branch") == "feat/legacy-generator-foundation"
            and run.get("name") == "Build UltimateGenerators"
            and run.get("status") == "completed"
            and run.get("conclusion") == "failure",
            "Expected exact known failed published-core cohort")
    rows = jobs.get("jobs")
    require(isinstance(rows, list) and len(rows) == 16
            and all(isinstance(row, dict) and row.get("status") == "completed"
                    for row in rows), "Incomplete failed-core job cohort")
    by_name = {row.get("name"): row.get("conclusion") for row in rows}
    require(len(by_name) == 16
            and set(by_name) == EXPECTED_FAILED | CORRECTED | OTHER_SUCCESS | EXPECTED_SKIPPED,
            "Changed published-core/cohort job identities")
    require({k for k, v in by_name.items() if v == "failure"} == EXPECTED_FAILED
            and {k for k, v in by_name.items() if v == "success"} == CORRECTED | OTHER_SUCCESS
            and {k for k, v in by_name.items() if v == "skipped"} == EXPECTED_SKIPPED,
            "Unexpected failed-cohort job outcomes")


def checked(path, sha, size, label):
    require(path.is_file() and not path.is_symlink() and path.stat().st_size == size
            and digest(path) == sha, label + " exact size/SHA mismatch")
    with zipfile.ZipFile(path) as jar:
        entries = jar.namelist()
        require(jar.testzip() is None and len(entries) == len(set(entries)), label + " invalid JAR")


def verify_inputs(lock, root):
    core = root / "core" / lock["core"]["name"]
    addon = root / "addon" / lock["addon"]["name"]
    probe = root / "probe" / "UltimateGeneratorsRuntimeProbe.jar"
    verification = root / "verification" / "current-candidate-matrix.json"
    checked(core, lock["core"]["sha256"], lock["core"]["size"], "Unpublished v84 core")
    checked(addon, lock["addon"]["sha256"], lock["addon"]["size"], "Current addon")
    require(probe.is_file() and not probe.is_symlink()
            and digest(probe) == lock["addon"]["probe_sha256"]
            and zipfile.is_zipfile(probe), "Wrong internal runtime probe")
    require((root / "probe" / "source-commit.txt").read_text().strip() == EXPECTED_ADDON,
            "Wrong internal probe source")
    require(verification.is_file() and not verification.is_symlink()
            and digest(verification) == lock["addon"]["verification_sha256"],
            "Wrong corrected-core receipt")
    cohort = json.loads(verification.read_text(encoding="utf-8"))
    require(cohort.get("status") == "DIAGNOSTIC_MATRIX_PASS"
            and cohort.get("scope") == "diagnostic-only-current-addon-reviewed-core"
            and cohort.get("addon", {}).get("source") == EXPECTED_ADDON
            and cohort["addon"].get("sha256") == lock["addon"]["sha256"]
            and cohort["addon"].get("probe_sha256") == lock["addon"]["probe_sha256"]
            and set(cohort.get("lanes", {})) == set(lock["lanes"]),
            "Corrected-core matrix receipt does not match exact current addon")
    for name, lane in lock["lanes"].items():
        observed = cohort["lanes"][name]
        require(observed["server_build"] == lane["build"]
                and observed["server_sha256"] == lane["sha256"],
                "Corrected-core server pin mismatch: " + name)
    with zipfile.ZipFile(core) as jar:
        descriptor = jar.read("plugin.yml").decode("utf-8")
        require(re.search(r"(?m)^name:\s*Slimefun\s*$", descriptor) is not None
                and re.search(r"(?m)^version:\s*['\"]?4\.1\.84['\"]?\s*$", descriptor) is not None,
                "Unpublished v84 core descriptor mismatch")
    with zipfile.ZipFile(addon) as jar:
        descriptor = jar.read("plugin.yml")
        require(b"folia-supported:" not in descriptor and b"3.0.0" in descriptor,
                "Unreviewed production addon descriptor")
    return core, addon, probe


def run(lane_name, root, work):
    lock = load_lock()
    require(lane_name in ("paper-26.3", "paper-26.4"),
            "Only exact reviewed Paper diagnostic lanes are allowed")
    core, addon, probe = verify_inputs(lock, root)
    experimental = lock["experimental_paper"] if lane_name == "paper-26.4" else None
    lane = experimental or lock["lanes"][lane_name]
    paper_smoke.main([
        "--software", "paper", "--minecraft", lane["minecraft"],
        "--server-build", str(lane["build"]), "--source", EXPECTED_ADDON,
        "--core", str(core), "--addon", str(addon), "--probe", str(probe),
        "--work", str(work)
    ], core_candidate=lock["core"], reviewed_paper=experimental)
    selected = dict(lock, lanes=dict(lock["lanes"], **{lane_name: lane}))
    result = verify_result(selected, lane_name, work)
    if experimental:
        receipt = result["receipt"]
        require(receipt["channel"] == "ALPHA"
                and receipt["server_url"] == experimental["url"]
                and receipt["pin_source"] == experimental["pin_source"],
                "Changed experimental launcher identity")
    result["scope"] = "diagnostic-only-v84-f29-failed-published-core"
    result["limitations"] = ("The current addon overall published-core matrix FAILED in three "
                             "documented immutable v4.1.83 lanes. This diagnostic only "
                             "tests the exact new addon with unpublished v84 on a pinned "
                             "Paper build. No release, stable-26.4, historical migration, "
                             "Folia admission, or active-fuel restart claim.")
    (work / "candidate-verification.json").write_text(json.dumps(result, indent=2) + "\n")
    print("DIAGNOSTIC_V84_F29_PASS", lane_name, EXPECTED_ADDON)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--lane", required=True)
    parser.add_argument("--inputs", type=pathlib.Path, required=True)
    parser.add_argument("--work", type=pathlib.Path, required=True)
    args = parser.parse_args()
    run(args.lane, args.inputs, args.work)
