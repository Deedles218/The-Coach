"""Contract checks for the snapshot lifecycle without a device."""
from contextlib import nullcontext, redirect_stdout
from datetime import datetime
import fcntl
import hashlib
from io import StringIO
from pathlib import Path
import subprocess
import tempfile
from types import SimpleNamespace
from unittest import TestCase, main
from unittest.mock import call, patch
from urllib.error import HTTPError

import qa_userdata_snapshot as snapshot
import run_android_email_enforcement as email_runner


class UserDataSnapshotTests(TestCase):
    def test_android_snapshot_reuses_the_reviewed_program_selection_apk_binding(self):
        sha256 = "a" * 64
        device = "emulator-1234"
        package = "com.vamapps.thecoach"
        args = SimpleNamespace(platform="android", device=device, app=package)

        def session(serial, allow_anonymous, additional_sha):
            self.assertEqual(device, serial)
            self.assertTrue(allow_anonymous)
            self.assertEqual("", additional_sha)
            self.assertEqual(package, snapshot.os.environ["COACH_ANDROID_EVIDENCE_PACKAGE"])
            self.assertEqual(sha256, snapshot.os.environ["COACH_ANDROID_EVIDENCE_APK_SHA256"])
            return "fixture-uid", "test.claims.signature"

        with patch.dict(snapshot.os.environ, {"COACH_PROGRAM_SELECTION_ANDROID_APK_SHA256": sha256,
                                            "COACH_ANDROID_EVIDENCE_UPDATED_APK_SHA256": "b" * 64}, clear=True), \
                patch.object(snapshot, "debug_session", side_effect=session), \
                patch.object(snapshot, "android_build", return_value={"version": "1.46.4", "build": "363"}), \
                patch.object(snapshot.base64, "urlsafe_b64decode",
                             return_value=b'{"user_id":"fixture-uid","sub":"fixture-uid","exp":4102444800}'):
            uid, headers = snapshot.identity(args)
        self.assertEqual("fixture-uid", uid)
        self.assertEqual("363", headers["BuildVersion"])

    def test_email_runner_saves_the_prepared_profile_only_in_the_measured_test(self):
        sha256 = "a" * 64
        uid = "A" * 28
        commands = []

        def maven(args, env, output, secrets):
            commands.append((args, env.copy()))
            return 0

        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            template = Path("src/test/resources/email-enforcement/android-preprod-him-353.properties")
            fixture = root / template
            fixture.parent.mkdir(parents=True)
            fixture.write_text((email_runner.ROOT / template).read_text())
            args = SimpleNamespace(device="emulator-1234", output=root / "runs",
                                   appium="http://127.0.0.1:4725", apk_sha256={"him": sha256})
            with patch.object(email_runner, "ROOT", root), \
                    patch.object(email_runner, "installed_build", return_value={"version": "1.44.1", "build": "353"}), \
                    patch.object(email_runner, "adb", return_value=b"Success"), \
                    patch.object(email_runner, "session", return_value=(uid, "test-token")), \
                    patch.object(email_runner, "read", return_value={"emailPresent": False, "emailVerified": False}), \
                    patch.object(email_runner, "run_maven", side_effect=maven):
                result = email_runner.execute(args, "him", "9411", "N", "cross", "qa@example.test", "000000")
        self.assertEqual("PASSED", result["status"])
        self.assertIn("-Dcoach.qa.userdata.enabled=false", commands[0][0])
        self.assertIn("-Dcoach.qa.userdata.enabled=true", commands[1][0])
        self.assertEqual(uid, commands[1][1]["COACH_EMAIL_ENFORCEMENT_UID"])
        self.assertEqual(sha256, commands[1][1]["COACH_ANDROID_EVIDENCE_APK_SHA256"])

    def test_physical_ios_uses_the_current_accounts_cache_after_switching(self):
        device = "12345678-0123456789ABCDEF"
        bundle = "com.vamapps.preprod.The-Coach"
        identities = ["A" * 28, "B" * 28]
        with patch.object(snapshot, "installed_build", return_value={}), \
                patch.object(snapshot, "physical_ios_uid", side_effect=identities), \
                patch.object(snapshot, "url_cache_snapshot", return_value=nullcontext(Path("Cache.db"))), \
                patch.object(snapshot, "cached_headers", side_effect=lambda _, host, uid, **options:
                             {"Authorization": "FirebaseToken cache-for-" + uid}) as headers, \
                patch.dict(snapshot.os.environ, {"COACH_IOS_QA_ID_TOKEN": "old-account-token"}):
            for uid in identities:
                self.assertEqual(snapshot.ios_identity(device, bundle)[:2], (uid, "cache-for-" + uid))
        self.assertEqual(headers.call_args_list, [
            call(Path("Cache.db"), snapshot.PREPROD_HOST, uid, allow_program_catalog=True) for uid in identities
        ])

    def test_physical_ios_uses_an_explicit_token_when_cache_cannot_be_copied(self):
        with patch.object(snapshot, "installed_build", return_value={}), \
                patch.object(snapshot, "physical_ios_uid", return_value="A" * 28), \
                patch.object(snapshot, "url_cache_snapshot", side_effect=subprocess.TimeoutExpired("copy", 10)), \
                patch.dict(snapshot.os.environ, {"COACH_IOS_QA_ID_TOKEN": "issued-token"}):
            self.assertEqual(snapshot.ios_identity("12345678-0123456789ABCDEF",
                                                  "com.vamapps.preprod.The-Coach")[:2],
                             ("A" * 28, "issued-token"))

    def test_runner_lease_is_reused_without_releasing_it(self):
        uid = "A" * 28
        with tempfile.TemporaryDirectory() as home, patch.object(snapshot.Path, "home", return_value=Path(home)):
            folder = Path(home) / ".codex/qa-state/the-coach/run-locks"
            folder.mkdir(parents=True)
            name = hashlib.sha256(("account:" + uid).encode()).hexdigest() + ".lock"
            with (folder / name).open("a") as runner:
                fcntl.flock(runner, fcntl.LOCK_EX | fcntl.LOCK_NB)
                with snapshot.lease(uid, runner):
                    with self.assertRaisesRegex(ValueError, "another account"):
                        with snapshot.lease("B" * 28, runner):
                            self.fail("a different account reused the lease")
                with self.assertRaises(BlockingIOError):
                    with snapshot.lease(uid):
                        self.fail("the runner lease was released early")
            with snapshot.lease(uid):
                pass

    def test_restore_runs_on_broken_parent_connection(self):
        args = SimpleNamespace(platform="android")
        headers = {"Authorization": "FirebaseToken fake-test-token"}
        saved = "2026-12-11T10:00:00.123917+00:00"
        with tempfile.TemporaryDirectory() as home, \
                patch.object(snapshot.Path, "home", return_value=Path(home)), \
                patch.object(snapshot, "identity", return_value=("test-uid", headers)), \
                patch.object(snapshot, "verify_account", return_value="backend-id") as verify, \
                patch.object(snapshot, "api", side_effect=[{"saved_at": saved},
                    {"saved_at": "2026-12-11T10:00:00.123000+00:00"}]) as api, \
                patch.object(snapshot.sys, "stdin") as stdin, redirect_stdout(StringIO()):
            stdin.read.side_effect = OSError("connection closed")
            with self.assertRaises(OSError):
                snapshot.run(args, "fixture@example.test")
        verify.assert_called_once_with(headers, "fixture@example.test")
        self.assertEqual(api.call_args_list, [
            call(headers, "qa/userdata/save", "POST"),
            call(headers, "qa/userdata/restore", "POST"),
        ])

    def test_distinct_firebase_uids_cannot_overwrite_the_same_backend_snapshot(self):
        saved = {"saved_at": "2026-12-11T10:00:00.123000+00:00"}
        with tempfile.TemporaryDirectory() as home, \
                patch.object(snapshot.Path, "home", return_value=Path(home)), \
                patch.object(snapshot, "identity", side_effect=[("ios-uid", {}), ("android-uid", {})]), \
                patch.object(snapshot, "verify_account", return_value="shared-backend-id"), \
                patch.object(snapshot, "api", return_value=saved) as api:
            with snapshot.preserve(None, "fixture@example.test"):
                with self.assertRaises(BlockingIOError):
                    with snapshot.preserve(None, "fixture@example.test"):
                        self.fail("the other device entered the scenario")
        self.assertEqual(api.call_args_list, [
            call({}, "qa/userdata/save", "POST"),
            call({}, "qa/userdata/restore", "POST"),
        ])

    def test_failed_restore_blocks_the_next_save_until_explicit_recovery(self):
        args = SimpleNamespace(platform="android")
        saved = {"saved_at": "2026-12-11T10:00:00.123000+00:00"}
        email = "fixture@example.test"
        with tempfile.TemporaryDirectory() as home, \
                patch.object(snapshot.Path, "home", return_value=Path(home)), \
                patch.object(snapshot, "identity", return_value=("test-uid", {})), \
                patch.object(snapshot, "verify_account", return_value="backend-id"), \
                patch.object(snapshot, "api", side_effect=[saved, TimeoutError(), saved, saved, saved]) as api:
            with self.assertRaises(TimeoutError):
                with snapshot.preserve(args, email):
                    pass
            with self.assertRaises(snapshot.PendingSnapshotError):
                with snapshot.preserve(args, email):
                    self.fail("the pending snapshot was overwritten")
            with snapshot.preserve(args, email, recover=True):
                pass
            with snapshot.preserve(args, email):
                pass
        self.assertEqual(api.call_args_list, [
            call({}, "qa/userdata/save", "POST"),
            call({}, "qa/userdata/restore", "POST"),
            call({}, "qa/userdata/restore", "POST"),
            call({}, "qa/userdata/save", "POST"),
            call({}, "qa/userdata/restore", "POST"),
        ])

    def test_wrong_email_never_saves(self):
        args = SimpleNamespace(platform="ios")
        user = {"user_id": "fixture", "connected_email": {
            "email": "wrong@example.test", "user_confirmed": True, "verified": True}}
        with patch.object(snapshot, "identity", return_value=("test-uid", {})), \
                patch.object(snapshot, "lease", return_value=nullcontext()), \
                patch.object(snapshot, "api", return_value={"userdata": user}) as api:
            with self.assertRaises(ValueError):
                snapshot.run(args, "fixture@example.test")
        api.assert_called_once_with({}, "user/")

    def test_expired_token_cannot_restore_a_different_account(self):
        args = SimpleNamespace(platform="ios")
        expired = HTTPError("https://example.test", 401, "Expired", None, StringIO())
        with patch.object(snapshot, "identity", return_value=("different-user", {})), \
                patch.object(snapshot, "api", side_effect=expired) as api:
            with self.assertRaisesRegex(ValueError, "Account changed"):
                snapshot.restore(args, "original-user", "original-profile", {}, datetime.now())
        api.assert_called_once_with({}, "qa/userdata/restore", "POST")

    def test_refreshed_token_must_resolve_to_the_original_backend_profile(self):
        args = SimpleNamespace(platform="android")
        saved = datetime.fromisoformat("2026-12-11T10:00:00.123917+00:00")
        fresh = {"Authorization": "FirebaseToken test-fresh-token"}
        for profile in ("original-profile", "different-profile"):
            with self.subTest(profile=profile):
                expired = HTTPError("https://example.test", 401, "Expired", None, StringIO())
                with patch.object(snapshot, "identity", return_value=("original-user", fresh)) as identity, \
                        patch.object(snapshot, "api", side_effect=[expired, {"userdata": {"user_id": profile}},
                            {"saved_at": "2026-12-11T10:00:00.123000+00:00"}]) as api:
                    if profile == "original-profile":
                        snapshot.restore(args, "original-user", "original-profile", {}, saved)
                        api.assert_called_with(fresh, "qa/userdata/restore", "POST")
                        self.assertEqual(api.call_count, 3)
                    else:
                        with self.assertRaisesRegex(ValueError, "Backend account changed"):
                            snapshot.restore(args, "original-user", "original-profile", {}, saved)
                        self.assertEqual(api.call_args_list, [
                            call({}, "qa/userdata/restore", "POST"), call(fresh, "user/"),
                        ])
                identity.assert_called_once_with(args, allow_updated_android=True)

    def test_uid_binding_rejects_the_wrong_installation_before_any_api_request(self):
        with patch.object(snapshot, "identity", return_value=("A" * 28, {})), \
                patch.object(snapshot, "api") as api:
            with self.assertRaisesRegex(ValueError, "UID differs"):
                snapshot.run(None, "", "B" * 28)
        api.assert_not_called()

    def test_anonymous_uid_only_binding_never_saves_a_registered_profile(self):
        uid = "A" * 28
        user = {"user_id": "fixture", "analytics_profile": {"email": "registered@example.test"}}
        with patch.object(snapshot, "identity", return_value=(uid, {})), \
                patch.object(snapshot, "lease", return_value=nullcontext()), \
                patch.object(snapshot, "api", return_value={"userdata": user}) as api:
            with self.assertRaisesRegex(ValueError, "requires an explicit email binding"):
                snapshot.run(None, "", uid)
        api.assert_called_once_with({}, "user/")

    def test_observed_uid_fingerprint_must_match_before_backend_access(self):
        fingerprint = "sha256:" + hashlib.sha256(b"A" * 28).hexdigest()
        with patch.object(snapshot, "identity", return_value=("B" * 28, {})), \
                patch.object(snapshot, "api") as api:
            with self.assertRaisesRegex(ValueError, "UID differs"):
                snapshot.run(None, "", fingerprint)
        api.assert_not_called()

    def test_fresh_login_without_a_uid_is_limited_to_android(self):
        with patch.object(snapshot, "identity") as identity:
            with self.assertRaisesRegex(ValueError, "dedicated QA account"):
                with snapshot.preserve(SimpleNamespace(platform="ios"), "", fresh_android=True):
                    self.fail("a fresh iOS profile requires an observed identity")
        identity.assert_not_called()

    def test_fresh_android_cannot_take_a_snapshot_of_a_linked_profile(self):
        args = SimpleNamespace(platform="android", fresh_android=True)
        user = {"user_id": "fixture", "connected_email": {"email": "registered@example.test"}}
        with patch.object(snapshot, "identity", return_value=("A" * 28, {})), \
                patch.object(snapshot, "lease", return_value=nullcontext()), \
                patch.object(snapshot, "api", return_value={"userdata": user}) as api:
            with self.assertRaisesRegex(ValueError, "requires an explicit email binding"):
                snapshot.run(args, "")
        api.assert_called_once_with({}, "user/")

    def test_detects_replaced_snapshot(self):
        saved = datetime.fromisoformat("2026-12-11T10:00:00.123917+00:00")
        with patch.object(snapshot, "api", return_value={"saved_at": "2026-12-11T10:00:01+00:00"}):
            with self.assertRaisesRegex(ValueError, "snapshot was replaced"):
                snapshot.restore(None, "test-user", "backend-id", {}, saved)


if __name__ == "__main__":
    main()
