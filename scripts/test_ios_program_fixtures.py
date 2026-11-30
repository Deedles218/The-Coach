import unittest
from unittest.mock import Mock, patch

from check_program_selection_api import ROOT
from ios_preprod_fixture_session import IOSPreprodFixtureSession
from program_completion_fixture import CompletionSession, final_activity, prepare, same_day_outcome, verify_inventory
from read_purchased_onboarding import observe


class IOSProgramFixtureTests(unittest.TestCase):
    def test_purchased_title_is_bound_to_id_even_with_another_recommendation(self):
        session = Mock()
        session.snapshot.return_value = {'subscription_active': True}
        session.get.side_effect = [{'programs': [{'program_id': 'one', 'title': 'One'},
                                                 {'program_id': 'two', 'title': 'Two'}]},
                                   {'program_id': 'two', 'title': 'Two'}]
        result = observe(session, 'one')
        self.assertEqual('One', result['expected_title'])
        self.assertEqual('two', result['recommendation']['program_id'])

    def test_missing_paid_program_is_distinct_from_an_inactive_subscription(self):
        session = Mock()
        session.snapshot.return_value = {'subscription_active': True}
        session.get.side_effect = [{'programs': []}, {}]
        self.assertIsNone(observe(session, 'absent')['expected_title'])
        session.snapshot.return_value = {'subscription_active': False}
        with self.assertRaisesRegex(AssertionError, 'active subscription'):
            observe(session, 'absent')

    def test_prepared_source_selects_an_uncompleted_final_day_card(self):
        session = Mock()
        session.snapshot.return_value = {'active': 'sample', 'catalog_membership': {'sample': 'main'}}
        session.daily.return_value = {'program_section': {'section_id': 'sample', 'day_in_program': 3,
                                      'total_days': 3, 'questions': [
                                          {'name': 'old', 'section_id': 0, 'completed': True},
                                          {'name': 'current', 'section_id': 0, 'completed': False,
                                           'link_type': {'coach_lesson': {}}}]}}
        self.assertEqual('current', prepare(session, 'sample', 3)['activity']['name'])
        session.activate.assert_not_called()
        with self.assertRaisesRegex(AssertionError, 'actual final day'):
            prepare(session, 'sample', 2)

    def test_core_continuations_wait_for_the_calendar_but_squirt_resumes_immediately(self):
        state = {'secondary': [{'program_id': 'sex_skill_man', 'current_program_day': 8}]}
        for pid in ('last_longer', 'for_her', 'menopause_for_her', 'keep_it_hard', 'no_successor'):
            self.assertEqual((pid, 35), same_day_outcome(pid, 35, state))
        self.assertEqual(('sex_skill_man', 8), same_day_outcome('squirt_man', 9, state))
        self.assertEqual(('sex_skill_app', 1), same_day_outcome('squirt_woman', 9, state))

    def test_squirt_uses_its_designated_activity(self):
        other = {'section_id': 0, 'completed': False, 'headline': 'Other'}
        trigger = dict(other, headline='Angle Training')
        self.assertEqual(trigger, final_activity({'questions': [other, trigger]}, 'squirt_woman'))
        with self.assertRaisesRegex(AssertionError, 'designated'):
            final_activity({'questions': [other, trigger]}, 'squirt_man')

    def test_unknown_source_stops_before_activation(self):
        session = Mock()
        session.snapshot.return_value = {'catalog_membership': {}}
        with self.assertRaisesRegex(AssertionError, 'absent'):
            prepare(session, 'missing', 5)
        session.activate.assert_not_called()

    def test_inventory_requires_the_same_profile_and_build(self):
        session = Mock(bundle='ios-qa', build='12')
        session.snapshot.return_value = {'backend_identity': 'current'}
        saved = {'operation': 'inventory', 'result': 'OK', 'bundle': 'ios-qa', 'build': '12',
                 'original': {'backend_identity': 'current'}, 'programs': [{'id': 'one', 'total_days': 3}]}
        verify_inventory(saved, session, 'one', 3)
        with self.assertRaisesRegex(AssertionError, 'installed build'):
            verify_inventory(dict(saved, build='11'), session, 'one', 3)
        with self.assertRaisesRegex(AssertionError, 'another completion profile'):
            verify_inventory(dict(saved, original={'backend_identity': 'other'}), session, 'one', 3)

    def test_reset_and_activation_require_explicit_fixture_permission(self):
        from read_update_account import PREPROD_HOST
        session = CompletionSession.__new__(CompletionSession)
        session.host = PREPROD_HOST
        with patch.dict('os.environ', {'COACH_COMPLETION_ALLOW_PREPARATION': ''}):
            for route, post in [('catalog/sample/reset/', False), ('sample/add_and_activate/', True)]:
                with self.assertRaisesRegex(AssertionError, 'explicit fixture preparation'):
                    session.request(ROOT + route, post=post)

    def test_live_session_rejects_production_before_accessing_device(self):
        with self.assertRaisesRegex(AssertionError, 'preprod'):
            IOSPreprodFixtureSession('unused', 'com.vamapps.The-Coach', 'uid', 'fixture@example.invalid')


if __name__ == '__main__':
    unittest.main()
