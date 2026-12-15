"""Read a private copy of the stopped disposable server database for each phase."""
import hashlib
import json
import pathlib
import shutil
import sqlite3
import tempfile
import uuid

from storage_audit import decode_data, digest, require


def records(path):
    lines = [line.split("\t") for line in path.read_text().splitlines()]
    require(len(lines) == 4 and all(len(line) == 6 for line in lines), "Expected four fixture identities")
    result = {line[0]: line[1:] for line in lines}
    require(len(result) == 4, "Duplicate fixture location")
    return result


def payment_audit(con, directory, phase):
    measured = [line.split("\t") for line in (directory / "measured-fuel.tsv").read_text().splitlines()]
    require(len(measured) == 2 and all(len(r) == 10 for r in measured), "Expected two measured intervals")
    results = {}
    if phase != "first":
        credits = [line.split("\t") for line in (directory / "credited-fuel.tsv").read_text().splitlines()]
        require(len(credits) == 2 and all(len(r) == 4 for r in credits), "Expected two receiver records")

    def data(key, sfid):
        parent = con.execute("SELECT sf_id,chunk FROM block_record WHERE loc=?", (key,)).fetchall()
        require(parent == [(sfid, "smoke-world;256:256")], "Payment parent changed")
        raw = con.execute("SELECT data_key,data_val FROM block_data WHERE loc=?", (key,)).fetchall()
        fields = {k: decode_data(v) for k, v in raw}
        require(len(raw) == len(fields), "Duplicate payment metadata")
        slots = con.execute("SELECT i_slot,i_item FROM block_inventory WHERE loc=?", (key,)).fetchall()
        return fields, {str(n): hashlib.sha256(blob).hexdigest() for n, blob in slots}

    for index, row in enumerate(measured):
        source, sfid, generation, revision, operation, buffer, receiver, account, ticks, joules = row
        x = (4098, 4109)[index]
        delta = (486, 540)[index]
        require(source == f"smoke-world;{x}:200:4108" and receiver == f"smoke-world;{x}:203:4108"
                and sfid == ("SFUG_DRAGON_BREATH_GENERATOR", "SFUG_ENLARGED_LAVA_GENERATOR")[index]
                and int(ticks) == (27, 54)[index] and int(joules) == delta and buffer == "73", "Measurement drift")
        require(len({uuid.UUID(x) for x in (generation, revision, operation, account)}) == 4, "Reused identity")
        source_data, slots = data(source, sfid)
        dest_data, dest_slots = data(receiver, "SFUG_PHI_ELECTRICITY_STORAGE")
        require(set(slots) == {"20"} and not dest_slots, "Unexpected receiver or generator inventory")
        require({k for k in source_data if k.startswith("native-fuel-")} == {
            "native-fuel-checkpoint", "native-fuel-operation", "native-fuel-revision", "native-fuel-generation"
        } and source_data["native-fuel-generation"] == generation and source_data["native-fuel-operation"] == operation
            and source_data["energy-charge"] == buffer, "Claim, generation or stored charge changed")
        wanted = 3_000_000_000
        if phase != "first":
            key, new_revision, dest, amount = credits[index]
            wanted += delta
            require(key == source and dest == receiver and int(amount) == wanted and new_revision != revision
                    and str(uuid.UUID(new_revision)) == new_revision, "Wrong credit receipt")
            revision = new_revision
        require(dest_data["energy-settlement-generation"] == account and dest_data["energy-charge"] == str(wanted)
                and source_data["native-fuel-revision"] == revision, "Wrong stored credit or revision")
        results[source] = dict(charge=wanted, delta=delta, revision=revision, slots=slots,
                               checkpoint=hashlib.sha256(source_data.pop("native-fuel-checkpoint").encode()).hexdigest(),
                               metadata={k: v for k, v in source_data.items() if k != "native-fuel-revision"},
                               receiver={k: v for k, v in dest_data.items() if k != "energy-charge"})
    if phase != "first":
        start = json.loads((directory / "controller-first.json").read_text())["payments"]
        for key, row in results.items():
            old = start[key]
            require(row["checkpoint"] != old["checkpoint"] and row["charge"] == old["charge"] + row["delta"]
                    and {**row, **{k: old[k] for k in ("checkpoint", "charge", "revision")}} == old,
                    "Payment changed unrelated stored state")
        if phase == "final":
            require(results == json.loads((directory / "controller-restart.json").read_text())["payments"],
                    "Payment changed on later boots")
    return results


def audit(directory, phase):
    root = directory / "data-storage" / "Slimefun"
    db = root / "block-storage.db"
    ids = records(directory / "expected-fuel.tsv")
    observations = {} if phase == "first" else records(directory / "suspended-fuel.tsv")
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
            payments = payment_audit(con, directory, phase)
            for lava in (False, True):
                for blocked in (False, True):
                    key = f"smoke-world;{4109 if lava else 4098}:{197 if blocked else 194}:4108"
                    sfid, generation, revision, operation, charge = ids[key]
                    require(sfid == ("SFUG_ENLARGED_LAVA_GENERATOR" if lava else "SFUG_DRAGON_BREATH_GENERATOR")
                            and charge == "73", "Unexpected identity or charge")
                    parent = con.execute("SELECT sf_id, chunk FROM block_record WHERE loc=?", (key,)).fetchall()
                    require(parent == [(sfid, "smoke-world;256:256")], "Unexpected block parent")
                    raw = con.execute("SELECT data_key, data_val FROM block_data WHERE loc=?", (key,)).fetchall()
                    fields = {k: decode_data(v) for k, v in raw}
                    require(len(raw) == len(fields), "Duplicate metadata")
                    require({k for k in fields if k.startswith("native-fuel-")} == {
                        "native-fuel-generation", "native-fuel-revision", "native-fuel-operation",
                        "native-fuel-checkpoint"}, "Unexpected or unresolved native marker")
                    require(fields["native-fuel-generation"] == generation and fields["native-fuel-operation"] == operation
                            and fields["energy-charge"] == charge and fields["sfug-fuel-fixture"] == "retain-" + generation,
                            "Generator identity, balance or auxiliary metadata changed")
                    total = 80 if lava else 40
                    paid = total if blocked else (26 if lava else 13)
                    result = "BUCKET" if lava else "GLASS_BOTTLE"
                    if phase != "first":
                        next_revision, stored_paid, remaining, material, is_blocked = observations[key]
                        require(str(uuid.UUID(next_revision)) == next_revision
                                and next_revision not in {revision, operation, generation}, "Revision reused")
                        require((int(stored_paid), int(remaining), material, is_blocked)
                                == (paid, total - paid, result, str(blocked).lower()), "Incorrect recovered burn")
                        revision = next_revision
                    require(fields["native-fuel-revision"] == revision, "Unconfirmed revision")
                    stored = con.execute("SELECT i_slot,i_item FROM block_inventory WHERE loc=? ORDER BY i_slot",
                                         (key,)).fetchall()
                    expected = [20] + (([24, 25, 50, 51, 52, 53] if lava else [24, 25]) if blocked else [])
                    require([int(slot) for slot, _ in stored] == expected, "Unexpected inventory layout " + key)
                    require(all(blob.startswith(b"SF2\x00\x1f\x8b") for _, blob in stored), "Invalid native item")
                    rows[key] = dict(machine=sfid, revision=revision, charge=int(charge), paid=paid, remaining=total-paid,
                                     pending=result, blocked=blocked,
                                     slots={str(slot): hashlib.sha256(blob).hexdigest() for slot, blob in stored},
                                     metadata={k: hashlib.sha256(v.encode()).hexdigest()
                                               for k, v in raw if k != "native-fuel-revision"})
        finally:
            con.close()
    require({path.name: digest(path) for path in sources} == checksums, "Source changed during read-only audit")
    if phase != "first":
        previous = json.loads((directory / "controller-first.json").read_text())["rows"]
        for key, row in rows.items():
            require(row["revision"] != previous[key]["revision"], "No new revision")
            require({**row, "revision": previous[key]["revision"]} == previous[key],
                    "Changed inventory, checkpoint or metadata " + key)
        if phase == "final":
            require(rows == json.loads((directory / "controller-restart.json").read_text())["rows"],
                    "Suspended revision changed on another boot")
    proof = dict(phase=phase, rows=rows, payments=payments, database_files=checksums)
    output = directory / f"controller-{phase}.json"
    output.write_text(json.dumps(proof, indent=2, sort_keys=True) + "\n")
    print("CONTROLLER_STORAGE_PASS", phase, len(rows), digest(output))
    return digest(output)
