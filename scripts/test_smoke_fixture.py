"""Exercise the reset hook contract with synthetic accounts and a local recorder."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest


class SmokeFixtureTests(unittest.TestCase):
    def prepare(self, **extra):
        with tempfile.TemporaryDirectory() as folder:
            hook = Path(folder) / "record"
            hook.write_text('#!/bin/bash\nprintf "<%s>\\n" "$@" > "$0.args"\n')
            hook.chmod(0o700)
            env = dict(PATH=os.environ["PATH"], COACH_FIXTURE_RESET_SCRIPT=str(hook),
                       COACH_EXISTING_PROGRESS_EMAIL="progress@example.invalid", COACH_EXISTING_PROGRESS_OTP="1234",
                       COACH_DAILY_PLAN_DAY="1", COACH_FIXTURE_ID="fixture", COACH_FIXTURE_ENVIRONMENT="preprod",
                       COACH_DAILY_PLAN_FIXTURE_ID="daily", COACH_KEGEL_FIXTURE_ID="kegel",
                       COACH_FIXTURE_RESET_MODE="backend_api")
            env.update(extra)
            result = subprocess.run(["bash", str(Path(__file__).with_name("prepare_smoke_fixture.sh"))],
                                    env=env, capture_output=True, text=True)
            self.assertNotIn("example.invalid", result.stdout + result.stderr)
            self.assertNotIn("1234", result.stdout + result.stderr)
            record = hook.with_suffix(".args")
            return result.returncode, record.read_text().splitlines() if record.exists() else None

    def test_p0_retains_five_hook_arguments_without_the_p1_fixture(self):
        self.assertEqual((0, ["<fixture>", "<preprod>", "<daily>", "<kegel>", "<>"]), self.prepare())

    def test_p1_requires_its_own_fixture_before_calling_the_hook(self):
        p1 = dict(SMOKE_DATA_SCOPE="p1", COACH_NO_PDF_ENTITLEMENT_EMAIL="p1@example.invalid",
                  COACH_NO_PDF_ENTITLEMENT_OTP="5678")
        self.assertEqual((2, None), self.prepare(**p1))
        self.assertEqual((0, ["<fixture>", "<preprod>", "<daily>", "<kegel>", "<pdf>"]),
                         self.prepare(**p1, COACH_NO_PDF_ENTITLEMENT_FIXTURE_ID="pdf"))

    def test_prebuilt_and_clean_install_never_invoke_the_hook(self):
        for mode in ("prebuilt", "clean_install"):
            with self.subTest(mode=mode):
                self.assertEqual((0, None), self.prepare(COACH_FIXTURE_RESET_MODE=mode))
