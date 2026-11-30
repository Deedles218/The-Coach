import json
import os
import unittest
from unittest.mock import patch
import xml.etree.ElementTree as ET

import read_android_module_content as sdk
import read_android_release_program_selection as observer
import test_android_module_content as fixtures


class ReleaseObserverTests(unittest.TestCase):
    def test_native_gender_values_match_the_reviewed_android_packages(self):
        self.assertEqual('M', sdk.gender_header('com.vamapps.thecoach'))
        self.assertEqual('F', sdk.gender_header('com.vamapps.thecoach.forher'))
        with self.assertRaises(sdk.EvidenceError): sdk.gender_header('another.app')
    def test_production_requires_explicit_opt_in_before_device_access(self):
        with patch.object(observer, 'adb') as adb:
            with self.assertRaisesRegex(AssertionError, 'opt-in'):
                observer.ReleaseSession('emulator-5600', 'com.vamapps.thecoach')
            adb.assert_not_called()

    def test_production_observer_cannot_write_any_selection_state(self):
        reader = observer.ReleaseSession.__new__(observer.ReleaseSession)
        reader.read_only = True
        with self.assertRaisesRegex(AssertionError, 'read-only'):
            reader.request('/api/v1/coachprogram/active_program/', {'program_id': 'last_longer'}, post=True)

    def test_different_installed_apk_is_rejected_before_sdk_or_network(self):
        env = {'COACH_EXISTING_PROGRESS_EMAIL': 'fixture@example.test',
               'COACH_EXPECTED_ACCOUNT_UID': 'fixtureIdentity123456789', 'COACH_RELEASE_APK_SHA256': 'a'*64}
        with patch.dict(os.environ, env), patch.object(observer, 'adb', side_effect=[
                b'versionName=1.45.7 versionCode=357', b'package:/data/app/release/base.apk\n',
                ('b'*64 + ' base.apk').encode()]), patch.object(observer, 'session') as session:
            with self.assertRaisesRegex(AssertionError, 'APK differs'):
                observer.ReleaseSession('emulator-5600', 'com.vamapps.thecoach', True)
            session.assert_not_called()

    def test_api_email_cannot_differ_from_bound_fixture(self):
        reader = observer.ReleaseSession.__new__(observer.ReleaseSession)
        reader.expected_email = 'fixture@example.test'
        reader.get = lambda route: {'userdata': {'user_id': 'backend-fixture', 'analytics_profile': {'email': 'other@example.test'}}}
        with self.assertRaisesRegex(AssertionError, 'API email'):
            reader.require_fixture_identity()

    def test_latest_sdk_token_is_used_without_refreshing_credentials(self):
        fixture = fixtures.AndroidModuleEvidenceTests()
        root = ET.fromstring(fixture.store('fixtureIdentity123456789', expires=1))
        current = ET.fromstring(fixture.store('fixtureIdentity123456789'))
        token = json.loads(current[0].text)['cachedTokenState']
        ET.SubElement(root, 'string', name='com.google.firebase.auth.GET_TOKEN_RESPONSE.fixtureIdentity123456789').text = token
        with patch.object(sdk, 'adb', side_effect=[b'com.google.firebase.auth.api.Store.fixture.xml\n', ET.tostring(root)]) as adb:
            self.assertEqual('fixtureIdentity123456789', sdk.session('emulator-5600', package='com.vamapps.thecoach.forher')[0])
            self.assertIn('/data/data/com.vamapps.thecoach.forher/', adb.call_args.args[-1])

    def test_current_apk_version_is_read_from_the_selected_device(self):
        with patch.object(sdk, 'adb', return_value=b'versionName=2.20.7 versionCode=357') as adb:
            self.assertEqual({'version': '2.20.7', 'build': '357', 'debuggable': False},
                             sdk.installed_build('emulator-5600', 'com.vamapps.thecoach.forher'))
            adb.assert_called_once_with('emulator-5600', 'shell', 'dumpsys', 'package', 'com.vamapps.thecoach.forher')


if __name__ == '__main__':
    unittest.main()
