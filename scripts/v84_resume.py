#!/usr/bin/env python3
"""Run the already qualified UltimateGenerators bytes against one exact v84 draft."""
import argparse
import json
import pathlib

import paper_smoke
from candidate_core import validate_lock, verify_core_provenance, verify_inputs, verify_result
from verify_universal_receipts import require

LOCK = pathlib.Path(__file__).resolve().parent.parent / "compatibility" / "v84-resume-lock.json"


def load_lock():
    lock = json.loads(LOCK.read_text())
    validate_lock(lock)
    require(lock["core"]["descriptor_version"] == "4.1.84"
            and lock["core"]["provenance"]["pull_request"] == 747
            and lock["core"]["provenance"]["head_source"] == "3cb1302d8965ab8142cd633b852faf8c93bfdbee",
            "Expected the reviewed integration candidate")
    paper_smoke.validate_reviewed_paper(lock["experimental_paper"])
    return lock


def run(lane_name, root, work):
    lock = load_lock()
    require(lane_name in ("paper-26.3", "paper-26.4"), "Unreviewed v84 diagnostic lane")
    core, addon, probe = verify_inputs(lock, root)
    # The prior published-core baseline covers exactly the historical six
    # lanes. Never pretend that it contains a 26.4 receipt.
    experimental = lock["experimental_paper"] if lane_name == "paper-26.4" else None
    lane = experimental or lock["lanes"][lane_name]
    paper_smoke.main(["--software", "paper", "--minecraft", lane["minecraft"],
                      "--server-build", str(lane["build"]), "--source", lock["addon"]["source"],
                      "--core", str(core), "--addon", str(addon), "--probe", str(probe),
                      "--work", str(work)], core_candidate=lock["core"], reviewed_paper=experimental)
    result_lock = dict(lock, lanes=dict(lock["lanes"], **{lane_name: lane}))
    result = verify_result(result_lock, lane_name, work)
    if experimental:
        receipt = result["receipt"]
        require(receipt["channel"] == "ALPHA" and receipt["server_url"] == experimental["url"]
                and receipt["pin_source"] == experimental["pin_source"],
                "Experimental launcher provenance mismatch")
    result["scope"] = "diagnostic-only-v84-draft"
    result["limitations"] = (
        "Unpublished exact v84 draft and newly qualified addon bytes; native probe only. "
        "No stable 26.4 claim, active fuel restore, historical migration, Folia admission or release approval.")
    (work / "candidate-verification.json").write_text(json.dumps(result, indent=2) + "\n")
    print("DIAGNOSTIC_PASS: exact v84 draft and current qualified UltimateGenerators distribution")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--lane", required=True)
    parser.add_argument("--inputs", type=pathlib.Path, required=True)
    parser.add_argument("--work", type=pathlib.Path, required=True)
    args = parser.parse_args()
    run(args.lane, args.inputs, args.work)
