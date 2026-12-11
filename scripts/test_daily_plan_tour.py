import argparse
from contextlib import contextmanager, redirect_stdout
import hashlib
from io import StringIO
import json
import os
import tempfile
import unittest
import subprocess
import sys
import plistlib
from unittest.mock import call, patch
from pathlib import Path

from read_daily_plan_tour import enabled, observe, first_content, ios_tour_flags
from observe_daily_plan_tour import fresh
from run_daily_plan_tour import command, main as run_tour, reopen_restored_app


class TourEvidenceTests(unittest.TestCase):
    def test_first_video_identity_is_bound_before_opening_without_exporting_its_url(self):
        data = {'program_section': {'questions': [{'name': 'first-item', 'headline': 'Start Your Journey', 'link_type': {
            'lesson_id': '', 'coach_video': {'content_id': 'first-asset', 'lesson_id': 'first-lesson', 'video_url': 'https://private/asset?token=secret'}}}]}}
        first = first_content(data)
        self.assertEqual('coach_video', first['kind'])
        self.assertFalse(first['backend_tracked'])
        self.assertEqual(hashlib.sha256(b'first-item').hexdigest(), first['target_sha256'])
        self.assertEqual(hashlib.sha256(b'first-lesson').hexdigest(), first['lesson_id_sha256'])
        self.assertNotIn('secret', json.dumps(first))
        self.assertNotIn('first-asset', json.dumps(first))
        data['program_section']['questions'][0]['link_type']['lesson_id'] = 'backend-lesson'
        self.assertTrue(first_content(data)['backend_tracked'])

    def test_backend_lessons_remain_tracked_and_unknown_first_content_is_not_assumed_safe(self):
        for lesson in ['lesson-id', {'lesson_id': 'lesson-id'}]:
            first = first_content({'program_section': {'questions': [{'headline': 'Lesson', 'link_type': {'coach_lesson': lesson}}]}})
            self.assertTrue(first['backend_tracked'])
        for questions in [[], [{'headline': 'Form', 'link_type': {'typeform': 'form'}}],
                          [{'headline': 'Video', 'link_type': {'coach_video': {'video_url': 'url'}}}]]:
            self.assertIsNone(first_content({'program_section': {'questions': questions}})['backend_tracked'])

    def test_local_ios_evidence_contains_only_reviewed_boolean_tour_flags(self):
        def copy(device, app, source, destination):
            destination.write_bytes(plistlib.dumps({'needShowNavigationTourDaysTooltip': True,
                'dailyPlanOnboardingShownKey': False, 'hasCompletedFirstDailyItemEver': True,
                'needShowNavigationTourSecret': 'private', 'email': 'private@example.test'}))
        with patch('read_daily_plan_tour.copy_data', copy):
            self.assertEqual({'needShowNavigationTourDaysTooltip': True, 'dailyPlanOnboardingShownKey': False,
                              'hasCompletedFirstDailyItemEver': True}, ios_tour_flags('device', 'app'))

    def test_video_sdk_evidence_exports_only_the_hashed_content_identity(self):
        event = {'user_id': 'qa', 'time': 100, 'event_type': 'ProgramVideoPlay',
                 'event_properties': {'content_id': 'first-video', 'email': 'private@example.test', 'token': 'secret'}}
        data = fresh([(event, 'new')], 'qa', 100, set())
        self.assertEqual(hashlib.sha256(b'first-video').hexdigest(), data[0]['content_id_sha256'])
        self.assertNotIn('private', json.dumps(data)); self.assertNotIn('secret', json.dumps(data))
        lesson = {'user_id': 'qa', 'time': 101, 'event_type': 'LessonOpen',
                  'event_properties': {'lesson_id': 'first-lesson', 'email': 'private@example.test'}}
        self.assertEqual(hashlib.sha256(b'first-lesson').hexdigest(), fresh([(lesson, 'lesson')], 'qa', 100, set())[0]['lesson_id_sha256'])

    def test_device_subprocess_cannot_consume_the_collectors_marker_channel(self):
        program = """import sys,subprocess
sys.path.insert(0, 'scripts')
from observe_daily_plan_tour import command_stream
commands=command_stream()
child=subprocess.check_output([sys.executable,'-c','import sys; print(len(sys.stdin.read()))'],text=True)
print(child.strip()+':'+commands.readline().strip(),flush=True)
"""
        result = subprocess.run([sys.executable, '-c', program], input='blocked-start\n',
                                capture_output=True, text=True, timeout=10)
        self.assertEqual(0, result.returncode)
        self.assertEqual('0:blocked-start', result.stdout.strip())

    def test_flag_does_not_treat_false_string_as_truthy(self):
        for value in (False, 'false', '{"isEnabled":false}'):
            self.assertFalse(enabled(value))
        for value in (None, 0, {}, '{"isEnabled":"false"}'):
            with self.assertRaises((AssertionError, TypeError)):
                enabled(value)

    def test_fresh_events_reject_old_identity_baseline_and_pre_action_events(self):
        def row(uid='qa', time=100, event='NavigationTourCompletionShown', key='fresh'):
            return ({'user_id': uid, 'time': time, 'event_type': event,
                     'user_properties': {'secret': 'must never escape'}}, key)
        rows = [row(uid='someone-else'), row(time=99), row(key='baseline'), row()]
        result = fresh(rows, 'qa', 100, {'baseline'})
        self.assertEqual([{'name': 'NavigationTourCompletionShown', 'timestamp': 100, 'fingerprint': 'fresh'}], result)
        self.assertNotIn('secret', json.dumps(result))

    def test_ios_timestamp_is_used_without_accepting_an_old_queue_row(self):
        self.assertEqual([], fresh([({'user_id': 'qa', 'timestamp': 99}, 'x')], 'qa', 100, set()))

    def test_missing_eligibility_is_an_environment_failure(self):
        class Session:
            uid = 'qa'
            def require_fixture_identity(self): return {}
        with self.assertRaisesRegex(AssertionError, 'eligibility'):
            observe(Session(), {'enabled': True})

    def args(self, platform):
        return argparse.Namespace(case='COA-9919', check='case', fixture=Path('/tmp/reviewed.properties'),
                                  platform=platform, entry='arrow', action='body', final='close',
                                  appium_url='http://127.0.0.1:4733', device='leased-device',
                                  app='com.vamapps.thecoach' if platform == 'android' else 'com.vamapps.preprod.The-Coach-for-her',
                                  os_version='18.0.1', driver_port=8233, mjpeg_port=9233)

    def test_runner_preserves_each_platform_and_does_not_inherit_installs(self):
        for platform in ('android', 'ios'):
            env = {'ANDROID_APP': '/wrong.apk', 'IOS_APP': '/wrong.ipa', 'IOS_SESSION_BUNDLE_ID': 'wrong'}
            cmd = command(self.args(platform), env)
            self.assertIn('-Dplatform=' + platform, cmd)
            self.assertIn('-D' + platform + '.noReset=true', cmd)
            self.assertIn('-D' + platform + '.fullReset=false', cmd)
            self.assertIn('-Dcoach.qa.userdata.enabled=false', cmd)
            self.assertFalse(any(k in env for k in ('ANDROID_APP', 'IOS_APP', 'IOS_SESSION_BUNDLE_ID')))
            self.assertEqual('logout', env['TEST_ISOLATION_MODE'])
            self.assertEqual('1', env['COACH_TOUR_LEASED'])

    def test_preprod_runner_snapshots_even_without_the_old_switch(self):
        uid = 'A' * 28
        events = []

        @contextmanager
        def snapshot(args, email, expected_uid, existing_lease):
            self.assertEqual((args.platform, email, expected_uid), ('ios', 'qa@example.test', uid))
            self.assertFalse(existing_lease.closed)
            events.append('save')
            try:
                yield
            finally:
                events.append('restore')

        def maven(cmd, **kwargs):
            events.append('maven')
            return subprocess.CompletedProcess(cmd, 7)

        def local_flags(device, app):
            events.append('local flags')
            return {}

        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            fixture = root / 'fixture.properties'
            fixture.write_text('reviewed fixture')
            args = ['run_daily_plan_tour.py', '--case', 'COA-9919', '--platform', 'ios',
                    '--device', 'test-device', '--app', 'com.vamapps.preprod.The-Coach',
                    '--fixture', str(fixture), '--appium-url', 'http://127.0.0.1:4733']
            with patch('run_daily_plan_tour.ROOT', root), patch.object(Path, 'home', return_value=root), \
                    patch.dict(os.environ, {'COACH_TOUR_UID': uid, 'COACH_TOUR_EMAIL': 'qa@example.test'}), \
                    patch.object(sys, 'argv', args), patch('run_daily_plan_tour.preserve', side_effect=snapshot), \
                    patch('run_daily_plan_tour.subprocess.check_output', side_effect=['revision', b'', '']), \
                    patch('run_daily_plan_tour.subprocess.run', side_effect=maven), \
                    patch('read_daily_plan_tour.config', return_value={}), \
                    patch('read_daily_plan_tour.ios_tour_flags', side_effect=local_flags), \
                    patch('run_daily_plan_tour.reopen_restored_app', side_effect=lambda args: events.append('reopen')), \
                    redirect_stdout(StringIO()):
                self.assertEqual(run_tour(), 7)
            metadata = json.loads(next(root.glob('target/tour-runs/**/run.json')).read_text())
            self.assertTrue(metadata['qa_userdata'])
            self.assertTrue(metadata['qa_userdata_restored'])
            self.assertTrue(metadata['post_restore_reopened'])
            self.assertEqual(metadata['maven_exit_code'], 7)
        self.assertEqual(events, ['save', 'maven', 'restore', 'local flags', 'reopen'])

    def test_reopen_force_stops_and_launches_only_the_leased_android_app(self):
        args = self.args('android')
        with patch('run_daily_plan_tour.adb', side_effect=[b'', b'Status: ok\n']) as adb:
            reopen_restored_app(args)
        self.assertEqual(adb.call_args_list, [
            call(args.device, 'shell', 'am', 'force-stop', args.app),
            call(args.device, 'shell', 'am', 'start', '-W', '-n', args.app + '/.MainActivity'),
        ])

    def test_reopen_uses_the_ios_device_type_and_default_launch_arguments(self):
        args = self.args('ios')
        for device, expected in (
            ('12345678-0123456789ABCDEF', ['devicectl', 'device', 'process', 'launch', '--terminate-existing', '--device']),
            ('01234567-89AB-CDEF-0123-456789ABCDEF', ['simctl', 'launch', '--terminate-running-process']),
        ):
            args.device = device
            with patch('run_daily_plan_tour.subprocess.run') as launch:
                reopen_restored_app(args)
            launch.assert_called_once_with(['xcrun', *expected, device, args.app], check=True,
                                           stdin=subprocess.DEVNULL, capture_output=True, timeout=35)

    def test_tracked_content_variant_cannot_run_under_an_unrelated_case(self):
        args = self.args('android'); args.check = 'tracked-open'
        with self.assertRaises(ValueError): command(args, {})

    def test_external_wda_is_explicit_and_does_not_change_android(self):
        args = self.args('ios'); args.wda_url = 'http://127.0.0.1:8233'
        self.assertIn('-Dcoach.tour.wdaUrl=' + args.wda_url, command(args, {}))
        android = self.args('android')
        self.assertFalse(any('wdaUrl' in value for value in command(android, {})))

    def test_ios_first_visit_launch_does_not_change_android_defaults(self):
        args = self.args('ios'); args.ios_first_visit = True
        result = command(args, {})
        self.assertIn('-Dcoach.tour.iosFirstVisit=true', result)
        self.assertIn('-Dcoach.tour.reopen=true', result)
        android = self.args('android')
        self.assertFalse(any('iosFirstVisit' in value for value in command(android, {})))
        android.ios_first_visit = True
        with self.assertRaises(ValueError): command(android, {})


if __name__ == '__main__':
    unittest.main()
