"""Abruptly stop only a disposable clone of the first clean Paper world."""
import base64
import hashlib
import json
import re
import shutil
import sqlite3
import tempfile
import uuid
import controller_audit


def check(ok, message):
    if not ok:
        raise RuntimeError(message)


def fingerprints(root):
    raw = (root / ".fuel-standby").read_bytes()
    check(raw[:4] == b"SFS1" and (len(raw) - 20) % 80 == 0, "Standby framing")
    check(uuid.UUID(bytes=raw[4:20]) == uuid.UUID((root / ".fuel-lineage").read_text()), "Standby epoch")
    available = set()
    for offset in range(20, len(raw), 80):
        record = raw[offset:offset + 80]
        if record[48:] == bytes(32):
            continue
        check(hashlib.sha256(raw[:20] + offset.to_bytes(4, "big") + record[:48]).digest() == record[48:],
              "Unrecognized proof")
        available.add(record[:32].hex())
    return available


def read_db(root, cut_epoch=None):
    with tempfile.TemporaryDirectory() as temp:
        from pathlib import Path
        for source in root.glob("block-storage.db*"):
            check(source.is_file() and not source.is_symlink(), "Unexpected database file")
            shutil.copyfile(source, Path(temp) / source.name)
        con = sqlite3.connect((Path(temp) / "block-storage.db").as_uri() + "?mode=ro", uri=True)
        try:
            con.execute("PRAGMA query_only=ON")
            check(con.execute("PRAGMA integrity_check").fetchall() == [("ok",)], "SQLite integrity")
            check(not con.execute("PRAGMA foreign_key_check").fetchall(), "SQLite foreign keys")
            def fields(x, y):
                key = f"smoke-world;{x}:{y}:4108"
                sql = "SELECT data_key,data_val FROM block_data WHERE loc=?"
                return {k: base64.b64decode(v, validate=True) for k, v in con.execute(sql, (key,))}
            rows = {}
            for y in (190, 220, 230, 210, 250, 260, 310):
                data = fields(4105, y)
                payload = data.get("live-fuel-checkpoint")
                slots = {str(k): hashlib.sha256(v).hexdigest() for k, v in con.execute(
                    "SELECT i_slot,i_item FROM block_inventory WHERE loc=?", (f"smoke-world;4105:{y}:4108",))}
                rows[y] = dict(key=hashlib.sha256(payload).hexdigest() if payload else None,
                               joules=int(fields(4103, y)["energy-charge"]) + int(data.get("energy-charge", b"0")),
                               slots=slots)
                if cut_epoch and y in (190, 220, 310):
                    item, ticks, paid, rate, product = {
                        190: ("DRAGON_BREATH_GENERATOR", 40, 18, 18, True),
                        220: ("NETHER_STAR_GENERATOR", 240, 126, 64, False),
                        310: ("ENLARGED_COMBUSTION_REACTOR", 180, 96, 12, True),
                    }[y]
                    controller_audit.verify_payload(
                        {k: v.decode() for k, v in data.items() if k.startswith("live-fuel-")}, cut_epoch,
                        str(y), "SFUG_" + item, y, 0, ticks, paid, rate, product)
            return rows
        finally:
            con.close()


def run(directory, version, boot, digest):
    clone = directory.parent / "guard-interruption"
    check(directory.name == "guard-paper" and not clone.exists(), "Expected fresh interruption directory")
    shutil.copytree(directory, clone)
    root = clone / "data-storage" / "Slimefun"
    marker = root / ".clean-shutdown"
    initial = read_db(root)
    proofs = fingerprints(root)
    check(all(r["key"] in proofs for r in initial.values()), "Missing initial standby proof")
    epoch = (root / ".fuel-lineage").read_text()
    evidence = dict(initial=initial, logs={}, epochs=[epoch], initial_proofs=len(proofs))
    for phase, payment in (("crash-cut", "dragon=90 bottles=1 lava=0 bio=0 star=384"),
                           ("crash-recover", "dragon=396 bottles=1 lava=540 bio=0 star=7296"),
                           ("crash-recheck", "dragon=0 bottles=1 lava=0 bio=8 star=0")):
        log = clone / (phase + ".console.log")
        try:
            boot(clone, phase, "paper", False, core_version=version)
        finally:
            if log.exists():
                shutil.copyfile(log, directory / log.name)
        text = log.read_text(errors="replace")
        check(text.count(f"SFUG_CRASH {phase} {payment}") == 1, "Wrong payment totals")
        check("Exception thrown while executing write task" not in text and "SQLITE_CONSTRAINT" not in text,
              "Storage error")
        evidence["logs"][phase] = digest(log)
        rows = read_db(root, epoch if phase == "crash-cut" else None)
        available = fingerprints(root)
        evidence[phase] = rows
        lineage = (root / ".fuel-lineage").read_text()
        evidence["epochs"].append(lineage)
        if phase == "crash-cut":
            check(not marker.exists() and "Disabling Slimefun v" not in text, "Unexpected orderly stop")
            expected = proofs - {initial[y]["key"] for y in (190, 220, 230, 310)}
            expected.update((rows[190]["key"], rows[220]["key"]))
            check(lineage == epoch and available == expected, "Wrong proof renewal or revocation")
            check(all(rows[y]["key"] != initial[y]["key"] and rows[y]["slots"] == initial[y]["slots"]
                      for y in (190, 220, 310)), "Quiet checkpoint missing or inventory changed")
            check(rows[230]["key"] == initial[230]["key"], "Stale return test not exercised")
            control = re.findall(r"SFUG_ACTIVE_CUT star=126 control=(\d+)", text)
            check(len(control) == 1 and 99 <= int(control[0]) < 180, "Moving control missing")
            evidence["control_tick"] = int(control[0])
            control_delta = rows[310]["joules"] - initial[310]["joules"]
            check(control_delta in range(72, (int(control[0]) - 90) * 12 + 1, 12), "Invalid control charge")
            check(rows[220]["joules"] - initial[220]["joules"] == 384, "Missing first star payment")
            check(rows[230]["slots"]["24"] != initial[230]["slots"]["24"], "Bottle was not persisted")
            check(rows[190]["joules"] - initial[190]["joules"] == 90, "Invalid pre-crash energy")
            continue
        check(marker.is_file() and lineage != epoch, "Unclean lineage was not rotated")
        check("Holding native fuel at smoke-world;4105:220:4108" not in text, "Star failed to restore")
        check(rows[220]["key"] is None and rows[220]["joules"] == initial[220]["joules"] + 7680
              and rows[220]["slots"] == initial[220]["slots"], "Lost or duplicated star fuel")
        for y in (310, 230):
            check(text.count(f"Holding native fuel at smoke-world;4105:{y}:4108") == 1, "Missing hold")
            check(rows[y] == evidence["crash-cut"][y] and rows[y]["key"] not in available, "Claim replay")
        check(rows[190]["key"] is None and rows[190]["joules"] == initial[190]["joules"] + 486
              and set(rows[190]["slots"]) == {"20", "24"}
              and rows[190]["slots"]["20"] == initial[190]["slots"]["20"]
              and rows[190]["slots"]["24"] == rows[230]["slots"]["24"], "Wrong Dragon Breath recovery")
        check(rows[210]["key"] is None and rows[210]["joules"] == initial[210]["joules"] + 540,
              "Partial burn recovery")
        check(rows[250]["key"] is None and rows[250]["joules"] == initial[250]["joules"], "Blocked return replay")
        if phase == "crash-recover":
            check(rows[260] == initial[260] and rows[260]["key"] in available, "Untouched proof lost")
        else:
            check(evidence["epochs"][-2] == lineage, "Clean stop broke continuity")
            check(rows[260]["key"] is None and rows[260]["joules"] == initial[260]["joules"] + 8, "Idle recovery")
            for y in (190, 210, 220, 250):
                check(rows[y] == evidence["crash-recover"][y], "Completed operation changed on second reboot")
    output = directory / "interruption.json"
    output.write_text(json.dumps(evidence, sort_keys=True, indent=2) + "\n")
    print("SFUG_INTERRUPTION_PASS", digest(output))
    return digest(output)
