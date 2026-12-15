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


# Y, item suffix, ticks, first stop, J/tick, pending return
CASES = (
    (120, "ENLARGED_LAVA_GENERATOR", 80, 72, 10, True),
    (130, "REACTION_GENERATOR", 12, 5, 8, False),
    (145, "DRAGON_BREATH_GENERATOR", 40, 40, 18, True),
    (170, "DRAGON_BREATH_GENERATOR", 40, 9, 18, True),
    (195, "DRAGON_BREATH_GENERATOR", 40, 7, 18, True),
    (190, "DRAGON_BREATH_GENERATOR", 40, 13, 18, True),
    (210, "ENLARGED_LAVA_GENERATOR", 80, 26, 10, True),
    (230, "DRAGON_BREATH_GENERATOR", 40, 40, 18, True),
    (250, "ENLARGED_LAVA_GENERATOR", 80, 80, 10, True),
    (180, "BIOFUEL_GENERATOR", 80, 37, 12, False),
    (200, "DIESEL_GENERATOR", 90, 43, 24, True),
    (220, "NETHER_STAR_GENERATOR", 240, 120, 64, False),
    (240, "ENLARGED_COAL_GENERATOR", 16, 7, 8, False),
    (260, "ENLARGED_BIO_REACTOR", 4, 2, 4, False),
    (280, "ENLARGED_COMBUSTION_REACTOR", 60, 21, 12, True),
    (300, "DRAGON_BREATH_GENERATOR", 40, 2, 18, True),
    (310, "ENLARGED_COMBUSTION_REACTOR", 180, 90, 12, True),
)


def verify_payload(data, lineage, key, machine, y, charge, total, progress, rate, product):
    encoded = base64.b64decode(data["live-fuel-checkpoint"], validate=True)
    body, digest_bytes = encoded[:-32], encoded[-32:]
    require(hashlib.sha256(body).digest() == digest_bytes, "Bad payload digest")
    xyz = (12297, y, 12296) if y in (120, 145, 170, 195) else (4105, y, 4108)
    require(body[:5] == b"SFFC\x02" and struct.unpack_from(">iii", body, 21) == xyz,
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
    for present in (True, product):
        length, = struct.unpack_from(">I", body, pos)
        require((length > 0) == present and length <= len(body) - pos - 4, "Unexpected ingredient or return")
        pos += length + 4
    require(pos == len(body), "Trailing fuel data")
    return dict(burn=str(operation), owner=generation, digest=digest_bytes.hex())


def read_rows(con, phase, lineage):
    def read(key, machine, chunk):
        parent = con.execute("SELECT sf_id,chunk FROM block_record WHERE loc=?", (key,)).fetchall()
        require(parent == [(machine, chunk)], "Parent changed " + key)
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
    for y, suffix, total, paid, rate, product in CASES:
        blocked = paid == total
        machine = "SFUG_" + suffix
        x, z = (12297, 12296) if y in (120, 145, 170, 195) else (4105, 4108)
        key = f"smoke-world;{x}:{y}:{z}"
        chunk = f"smoke-world;{x >> 4}:{z >> 4}"
        data, slots = read(key, machine, chunk)
        dest, inventory = read(f"smoke-world;{x-2}:{y}:{z}", "SFUG_PHI_ELECTRICITY_STORAGE", chunk)
        require(not inventory, "Unexpected receiver inventory")
        progress = paid if phase == "first" else total
        charge = int(data.get("energy-charge", "0"))
        receiver = int(dest["energy-charge"])
        initial = 4_294_967_296 + 476 if y == 300 else 3_000_000_073
        debit = 2048 if y == 300 and phase != "first" else 0
        require(charge == (512 if y == 300 and phase == "first" else 0), "Unexpected buffer " + key)
        retired = 5 if y == 170 else 8 if y == 195 and phase != "first" else 0
        require(charge + receiver + debit == initial + rate * (progress + retired), "Incorrect live credit " + key)
        outputs = {24, 25, 50, 51, 52, 53} if suffix.startswith("ENLARGED_") else {24, 25}
        other = {20, 48} if y == 240 else {20}
        require(other <= set(slots), "Missing adjacent inventory " + key)
        if phase != "first" and product and not blocked:
            require(len(slots) == 2 and (set(slots) - other) <= outputs, "Wrong return inventory")
        else:
            require(set(slots) == (outputs if blocked else set()) | other, "Changed inventory " + key)
        fields = {k for k in data if k.startswith("live-fuel-")}
        if phase == "first":
            require(fields == {"live-fuel-owner", "live-fuel-burn", "live-fuel-checkpoint"}, "Missing fuel data")
            payload = verify_payload(data, lineage, key, machine, y, charge, total, progress, rate, product)
        else:
            require(not fields, "Completed fuel could replay " + key)
            payload = None
        rows[key] = dict(machine=machine, receiver=receiver, progress=progress, buffer=charge, joules=rate*(progress + retired), retired=retired,
                         slots={str(k): v for k, v in slots.items()}, payload=payload, blocked=blocked, debit=debit)
    if phase == "first":
        for field in ("owner", "burn"):
            require(len({row["payload"][field] for row in rows.values()}) == len(CASES), "Reused fuel identity")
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
            if "48" in before["slots"]:
                require(row["slots"]["48"] == before["slots"]["48"], "Replacement input changed")
            net = row["receiver"] + row["buffer"] + row["debit"] - before["receiver"] - before["buffer"]
            require(net == row["joules"] - before["joules"], "Replay")
        if phase == "final":
            require(rows == json.loads((directory / "controller-restart.json").read_text())["rows"],
                    "Completed burn changed on later boots")
    proof = dict(phase=phase, rows=rows, lineage=lineage, database_files=checksums)
    output = directory / f"controller-{phase}.json"
    output.write_text(json.dumps(proof, indent=2, sort_keys=True) + "\n")
    print("LIVE_STORAGE_PASS", phase, len(rows), digest(output))
    return digest(output)
