import base64
import json
import pathlib
import sqlite3
import tempfile
import unittest

from storage_audit import audit_stopped_server, capture_failed_boot, expected_rows, inspect_database, verify_storage_evidence


def make_fixture(root, software):
    storage = root / "data-storage" / "Slimefun"
    storage.mkdir(parents=True)
    (storage / ".clean-shutdown").write_text("Slimefun Legacy clean shutdown\n")
    db = storage / "block-storage.db"
    with sqlite3.connect(db) as conn:
        conn.executescript("""
        PRAGMA foreign_keys=ON;
        CREATE TABLE block_record(loc TEXT PRIMARY KEY,sf_id TEXT NOT NULL);
        CREATE TABLE block_data(loc TEXT REFERENCES block_record(loc) ON DELETE CASCADE,
            data_key TEXT,data_val TEXT,PRIMARY KEY(loc,data_key));
        CREATE TABLE block_inventory(loc TEXT REFERENCES block_record(loc) ON DELETE CASCADE,
            i_slot INTEGER,i_item BLOB,PRIMARY KEY(loc,i_slot));
        """)
        for loc, row in expected_rows(software).items():
            conn.execute("INSERT INTO block_record VALUES (?,?)", (loc, row["id"]))
            for key, value in (("sfug-replacement-probe", row["marker"]), ("energy-charge", str(row["charge"]))):
                conn.execute("INSERT INTO block_data VALUES (?,?,?)",
                             (loc, key, base64.b64encode(value.encode()).decode()))
            # Unit fixture tests structure/envelope only; native boots test actual item contents.
            conn.execute("INSERT INTO block_inventory VALUES (?,?,?)",
                         (loc, row["slot"], b"SF2\x00\x1f\x8bfixture"))
    return db


class StorageAuditTest(unittest.TestCase):
    def test_read_only_and_exact_receipts(self):
        for software in ("paper", "folia"):
            with self.subTest(software=software), tempfile.TemporaryDirectory() as temp:
                root = pathlib.Path(temp)
                db = make_fixture(root, software)
                before = db.read_bytes()
                receipt = {f"{phase}_storage_sha256": audit_stopped_server(root, phase, software)
                           for phase in ("first", "restart")}
                verify_storage_evidence(root, receipt, software)
                self.assertEqual(before, db.read_bytes())
                path = root / "storage-first.json"
                report = json.loads(path.read_text())
                report["replacement_rows"].pop(next(iter(report["replacement_rows"])))
                path.write_text(json.dumps(report))
                with self.assertRaises(RuntimeError):
                    verify_storage_evidence(root, receipt, software)

    def test_missing_parent_old_marker_wrong_charge_extra_slot_and_foreign_key(self):
        mutations = (
            ("DELETE FROM block_record WHERE loc=?", ()),
            ("UPDATE block_data SET data_val=? WHERE data_key='sfug-replacement-probe' AND loc=?",
             (base64.b64encode(b"old-generation").decode(),)),
            ("UPDATE block_data SET data_val=? WHERE data_key='energy-charge' AND loc=?",
             (base64.b64encode(b"36").decode(),)),
            ("DELETE FROM block_inventory WHERE loc=?", ()),
            ("INSERT INTO block_inventory(i_slot,i_item,loc) VALUES (19,?,?)", (b"SF2\x00\x1f\x8bold",)),
            ("UPDATE block_inventory SET i_item=? WHERE loc=?", (b"bad",)),
        )
        for sql, args in mutations:
            with self.subTest(sql=sql), tempfile.TemporaryDirectory() as temp:
                root = pathlib.Path(temp)
                db = make_fixture(root, "paper")
                loc = next(iter(expected_rows("paper")))
                with sqlite3.connect(db) as conn:
                    conn.execute(sql, (*args, loc))
                self.assertTrue(inspect_database(db, "paper")["errors"])
                with self.assertRaises(RuntimeError):
                    audit_stopped_server(root, "first", "paper")
                self.assertEqual("FAIL", json.loads((root / "storage-first.json").read_text())["status"])

    def test_failed_boot_records_missing_parent_without_pass_evidence(self):
        with tempfile.TemporaryDirectory() as temp:
            root = pathlib.Path(temp)
            db = make_fixture(root, "folia")
            (root / "data-storage" / "Slimefun" / ".clean-shutdown").unlink()
            loc = next(iter(expected_rows("folia")))
            with sqlite3.connect(db) as conn:
                conn.execute("PRAGMA foreign_keys=ON")
                conn.execute("DELETE FROM block_record WHERE loc=?", (loc,))
            before = db.read_bytes()
            capture_failed_boot(root, "first", "folia", RuntimeError("native log failure"))
            report = json.loads((root / "storage-failed-first.json").read_text())
            self.assertEqual("DIAGNOSTIC_FAILURE", report["status"])
            self.assertEqual("native log failure", report["boot_failure"])
            self.assertFalse(report["clean_shutdown_marker_present"])
            self.assertEqual([], report["storage"]["replacement_rows"][loc]["parent_ids"])
            self.assertEqual([], report["storage"]["foreign_key_violations"])
            self.assertEqual(["ok"], report["storage"]["integrity"])
            self.assertFalse((root / "storage-first.json").exists())
            self.assertEqual(before, db.read_bytes())

    def test_failed_boot_missing_database_is_reported_without_creating_one(self):
        with tempfile.TemporaryDirectory() as temp:
            root = pathlib.Path(temp)
            capture_failed_boot(root, "first", "paper", RuntimeError("startup failure"))
            report = json.loads((root / "storage-failed-first.json").read_text())
            self.assertEqual("DIAGNOSTIC_FAILURE", report["status"])
            self.assertIn("storage_inspection_failure", report)
            self.assertFalse((root / "data-storage").exists())

    def test_missing_clean_shutdown_marker(self):
        with tempfile.TemporaryDirectory() as temp:
            root = pathlib.Path(temp)
            make_fixture(root, "paper")
            (root / "data-storage" / "Slimefun" / ".clean-shutdown").unlink()
            with self.assertRaises(RuntimeError):
                audit_stopped_server(root, "first", "paper")


if __name__ == "__main__":
    unittest.main()
