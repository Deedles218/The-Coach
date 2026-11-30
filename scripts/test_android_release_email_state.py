import unittest
from read_android_release_email_state import active_config, counters, fields, read


class ReleaseEmailStateTests(unittest.TestCase):
    def test_preferences_include_only_counters_and_preserve_missing_baseline(self):
        # Actual AndroidX wire shape: repeated map entry, string key, Value.int32.
        data = b'\x0a\x11\x0a\x0bnumberOpens\x12\x02\x18\x07'
        self.assertEqual({'numberOpens': 7, 'forceEmailShownCount': None,
                          'forceEmailDelayStartOpen': None}, counters(data))

    def test_corrupt_or_wrong_typed_counter_is_rejected(self):
        for value in (b'\x0a\x7f', b'\x0a\x11\x0a\x0bnumberOpens\x12\x02\x08\x01'):
            with self.assertRaises(ValueError):
                counters(value)

    def test_unknown_wire_type_and_truncated_varint_are_rejected(self):
        for value in (b'\x0b', b'\x80'):
            with self.assertRaises(ValueError):
                list(fields(value))

    def test_android_key_is_used_even_when_ios_value_differs(self):
        document = {'configs_key': {
            'abtest_force_connect_email_for_her': '{"isEnabled":true,"launchesBeforeShow":3}',
            'force_connect_email_config_for_her': '{"isEnabled":false,"launchesBeforeShow":4}'},
            'template_version_number_key': 1861}
        state = active_config(document, 'com.vamapps.thecoach.forher')
        self.assertTrue(state['enabled'])
        self.assertEqual(3, state['launchesBeforeShow'])
        self.assertEqual(1861, state['templateVersion'])

    def test_string_boolean_and_boolean_delay_are_rejected(self):
        for config in ({'isEnabled': 'true', 'launchesBeforeShow': 3},
                       {'isEnabled': True, 'launchesBeforeShow': True}):
            with self.assertRaises(ValueError):
                active_config({'configs_key': {'abtest_force_connect_email': config}}, PACK)

    def test_physical_device_is_rejected_before_any_adb_or_file_access(self):
        with self.assertRaises(ValueError):
            read('RF8RC1A0REN', PACK, '/does/not/exist.apk')


PACK = 'com.vamapps.thecoach'

if __name__ == '__main__':
    unittest.main()
