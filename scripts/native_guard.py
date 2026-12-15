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
    expected = "SFUG_GUARD_PATH_PASS native=true fixed=9 variable=2"
    assert log.count(expected) == 1, expected
    receipt = json.loads((work / "runtime-receipt.json").read_text())
    assert receipt["completed"] and receipt["server_sha256"] == pin["sha256"]
    assert receipt["addon_sha256"] == lock["addon_sha256"]
    assert receipt["interruption_sha256"] == paper_smoke.digest(work / "interruption.json")
    restart = (work / "restart.console.log").read_text(errors="replace")
    assert log.count("SFUG_CHUNK_PASS absent=40 active=") == 1
    assert log.count("SFUG_CHUNK_RESUME y=120 progress=") == 1
    assert log.count("SFUG_CHUNK_RESUME y=145 progress=40") == 1
    assert log.count("SFUG_TRACKED_REPLACE listener retired=5") == 1
    assert restart.count("SFUG_TRACKED_REPLACE controller retired=8") == 1
    for phase, console in (("first", log), ("restart", restart)):
        assert console.count(f"SFUG_LIVE_PASS {phase} cases=17") == 1
        assert "Holding native fuel" not in console and "Cannot checkpoint fuel" not in console
        for y, _, total, paid, rate, _ in controller_audit.CASES:
            progress = paid if phase == "first" else total
            debit = 2048 if y == 300 and phase == "restart" else 0
            line = f"SFUG_LIVE_CASE y={y} ticks={progress} joules={progress*rate} withdrawn={debit}"
            retired = 5 if y == 170 else 8 if y == 195 and phase == "restart" else 0
            assert console.count(f"{line} retired={retired}") == 1, line
    for phase in ("first", "restart", "final"):
        assert receipt[f"controller_{phase}_sha256"] == paper_smoke.digest(work / f"controller-{phase}.json")
    proof = dict(scope="Scheduled EnergyNet, automatic clean stop and remaining native ticks",
                 resumed_joules=[(total-paid+(8 if y == 195 else 0))*rate
                                 for y, _, total, paid, rate, _ in controller_audit.CASES],
                 returned_containers=12, withdrawal=2048, unloaded_ticks=40, retired_ticks=[5, 8],
                 core=lock["core"], source=source, lane=lane, addon=receipt["addon_sha256"],
                 restart_log=receipt["restart_log_sha256"], audits={
                     p: receipt[f"controller_{p}_sha256"] for p in ("first", "restart", "final")})
    (work / "fuel-proof.json").write_text(json.dumps(proof, indent=2) + "\n")
    print("SCHEDULED_ENERGYNET_PASS", lane, proof)


if __name__ == "__main__":
    main(sys.argv[1])
