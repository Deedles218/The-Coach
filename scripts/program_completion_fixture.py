#!/usr/bin/env python3
"""UID-bound preprod preparation and redacted evidence for real-device completion.

Never completes content: the mobile Page Objects perform every activity.
The authenticated QA move_to_day form is submitted separately before prepare.
"""
import argparse
import json
import os
from pathlib import Path
import re
import time
import urllib.error
import urllib.parse
import urllib.request

from check_program_selection_api import ROOT, require
from ios_preprod_fixture_session import IOSPreprodFixtureSession
from read_update_account import PREPROD_HOST

TRANSITIONS = {
    'last_longer': 'maintenance_pe', 'for_her': 'for_her_retain',
    'menopause_for_her': 'kegel_journey', 'keep_it_hard': 'overall_health',
    'squirt_woman': 'sex_skill_app', 'squirt_man': 'sex_skill_man',
}


SQUIRT_FINAL_ACTIVITIES = {
    'squirt_man': 'Common Mistakes That Kill Momentum',
    'squirt_woman': 'Angle Training',
}


class CompletionSession(IOSPreprodFixtureSession):
    def __init__(self, device, bundle):
        super().__init__(device, bundle, os.environ.get('COACH_PROGRAM_COMPLETION_UID'),
                         os.environ.get('COACH_PROGRAM_COMPLETION_EMAIL'))

    def request(self, route, payload=None, post=False):
        require(self.host == PREPROD_HOST, 'Only preprod is supported')
        parsed = urllib.parse.urlsplit(route)
        require(not parsed.netloc and not parsed.scheme and not parsed.fragment and '..' not in route,
                'Invalid completion API route')
        allowed = parsed.path in (ROOT + 'my_programs/', ROOT + 'catalog/v4/',
                                   '/api/v1/user/', '/api/v1/user/achievments/',
                                   '/api/v1/daily_program/v2/')
        allowed |= bool(re.fullmatch(re.escape(ROOT) + r'catalog/v4/[a-z0-9_]+/', parsed.path))
        allowed |= bool(re.fullmatch(re.escape(ROOT) + r'catalog/[a-z0-9_]+/reset/', parsed.path))
        if post:
            require(payload is None or parsed.path in (ROOT + 'active_program/', ROOT + 'main_journey/'),
                    'Unexpected completion preparation payload')
            allowed = parsed.path in (ROOT + 'active_program/', ROOT + 'main_journey/') or bool(re.fullmatch(
                re.escape(ROOT) + r'[a-z0-9_]+/add_and_activate/', parsed.path))
            require(not parsed.query, 'Preparation POST cannot contain query parameters')
        else:
            require(payload is None, 'Observation GET cannot contain a payload')
            query = urllib.parse.parse_qs(parsed.query)
            require(not query or parsed.path == '/api/v1/daily_program/v2/'
                    and set(query) <= {'program_id', 'day_of_program'}, 'Unexpected observation query')
        if post or parsed.path.endswith('/reset/'):
            require(os.environ.get('COACH_COMPLETION_ALLOW_PREPARATION') == '1',
                    'Changing the dedicated profile requires explicit fixture preparation')
        require(allowed, 'Endpoint is outside completion preparation/evidence scope')
        data = None if payload is None else json.dumps(payload).encode()
        request = urllib.request.Request(self.host + route, headers=self.headers,
                                         data=data, method='POST' if post else 'GET')
        try:
            with self.opener.open(request, timeout=20) as response:
                return response.status, json.load(response)
        except urllib.error.HTTPError as failure:
            failure.close()
            return failure.code, None

    def daily(self, program=None, day=None):
        query = {}
        if program is not None:
            require(bool(re.fullmatch(r'[a-z0-9_]+', program)), 'Invalid program ID')
            query['program_id'] = program
        if day is not None:
            require(type(day) is int and day > 0, 'Invalid day')
            query['day_of_program'] = day
        return self.get('/api/v1/daily_program/v2/' + (
            '?' + urllib.parse.urlencode(query) if query else ''))

    def activate(self, program, as_main=False):
        self.require_fixture_identity()
        if as_main:
            self.post('main_journey/', {'program_id': program})
        membership = self.snapshot()['catalog_membership'].get(program)
        if membership == 'none':
            self.post(program + '/add_and_activate/')
        else:
            self.post('active_program/', {'program_id': program})


def safe_daily(data):
    section = data['program_section']
    fields = ('section_id', 'headline', 'day_in_program', 'total_days', 'module_name',
              'module_current_day', 'module_total_days', 'module_order', 'module_program',
              'last_day_of_module', 'module_completed', 'program_progress_percent', 'last_available_day')
    return dict({k: section[k] for k in fields if k in section}, questions=[
        dict({k: q[k] for k in ('name', 'headline', 'description', 'actionable', 'completed',
                           'optional', 'must_be_completed', 'section_id', 'is_moved_forward',
                           'times_completed', 'total_completed') if k in q},
             link_types=list(q.get('link_type', {})))
        for q in section.get('questions', [])])


def observe(session):
    # Read active state before the content request and do not supply another day.
    state = session.snapshot()
    daily = safe_daily(session.daily())
    return {'state': state, 'daily': daily}


def inventory(session):
    original = session.snapshot()
    current = session.daily()
    programs = session.get(ROOT + 'catalog/v4/')['programs']
    result = {'original': original, 'build': session.build, 'available_programs': current.get('available_programs'),
              'programs': []}
    try:
        for p in programs:
            program = p['program_id']
            section = safe_daily(session.daily(program))
            require(section['section_id'] == program, 'Daily API returned another program')
            total = section['total_days']
            require(type(total) is int and total > 0, 'Daily API has no valid total_days')
            result['programs'].append({'id': program, 'title': p['title'], 'total_days': total,
                                       'successor': TRANSITIONS.get(program),
                                       'initial_daily': section})
    finally:
        if original['active'] and session.snapshot()['active'] != original['active']:
            session.activate(original['active'])
    return result


def verify_inventory(saved, session, program, total):
    require(saved.get('operation') == 'inventory' and saved.get('result') == 'OK'
            and saved.get('bundle') == session.bundle, 'Inventory belongs to another app or run')
    if 'build' in saved:
        require(saved['build'] == session.build, 'Generate an inventory for the installed build')
    original = saved.get('original', {}).get('backend_identity')
    require(bool(original) and original == session.snapshot()['backend_identity'],
            'Inventory belongs to another completion profile')
    matches = [row for row in saved['programs'] if row['id'] == program]
    require(len(matches) == 1 and matches[0]['total_days'] == total,
            'Final day differs from the selected inventory program')


def prepare(session, program, total):
    require(type(total) is int and total > 0, 'Use the total_days obtained from the inventory API')
    catalog = session.snapshot()
    require(program in catalog['catalog_membership'], 'Source program is absent from this profile')
    if catalog['active'] != program or (program in TRANSITIONS and
                                        (catalog['main'] or {}).get('program_id') != program):
        session.activate(program, as_main=program in TRANSITIONS)
    result = observe(session)
    daily = result['daily']
    require(result['state']['active'] == program and daily['section_id'] == program,
            'Preparation did not activate the expected program')
    require(daily['day_in_program'] == total and daily['total_days'] == total,
            'move_to_day has not prepared the actual final day')
    if program in TRANSITIONS:
        state = result['state']
        require(state['main'] and state['main']['program_id'] == program,
                'Transition source must be the prepared Main Journey')
        require(state['main'].get('status') == 'in_progress',
                'Restart the previously completed source programme through UI before this check')
    result['expected_program'], result['expected_day'] = same_day_outcome(program, total, result['state'])
    result['activity'] = final_activity(daily, program)
    return result


def same_day_outcome(program, total, state):
    if program not in SQUIRT_FINAL_ACTIVITIES:
        # The core continuations are evaluated after the next real calendar boundary.
        return program, total
    target = TRANSITIONS[program]
    saved = [row for row in state['secondary'] if row['program_id'] == target]
    require(len(saved) <= 1, 'Continuation target is duplicated in the prepared profile')
    return target, saved[0]['current_program_day'] if saved else 1


def final_activity(daily, program):
    candidates = [q for q in daily['questions'] if q.get('completed') is False
                  and not q.get('is_moved_forward') and q.get('section_id') in (0, 1)]
    if program in SQUIRT_FINAL_ACTIVITIES:
        matches = [q for q in candidates if q.get('headline') == SQUIRT_FINAL_ACTIVITIES[program]]
        require(len(matches) == 1, 'The designated Squirt completion activity is absent or ambiguous')
        return matches[0]
    candidates.sort(key=lambda q: (not any(k in q['link_types'] for k in
                                          ('coach_lesson', 'kegel_workout', 'coach_video')),
                                  q.get('actionable') != 'theory',
                                  'coach_lesson' not in q['link_types'],
                                  'kegel_workout' not in q['link_types'], q.get('optional', False)))
    require(candidates, 'No incomplete final-day lesson or practice is available')
    return candidates[0]


def reset_for_preparation(session, program):
    """Observed native RESTART PROGRAM GET; restore membership before checking isolation."""
    before = session.snapshot()
    require(program in before['catalog_membership'], 'Reset target is absent from the QA catalog')
    session.get(ROOT + 'catalog/' + program + '/reset/')
    session.activate(program)
    after = observe(session)
    previous = {p['program_id']: p for p in ([before['main']] if before['main'] else []) + before['secondary']}
    current = {p['program_id']: p for p in ([after['state']['main']] if after['state']['main'] else []) + after['state']['secondary']}
    require(set(previous) == set(current), 'Preparation reset did not restore program membership')
    for p, row in previous.items():
        if p != program:
            require({k: v for k, v in row.items() if k != 'is_active'} ==
                    {k: v for k, v in current[p].items() if k != 'is_active'},
                    'Preparation reset changed another program')
    row = current[program]
    require(row['status'] == 'in_progress' and row['current_program_day'] == 1
            and row['progress_percent'] == 0 and after['daily']['day_in_program'] == 1,
            'Preparation reset did not produce a fresh day 1')
    return {'reset_before': before, **after, 'other_programs_unchanged': True,
            'route': ROOT + 'catalog/' + program + '/reset/'}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('operation', choices=('inventory', 'prepare', 'observe', 'source', 'activate', 'reset'))
    parser.add_argument('--device', required=True)
    parser.add_argument('--bundle', required=True)
    parser.add_argument('--program')
    parser.add_argument('--total-days', type=int)
    parser.add_argument('--inventory', type=Path)
    parser.add_argument('--activity')
    parser.add_argument('--expected-program')
    parser.add_argument('--expected-day', type=int)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    result = {'operation': args.operation, 'bundle': args.bundle}
    try:
        session = CompletionSession(args.device, args.bundle)
        if args.operation == 'inventory':
            result.update(inventory(session))
        elif args.operation == 'prepare':
            if args.inventory:
                verify_inventory(json.loads(args.inventory.read_text()), session, args.program, args.total_days)
            result.update(prepare(session, args.program, args.total_days))
        elif args.operation == 'activate':
            session.activate(args.program)
            result.update(observe(session))
        elif args.operation == 'reset':
            result.update(reset_for_preparation(session, args.program))
        elif args.operation == 'source':
            # Called only AFTER UI outcome and cold-restart assertions were recorded.
            # An explicit day selects it, so it must never trigger the tested outcome.
            source = safe_daily(session.daily(args.program, args.total_days))
            matches = [q for q in source['questions'] if q['name'] == args.activity]
            require(len(matches) == 1, 'Completed activity is absent or ambiguous in the source day')
            result.update(source=source, activity_completed=matches[0]['completed'],
                          state_after_source_audit=session.snapshot())
        else:
            deadline = time.monotonic() + 20
            attempts = 0
            while True:
                observation = observe(session)
                attempts += 1
                if not args.expected_program or (observation['state']['active'] == args.expected_program
                        and observation['daily']['section_id'] == args.expected_program
                        and observation['daily']['day_in_program'] == args.expected_day):
                    break
                if time.monotonic() >= deadline:
                    break
                time.sleep(1)  # Bounded backend propagation polling, never an activity completion.
            result.update(observation, observation_attempts=attempts)
        result['result'] = 'OK'
    except Exception as error:
        result.update(result='ERROR', error=str(error) if isinstance(error, (AssertionError, RuntimeError))
                      else type(error).__name__)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n')
    if result['result'] != 'OK':
        raise SystemExit('Completion fixture: ' + result['error'])


if __name__ == '__main__':
    main()
