import unittest
from copy import deepcopy

from v84_ug_f29 import (
    CORRECTED, EXPECTED_ADDON, EXPECTED_FAILED,
    EXPECTED_SKIPPED, OTHER_SUCCESS, load_lock, verify_failed_cohort,
)


class FailedBaselineF29Contract(unittest.TestCase):
    @staticmethod
    def sample():
        lock = load_lock()
        run = dict(id=49208746259, event="push", head_sha=EXPECTED_ADDON,
                   head_branch="feat/legacy-generator-foundation", name="Build UltimateGenerators",
                   status="completed", conclusion="failure")
        jobs = {"jobs": [dict(name=name, status="completed", conclusion=status)
                         for status, names in (("failure", EXPECTED_FAILED),
                                               ("success", CORRECTED | OTHER_SUCCESS),
                                               ("skipped", EXPECTED_SKIPPED))
                         for name in sorted(names)]}
        return lock, run, jobs

    def test_exact_failure_is_preserved_and_all_corrected_core_lanes_succeed(self):
        verify_failed_cohort(*self.sample())

    def test_can_never_substitute_green_aggregate_for_recorded_failures(self):
        for mutator in (
            lambda run, jobs: run.update(conclusion="success"),
            lambda run, jobs: jobs["jobs"][0].update(conclusion="success"),
            lambda run, jobs: jobs["jobs"].append(dict(name="other", status="completed", conclusion="success")),
            lambda run, jobs: jobs["jobs"].pop(),
            lambda run, jobs: run.update(head_sha="a" * 40),
            lambda run, jobs: jobs["jobs"][-1].update(status="in_progress"),
        ):
            lock, run, jobs = self.sample()
            mutator(run, jobs)
            with self.assertRaises((AssertionError, RuntimeError, ValueError)):
                verify_failed_cohort(lock, run, jobs)


if __name__ == "__main__":
    unittest.main()
