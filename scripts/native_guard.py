"""Isolated CI only. No release credentials or deployment steps."""
import json
import pathlib
import subprocess
import sys

import paper_smoke


def git(*args):
    return subprocess.check_output(["git", *args], text=True).strip()


def main(lane):
    lock = json.loads(pathlib.Path("compatibility/native-guard.json").read_text())
    pin = lock["lanes"][lane]
    source = git("rev-parse", "HEAD")
    addon_commit = lock["addon"]
    git("merge-base", "--is-ancestor", addon_commit, source)
    for path in ("src", "build.gradle.kts", "gradle.properties"):
        assert git("rev-parse", f"HEAD:{path}") == git("rev-parse", f"{addon_commit}:{path}")
    inputs = pathlib.Path("inputs")
    baseline = lane == "paper-1.21.11"
    core = inputs / ("published.jar" if baseline else "candidate.jar")
    candidate = None
    if not baseline:
        assert (inputs / "core.commit").read_text().strip() == lock["core"]
        candidate = dict(source=lock["core"], descriptor_version="4.1.84", sha256=paper_smoke.digest(core))
    work = pathlib.Path("build/guard-paper")
    paper_smoke.main([
        "--minecraft", pin["minecraft"], "--server-build", str(pin["build"]),
        "--core", str(core), "--addon", str(inputs / "SF_UltimateGenerator3.0.0.jar"),
        "--probe", str(inputs / "UltimateGeneratorsRuntimeProbe.jar"),
        "--work", str(work), "--source", source,
    ], core_candidate=candidate, reviewed_paper=pin if lane == "paper-26.4" else None)
    log = (work / "first.console.log").read_text(errors="replace")
    expected = f"SFUG_GUARD_PATH_PASS native={str(not baseline).lower()} fixed=8 variable=2"
    assert log.count(expected) == 1, expected
    receipt = json.loads((work / "runtime-receipt.json").read_text())
    assert receipt["completed"] and receipt["server_sha256"] == pin["sha256"]
    print("GUARD_QUALIFIED", lane, expected, receipt["addon_sha256"], receipt["core_sha256"])


if __name__ == "__main__":
    main(sys.argv[1])
