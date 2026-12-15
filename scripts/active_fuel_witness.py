#!/usr/bin/env python3
"""Observe native fuel restart state; a witnessed gap is NOT release validation."""
import argparse
import json
import pathlib
import re
import shutil
import sqlite3
import subprocess
import tempfile
import time
import zipfile

import paper_smoke
from v84_ug_f29 import load_lock, verify_inputs
from storage_audit import decode_data, digest, require

CASES = {
    "dragon-partial": ("SFUG_DRAGON_BREATH_GENERATOR", 40, 13, 18, 20, (24, 25)),
    "dragon-finished": ("SFUG_DRAGON_BREATH_GENERATOR", 40, 40, 18, 20, (24, 25)),
    "lava-partial": ("SFUG_ENLARGED_LAVA_GENERATOR", 80, 26, 10, 48, (24, 25, 50, 51, 52, 53)),
    "lava-finished": ("SFUG_ENLARGED_LAVA_GENERATOR", 80, 80, 10, 48, (24, 25, 50, 51, 52, 53)),
}


def parse(log, phase):
    marker = f"SFUG_FUEL_WITNESS phase {phase} COMPLETE"
    require(log.count(marker) == 1 and f"SFUG_FUEL_WITNESS phase {phase} FAIL" not in log,
            "Missing or failed native witness phase")
    result = {}
    pattern = r"SFUG_FUEL_WITNESS " + phase + r" ([a-z-]+) ([^\r\n]+)"
    for name, fields in re.findall(pattern, log):
        require(name in CASES and name not in result, "Unexpected or duplicate witness case")
        row = {}
        for part in fields.split():
            key, sep, value = part.partition("=")
            require(sep and key not in row, "Malformed witness field")
            row[key] = value
        _, total, elapsed, rate, _, _ = CASES[name]
        if phase == "seed":
            expected = dict(total=str(total), elapsed=str(elapsed), rate=str(rate),
                            returned=str(elapsed * rate), charge="73")
        else:
            outcome = row.get("outcome")
            require(outcome in ("MISSING_OPERATION", "RESTORED_OPERATION"), "Unknown restart outcome")
            restored = outcome == "RESTORED_OPERATION"
            expected = dict(outcome=outcome, remaining=str(total - elapsed),
                            returned=str((total - elapsed) * rate if restored else 0),
                            byproducts="1" if restored else "0", charge="73")
        require(row == expected, "Unexpected witness arithmetic or state: " + name)
        result[name] = row
    require(set(result) == set(CASES), "Incomplete native witness cases")
    return result


def wait(process, log, marker, deadline):
    while time.monotonic() < deadline:
        text = log.read_text(errors="replace")
        require(not re.search(r"SFUG_FUEL_WITNESS phase \w+ FAIL|Error occurred while enabling|"
                              r"Could not load .*UltimateGenerators", text), "Native witness runtime failure")
        if marker in text:
            return
        require(process.poll() is None, "Server exited before witness marker")
        time.sleep(1)
    raise RuntimeError("Timed out waiting for " + marker)


def boot(directory, phase, core_version):
    log = directory / f"{phase}.console.log"
    with log.open("wb") as stream:
        process = subprocess.Popen(
            ["java", "-Dsfug.activeFuelWitness=true", "-Xms512M", "-Xmx2G", "-jar", "paper.jar", "--nogui"],
            cwd=directory, stdin=subprocess.PIPE, stdout=stream, stderr=subprocess.STDOUT)
        try:
            wait(process, log, "Done (", time.monotonic() + 360)
            process.stdin.write(f"sfugfuelwitness {phase}\n".encode("ascii"))
            process.stdin.flush()
            wait(process, log, f"SFUG_FUEL_WITNESS phase {phase} COMPLETE", time.monotonic() + 120)
            process.stdin.write(b"stop\n")
            process.stdin.flush()
            require(process.wait(timeout=90) == 0, "Server failed clean shutdown")
        finally:
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=10)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait()
            process.stdin.close()
    content = log.read_text(errors="replace")
    paper_smoke.validate_log(content, core_version=core_version)
    require(not re.search(r"Watchdog Thread|Server thread dump|SFUG_FUEL_WITNESS phase \w+ FAIL|"
                          r"Could not pass event .*UltimateGenerators|Exception in server tick loop", content),
            "Runtime/shutdown failure in witness")
    return parse(content, phase)


def audit(directory, phase, observed):
    storage = directory / "data-storage" / "Slimefun"
    marker = storage / ".clean-shutdown"
    require(marker.is_file() and not marker.is_symlink()
            and marker.read_text() == "Slimefun Legacy clean shutdown\n", "Missing genuine clean shutdown")
    db = storage / "block-storage.db"
    sources = [db] + [db.with_name(db.name + suffix) for suffix in ("-wal", "-shm", "-journal")
                      if db.with_name(db.name + suffix).exists()]
    require(all(p.is_file() and not p.is_symlink() for p in sources), "Missing or unsafe fixture SQLite file")
    hashes = {p.name: digest(p) for p in sources}
    rows = {}
    with tempfile.TemporaryDirectory(prefix="sfug-active-fuel-audit-") as temp:
        root = pathlib.Path(temp)
        for source in sources:
            shutil.copyfile(source, root / source.name)
        require({p.name: digest(p) for p in sources} == hashes, "SQLite source changed during copy")
        connection = sqlite3.connect((root / db.name).as_uri() + "?mode=ro", uri=True)
        try:
            connection.execute("PRAGMA query_only=ON")
            require(list(connection.execute("PRAGMA integrity_check")) == [("ok",)], "SQLite integrity failure")
            require(not list(connection.execute("PRAGMA foreign_key_check")), "SQLite foreign-key failure")
            for index, (name, case) in enumerate(CASES.items()):
                item_id, total, elapsed, _, sentinel, output_slots = case
                loc = f"smoke-world;{12290 + index * 3}:100:12292"
                parents = list(connection.execute("SELECT sf_id FROM block_record WHERE loc=?", (loc,)))
                require(parents == [(item_id,)], "Missing or changed parent: " + name)
                data = {key: decode_data(value) for key, value in connection.execute(
                    "SELECT data_key,data_val FROM block_data WHERE loc=?", (loc,))}
                require(data.get("sfug-active-fuel-witness") == name and data.get("energy-charge") == "73",
                        "Stored identity or charge mismatch: " + name)
                inventory = {}
                for slot, payload in connection.execute("SELECT i_slot,i_item FROM block_inventory WHERE loc=?", (loc,)):
                    require(isinstance(payload, bytes) and payload.startswith(b"SF2\x00\x1f\x8b") and len(payload) > 6,
                            "Invalid native inventory envelope")
                    import hashlib
                    inventory[int(slot)] = hashlib.sha256(payload).hexdigest()
                restored = phase == "restart" and observed[name]["outcome"] == "RESTORED_OPERATION"
                expected = {sentinel}
                if restored:
                    require(len(inventory) == 2 and len(set(inventory) & set(output_slots)) == 1,
                            "Restored result not persisted exactly once")
                    expected.update(set(inventory) & set(output_slots))
                elif elapsed == total:
                    expected.update(output_slots)
                require(set(inventory) == expected, "Unexpected persisted fixture slots: " + name)
                rows[name] = {"location": loc, "id": item_id, "charge": data["energy-charge"],
                              "inventory_sha256_by_slot": inventory, "metadata_keys": sorted(data)}
        finally:
            connection.close()
    require({p.name: digest(p) for p in sources} == hashes, "Read-only audit changed source SQLite")
    result = {"phase": phase, "database_files": hashes, "integrity": "ok", "foreign_keys": [],
              "clean_shutdown": True, "rows": rows}
    (directory / f"storage-{phase}.json").write_text(json.dumps(result, indent=2, sort_keys=True) + "\n")
    return result


def losses(restart):
    missing = [name for name in CASES if restart[name]["outcome"] == "MISSING_OPERATION"]
    return {name: {"unpaid_ticks": total - elapsed, "unpaid_joules": (total - elapsed) * rate,
                   "finished_output_missing": elapsed == total}
            for name in missing for _, total, elapsed, rate, _, _ in [CASES[name]]}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ("inputs", "witness", "work"):
        parser.add_argument("--" + key, required=True, type=pathlib.Path)
    parser.add_argument("--harness-source", required=True)
    parser.add_argument("--lane", choices=("paper-26.3", "paper-26.4"), required=True)
    args = parser.parse_args()
    require(re.fullmatch(r"[0-9a-f]{40}", args.harness_source), "Invalid harness source")
    lock = load_lock()
    core, addon, _ = verify_inputs(lock, args.inputs)
    require(not args.work.exists(), "Refusing to reuse server data")
    with zipfile.ZipFile(args.witness) as jar:
        require(jar.testzip() is None and len(jar.namelist()) == len(set(jar.namelist()))
                and b"UltimateGeneratorsFuelWitness" in jar.read("plugin.yml"), "Invalid disposable witness")
    directory = args.work.resolve()
    plugins = directory / "plugins"
    plugins.mkdir(parents=True)
    inputs = [(core, plugins / "Slimefun-Legacy.jar"), (addon, plugins / "UltimateGenerators.jar"),
              (args.witness, plugins / "UltimateGeneratorsFuelWitness.jar")]
    hashes = {target.name: digest(source) for source, target in inputs}
    for source, target in inputs:
        shutil.copyfile(source, target)
    (plugins / "bStats").mkdir()
    (plugins / "bStats" / "config.yml").write_text("enabled: false\n")
    (directory / "eula.txt").write_text("eula=true\n")
    (directory / "server.properties").write_text(
        "server-ip=127.0.0.1\nserver-port=25565\nonline-mode=false\n"
        "level-name=smoke-world\nlevel-type=minecraft:flat\ngenerate-structures=false\n"
        "max-players=1\nspawn-protection=0\nview-distance=2\nsimulation-distance=2\n"
        "pause-when-empty-seconds=-1\nenable-query=false\nenable-rcon=false\n")
    if args.lane == "paper-26.4":
        lane = lock["experimental_paper"]
        server = paper_smoke.download_reviewed_paper(directory, lane)
    else:
        lane = lock["lanes"][args.lane]
        server = paper_smoke.download_paper(directory, lane["minecraft"], lane["build"])
    require(server["server_sha256"] == lane["sha256"], "Reviewed server digest mismatch")
    seed = boot(directory, "seed", lock["core"]["descriptor_version"])
    before = audit(directory, "seed", seed)
    restart = boot(directory, "restart", lock["core"]["descriptor_version"])
    after = audit(directory, "restart", restart)
    for name in CASES:
        sentinel = CASES[name][4]
        old = before["rows"][name]["inventory_sha256_by_slot"]
        new = after["rows"][name]["inventory_sha256_by_slot"]
        require(old[sentinel] == new[sentinel], "Restart changed unrelated input bytes")
        if restart[name]["outcome"] == "MISSING_OPERATION":
            require(old == new, "Missing operation observation changed physical inventory")
    require(all(digest(source) == digest(target) == hashes[target.name] for source, target in inputs)
            and digest(directory / "paper.jar") == lane["sha256"], "Verified runtime inputs changed")
    missing = [name for name, row in restart.items() if row["outcome"] == "MISSING_OPERATION"]
    result = {
        "status": "OBSERVED_PERSISTENCE_GAP" if missing else "OBSERVED_NATIVE_RESTORE",
        "scope": "diagnostic-only-v84-draft-direct-provider-two-jvm",
        "harness_source": args.harness_source, "core": lock["core"], "addon": lock["addon"],
        "input_sha256": hashes, "server": server, "seed": seed, "restart": restart,
        "lane": args.lane, "missing_operations": missing, "losses": losses(restart),
        "seed_log_sha256": digest(directory / "seed.console.log"),
        "restart_log_sha256": digest(directory / "restart.console.log"),
        "seed_storage_sha256": digest(directory / "storage-seed.json"),
        "restart_storage_sha256": digest(directory / "storage-restart.json"),
        "limitations": "Direct native provider calls; not aggregate EnergyNet, forced-crash, historical migration, "
                       "thermal hazard, Folia, or release qualification. Missing operation is an observed defect, not a pass.",
    }
    (directory / "witness-receipt.json").write_text(json.dumps(result, indent=2) + "\n")
    print(json.dumps(result, indent=2))
    print("FUEL_RESTART_RESULT", args.lane, result["status"], json.dumps(result["losses"]))


if __name__ == "__main__":
    main()
