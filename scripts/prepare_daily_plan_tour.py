#!/usr/bin/env python3
"""Create a new native QA profile for tour checks; credentials stay in macOS Keychain."""
import argparse
import datetime
import fcntl
import hashlib
import json
import os
from pathlib import Path
import subprocess
import shutil
import sys
import uuid
import time
import xml.etree.ElementTree as ET
from types import SimpleNamespace
from urllib.parse import urlsplit

from run_test_model_local import keychain, save
from run_daily_plan_tour import ROOT, command
from read_android_email_enforcement import session as android_session
from ios_device_evidence import read_identity
from read_daily_plan_tour import TourSession, config, observe, ROOT as API_ROOT
from read_android_module_content import adb

SERVICE = 'the-coach-daily-plan-tour-accounts'
ANDROID_COHORT = {
    'abtest_daily_plan_navigation_tour': True,
    'abtest_program_onboarding_v1': True,
    'abtest_program_onboarding_v1_android': True,
    'abtest_enter_email_after_subscription': False,
    'abtest_force_connect_email': False,
}


def write_android_file(device, app, relative, expected):
    adb(device, 'shell', 'am', 'force-stop', app)
    temporary = relative + '.tour-tmp'
    p = subprocess.run(['adb', '-s', device, 'exec-in', 'run-as', app, 'sh', '-c', 'cat > ' + temporary],
                       input=expected, capture_output=True, timeout=15)
    if p.returncode: raise RuntimeError('Could not stage the scoped local tour config')
    deadline = time.monotonic() + 5
    while True:
        try: actual = adb(device, 'exec-out', 'run-as', app, 'cat', temporary)
        except RuntimeError: actual = None  # exec-in may return before creating the remote staging file.
        if actual == expected: break
        if time.monotonic() >= deadline: raise RuntimeError('Config staging bytes differ')
        time.sleep(.1)
    adb(device, 'shell', 'run-as', app, 'mv', temporary, relative)
    if adb(device, 'exec-out', 'run-as', app, 'cat', relative) != expected:
        raise RuntimeError('Activated config bytes differ after rename')


def write_android_config(device, app, relative, data):
    write_android_file(device, app, relative, json.dumps(data).encode())


def pin_android_fetch(device, app, relative, backup):
    settings = 'shared_prefs/' + Path(relative).name.replace('_activate.json', '_settings.xml')
    raw = adb(device, 'exec-out', 'run-as', app, 'cat', settings)
    original = backup.with_suffix('.fetch-original.xml')
    if not original.exists(): original.write_bytes(raw); original.chmod(0o600)
    data = ET.fromstring(raw)
    # This debug APK resets the interval to 15 s on launch. A bounded local cache
    # lease also survives that reset while the independent API preflight runs.
    values = {'minimum_fetch_interval_in_seconds': 86400, 'last_fetch_time_in_millis': int((time.time() + 3600) * 1000)}
    for key, value in values.items():
        node = data.find("./long[@name='" + key + "']")
        if node is None: raise RuntimeError('Unknown Remote Config fetch-settings schema')
        node.set('value', str(value))
    write_android_file(device, app, settings, ET.tostring(data, encoding='utf-8', xml_declaration=True))
    backup.with_suffix('.fetch-preset.json').write_text(json.dumps({'relative': settings, 'local_only': True, 'values': values}, indent=2))


def set_android_flag(device, app, backup, tour_enabled=True):
    names = adb(device, 'shell', 'run-as', app, 'ls', 'files').decode().splitlines()
    names = [n for n in names if n.startswith('frc_') and n.endswith('_firebase_activate.json')]
    if len(names) != 1: raise RuntimeError('Expected one activated config')
    relative = 'files/' + names[0]
    raw = adb(device, 'exec-out', 'run-as', app, 'cat', relative)
    data = json.loads(raw); key = 'abtest_daily_plan_navigation_tour' + ('_for_her' if app.endswith('.forher') else '')
    full_backup = backup.with_suffix('.full.json')
    if not full_backup.exists(): full_backup.write_bytes(raw); full_backup.chmod(0o600)
    if not backup.exists():
        backup.write_text(json.dumps({'device': device, 'app': app, 'relative': relative, 'key': key, 'original': data['configs_key'][key]})); backup.chmod(0o600)
    # Match all five local overrides from the reviewed source run. No server config is changed.
    cohort = dict(ANDROID_COHORT)
    cohort['abtest_daily_plan_navigation_tour'] = tour_enabled
    if key != 'abtest_daily_plan_navigation_tour':
        cohort[key] = cohort.pop('abtest_daily_plan_navigation_tour')
    for selected, active in cohort.items():
        value = data['configs_key'][selected]
        parsed = json.loads(value) if isinstance(value, str) else value
        if isinstance(parsed, dict): parsed['isEnabled'] = active
        else: parsed = active
        data['configs_key'][selected] = json.dumps(parsed) if isinstance(value, str) else parsed
    write_android_config(device, app, relative, data)
    pin_android_fetch(device, app, relative, backup)
    backup.with_suffix('.cohort.json').write_text(json.dumps(cohort, indent=2))


def prepare_android_first_visit(device, app, folder, session):
    """Clean only observed local tour counters on a new, still-eligible QA profile."""
    before = observe(session, config(device, app, 'android'))
    if not before['eligible']: raise RuntimeError('Never restore backend tour eligibility')
    if any(p['progress_percent'] != 0 for p in [before['state']['main']] + before['state']['secondary']):
        raise RuntimeError('A clean tour fixture needs a zero-progress profile')
    relative = 'files/datastore/CoachTooltips.preferences_pb'
    adb(device, 'shell', 'am', 'force-stop', app)
    raw = adb(device, 'exec-out', 'run-as', app, 'cat', relative)
    import re
    keys = re.findall(rb'[A-Za-z_][A-Za-z0-9_.]{4,}', raw)
    if not all(k.startswith(b'daily_tour_') or k == b'scenario_daily_tour_completed' for k in keys):
        raise RuntimeError('The tour datastore contains unrelated preferences; preserve them')
    backup = folder / 'tour-preferences-before.pb'
    if not backup.exists(): backup.write_bytes(raw); backup.chmod(0o600)
    temporary = relative + '.tour-' + uuid.uuid4().hex
    adb(device, 'shell', 'run-as', app, 'touch', temporary)
    if adb(device, 'exec-out', 'run-as', app, 'cat', temporary) != b'':
        raise RuntimeError('First-visit staging file is not empty')
    adb(device, 'shell', 'run-as', app, 'mv', temporary, relative)
    if adb(device, 'exec-out', 'run-as', app, 'cat', relative) != b'':
        raise RuntimeError('Local tour precondition was not applied')
    (folder / 'first-visit-precondition.json').write_text(json.dumps({
        'identity_sha256': before['identity'], 'backend_eligible': before['eligible'],
        'local_preferences_before_sha256': hashlib.sha256(raw).hexdigest(),
        'local_only': True, 'backend_writes': False}, indent=2))


def restore_android_config(backup):
    metadata = json.loads(backup.read_text())
    original = json.loads(backup.with_suffix('.full.json').read_bytes())
    device, app, relative = (metadata[k] for k in ('device', 'app', 'relative'))
    current = json.loads(adb(device, 'exec-out', 'run-as', app, 'cat', relative))
    for key in json.loads(backup.with_suffix('.cohort.json').read_text()):
        current['configs_key'][key] = original['configs_key'][key]
    write_android_config(device, app, relative, current)
    preset = backup.with_suffix('.fetch-preset.json')
    if preset.exists():
        settings = json.loads(preset.read_text())['relative']
        fetched = ET.fromstring(adb(device, 'exec-out', 'run-as', app, 'cat', settings))
        saved = ET.fromstring(backup.with_suffix('.fetch-original.xml').read_bytes())
        for key in ('minimum_fetch_interval_in_seconds', 'last_fetch_time_in_millis'):
            fetched.find("./long[@name='" + key + "']").set('value', saved.find("./long[@name='" + key + "']").get('value'))
        write_android_file(device, app, settings, ET.tostring(fetched, encoding='utf-8', xml_declaration=True))
    backup.with_suffix('.restored.json').write_text(json.dumps({'restored_keys': list(ANDROID_COHORT),
        'all_config_values_match_backup': current['configs_key'] == original['configs_key']}, indent=2))


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--platform', choices=('android', 'ios'), required=True); p.add_argument('--device', required=True)
    p.add_argument('--app', required=True); p.add_argument('--appium-url', required=True)
    p.add_argument('--driver-port', type=int, required=True); p.add_argument('--mjpeg-port', type=int, required=True)
    p.add_argument('--wda-url'); p.add_argument('--goal', required=True); p.add_argument('--no-secondary', action='store_true')
    p.add_argument('--resume-record', help='Resume only a UID-bound profile created by this task')
    p.add_argument('--output', type=Path, required=True); p.add_argument('--create-account', action='store_true', required=True)
    a = p.parse_args()
    supported = {'android': ('com.vamapps.thecoach',),
                 'ios': ('com.vamapps.preprod.The-Coach', 'com.vamapps.preprod.The-Coach-for-her')}
    endpoint = urlsplit(a.appium_url)
    if a.app not in supported[a.platform]: p.error('No reviewed new-account preparation contract for this app/platform')
    if (endpoint.hostname not in ('localhost', '127.0.0.1') or not endpoint.port or endpoint.username or endpoint.password
            or len({endpoint.port, a.driver_port, a.mjpeg_port}) != 3):
        p.error('Use distinct local Appium, driver and MJPEG ports without credentials')
    goals = ('Beat premature ejaculation', 'Beat erectile dysfunction', 'Boost overall health',
             'Overcome porn addiction', 'Improve sex skills', 'Cultivate desire', 'Increase pelvic sensitivity')
    if a.goal.casefold() not in {g.casefold() for g in goals}: p.error('Use an existing OnboardingGoal display name')
    a.output = a.output.resolve(); a.output.mkdir(parents=True, exist_ok=True)
    record_key = a.platform + ('-her' if a.app.endswith(('.forher', '-for-her')) else '-him') + '-' + datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%dT%H%M%S') + '-' + uuid.uuid4().hex[:6]
    root_email = keychain('the-coach-test-model-email'); otp = keychain('the-coach-test-model-otp')
    local, domain = root_email.split('@', 1)
    email = local.split('+', 1)[0] + '+tour' + uuid.uuid4().hex[:14] + '@' + domain
    accounts = json.loads(keychain(SERVICE, optional=True) or '{}')
    if a.resume_record:
        record_key = a.resume_record; record = accounts[record_key]
        current = android_session(a.device,a.app)[0] if a.platform == 'android' else read_identity(a.device,a.app)
        if record.get('uid') != current or record.get('app') != a.app or record.get('platform') != a.platform: raise RuntimeError('Resume identity/platform mismatch')
        email,otp = record['email'],record['otp']
    else: accounts[record_key] = {'email': email, 'otp': otp, 'status': 'pending', 'platform': a.platform, 'app': a.app}
    save(accounts, SERVICE)
    locks = []; lockroot = Path.home() / '.codex/qa-state/the-coach/run-locks'; lockroot.mkdir(parents=True, exist_ok=True)
    def acquire(resource):
        handle = (lockroot / (hashlib.sha256(resource.encode()).hexdigest() + '.lock')).open('a')
        fcntl.flock(handle, fcntl.LOCK_EX | fcntl.LOCK_NB); locks.append(handle)
    for resource in ['device:' + a.device, 'account-email:' + hashlib.sha256(email.casefold().encode()).hexdigest(), 'maven:' + str(ROOT),
                     'port:' + str(endpoint.port), 'port:' + str(a.driver_port), 'port:' + str(a.mjpeg_port)]: acquire(resource)
    if a.platform == 'android':
        set_android_flag(a.device, a.app, a.output.parent / 'android-original-tour-config.json', tour_enabled=False)
    args = SimpleNamespace(case='COA-9916', check='case', platform=a.platform, device=a.device, app=a.app,
                           fixture=a.output / 'pending.properties', appium_url=a.appium_url, driver_port=a.driver_port,
                           mjpeg_port=a.mjpeg_port, wda_url=a.wda_url, os_version='18.0.1', entry='button', action='button', final='close')
    env = os.environ.copy(); cmd = command(args, env)
    cmd = [x for x in cmd if not x.startswith('-Dtest=')]
    cmd += ['-Dtest=tests.DailyPlanTourPreparation#createNewProfileKeepingTheNavigationTour', '-Donboarding.goal=' + a.goal,
            '-Dcoach.tour.sourceRevision=' + subprocess.check_output(['git','rev-parse','HEAD'],cwd=ROOT,text=True).strip()]
    if a.no_secondary: cmd.append('-Dcoach.tour.prepareNoSecondary=true')
    if a.resume_record: cmd.append('-Dcoach.tour.resumePreparation=true')
    env.update(COACH_TOUR_CREATE_ACCOUNT='1', COACH_TOUR_NEW_EMAIL=email, COACH_TOUR_NEW_OTP=otp,
               COACH_VALID_EMAIL_WITHOUT_PROGRESS=email, COACH_EXISTING_PROGRESS_OTP=otp, COACH_TOUR_OUTPUT=str(a.output))
    already_confirmed = False
    if a.resume_record:
        os.environ['COACH_TOUR_UID'] = accounts[record_key]['uid']
        connected = TourSession(a.device, a.app, a.platform).require_fixture_identity().get('connected_email') or {}
        already_confirmed = (connected.get('email', '').casefold() == email.casefold()
                             and connected.get('verified') is True and connected.get('user_confirmed') is True)
    started = time.time()
    with (a.output / 'preparation.log').open('w') as log:
        if already_confirmed:
            log.write('Resumed UID-bound profile: API confirms the exact QA email; enrollment is not repeated.\n')
            code = 0
        else:
            proc = subprocess.Popen(cmd, cwd=ROOT, env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
            for line in proc.stdout:
                for secret in (email, otp): line = line.replace(secret, '<redacted>')
                log.write(line); log.flush()
            code = proc.wait()
    for name in ('surefire-reports', 'allure-results', 'screenshots', 'page-source'):
        for source in (ROOT / 'target' / name).glob('*'):
            if source.is_file() and source.stat().st_mtime >= started:
                destination = a.output / name / source.name
                destination.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(source, destination)
    uid = android_session(a.device, a.app)[0] if a.platform == 'android' else read_identity(a.device, a.app)
    acquire('account:' + uid)
    accounts[record_key].update(uid=uid, preparation_exit=code); save(accounts, SERVICE)
    if code: print('PREPARATION_FAILED', record_key, a.output); return code
    os.environ['COACH_TOUR_UID'] = uid
    session = TourSession(a.device, a.app, a.platform)
    user = session.require_fixture_identity()
    connected = user.get('connected_email') or {}
    if (connected.get('email','').casefold() != email.casefold()
            or connected.get('verified') is not True or connected.get('user_confirmed') is not True):
        raise RuntimeError('New profile email binding is not confirmed')
    finalize_selection = user.get('should_show_program_onboarding') is True
    if finalize_selection:
        state = session.snapshot()
        if (not state['main'] or not user.get('should_show_daily_plan_navigation')
                or any(p['progress_percent'] != 0 for p in [state['main']] + state['secondary'])):
            raise RuntimeError('Program setup requires the new eligible zero-progress QA profile')
        # A legacy Daily Plan can expose a fallback Main without saving the v3 draft.
        # Commit the observed Main before completing selection; never change a pre-existing QA profile.
        session.read_only = False
        try: session.post('main_journey/', {'program_id': state['main']['program_id']})
        finally: session.read_only = True
    if not a.no_secondary:
        programs = session.get(API_ROOT + 'my_programs/')
        if not programs['secondary_programs']:
            if not user.get('should_show_daily_plan_navigation') or programs['main_journey']['progress_percent'] != 0:
                raise RuntimeError('Secondary setup requires the new eligible zero-progress QA profile')
            matches = [p for p in session.get(API_ROOT + 'catalog/v4/')['programs'] if p.get('title') == 'Sex Is a Skill']
            if len(matches) != 1: raise RuntimeError('Expected one platform-specific secondary program in the catalog')
            session.read_only = False
            try: session.post('secondary_programs/', {'program_ids': [matches[0]['program_id']]})
            finally: session.read_only = True
            after = session.get(API_ROOT + 'my_programs/')
            if (after['main_journey'] != programs['main_journey'] or after['active_program_id'] != programs['active_program_id']
                    or [p['program_id'] for p in after['secondary_programs']] != [matches[0]['program_id']]):
                raise RuntimeError('Secondary setup changed the source plan')
            (a.output / 'secondary-setup.json').write_text(json.dumps({'new_qa_profile_only': True,
                'program_id': matches[0]['program_id'], 'route': 'secondary_programs/', 'content_opened': False}))
    if finalize_selection:
        session.read_only = False
        try:
            status, _ = session.request(API_ROOT + 'onboarding/complete/', post=True)
            if status != 200: raise RuntimeError('QA program selection was not completed')
        finally: session.read_only = True
        if session.require_fixture_identity().get('should_show_program_onboarding') is not False:
            raise RuntimeError('QA program selection remains incomplete')
        (a.output / 'program-selection-setup.json').write_text(json.dumps({
            'main_program_id': state['main']['program_id'], 'completed': True, 'content_opened': False}))
    if a.platform == 'android':
        set_android_flag(a.device, a.app, a.output.parent / 'android-original-tour-config.json')
        prepare_android_first_visit(a.device, a.app, a.output, session)
    data = observe(session, config(a.device,a.app,a.platform))
    if not data['eligible'] or not data['config']['enabled']: raise RuntimeError('Prepared profile is not eligible/ON')
    (a.output / 'baseline.json').write_text(json.dumps(data,indent=2))
    accounts[record_key]['status'] = 'confirmed'; save(accounts, SERVICE)
    (a.output / 'account.json').write_text(json.dumps({'keychain_service':SERVICE,'record':record_key,'identity_sha256':data['identity']}))
    print('CREATED_ELIGIBLE_ACCOUNT', record_key, a.output)
    return 0


if __name__ == '__main__':
    sys.exit(main())
