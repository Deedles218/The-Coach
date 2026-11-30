"""Replay the existing native-cache fixture; never use a device or network."""
import datetime
import json
import plistlib
import unittest
from zoneinfo import ZoneInfo

import test_read_simulator_program_content as native_cache
from read_program_calendar import read_calendar_cache
from read_simulator_program_content import EvidenceError, HOST, ROUTE


class ProgramCalendarTests(unittest.TestCase):
    def setUp(self):
        self.cache = native_cache.SimulatorProgramContentTests()
        self.cache.setUp()
        self.addCleanup(self.cache.doCleanups)
        self.date = datetime.datetime.fromtimestamp(self.cache.NOW, ZoneInfo('Europe/Samara')).date()
        section = self.cache.payload['program_section']
        section['daily_sections'] = [{'id': 1, 'title': 'Daily Practice'}, {'id': 3, 'title': 'To Catch-Up'}]
        section['questions'][0].update(must_be_completed=False, allow_modification=True,
                                      is_moved_forward=True, section_id=1)

    def insert(self, extra_query='', date=None, **options):
        url = 'https://' + HOST + ROUTE + '?date=' + (date or self.date).isoformat() + extra_query
        self.cache.insert(url=url, **options)
        connection = self.cache.connection
        for rowid, blob in connection.execute('SELECT rowid,request_object FROM cfurl_cache_blob_data').fetchall():
            request = plistlib.loads(blob)
            request['Array'][1].update(BuildVersion='3623', Timezone='Europe/Samara')
            connection.execute('UPDATE cfurl_cache_blob_data SET request_object=? WHERE rowid=?',
                               (plistlib.dumps(request), rowid))
        connection.commit()

    def read(self, build='3623'):
        return read_calendar_cache(self.cache.database, self.cache.UID, self.cache.PROGRAM,
                                   self.cache.boundary, build, now=self.cache.NOW)

    def test_exports_exact_flags_section_and_verified_calendar_without_private_payload(self):
        self.insert()
        data = self.read()
        self.assertEqual(self.date.isoformat(), data['requestDate'])
        self.assertEqual('Europe/Samara', data['timezone'])
        self.assertEqual('3623', data['appBuild'])
        self.assertEqual({'id': 'lesson_health', 'headline': 'Your Health', 'completed': False,
                          'mandatory': False, 'modifiable': True, 'postponed': True,
                          'section': 'Daily Practice'}, data['questions'][0])
        encoded = json.dumps(data)
        self.assertNotIn('must-not-be-exported', encoded)
        self.assertNotIn('Authorization', encoded)
        self.assertNotIn(self.cache.UID, encoded)

    def test_manual_program_day_cannot_be_used_as_calendar_evidence(self):
        self.insert(extra_query='&day_of_program=2')
        with self.assertRaisesRegex(EvidenceError, 'default Today request'):
            self.read()

    def test_ignored_program_id_query_cannot_be_used_as_native_default_request(self):
        self.insert(extra_query='&program_id=last_longer')
        with self.assertRaisesRegex(EvidenceError, 'default Today request'):
            self.read()

    def test_future_native_date_cannot_override_the_server_calendar(self):
        self.insert(date=self.date + datetime.timedelta(days=1))
        with self.assertRaisesRegex(EvidenceError, 'server date'):
            self.read()

    def test_another_build_is_rejected(self):
        self.insert()
        with self.assertRaisesRegex(EvidenceError, 'another app build'):
            self.read('3625')

    def test_unknown_postponed_flag_cannot_pass_as_true(self):
        self.cache.payload['program_section']['questions'][0]['is_moved_forward'] = 'true'
        self.insert()
        with self.assertRaisesRegex(EvidenceError, 'flags are unknown'):
            self.read()

    def test_catch_up_section_is_preserved_in_the_oracle(self):
        self.cache.payload['program_section']['questions'][0].update(section_id=3, is_moved_forward=False)
        self.insert()
        self.assertEqual('To Catch-Up', self.read()['questions'][0]['section'])

    def test_newer_foreign_profile_cannot_fall_back_to_older_matching_cache(self):
        self.insert(stamp=self.cache.NOW - .7)
        self.insert(entry=2, uid='another-account-uid-1234567890', stamp=self.cache.NOW - .1)
        with self.assertRaisesRegex(EvidenceError, 'UID does not match'):
            self.read()


if __name__ == '__main__':
    unittest.main()
