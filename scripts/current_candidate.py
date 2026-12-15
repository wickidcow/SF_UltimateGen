#!/usr/bin/env python3
"""Test the same-run addon/probe against reviewed core bytes; never certify a release."""
import argparse
import json
import pathlib
import re
import zipfile

import paper_smoke
from candidate_core import LOCK, checked_file, validate_lock, verify_core_provenance, verify_result
from verify_universal_receipts import require, valid_sha


def verify_current_artifacts(lock, addon, probe_dir, source, addon_sha, probe_sha):
    validate_lock(lock)
    require(re.fullmatch(r"[0-9a-f]{40}", source) is not None, "Invalid current addon source")
    require(valid_sha(addon_sha) and valid_sha(probe_sha), "Missing same-run build digests")
    require((probe_dir / "source-commit.txt").read_text().strip() == source,
            "Same-run probe source mismatch")
    require((probe_dir / "reproducibility.txt").read_text().strip()
            == "PASS: independently rebuilt baseline JAR and probe are byte-identical.",
            "Missing reproducible same-run build evidence")
    version = re.fullmatch(r"SF_UltimateGenerator(3\.0\.[0-9]+)\.jar", addon.name)
    require(version is not None, "Unexpected same-run distribution filename")
    probe = probe_dir / "UltimateGeneratorsRuntimeProbe.jar"
    for path, sha, label in ((addon, addon_sha, "Addon"), (probe, probe_sha, "Probe")):
        require(path.is_file() and not path.is_symlink(), label + ": expected regular file")
        checked_file(path, {"size": path.stat().st_size, "sha256": sha}, label)
    with zipfile.ZipFile(addon) as jar:
        names = jar.namelist()
        descriptor = jar.read("plugin.yml").decode("utf-8")
        require(re.search(r"(?m)^version:\s*['\"]?" + re.escape(version.group(1))
                          + r"['\"]?\s*$", descriptor) is not None,
                "Distribution descriptor version mismatch")
        require("folia-supported:" not in descriptor, "Experimental Folia flag in production addon")
        require("com/wickidcow/ultimategenerators/UltimateGenerators.class" in names
                and not any(n.startswith("com/wickidcow/ultimategenerators/probe/") for n in names),
                "Unexpected production addon contents")
    # This evidence is not the historical published-core baseline in the lock.
    # Retain the reviewed core/server pins but bind this run's exact addon/probe
    # independently. Never fabricate a published-core verification receipt.
    current = {
        "scope": "diagnostic-only-current-addon-reviewed-core",
        "core": lock["core"], "lanes": lock["lanes"],
        "addon": {"repository": "wickidcow/SF_UltimateGen", "source": source,
                  "name": addon.name, "sha256": addon_sha, "probe_sha256": probe_sha},
    }
    return current, probe


def verify_current_inputs(lock, core, addon, probe_dir, source, addon_sha, probe_sha):
    current, probe = verify_current_artifacts(lock, addon, probe_dir, source, addon_sha, probe_sha)
    require(core.name == lock["core"]["name"], "Unexpected core filename")
    checked_file(core, lock["core"], "Reviewed core")
    return current, probe


def verify_matrix(current, root):
    """Revalidate every retained lane rather than trusting job names or PASS text."""
    require(current.get("scope") == "diagnostic-only-current-addon-reviewed-core",
            "Unexpected current-addon matrix scope")
    expected = {"current-candidate-" + lane for lane in current["lanes"]}
    require(root.is_dir() and {entry.name for entry in root.iterdir()} == expected,
            "Incomplete or unexpected corrected-core matrix evidence")
    lanes = {}
    core = current["core"]
    for lane in sorted(current["lanes"]):
        directory = root / ("current-candidate-" + lane)
        require(directory.is_dir() and not directory.is_symlink(), "Invalid candidate evidence directory")
        provenance = json.loads((directory / "compatibility/candidate-core-lock.json").read_text())
        validate_lock(provenance)
        require(provenance["core"] == core and provenance["lanes"] == current["lanes"],
                lane + ": reviewed core/server pin changed")
        verify_core_provenance(provenance, json.loads((directory / "current-core-run.json").read_text()),
                               json.loads((directory / "current-core-checkout.json").read_text()),
                               json.loads((directory / "current-core-pr.json").read_text()))
        artifacts = json.loads((directory / "current-core-artifacts.json").read_text())["artifacts"]
        matches = [artifact for artifact in artifacts if artifact.get("id") == core["artifact_id"]]
        require(len(matches) == 1 and matches[0].get("name") == core["name"]
                and matches[0].get("expired") is False
                and matches[0].get("digest") == "sha256:" + core["sha256"],
                lane + ": core artifact provenance mismatch")
        work = directory / "build/current-candidate-smoke"
        result = verify_result(current, lane, work)
        saved = json.loads((work / "current-candidate-verification.json").read_text())
        require(saved == result, lane + ": retained verification receipt changed")
        lanes[lane] = {
            "verification_sha256": paper_smoke.digest(work / "current-candidate-verification.json"),
            "runtime_receipt_sha256": paper_smoke.digest(work / "runtime-receipt.json"),
            "server_build": result["receipt"]["server_build"],
            "server_sha256": result["receipt"]["server_sha256"],
        }
    return {"status": "DIAGNOSTIC_MATRIX_PASS", "scope": current["scope"],
            "core": core, "addon": current["addon"], "lanes": lanes,
            "limitations": "Unpublished corrected-core diagnostics only. No stable release or Folia admission."}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--lane", required=True)
    parser.add_argument("--source", required=True)
    parser.add_argument("--core", type=pathlib.Path, required=True)
    parser.add_argument("--addon", type=pathlib.Path, required=True)
    parser.add_argument("--probe-dir", type=pathlib.Path, required=True)
    parser.add_argument("--addon-sha", required=True)
    parser.add_argument("--probe-sha", required=True)
    parser.add_argument("--work", type=pathlib.Path, required=True)
    args = parser.parse_args()
    lock = json.loads(LOCK.read_text())
    current, probe = verify_current_inputs(lock, args.core, args.addon, args.probe_dir,
                                          args.source, args.addon_sha, args.probe_sha)
    require(args.lane in current["lanes"], "Unreviewed current-addon lane")
    lane = current["lanes"][args.lane]
    paper_smoke.main(["--software", lane["software"], "--minecraft", lane["minecraft"],
                      "--server-build", str(lane["build"]), "--source", args.source,
                      "--core", str(args.core), "--addon", str(args.addon), "--probe", str(probe),
                      "--work", str(args.work)], core_candidate=current["core"])
    result = verify_result(current, args.lane, args.work)
    (args.work / "current-candidate-verification.json").write_text(json.dumps(result, indent=2) + "\n")
    print("DIAGNOSTIC_PASS: exact same-run addon and reviewed unpublished core")


if __name__ == "__main__":
    main()
