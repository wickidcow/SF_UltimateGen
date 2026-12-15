import unittest
from active_fuel_witness import CASES, losses, parse


class ActiveFuelWitnessTest(unittest.TestCase):
    def sample(self, phase, restored=False):
        lines = []
        for name, (_, total, elapsed, rate, _, _) in CASES.items():
            if phase == "seed":
                fields = f"total={total} elapsed={elapsed} rate={rate} returned={elapsed*rate} charge=73"
            else:
                outcome = "RESTORED_OPERATION" if restored else "MISSING_OPERATION"
                returned = (total - elapsed) * rate if restored else 0
                fields = f"outcome={outcome} remaining={total-elapsed} returned={returned} byproducts={int(restored)} charge=73"
            lines.append(f"SFUG_FUEL_WITNESS {phase} {name} {fields}")
        return "\n".join(lines + [f"SFUG_FUEL_WITNESS phase {phase} COMPLETE"])

    def test_gap_and_restore_remain_distinct(self):
        self.assertEqual(4, len(parse(self.sample("seed"), "seed")))
        self.assertTrue(all(row["outcome"] == "MISSING_OPERATION"
                            for row in parse(self.sample("restart"), "restart").values()))
        self.assertTrue(all(row["byproducts"] == "1"
                            for row in parse(self.sample("restart", True), "restart").values()))

    def test_loss_accounting_distinguishes_paid_outputs_and_unpaid_ticks(self):
        rows = parse(self.sample("restart"), "restart")
        self.assertEqual({"dragon-partial": 486, "dragon-finished": 0,
                          "lava-partial": 540, "lava-finished": 0},
                         {name: row["unpaid_joules"] for name, row in losses(rows).items()})
        self.assertEqual({"dragon-finished", "lava-finished"},
                         {name for name, row in losses(rows).items() if row["finished_output_missing"]})
        restored = parse(self.sample("restart", True), "restart")
        self.assertEqual({}, losses(restored))
        rows["lava-partial"] = restored["lava-partial"]
        self.assertEqual(3, len(losses(rows)))
        self.assertNotIn("lava-partial", losses(rows))

    def test_incomplete_duplicate_or_wrong_conservation_fails(self):
        good = self.sample("restart", True)
        for invalid in (good.replace("returned=486", "returned=720"),
                        good.replace("byproducts=1", "byproducts=2"),
                        "\n".join(good.splitlines()[1:]),
                        good + "\n" + good.splitlines()[0],
                        good + "\nSFUG_FUEL_WITNESS phase restart FAIL",
                        good.replace("outcome=RESTORED_OPERATION", "outcome=PASS")):
            with self.subTest(invalid=invalid), self.assertRaises(RuntimeError):
                parse(invalid, "restart")


if __name__ == "__main__":
    unittest.main()
