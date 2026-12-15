"""Isolated CI only. No release credentials or deployment steps."""
import json
import pathlib
import sqlite3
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
    candidate = dict(source=lock["core"], descriptor_version="4.1.84", sha256=paper_smoke.digest(core))
    work = pathlib.Path("build/guard-paper")
    paper_smoke.main([
        "--minecraft", pin["minecraft"], "--server-build", str(pin["build"]),
        "--core", str(core), "--addon", str(inputs / "SF_UltimateGenerator3.0.0.jar"),
        "--probe", str(inputs / "UltimateGeneratorsRuntimeProbe.jar"),
        "--work", str(work), "--source", source,
    ], core_candidate=candidate, reviewed_paper=pin if lane == "paper-26.4" else None)
    log = (work / "first.console.log").read_text(errors="replace")
    expected = "SFUG_GUARD_PATH_PASS native=true fixed=8 variable=2"
    assert log.count(expected) == 1, expected
    receipt = json.loads((work / "runtime-receipt.json").read_text())
    assert receipt["completed"] and receipt["server_sha256"] == pin["sha256"]
    assert receipt["addon_sha256"] == lock["addon_sha256"]
    assert log.count("SFUG_CHECKPOINT_FIXTURE first PASS cases=4") == 1
    restart = (work / "restart.console.log").read_text(errors="replace")
    assert restart.count("SFUG_CHECKPOINT_FIXTURE restart PASS cases=4") == 1
    observed = [line.split("SFUG_CONSERVED ", 1)[1].strip() for line in restart.splitlines()
                if "SFUG_CONSERVED " in line]
    expected_results = [
        "SFUG_DRAGON_BREATH_GENERATOR paid=13 resumed=27 joules=486 result=GLASS_BOTTLE count=1",
        "SFUG_ENLARGED_LAVA_GENERATOR paid=26 resumed=54 joules=540 result=BUCKET count=1",
        "SFUG_DRAGON_BREATH_GENERATOR paid=40 resumed=0 joules=0 result=GLASS_BOTTLE count=1",
        "SFUG_ENLARGED_LAVA_GENERATOR paid=80 resumed=0 joules=0 result=BUCKET count=1",
    ]
    assert observed == expected_results, observed
    db = work / "fixture-fuel.sqlite"
    with sqlite3.connect(db.resolve().as_uri() + "?mode=ro", uri=True) as connection:
        assert connection.execute("PRAGMA integrity_check").fetchall() == [("ok",)]
        assert not connection.execute("PRAGMA foreign_key_check").fetchall()
        parents = dict(connection.execute("SELECT loc,sf_id FROM block_record"))
        assert len(parents) == 4
        assert sorted(parents.values()) == sorted(result.split()[0] for result in expected_results)
        for key in parents:
            slots = connection.execute("SELECT i_slot FROM block_inventory WHERE loc=? ORDER BY i_slot", (key,))
            assert list(slots) == [(20,), (24,)]
            data = dict(connection.execute("SELECT data_key,data_val FROM block_data WHERE loc=?", (key,)))
            assert set(data) == {"native-fuel-generation", "native-fuel-revision", "energy-charge"}, data
            assert data["energy-charge"] == "0"
    proof = dict(scope="explicit test injection with independent SQLite fixture", core=lock["core"],
                 source=source, lane=lane, addon=receipt["addon_sha256"], results=observed,
                 database=paper_smoke.digest(db), restart_log=receipt["restart_log_sha256"])
    (work / "fuel-proof.json").write_text(json.dumps(proof, indent=2) + "\n")
    print("CONTROLLED_RESTORE_PASS", lane, observed)


if __name__ == "__main__":
    main(sys.argv[1])
