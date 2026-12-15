"""Read a private copy of the stopped disposable server database for each phase."""
import base64
import hashlib
import struct
import json
import pathlib
import shutil
import sqlite3
import tempfile
import uuid

from storage_audit import decode_data, digest, require


def verify_payload(data, lineage, key, machine, y, charge, total, progress, rate):
    encoded = base64.b64decode(data["live-fuel-checkpoint"], validate=True)
    body, digest_bytes = encoded[:-32], encoded[-32:]
    require(hashlib.sha256(body).digest() == digest_bytes, "Bad payload digest")
    require(body[:5] == b"SFFC\x02" and struct.unpack_from(">iii", body, 21) == (4105, y, 4108),
            "Wrong version or position " + key)
    size, = struct.unpack_from(">H", body, 33)
    require(body[35:35 + size].decode() == machine, "Machine mismatch")
    pos = 35 + size
    generation = str(uuid.UUID(data["live-fuel-owner"]))
    operation = uuid.UUID(data["live-fuel-burn"])
    scoped = uuid.UUID(bytes=hashlib.md5(f"{lineage}/{generation}".encode(), usedforsecurity=False).digest(), version=3)
    require(body[pos:pos + 32] == scoped.bytes + operation.bytes, "Incorrect lifecycle identity")
    require(struct.unpack_from(">qiii", body, pos + 32) == (charge, total, progress, rate),
            "Mismatched buffer, duration, progress or rate")
    pos += 52
    for _ in range(2):
        length, = struct.unpack_from(">I", body, pos)
        require(0 < length <= len(body) - pos - 4, "Missing ingredient or pending byproduct")
        pos += length + 4
    require(pos == len(body), "Trailing fuel data")
    return dict(burn=str(operation), owner=generation, digest=digest_bytes.hex())


def read_rows(con, phase, lineage):
    def read(key, machine):
        parent = con.execute("SELECT sf_id,chunk FROM block_record WHERE loc=?", (key,)).fetchall()
        require(parent == [(machine, "smoke-world;256:256")], "Parent changed " + key)
        raw = con.execute("SELECT data_key,data_val FROM block_data WHERE loc=?", (key,)).fetchall()
        fields = {k: decode_data(v) for k, v in raw}
        require(len(fields) == len(raw), "Duplicate metadata")
        require(not any(k.startswith("native-fuel-") for k in fields), "Controlled fixture in live test")
        stored = con.execute("SELECT i_slot,i_item FROM block_inventory WHERE loc=?", (key,)).fetchall()
        require(all(blob.startswith(b"SF2\x00\x1f\x8b") for _, blob in stored), "Invalid saved item")
        slots = {int(slot): hashlib.sha256(blob).hexdigest() for slot, blob in stored}
        require(len(slots) == len(stored), "Duplicate slot")
        return fields, slots

    rows = {}
    for index, y in enumerate((190, 210, 230, 250)):
        lava = index % 2 == 1
        blocked = index >= 2
        machine = "SFUG_ENLARGED_LAVA_GENERATOR" if lava else "SFUG_DRAGON_BREATH_GENERATOR"
        key = f"smoke-world;4105:{y}:4108"
        data, slots = read(key, machine)
        dest, inventory = read(f"smoke-world;4103:{y}:4108", "SFUG_PHI_ELECTRICITY_STORAGE")
        require(not inventory, "Unexpected receiver inventory")
        total, rate = (80, 10) if lava else (40, 18)
        progress = (26 if lava else 13) if phase == "first" and not blocked else total
        charge = int(data.get("energy-charge", "0"))
        receiver = int(dest["energy-charge"])
        require(charge == 0 and receiver == 3_000_000_073 + rate * progress, "Incorrect live credit " + key)
        outputs = {24, 25, 50, 51, 52, 53} if lava else {24, 25}
        expected = outputs if blocked else set()
        if phase != "first" and not blocked:
            require(len(slots) == 2 and (set(slots) - {20}) <= outputs, "Wrong return inventory")
        else:
            require(set(slots) == expected | {20}, "Changed inventory " + key)
        fields = {k for k in data if k.startswith("live-fuel-")}
        if phase == "first":
            require(fields == {"live-fuel-owner", "live-fuel-burn", "live-fuel-checkpoint"}, "Missing fuel data")
            payload = verify_payload(data, lineage, key, machine, y, charge, total, progress, rate)
        else:
            require(not fields, "Completed fuel could replay " + key)
            payload = None
        rows[key] = dict(machine=machine, receiver=receiver, progress=progress, buffer=charge, joules=rate*progress,
                         slots={str(k): v for k, v in slots.items()}, payload=payload, blocked=blocked)
    if phase == "first":
        for field in ("owner", "burn"):
            require(len({row["payload"][field] for row in rows.values()}) == 4, "Reused fuel identity")
    return rows


def audit(directory, phase):
    root = directory / "data-storage" / "Slimefun"
    db = root / "block-storage.db"
    lineage = str(uuid.UUID((root / ".fuel-lineage").read_text()))
    require((root / ".clean-shutdown").read_text() == "Slimefun Legacy clean shutdown\n", "Unclean server exit")
    sources = [db] + [path for path in root.glob("block-storage.db-*") if path.is_file()]
    require(all(not path.is_symlink() and path.is_file() for path in sources), "Non-regular storage files")
    checksums = {path.name: digest(path) for path in sources}
    rows = {}
    with tempfile.TemporaryDirectory(prefix="native-fuel-audit-") as tmp:
        copy = pathlib.Path(tmp)
        for path in sources:
            shutil.copyfile(path, copy / path.name)
        require({path.name: digest(copy / path.name) for path in sources} == checksums, "Database copy drift")
        con = sqlite3.connect((copy / db.name).as_uri() + "?mode=ro", uri=True)
        try:
            con.execute("PRAGMA query_only=ON")
            require(con.execute("PRAGMA integrity_check").fetchall() == [("ok",)], "SQLite integrity")
            require(not con.execute("PRAGMA foreign_key_check").fetchall(), "Orphaned storage row")
            rows = read_rows(con, phase, lineage)
        finally:
            con.close()
    require({path.name: digest(path) for path in sources} == checksums, "Source changed during read-only audit")
    if phase != "first":
        initial = json.loads((directory / "controller-first.json").read_text())
        require(initial["lineage"] == lineage, "Lost clean shutdown continuity")
        for key, row in rows.items():
            before = initial["rows"][key]
            require(row["slots"]["20"] == before["slots"]["20"], "Adjacent item changed")
            if row["blocked"]:
                require(sum(row["slots"][k] != v for k, v in before["slots"].items()) == 1,
                        "Expected exactly one freed slot to receive the byproduct")
            require(row["receiver"] - before["receiver"] == row["joules"] - before["joules"], "Replay")
        if phase == "final":
            require(rows == json.loads((directory / "controller-restart.json").read_text())["rows"],
                    "Completed burn changed on later boots")
    proof = dict(phase=phase, rows=rows, lineage=lineage, database_files=checksums)
    output = directory / f"controller-{phase}.json"
    output.write_text(json.dumps(proof, indent=2, sort_keys=True) + "\n")
    print("LIVE_STORAGE_PASS", phase, len(rows), digest(output))
    return digest(output)
