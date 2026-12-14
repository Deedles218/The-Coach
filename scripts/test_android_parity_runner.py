"""Guard against a green safe-suite run silently skipping the module scenarios."""
import contextlib
import hashlib
import io
import json
from pathlib import Path
import tempfile
import types
import unittest
from unittest.mock import patch
import run_android_parity as runner


class AndroidParityRunnerTests(unittest.TestCase):
    def test_slides_without_active_fixture_fail_before_keychain_or_device_access(self):
        with patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "slides"]), \
                patch.object(runner, "keychain") as secrets, \
                patch.object(runner.subprocess, "check_output") as device, \
                contextlib.redirect_stderr(io.StringIO()):
            with self.assertRaises(SystemExit):
                runner.main()
            secrets.assert_not_called()
            device.assert_not_called()

    def test_prepared_slides_keep_installation_and_select_shared_test(self):
        record = {"email": "fixture@example.invalid", "otp": "0000", "uid": "fixture-uid"}
        process = types.SimpleNamespace(stdout=iter([]), wait=lambda: 0)
        with tempfile.TemporaryDirectory() as folder:
            fixture = Path(folder) / "slides.properties"
            fixture.write_text("appPackage=com.vamapps.thecoach\n")
            with patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "slides",
                                    "--slides-fixture", str(fixture), "--prepared-slides"]), \
                    patch.object(runner, "ROOT", Path(folder)), \
                    patch.object(runner, "keychain", return_value=json.dumps(record)), \
                    patch.object(runner.subprocess, "check_output", return_value="16\n"), \
                    patch.object(runner.subprocess, "Popen", return_value=process) as launch, \
                    contextlib.redirect_stdout(io.StringIO()):
                self.assertEqual(0, runner.main())
            command = launch.call_args.args[0]
            self.assertIn("-Dtest=tests.OnboardingSlidesTests", command)
            self.assertIn("-Donboarding.slides.prepared=true", command)
            self.assertIn("-Dandroid.fullReset=false", command)
            self.assertNotIn("-Dandroid.fullReset=true", command)

    def test_safe_suite_enables_uid_bound_module_tests_and_preserves_exit_status(self):
        record = {"email": "fixture@example.invalid", "otp": "0000", "uid": "fixture-uid"}
        process = types.SimpleNamespace(stdout=iter([]), wait=lambda: 1)
        with tempfile.TemporaryDirectory() as folder, \
                patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "safe"]), \
                patch.object(runner, "ROOT", Path(folder)), \
                patch.object(runner, "keychain", return_value=json.dumps(record)), \
                patch.object(runner.subprocess, "check_output", return_value="16\n"), \
                patch.object(runner.subprocess, "Popen", return_value=process) as launch, \
                contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(1, runner.main())
        command = launch.call_args.args[0]
        environment = launch.call_args.kwargs["env"]
        self.assertIn("-Dtest=suites.AndroidRegressionSuite", command)
        self.assertIn("-Dcoach.modules.enabled=true", command)
        self.assertIn("-Dcoach.modules.programId=last_longer", command)
        self.assertEqual(record["uid"], environment["COACH_COA9044_UID"])
        self.assertEqual(record["email"], environment["COACH_COA9044_EMAIL"])
        self.assertEqual(record["otp"], environment["COACH_COA9044_OTP"])

    def test_failed_run_archives_only_current_diagnostics_and_masks_the_log(self):
        record = {"email": "fixture@example.invalid", "otp": "9472", "uid": "fixture-uid"}
        with tempfile.TemporaryDirectory() as folder:
            target = Path(folder) / "target"
            for name in ("appium-logs", "allure-results"):
                (target / name).mkdir(parents=True)
                (target / name / "previous").write_text("old")
                runner.os.utime(target / name / "previous", (1, 1))

            def launch(*args, **kwargs):
                for name in ("appium-logs", "allure-results"):
                    (target / name / "current").write_text("new")
                return types.SimpleNamespace(stdout=["9472 fixture-uid fixture@example.invalid Bearer hidden HTTP 503\n"],
                                             wait=lambda: 1)

            with patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "safe"]), \
                    patch.dict("os.environ", {}, clear=True), patch.object(runner, "ROOT", Path(folder)), \
                    patch.object(runner, "keychain", return_value=json.dumps(record)), \
                    patch.object(runner.subprocess, "check_output", return_value="16\n"), \
                    patch.object(runner.subprocess, "Popen", side_effect=launch), \
                    contextlib.redirect_stdout(io.StringIO()) as output:
                self.assertEqual(1, runner.main())
            archive, = target.glob("android-parity-*")
            for name in ("appium-logs", "allure-results"):
                self.assertEqual("new", (archive / name / "current").read_text())
                self.assertFalse((archive / name / "previous").exists())
            for text in (output.getvalue(), (archive / "run.log").read_text()):
                self.assertIn("HTTP 503", text)
                for value in ("9472", "fixture-uid", "example.invalid", "hidden"):
                    self.assertNotIn(value, text)

    def test_apk_hash_covers_multiple_blocks_and_partial_tail(self):
        with tempfile.TemporaryDirectory() as folder:
            apk = Path(folder) / "fixture.apk"
            content = b"a" * (2 * 1024 * 1024) + b"tail"
            apk.write_bytes(content)
            with patch.object(Path, "read_bytes", side_effect=AssertionError("Unbounded APK read")):
                runner.require_reviewed_apk(None, apk, hashlib.sha256(content).hexdigest())

    def test_reviewed_apk_enables_snapshot_mode_for_profile_suite(self):
        record = {"email": "fixture@example.invalid", "otp": "0000"}
        process = types.SimpleNamespace(stdout=iter([]), wait=lambda: 0)
        with tempfile.TemporaryDirectory() as folder:
            apk = Path(folder) / "fixture.apk"
            apk.write_bytes(b"reviewed fixture")
            digest = hashlib.sha256(apk.read_bytes()).hexdigest()
            with patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "profile",
                                    "--new-apk", str(apk)]), \
                    patch.dict("os.environ", {"COACH_ANDROID_EVIDENCE_APK_SHA256": digest}, clear=True), \
                    patch.object(runner, "ROOT", Path(folder)), \
                    patch.object(runner, "keychain", return_value=json.dumps(record)), \
                    patch.object(runner.subprocess, "check_output", return_value="16\n"), \
                    patch.object(runner.subprocess, "Popen", return_value=process) as launch, \
                    contextlib.redirect_stdout(io.StringIO()):
                self.assertEqual(0, runner.main())
            self.assertEqual("preprod", launch.call_args.kwargs["env"]["COACH_FIXTURE_ENVIRONMENT"])

    def test_wrong_preprod_artifact_fails_before_account_or_device_access(self):
        with tempfile.TemporaryDirectory() as folder:
            apk = Path(folder) / "fixture.apk"
            apk.write_bytes(b"another fixture")
            with patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "profile",
                                    "--new-apk", str(apk)]), \
                    patch.dict("os.environ", {"COACH_ANDROID_EVIDENCE_APK_SHA256": "a" * 64}, clear=True), \
                    patch.object(runner, "keychain") as secrets, \
                    patch.object(runner.subprocess, "check_output") as device, \
                    contextlib.redirect_stderr(io.StringIO()) as errors:
                with self.assertRaises(SystemExit):
                    runner.main()
            self.assertIn("differs from the reviewed artifact", errors.getvalue())
            secrets.assert_not_called()
            device.assert_not_called()

    def test_update_passes_both_verified_builds_to_the_selected_backend(self):
        record = {"email": "fixture@example.invalid", "otp": "0000", "uid": "fixture-uid"}
        process = types.SimpleNamespace(stdout=iter([]), wait=lambda: 0)
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            old_apk, new_apk = root / "old.apk", root / "new.apk"
            old_apk.write_bytes(b"old fixture")
            new_apk.write_bytes(b"new fixture")
            digests = {
                "COACH_ANDROID_EVIDENCE_APK_SHA256": hashlib.sha256(old_apk.read_bytes()).hexdigest(),
                "COACH_ANDROID_EVIDENCE_UPDATED_APK_SHA256": hashlib.sha256(new_apk.read_bytes()).hexdigest(),
            }
            for expected, settings in (("preprod", {}), ("prod", {"COACH_FIXTURE_ENVIRONMENT": "prod"})):
                with patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "update",
                                        "--old-apk", str(old_apk), "--new-apk", str(new_apk)]), \
                        patch.dict("os.environ", {**digests, **settings}, clear=True), \
                        patch.object(runner, "ROOT", root / expected), \
                        patch.object(runner, "keychain", return_value=json.dumps(record)), \
                        patch.object(runner.subprocess, "check_output", return_value="16\n"), \
                        patch.object(runner.subprocess, "Popen", return_value=process) as launch, \
                        contextlib.redirect_stdout(io.StringIO()):
                    self.assertEqual(0, runner.main())
                env = launch.call_args.kwargs["env"]
                self.assertEqual(expected, env["COACH_FIXTURE_ENVIRONMENT"])
                if expected == "preprod":
                    self.assertEqual("com.vamapps.thecoach", env["COACH_ANDROID_EVIDENCE_PACKAGE"])
                else:
                    self.assertNotIn("COACH_ANDROID_EVIDENCE_PACKAGE", env)
                for key, digest in digests.items():
                    self.assertEqual(digest, env[key])

    def test_female_variant_selects_female_package_and_account_contract(self):
        record = {"email": "fixture@example.invalid", "otp": "0000", "variant": "female", "onboardingGoal": "Cultivate desire"}
        process = types.SimpleNamespace(stdout=iter([]), wait=lambda: 0)
        with tempfile.TemporaryDirectory() as folder, \
                patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "auth",
                                   "--variant", "female", "--confirm-immersive-mode"]), \
                patch.dict("os.environ", {"COACH_VALID_EMAIL_WITHOUT_PROGRESS": "new@example.invalid"}), \
                patch.object(runner, "ROOT", Path(folder)), \
                patch.object(runner, "keychain", return_value=json.dumps(record)), \
                patch.object(runner.subprocess, "check_output", return_value="16\n") as device, \
                patch.object(runner.subprocess, "Popen", return_value=process) as launch, \
                contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(0, runner.main())
        command = launch.call_args.args[0]
        environment = launch.call_args.kwargs["env"]
        self.assertIn("-Dandroid.appPackage=com.vamapps.thecoach.forher", command)
        self.assertIn("-Dandroid.appActivity=com.vamapps.thecoach.MainActivity", command)
        self.assertEqual("female", environment["COACH_ACCOUNT_VARIANT"])
        self.assertEqual("female", environment["ANDROID_APP_VARIANT"])
        self.assertEqual("Cultivate desire", environment["POST_AUTH_QUESTIONNAIRE_GOAL"])
        self.assertIn(["adb", "-s", "emulator-5554", "shell", "settings", "put", "secure",
                       "immersive_mode_confirmations", "confirmed"], [call.args[0] for call in device.call_args_list])

    def test_account_variant_mismatch_fails_before_maven(self):
        record = {"email": "fixture@example.invalid", "otp": "0000", "variant": "male"}
        with patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "auth",
                                "--variant", "female"]), \
                patch.dict("os.environ", {"COACH_VALID_EMAIL_WITHOUT_PROGRESS": "new@example.invalid"}), \
                patch.object(runner, "keychain", return_value=json.dumps(record)), \
                patch.object(runner.subprocess, "check_output", return_value="16\n") as device, \
                patch.object(runner.subprocess, "Popen") as launch, \
                contextlib.redirect_stderr(io.StringIO()):
            with self.assertRaises(SystemExit):
                runner.main()
        launch.assert_not_called()
        device.assert_not_called()

    def test_multi_method_selector_fails_before_keychain_or_device_access(self):
        with patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "auth", "--method", "first+second"]), \
                patch.object(runner, "keychain") as secrets, \
                patch.object(runner.subprocess, "check_output") as device, \
                contextlib.redirect_stderr(io.StringIO()):
            with self.assertRaises(SystemExit):
                runner.main()
        secrets.assert_not_called()
        device.assert_not_called()

    def test_default_does_not_write_device_settings_or_enable_questionnaire(self):
        record = {"email": "fixture@example.invalid", "otp": "0000", "uid": "fixture-uid", "onboardingGoal": "Prepared goal"}
        process = types.SimpleNamespace(stdout=iter([]), wait=lambda: 0)
        with tempfile.TemporaryDirectory() as folder, \
                patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "profile"]), \
                patch.object(runner, "ROOT", Path(folder)), \
                patch.dict("os.environ", {}, clear=True), \
                patch.object(runner, "keychain", return_value=json.dumps(record)), \
                patch.object(runner.subprocess, "check_output", return_value="16\n") as device, \
                patch.object(runner.subprocess, "Popen", return_value=process) as launch, \
                contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(0, runner.main())
        self.assertEqual(1, device.call_count)
        self.assertEqual("Prepared goal", launch.call_args.kwargs["env"]["POST_AUTH_QUESTIONNAIRE_GOAL"])
        self.assertNotIn("COACH_ANDROID_PREPARE_POST_AUTH_QUESTIONNAIRE", launch.call_args.kwargs["env"])

    def test_explicit_goal_overrides_record_without_enabling_preparation(self):
        record = {"email": "fixture@example.invalid", "otp": "0000", "onboardingGoal": "Recorded goal"}
        process = types.SimpleNamespace(stdout=iter([]), wait=lambda: 0)
        with tempfile.TemporaryDirectory() as folder, \
                patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "profile", "--post-auth-goal", "Chosen goal"]), \
                patch.object(runner, "ROOT", Path(folder)), \
                patch.dict("os.environ", {}, clear=True), \
                patch.object(runner, "keychain", return_value=json.dumps(record)), \
                patch.object(runner.subprocess, "check_output", return_value="16\n"), \
                patch.object(runner.subprocess, "Popen", return_value=process) as launch, \
                contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(0, runner.main())
        self.assertEqual("Chosen goal", launch.call_args.kwargs["env"]["POST_AUTH_QUESTIONNAIRE_GOAL"])
        self.assertNotIn("COACH_ANDROID_PREPARE_POST_AUTH_QUESTIONNAIRE", launch.call_args.kwargs["env"])

    def test_missing_fixture_goal_does_not_invent_a_program_selection(self):
        record = {"email": "fixture@example.invalid", "otp": "0000"}
        process = types.SimpleNamespace(stdout=iter([]), wait=lambda: 0)
        with tempfile.TemporaryDirectory() as folder, \
                patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "profile"]), \
                patch.object(runner, "ROOT", Path(folder)), \
                patch.dict("os.environ", {}, clear=True), \
                patch.object(runner, "keychain", return_value=json.dumps(record)), \
                patch.object(runner.subprocess, "check_output", return_value="16\n"), \
                patch.object(runner.subprocess, "Popen", return_value=process) as launch, \
                contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(0, runner.main())
        self.assertNotIn("POST_AUTH_QUESTIONNAIRE_GOAL", launch.call_args.kwargs["env"])

    def test_explicit_environment_goal_is_preserved_when_record_has_none(self):
        record = {"email": "fixture@example.invalid", "otp": "0000"}
        process = types.SimpleNamespace(stdout=iter([]), wait=lambda: 0)
        with tempfile.TemporaryDirectory() as folder, \
                patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "profile"]), \
                patch.object(runner, "ROOT", Path(folder)), \
                patch.dict("os.environ", {"POST_AUTH_QUESTIONNAIRE_GOAL": "Explicit fixture goal"}, clear=True), \
                patch.object(runner, "keychain", return_value=json.dumps(record)), \
                patch.object(runner.subprocess, "check_output", return_value="16\n"), \
                patch.object(runner.subprocess, "Popen", return_value=process) as launch, \
                contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(0, runner.main())
        self.assertEqual("Explicit fixture goal", launch.call_args.kwargs["env"]["POST_AUTH_QUESTIONNAIRE_GOAL"])

    def test_functional_suite_missing_role_data_fails_before_device_access(self):
        with patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "functional"]), \
                patch.dict("os.environ", {}, clear=True), \
                patch.object(runner, "keychain") as secrets, \
                patch.object(runner.subprocess, "check_output") as device, \
                contextlib.redirect_stderr(io.StringIO()):
            with self.assertRaises(SystemExit):
                runner.main()
        secrets.assert_not_called()
        device.assert_not_called()

    def test_male_only_suite_is_rejected_for_female_before_device_access(self):
        with patch("sys.argv", ["runner", "--serial", "emulator-5554", "--suite", "functional",
                                "--variant", "female"]), \
                patch.object(runner, "keychain") as secrets, \
                patch.object(runner.subprocess, "check_output") as device, \
                contextlib.redirect_stderr(io.StringIO()):
            with self.assertRaises(SystemExit):
                runner.main()
        secrets.assert_not_called()
        device.assert_not_called()


if __name__ == "__main__":
    unittest.main()
