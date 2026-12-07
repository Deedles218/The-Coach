"""Read-only COA-7949 routing and strict account evidence; no live devices or API writes."""
import contextlib
import hashlib
import io
import json
import os
from pathlib import Path
import sqlite3
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

import test_model_fixture_commands as bridge
from read_ios_email_enforcement import BUNDLES

UID = "verifiedExistingAccount123456789"
EMAIL = "existing@example.invalid"
DEVICE = "00008030-000929442E01802E"
BUNDLE = "com.vamapps.The-Coach-for-her"


class IOSAccountIdentityTests(unittest.TestCase):
    def evidence(self, **changes):
        data = {"bundleId": BUNDLE, "identity": hashlib.sha256(UID.encode()).hexdigest(),
                "emailPresent": True, "emailVerified": True, "emailMatchesExpected": True, "build": "3645"}
        data.update(changes)
        return data

    def verify(self, data, bundle=BUNDLE):
        with patch.object(bridge.subprocess, "run", return_value=subprocess.CompletedProcess([], 0, json.dumps(data))):
            return bridge.verify_ios_existing_account(DEVICE, bundle, EMAIL, UID)

    def test_all_supported_installations_use_explicit_bundle_and_private_environment_binding(self):
        before = dict(os.environ)
        for bundle in BUNDLES:
            data = self.evidence(bundleId=bundle)
            with patch.object(bridge.subprocess, "run", return_value=subprocess.CompletedProcess([], 0, json.dumps(data))) as run:
                self.assertEqual(data, bridge.verify_ios_existing_account(DEVICE, bundle, EMAIL, UID))
                args, options = run.call_args.args[0], run.call_args.kwargs
                self.assertEqual(bundle, args[args.index("--bundle") + 1])
                self.assertEqual(DEVICE, args[args.index("--device") + 1])
                self.assertNotIn(EMAIL, args)
                self.assertNotIn(UID, args)
                self.assertEqual(EMAIL, options["env"]["COACH_VALID_EMAIL_WITHOUT_PROGRESS"])
                self.assertEqual(UID, options["env"]["COACH_EMAIL_ENFORCEMENT_UID"])
                self.assertTrue(options["check"])
        self.assertEqual(before, dict(os.environ))

    def test_other_bundle_or_sdk_cannot_verify_the_requested_account(self):
        for change in ({"bundleId": "com.vamapps.The-Coach"}, {"identity": "another-identity"}):
            with self.assertRaisesRegex(RuntimeError, "installation and SDK identity"):
                self.verify(self.evidence(**change))

    def test_unconfirmed_wrong_or_unknown_email_cannot_pass(self):
        for key in ("emailPresent", "emailVerified", "emailMatchesExpected"):
            for value in (False, None, "true", 1):
                with self.assertRaisesRegex(RuntimeError, "requested confirmed email"):
                    self.verify(self.evidence(**{key: value}))

    def test_unbound_identity_and_unsupported_installation_fail_before_any_process(self):
        for bundle, email, uid in (("com.example.Other", EMAIL, UID), (BUNDLE, "", UID), (BUNDLE, EMAIL, "")):
            with patch.object(bridge.subprocess, "run") as run:
                with self.assertRaises(RuntimeError):
                    bridge.verify_ios_existing_account(DEVICE, bundle, email, uid)
                run.assert_not_called()

    def test_device_or_api_reader_failure_cannot_become_success(self):
        for error in (subprocess.CalledProcessError(1, ["reader"]), subprocess.TimeoutExpired("reader", 90)):
            with patch.object(bridge.subprocess, "run", side_effect=error):
                with self.assertRaises(type(error)):
                    bridge.verify_ios_existing_account(DEVICE, BUNDLE, EMAIL, UID)

    def run_main(self, folder, extra, operation="verify-existing-account", device=DEVICE):
        argv = ["fixture", operation, "--case", "COA-7949", "--udid", device, "--evidence", str(folder)] + extra
        with patch.object(sys, "argv", argv), contextlib.redirect_stdout(io.StringIO()):
            bridge.main()

    def test_cli_writes_only_current_verified_evidence_without_email_or_raw_uid(self):
        with tempfile.TemporaryDirectory() as tmp, patch.dict(os.environ, {"COACH_COA7949_EMAIL": EMAIL, "COACH_COA7949_UID": UID}):
            folder = Path(tmp) / "evidence"
            with patch.object(bridge, "verify_ios_existing_account", return_value=self.evidence()) as verify:
                self.run_main(folder, ["--bundle", BUNDLE])
                verify.assert_called_once_with(DEVICE, BUNDLE, EMAIL, UID)
            body = (folder / "account.json").read_text()
            self.assertNotIn(EMAIL, body)
            self.assertNotIn(UID, body)
            self.assertTrue(json.loads(body)["readOnly"])

    def test_failed_identity_verification_does_not_create_success_evidence(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp) / "evidence"
            with patch.object(bridge, "verify_ios_existing_account", side_effect=RuntimeError("identity mismatch")):
                with self.assertRaisesRegex(RuntimeError, "identity mismatch"):
                    self.run_main(folder, ["--bundle", BUNDLE])
            self.assertFalse((folder / "account.json").exists())

    def test_bundle_cannot_redirect_mutating_preprod_operations(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(bridge, "PreprodFixtures") as fixtures:
            with self.assertRaisesRegex(RuntimeError, "limited to read-only"):
                self.run_main(Path(tmp), ["--bundle", BUNDLE], operation="prepare-recovery")
            fixtures.assert_not_called()

    def test_physical_device_without_bundle_fails_before_simulator_access(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(bridge.subprocess, "check_output") as simulator:
            with self.assertRaisesRegex(RuntimeError, "requires an explicit bundle"):
                self.run_main(Path(tmp), [])
            simulator.assert_not_called()

    def test_legacy_preprod_simulator_route_remains_available(self):
        with tempfile.TemporaryDirectory() as tmp, patch.dict(os.environ, {"COACH_COA7949_EMAIL": EMAIL}):
            root = Path(tmp)
            (root / "Library").mkdir()
            with contextlib.closing(sqlite3.connect(root / "Library/com.amplitude.database")) as db:
                db.execute("CREATE TABLE store(key TEXT,value TEXT)")
                db.execute("INSERT INTO store VALUES('user_id',?)", (UID,))
                db.commit()
            with patch.object(bridge.subprocess, "check_output", return_value=str(root)), \
                    patch.object(bridge, "verify_preprod_account_email") as verify:
                self.run_main(root / "evidence", [], device="01234567-89AB-CDEF-0123-456789ABCDEF")
                verify.assert_called_once_with(UID, EMAIL)


if __name__ == "__main__":
    unittest.main()
