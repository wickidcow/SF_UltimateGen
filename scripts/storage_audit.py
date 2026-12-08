#!/usr/bin/env python3
"""Read-only audit of the stopped disposable Legacy SQLite replacement fixtures."""
import base64
import hashlib
import json
import pathlib
import re
import shutil
import sqlite3
import tempfile

PHASES = ("first", "restart")


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def expected_rows(software):
    if software == "folia":
        origins = [(-4096, 40, -4096), (4096, 40, 4096)]
    elif software in ("paper", "purpur", "leaf"):
        origins = [(8192, 0, 8192)]
    else:
        raise RuntimeError("Unknown storage audit platform")
    rows = {}
    for x, y, z in origins:
        rows[f"smoke-world;{x+4}:{y+170}:{z+4}"] = {
            "id": "SFUG_BIOMASS_EXTRACTOR", "marker": "new-refinery",
            "charge": 0, "slot": 20,
        }
        rows[f"smoke-world;{x+11}:{y+170}:{z+4}"] = {
            "id": "SFUG_ENLARGED_LAVA_GENERATOR", "marker": "new-lava",
            "charge": 2048, "slot": 48,
        }
    return rows


def require(ok, message):
    if not ok:
        raise RuntimeError(message)


def decode_data(value):
    return base64.b64decode(value, validate=True).decode("utf-8")


def inspect_database(db, software):
    """Read a private copy, never repair or write the original server database."""
    expected = expected_rows(software)
    require(db.is_file() and not db.is_symlink(), "Missing disposable block-storage.db")
    sources = [db] + [db.with_name(db.name + suffix) for suffix in ("-wal", "-shm", "-journal")
                      if db.with_name(db.name + suffix).exists()]
    require(all(p.is_file() and not p.is_symlink() for p in sources), "Unsafe database sidecar")
    before = {p.name: digest(p) for p in sources}
    errors = []
    report = {"database_files": before, "integrity": [], "foreign_key_violations": [],
              "replacement_rows": {}, "errors": errors}
    with tempfile.TemporaryDirectory(prefix="sfug-storage-audit-") as temp:
        root = pathlib.Path(temp)
        for path in sources:
            shutil.copyfile(path, root / path.name)
        require({p.name: digest(p) for p in sources} == before,
                "Source database changed while taking stopped-server copy")
        # SQLite may create/update private-copy sidecars; never the real database.
        connection = sqlite3.connect((root / db.name).as_uri() + "?mode=ro", uri=True)
        try:
            connection.execute("PRAGMA query_only=ON")
            report["integrity"] = [row[0] for row in connection.execute("PRAGMA integrity_check")]
            report["foreign_key_violations"] = [list(row) for row in connection.execute("PRAGMA foreign_key_check")]
            if report["integrity"] != ["ok"]:
                errors.append("SQLite integrity check failed")
            if report["foreign_key_violations"]:
                errors.append("SQLite foreign-key check failed")
            for loc, wanted in expected.items():
                parents = [row[0] for row in connection.execute(
                    "SELECT sf_id FROM block_record WHERE loc=?", (loc,))]
                kv_rows = list(connection.execute(
                    "SELECT data_key,data_val FROM block_data WHERE loc=? ORDER BY data_key", (loc,)))
                keys = {}
                for key, value in kv_rows:
                    try:
                        keys[key] = decode_data(value)
                    except (ValueError, TypeError, UnicodeError):
                        errors.append(loc + ": malformed persisted metadata " + str(key))
                items = []
                for slot, payload in connection.execute(
                        "SELECT i_slot,i_item FROM block_inventory WHERE loc=? ORDER BY i_slot", (loc,)):
                    valid_blob = isinstance(payload, bytes)
                    items.append({"slot": int(slot), "bytes": len(payload) if valid_blob else 0,
                                  "sha256": hashlib.sha256(payload).hexdigest() if valid_blob else None,
                                  "native_envelope": valid_blob and payload.startswith(b"SF2\x00\x1f\x8b")
                                  and len(payload) > 6})
                actual = {"parent_ids": parents, "marker": keys.get("sfug-replacement-probe"),
                          "charge": keys.get("energy-charge", "0"), "inventory": items}
                report["replacement_rows"][loc] = actual
                if (parents != [wanted["id"]] or actual["marker"] != wanted["marker"]
                        or actual["charge"] != str(wanted["charge"])
                        or [row["slot"] for row in items] != [wanted["slot"]]
                        or not all(row["native_envelope"] for row in items)):
                    errors.append(loc + ": replacement parent, marker, charge or inventory mismatch")
        finally:
            connection.close()
    require({p.name: digest(p) for p in sources} == before,
            "Read-only storage audit changed the source database")
    return report


def audit_stopped_server(directory, phase, software):
    require(phase in PHASES, "Unexpected storage audit phase")
    storage = directory / "data-storage" / "Slimefun"
    marker = storage / ".clean-shutdown"
    clean = (marker.is_file() and not marker.is_symlink()
             and marker.read_text(encoding="utf-8") == "Slimefun Legacy clean shutdown\n")
    report = inspect_database(storage / "block-storage.db", software)
    report.update(phase=phase, software=software, clean_shutdown_marker=clean)
    if not clean:
        report["errors"].append("Missing genuine Legacy clean-shutdown marker")
    report["status"] = "PASS" if not report["errors"] else "FAIL"
    output = directory / f"storage-{phase}.json"
    output.write_text(json.dumps(report, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    require(report["status"] == "PASS", "Stopped-server storage audit failed: " + "; ".join(report["errors"]))
    print(f"PASS: {phase} read-only SQLite and replacement-row audit")
    return digest(output)


def capture_failed_boot(directory, phase, software, failure):
    """Best-effort diagnostic from a terminated fixture; never a passing receipt."""
    if phase not in PHASES:
        return
    storage = directory / "data-storage" / "Slimefun"
    report = {"status": "DIAGNOSTIC_FAILURE", "phase": phase, "software": software,
              "boot_failure": str(failure), "clean_shutdown_marker_present":
                  (storage / ".clean-shutdown").is_file()}
    try:
        report["storage"] = inspect_database(storage / "block-storage.db", software)
    except (RuntimeError, OSError, sqlite3.Error, ValueError) as error:
        report["storage_inspection_failure"] = str(error)
    output = directory / f"storage-failed-{phase}.json"
    output.write_text(json.dumps(report, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    print(f"Retained diagnostic-only failed storage evidence: {output.name}")


def verify_storage_evidence(directory, receipt, software):
    """Require the exact retained report for both replacement persistence phases."""
    expected = expected_rows(software)
    for phase in PHASES:
        path = directory / f"storage-{phase}.json"
        require(path.is_file() and receipt.get(f"{phase}_storage_sha256") == digest(path),
                "Missing or changed storage evidence: " + phase)
        report = json.loads(path.read_text(encoding="utf-8"))
        require(report.get("status") == "PASS" and report.get("phase") == phase
                and report.get("software") == software and report.get("clean_shutdown_marker") is True
                and report.get("integrity") == ["ok"] and report.get("foreign_key_violations") == []
                and report.get("errors") == [], "Invalid stopped-server storage result: " + phase)
        files = report.get("database_files", {})
        require("block-storage.db" in files and all(
            isinstance(value, str) and re.fullmatch(r"[0-9a-f]{64}", value)
            for value in files.values()), "Missing database file digests")
        rows = report.get("replacement_rows", {})
        require(set(rows) == set(expected), "Incomplete replacement-row evidence")
        for loc, wanted in expected.items():
            row = rows[loc]
            inventory = row.get("inventory", [])
            require(row.get("parent_ids") == [wanted["id"]] and row.get("marker") == wanted["marker"]
                    and row.get("charge") == str(wanted["charge"]) and len(inventory) == 1
                    and inventory[0].get("slot") == wanted["slot"]
                    and inventory[0].get("native_envelope") is True
                    and isinstance(inventory[0].get("bytes"), int) and inventory[0]["bytes"] > 6
                    and re.fullmatch(r"[0-9a-f]{64}", str(inventory[0].get("sha256"))),
                    "Incorrect persisted replacement evidence: " + loc)
