#!/usr/bin/env python3
"""Diagnostic-only testing of reviewed raw core and addon CI assets."""
import argparse
import json
import pathlib
import re
import zipfile

import paper_smoke
from paper_smoke import CORE_SHA256, LEAF_URL, RUNTIME_PHASES, digest, validate_log
from verify_universal_receipts import require, valid_sha
from storage_audit import verify_storage_evidence

LOCK = pathlib.Path(__file__).resolve().parent.parent / "compatibility" / "candidate-core-lock.json"


def validate_lock(lock):
    require(lock.get("scope") in ("diagnostic-only-current-master-not-a-fix",
                                  "diagnostic-only-reviewed-core"), "Unsupported candidate scope")
    core, addon = lock["core"], lock["addon"]
    require(core.get("repository") == "wickidcow/Slimefun-Legacy"
            and addon.get("repository") == "wickidcow/SF_UltimateGen", "Unreviewed repository")
    version = core.get("descriptor_version")
    require(isinstance(version, str) and re.fullmatch(r"4\.1\.[0-9]+(?:[-+][A-Za-z0-9.-]+)?", version),
            "Invalid core descriptor version")
    require(core.get("name") == f"Slimefun-Legacy{version}.jar", "Unexpected core artifact name")
    require(isinstance(addon.get("name"), str)
            and re.fullmatch(r"SF_UltimateGenerator3\.0\.[0-9]+\.jar", addon["name"]),
            "Unexpected addon artifact name")
    for pin in (core, addon):
        require(isinstance(pin.get("source"), str) and re.fullmatch(r"[0-9a-f]{40}", pin["source"]),
                "Invalid source revision")
        require(isinstance(pin.get("sha256"), str) and re.fullmatch(r"[0-9a-f]{64}", pin["sha256"]),
                "Invalid artifact digest")
        for key in ("run_id", "artifact_id", "size"):
            require(type(pin.get(key)) is int and pin[key] > 0, "Invalid artifact pin: " + key)
    require(core["sha256"] != CORE_SHA256, "Published core cannot be relabeled")
    provenance = core.get("provenance")
    if provenance is not None:
        require(lock["scope"] == "diagnostic-only-reviewed-core"
                and isinstance(provenance, dict)
                and set(provenance) == {"event", "branch", "pull_request", "head_source", "base_source", "tree",
                                         "repository_id"}
                and provenance["repository_id"] == 1309316921
                and type(provenance["repository_id"]) is int
                and provenance["event"] == "pull_request"
                and isinstance(provenance["branch"], str)
                and re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._/-]*", provenance["branch"])
                and type(provenance["pull_request"]) is int and provenance["pull_request"] > 0,
                "Invalid reviewed PR build provenance")
        require(all(isinstance(provenance[key], str) and re.fullmatch(r"[0-9a-f]{40}", provenance[key])
                    for key in ("head_source", "base_source", "tree"))
                and len({core["source"], provenance["head_source"], provenance["base_source"]}) == 3,
                "Invalid PR checkout revision")
    for key in ("probe_sha256", "verification_sha256"):
        require(isinstance(addon.get(key), str) and re.fullmatch(r"[0-9a-f]{64}", addon[key]),
                "Invalid internal artifact digest")
    for key in ("probe_artifact_id", "verification_artifact_id"):
        require(type(addon.get(key)) is int and addon[key] > 0, "Invalid internal artifact ID")
    require(set(lock.get("lanes", {})) == {"paper-1.21.11", "paper-26.2", "paper-26.3",
                                           "purpur-26.3", "folia-26.3", "leaf-26.2"},
            "Incomplete reviewed diagnostic lanes")
    for name, lane in lock["lanes"].items():
        software, minecraft = name.split("-", 1)
        require(lane.get("software") == software and lane.get("minecraft") == minecraft
                and type(lane.get("build")) is int and lane["build"] > 0
                and isinstance(lane.get("sha256"), str) and re.fullmatch(r"[0-9a-f]{64}", lane["sha256"]),
                "Invalid reviewed server pin: " + name)


def verify_core_provenance(lock, run, checkout=None, pull_request=None):
    """Verify the actual checkout, not merely the PR head reported by the Actions API."""
    validate_lock(lock)
    core = lock["core"]
    require(run.get("id") == core["run_id"] and run.get("conclusion") == "success"
            and run.get("name") == "Build Slimefun Legacy", "Unexpected core build run")
    provenance = core.get("provenance")
    if provenance is None:
        require(run.get("event") == "push" and run.get("head_branch") == "master"
                and run.get("head_sha") == core["source"], "Unexpected master build provenance")
        return
    repo_id = provenance["repository_id"]
    require(run.get("event") == "pull_request" and run.get("head_branch") == provenance["branch"]
            and run.get("head_sha") == provenance["head_source"]
            and run.get("repository", {}).get("id") == repo_id
            and run.get("head_repository", {}).get("id") == repo_id, "Unexpected PR build provenance")
    # GitHub may clear a historical run's pull_requests association after the
    # PR merges. Read the PR independently and verify its identity as well as
    # the immutable run head, merge checkout parents and exact core artifact.
    # The PR's live head SHA is mutable and is never used as build identity.
    require(isinstance(pull_request, dict)
            and pull_request.get("number") == provenance["pull_request"]
            and pull_request.get("base", {}).get("ref") == "master"
            and pull_request.get("head", {}).get("ref") == provenance["branch"]
            and pull_request.get("head", {}).get("repo", {}).get("id") == repo_id
            and pull_request.get("base", {}).get("repo", {}).get("id") == repo_id,
            "Reviewed PR identity mismatch")
    associations = run.get("pull_requests")
    require(isinstance(associations, list), "Missing run PR association field")
    if associations:
        require(any(pr.get("number") == provenance["pull_request"]
                    and pr.get("base", {}).get("ref") == "master"
                    and pr.get("head", {}).get("ref") == provenance["branch"]
                    and pr.get("head", {}).get("repo", {}).get("id") == repo_id
                    and pr.get("base", {}).get("repo", {}).get("id") == repo_id
                    for pr in associations), "Run PR identity mismatch")
    else:
        # Without a recorded association, require an independently verified
        # merged PR. An open, rejected or merely closed PR cannot substitute.
        require(pull_request.get("state") == "closed"
                and pull_request.get("merged") is True,
                "Historical run lost PR association without a verified merge")
    require(isinstance(checkout, dict) and checkout.get("sha") == core["source"]
            and checkout.get("tree", {}).get("sha") == provenance["tree"]
            and [p.get("sha") for p in checkout.get("parents", [])]
            == [provenance["base_source"], provenance["head_source"]],
            "PR merge checkout mismatch")


def checked_file(path, pin, label):
    require(path.is_file() and not path.is_symlink(), label + ": expected regular file")
    require(path.stat().st_size == pin["size"] and digest(path) == pin["sha256"],
            label + ": exact artifact mismatch")
    with zipfile.ZipFile(path) as jar:
        require(jar.testzip() is None and len(jar.namelist()) == len(set(jar.namelist())),
                label + ": invalid JAR")


def verify_inputs(lock, root):
    validate_lock(lock)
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
        "core_descriptor_version": core["descriptor_version"],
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
        require(valid_sha(receipt.get("installed_addon_sha256"))
                and receipt["installed_addon_sha256"] != addon["sha256"], "Missing private Folia fixture")
    else:
        require(receipt["installed_addon_sha256"] == addon["sha256"], "Changed installed distribution")
    bootstrap = work / "leaf-loader.bootstrap.console.log"
    bootstrap_sha = receipt.get("leaf_bootstrap_sha256")
    if bootstrap_sha is not None:
        require(lane["software"] == "leaf" and valid_sha(bootstrap_sha) and bootstrap.is_file()
                and digest(bootstrap) == bootstrap_sha, "Invalid candidate Leaf loader evidence")
    else:
        require(not bootstrap.exists(), "Unrecorded candidate loader bootstrap log")
    if lane["software"] == "leaf":
        require(receipt.get("server_url") == LEAF_URL
                and receipt.get("pin_evidence") == "47594154524/15964286003",
                "Candidate Leaf download identity mismatch")
    require((work / "smoke-result.txt").read_text(encoding="utf-8").startswith(
            f"PASS: four {lane['software']} boots,"), "Missing native candidate pass result")
    verify_storage_evidence(work, receipt, lane["software"])
    for phase in RUNTIME_PHASES:
        log = work / f"{phase}.console.log"
        require(digest(log) == receipt[f"{phase}_log_sha256"], "Changed candidate console " + phase)
        validate_log(log.read_text(encoding="utf-8", errors="replace"), phase, lane["software"],
                     core_version=core["descriptor_version"])
    return {"status": "DIAGNOSTIC_PASS", "scope": lock["scope"], "lane": lane_name,
            "core": core, "addon": addon, "receipt": receipt,
            "limitations": "Reviewed unpublished core diagnostic only. Not release approval or Folia admission."}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--lane", required=True)
    parser.add_argument("--inputs", type=pathlib.Path, required=True)
    parser.add_argument("--work", type=pathlib.Path, required=True)
    args = parser.parse_args()
    lock = json.loads(LOCK.read_text())
    validate_lock(lock)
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
