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
    fixture = paper_smoke.digest(pathlib.Path("scripts/fixtures/ControllerPaymentFixture.java"))
    assert fixture == (inputs / "fixture.sha256").read_text().strip()
    candidate = dict(source=lock["core"], descriptor_version="4.1.84", sha256=paper_smoke.digest(core),
                     fixture_sha256=fixture, test_only=True)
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
    assert log.count("SFUG_CONTROLLER_SEED PASS cases=4 charge=73") == 1
    restart = (work / "restart.console.log").read_text(errors="replace")
    assert restart.count("SFUG_CONTROLLER_SUSPEND PASS cases=4") == 1
    assert restart.count("SFUG_CONTROLLER_SUSPEND SFUG_") == 4
    assert restart.count("SFUG_CACHE_GUARD PASS cases=4 lookups=4096 writes=24 stale=4") == 1
    assert log.count("SFUG_PAYMENT_MEASURE SFUG_DRAGON_BREATH_GENERATOR ticks=27 joules=486") == 1
    assert log.count("SFUG_PAYMENT_MEASURE SFUG_ENLARGED_LAVA_GENERATOR ticks=54 joules=540") == 1
    assert restart.count("SFUG_PAYMENT_PASS dragon=486 lava=540 receivers=2 stale=2") == 1
    for phase in ("first", "restart", "final"):
        assert receipt[f"controller_{phase}_sha256"] == paper_smoke.digest(work / f"controller-{phase}.json")
    proof = dict(scope="test-only core fixture, measured unallocated output, controlled payment and suspension",
                 fixture_sha256=fixture, measured=paper_smoke.digest(work / "measured-fuel.tsv"),
                 credited=paper_smoke.digest(work / "credited-fuel.tsv"),
                 cache=dict(lookups=4096, attempted_writes=24, stale_requests_refused=4),
                 core=lock["core"], source=source, lane=lane, addon=receipt["addon_sha256"],
                 restart_log=receipt["restart_log_sha256"], audits={
                     p: receipt[f"controller_{p}_sha256"] for p in ("first", "restart", "final")})
    (work / "fuel-proof.json").write_text(json.dumps(proof, indent=2) + "\n")
    print("CONTROLLER_SUSPEND_PASS", lane, proof)


if __name__ == "__main__":
    main(sys.argv[1])
