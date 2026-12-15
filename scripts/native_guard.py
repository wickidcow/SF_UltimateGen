"""Isolated CI only. No release credentials or deployment steps."""
import json
import pathlib
import controller_audit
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
    for path in ("src/main", "src/test", "build.gradle.kts", "gradle.properties"):
        assert git("rev-parse", f"HEAD:{path}") == git("rev-parse", f"{addon_commit}:{path}")
    inputs = pathlib.Path("inputs")
    core = inputs / "candidate.jar"
    assert (inputs / "core.commit").read_text().strip() == lock["core"]
    candidate = dict(source=lock["core"], descriptor_version="4.1.84", sha256=paper_smoke.digest(core),
                     scheduled_energy_net=True)
    work = pathlib.Path("build/guard-paper")
    paper_smoke.main([
        "--minecraft", pin["minecraft"], "--server-build", str(pin["build"]),
        "--core", str(core), "--addon", str(inputs / "SF_UltimateGenerator3.0.0.jar"),
        "--probe", str(inputs / "UltimateGeneratorsRuntimeProbe.jar"),
        "--work", str(work), "--source", source,
    ], core_candidate=candidate, reviewed_paper=pin if lane == "paper-26.4" else None,
        checkpoint_audit=controller_audit.audit)
    log = (work / "first.console.log").read_text(errors="replace")
    expected = "SFUG_GUARD_PATH_PASS native=true fixed=8 variable=2"
    assert log.count(expected) == 1, expected
    receipt = json.loads((work / "runtime-receipt.json").read_text())
    assert receipt["completed"] and receipt["server_sha256"] == pin["sha256"]
    assert receipt["addon_sha256"] == lock["addon_sha256"]
    restart = (work / "restart.console.log").read_text(errors="replace")
    for phase, console, amounts in (("first", log, (13, 26, 40, 80)), ("restart", restart, (40, 80, 40, 80))):
        assert console.count(f"SFUG_LIVE_PASS {phase} cases=4") == 1
        assert "Holding native fuel" not in console and "Cannot checkpoint fuel" not in console
        for y, progress, rate in zip((190, 210, 230, 250), amounts, (18, 10, 18, 10)):
            assert console.count(f"SFUG_LIVE_CASE y={y} ticks={progress} joules={progress*rate}") == 1
    for phase in ("first", "restart", "final"):
        assert receipt[f"controller_{phase}_sha256"] == paper_smoke.digest(work / f"controller-{phase}.json")
    proof = dict(scope="Scheduled EnergyNet, automatic clean stop and remaining native ticks",
                 resumed_joules=[486, 540, 0, 0], returned_containers=4,
                 core=lock["core"], source=source, lane=lane, addon=receipt["addon_sha256"],
                 restart_log=receipt["restart_log_sha256"], audits={
                     p: receipt[f"controller_{p}_sha256"] for p in ("first", "restart", "final")})
    (work / "fuel-proof.json").write_text(json.dumps(proof, indent=2) + "\n")
    print("SCHEDULED_ENERGYNET_PASS", lane, proof)


if __name__ == "__main__":
    main(sys.argv[1])
