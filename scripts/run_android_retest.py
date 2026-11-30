#!/usr/bin/env python3
"""Repeat an explicit Android failure manifest with Keychain-backed production fixtures."""
import argparse
from contextlib import contextmanager, ExitStack
import fcntl
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import time
import urllib.request
import xml.etree.ElementTree as ET

from run_test_model_local import keychain, save

ROOT = Path(__file__).resolve().parents[1]
SERVICE = 'the-coach-android-357-retest-fixtures'
VERSIONS = {'man': '1.45.7', 'her': '2.20.7'}
APKS = {'man': Path.home() / 'Downloads/app-1.45.7-manProd-release.apk',
        'her': Path.home() / 'Downloads/app-2.20.7-herProd-release.apk'}
ROOT_CLASSES = {'AndroidBookmarksTests', 'AndroidProgramSelectorTests', 'ModulesTests', 'LocalizationTests'}
FRESH_ENTRY_TESTS = {'tests.CoachAuthorizationTests#testStartNowOpensQuestionnaireWithoutLogin',
                     'tests.MaleBuildStartScreenTests#test01MaleBuildStartScreenButtonsAndLinks'}
PREPARATION_TEST = 'tests.AndroidReleaseFixturePreparationTests#prepareAndVerifyReturningIdentity'
EMAIL_OTP_TESTS = {'tests.AndroidEmailReleaseRegression#' + name for name in (
    'testCoa9761ConfirmedEmailDoesNotReappearOnLaunchOrLogin',
    'testCoa9762ResendKeepsOtpAndDeliversAnotherEmail', 'testCoa9767ChangeEmailClearsInput',
    'testCoa9768SupportDoesNotOverlapOtp', 'testCoa9806BackFromExistingAccountAllowsAnotherEmail',
    'testCoa9807ExistingAccountCopyInSpanish')}


@contextmanager
def execution_lease(serial, workdir, lock_root=None, blocking=True):
    """Neither Appium nor Maven's output directory may be shared by concurrent runs."""
    lock_root = lock_root or ROOT / 'target/android-retest-locks'
    lock_root.mkdir(parents=True, exist_ok=True)
    resources = ['device:' + serial, 'workdir:' + str(workdir.resolve())]
    paths = sorted(lock_root / (hashlib.sha256(value.encode()).hexdigest() + '.lock') for value in resources)
    with ExitStack() as stack:
        for path in paths:
            handle = stack.enter_context(path.open('a'))
            fcntl.flock(handle.fileno(), fcntl.LOCK_EX | (0 if blocking else fcntl.LOCK_NB))
        yield


def properties(command):
    return dict(part[2:].split('=', 1) for part in command if part.startswith('-D') and '=' in part)


def mode(row, baseline_root):
    command = baseline_root / Path(row['junit']).parent.parent / 'command.json' if row.get('junit') else None
    props = properties(json.loads(command.read_text())) if command and command.is_file() else {}
    name = row['test'].split('#')[0].split('.')[-1]
    if name in ROOT_CLASSES: return 'root'
    if name == 'AndroidEmailReleaseRegression' or row['test'] in FRESH_ENTRY_TESTS or props.get('android.fullReset') == 'true': return 'fresh'
    return 'warm'


def select(rows, variant, lane, baseline_root):
    selected = [row for row in rows if row['variant'] == variant
                and (lane == 'all' or mode(row, baseline_root) == lane)]
    assert len({row['test'] for row in selected}) == len(selected), 'Duplicate test selectors in failure manifest'
    # Play restores an active test subscription across APK reinstalls. Keep unpurchased fixtures first.
    selected.sort(key=lambda row: any(name in row['test'] for name in (
        'OnboardingPaywallTests#test01NewUserPurchasesTopSubscription',
        'OnboardingPaywallTests#test02NewUserPurchasesBottomSubscription',
        'AndroidPurchaseTests#testTrialActivatesSelectedSubscription')))
    return selected


def role_for(row, gender, override=None):
    if override: return override
    name = row['test']
    if 'ModulesTests#' in name: return 'male-SWITCHB'
    if 'SmokeTests#testKegelPlayerFlow' in name or 'AndroidSmokeTests#test04DailyPracticeOpensCustomKegelStartScreen' in name:
        return gender + '-KEGEL'
    if 'AndroidBookmarksTests#' in name and any(case in name for case in ['emptyListNeverShowsTooltip','tooltipWaitsForFirstNonEmptyEntry']):
        return gender + '-BASELINE'
    if 'LocalizationTests#' in name: return gender + '-LOCALE'
    if name == 'tests.MasterclassTests#testUnpaidCourseOpensAndReturns': return gender + '-MASTERCLASSFREE'
    if 'MobileSharingTests#' in name: return 'male-CONTENT'
    if 'AndroidProgramSelectorTests#' in name: return gender + '-SWITCHA'
    if 'testCoa7980' in name: return gender + '-PERSISTENCE'
    if gender == 'male' and name == 'tests.DailyPlanTests#test03DailyPlanLessonOpensAndReturns':
        return 'male-TOOLTIP'
    return gender + '-CONTENT'


def row_for_test(rows, variant, test):
    matches = [row for row in rows if row['variant'] == variant and row['test'] == test]
    if len(matches) > 1:
        raise ValueError('Duplicate selected test in failure manifest')
    return matches[0] if matches else {'variant': variant, 'test': test}


def redact(text, registry):
    secrets = [str(v) for row in registry.values() if isinstance(row, dict)
               for key, v in row.items() if key in ('email', 'otp', 'uid', 'password', 'mail_token') and v]
    for value in sorted(set(secrets), key=len, reverse=True): text = text.replace(value, '<redacted>')
    text = re.sub(r'[\w.+%+-]+@[\w.-]+', '<redacted-email>', text)
    text = re.sub(r'(?i)((?:otp|security.?code|verification.?code)["\x27]?\s*[:=]\s*["\x27]?)[0-9]{4}(?![0-9])',
                  r'\1[redacted-otp]', text)
    return re.sub(r'\beyJ[\w-]+\.[\w-]+\.[\w-]+', '[redacted-jwt]', text)


def selected_test_executed(cases, test):
    return len(cases) == 1 and cases[0]['test'] == test and cases[0]['status'] != 'skipped'


def appium_sessions(url):
    with urllib.request.urlopen(url.rstrip('/') + '/sessions', timeout=10) as response:
        sessions = json.load(response)['value']
    if not isinstance(sessions, list): raise RuntimeError('Appium did not provide its session inventory')
    return sessions


def target_sessions(sessions, serial, package=None):
    result = []
    for session in sessions:
        caps = session.get('capabilities', {})
        if (caps.get('appium:udid', caps.get('udid')) == serial
                and (package is None or caps.get('appium:appPackage', caps.get('appPackage')) == package)
                and isinstance(session.get('id'), str) and session['id']):
            result.append(session['id'])
    return result


def cleanup_interrupted_run(child, args, package, initial_ids):
    """Called while the device lease is held; never delete a pre-existing session."""
    cleanup = {'closedSessions': [], 'errors': []}
    try:
        try: os.killpg(child.pid, signal.SIGTERM)
        except ProcessLookupError: pass
        try: child.wait(timeout=10)
        except subprocess.TimeoutExpired:
            os.killpg(child.pid, signal.SIGKILL)
            child.wait(timeout=5)
    except Exception as error:
        cleanup['errors'].append('Maven stop: ' + type(error).__name__)
    try:
        for session in target_sessions(appium_sessions(args.appium_url), args.serial, package):
            if session in initial_ids: continue
            request = urllib.request.Request(args.appium_url.rstrip('/') + '/session/' + session, method='DELETE')
            with urllib.request.urlopen(request, timeout=20) as response: response.read()
            cleanup['closedSessions'].append(session)
    except Exception as error:
        cleanup['errors'].append('Appium cleanup: ' + type(error).__name__)
    return cleanup


def source_snapshot(workdir, root=ROOT):
    """Called inside the execution lease, before Maven; never mutate another checkout."""
    workdir, root = workdir.resolve(), root.resolve()
    if workdir != root and not workdir.is_relative_to(root / 'target/android-357-retest/workers'):
        raise ValueError('Source synchronization requires this task\'s owned worker directory')
    names = subprocess.check_output(['git', 'diff', 'HEAD', '--name-only'], cwd=root, text=True).splitlines()
    names += subprocess.check_output(['git', 'ls-files', '--others', '--exclude-standard'], cwd=root, text=True).splitlines()
    head = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=root, text=True).strip()
    # Read the complete set before copying dependencies; no Maven process is running in this directory.
    inputs = [(name, (root / name).read_bytes()) for name in sorted(set(names))
              if (root / name).is_file() and (name.startswith(('src/', 'scripts/')) or name == 'pom.xml')]
    digest = hashlib.sha256(head.encode())
    for name, content in inputs:
        digest.update(name.encode()); digest.update(hashlib.sha256(content).digest())
        if workdir != root:
            target = workdir / name
            if not target.exists() or target.read_bytes() != content:
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(content)  # Fresh mtime makes Maven recompile changed dependencies.
    return {'gitHead': head, 'sha256': digest.hexdigest(), 'changedInputs': len(inputs)}


def adb(serial, *args):
    return subprocess.check_output([os.environ.get('ADB', 'adb'), '-s', serial, *args],
                                   text=True, stderr=subprocess.STDOUT, timeout=90)


def ensure_release_installed(args):
    package = 'com.vamapps.thecoach' + ('.forher' if args.variant == 'her' else '')
    def version():
        state = adb(args.serial, 'shell', 'dumpsys', 'package', package)
        name = re.search(r'\bversionName=(\S+)', state)
        code = re.search(r'\bversionCode=(\d+)', state)
        return (name[1] if name else None, code[1] if code else None)
    expected = (VERSIONS[args.variant], '357')
    if version() != expected:
        apk = APKS[args.variant]
        assert apk.is_file(), 'The requested release APK is missing'
        assert 'Success' in adb(args.serial, 'install', '-r', str(apk)), 'Release installation failed'
        assert version() == expected, 'Installed app version differs from the requested release'
    return {'package': package, 'version': expected[0], 'versionCode': 357}


def environment(variant, record, registry):
    gender = 'male' if variant == 'man' else 'female'
    env = dict(os.environ, ANDROID_APP_VARIANT=gender, COACH_ACCOUNT_VARIANT=gender,
               TEST_ISOLATION_MODE='logout', ANDROID_RECOVERY_MODE='relaunch',
               COACH_FIXTURE_RESET_MODE='prebuilt', COACH_EXISTING_PROGRESS_EMAIL=record['email'],
               COACH_EXISTING_PROGRESS_OTP=record['otp'], COACH_EXPECTED_ACCOUNT_UID=record['uid'],
               POST_AUTH_QUESTIONNAIRE_GOAL=record.get('onboardingGoal', 'Boost overall health' if variant == 'man' else 'Cultivate desire'))
    for role, data in registry.items():
        if role.startswith(gender + '-'):
            for field in ('email', 'otp'):
                env['COACH_BOOKMARKS_' + role.split('-', 1)[1] + '_' + field.upper()] = data[field]
    for case in ['COA-7949', 'COA-8235', 'COA-7917', 'COA-7980', 'COA-9044', 'COA-8231', 'COA-8232']:
        for field in ('email', 'otp', 'uid'): env['COACH_' + case.replace('-', '') + '_' + field.upper()] = record[field]
    address = keychain('the-coach-test-model-email')
    local, domain = address.split('@', 1)
    env['COACH_VALID_EMAIL_WITHOUT_PROGRESS'] = local.split('+', 1)[0] + '+android357_validation_' + variant + '@' + domain
    if record.get('uiBaseline', {}).get('day'): env['COACH_DAILY_PLAN_DAY'] = record['uiBaseline']['day']
    env['COACH_RELEASE_APK_SHA256'] = hashlib.sha256(APKS[variant].read_bytes()).hexdigest()
    return env


def command_for(row, args, record, prepare=False):
    pkg = 'com.vamapps.thecoach' + ('.forher' if args.variant == 'her' else '')
    source = args.baseline_root / Path(row['junit']).parent.parent / 'command.json' if row.get('junit') else None
    props = properties(json.loads(source.read_text())) if source and source.exists() else {}
    # Per-case configuration can describe the reviewed document/driver contract; device identity is bound below.
    props.update({name: str(value) for name, value in row.get('properties', {}).items()})
    props.update(platform='android', **{'android.udid': args.serial, 'android.deviceName': args.serial,
        'android.platformVersion': args.android_version, 'android.appPackage': pkg,
        'android.appActivity': 'com.vamapps.thecoach.MainActivity', 'appium.url': args.appium_url,
        'android.disableSuppressAccessibilityService': 'true', 'coach.android.physicalUiSettings': 'true',
        'android.app.variant': 'female' if args.variant == 'her' else 'male',
        'coach.android.questionnaireReader': str(args.questionnaire_reader)})
    props['coach.emailRelease.questionnaireReader'] = str(args.questionnaire_reader)
    props['onboarding.goal'] = 'Cultivate desire' if args.variant == 'her' else 'Boost overall health'
    props['coach.programOnboarding.expectedMain'] = 'Path to Desire' if args.variant == 'her' else 'Overall Health'
    for key in ['coach.explore.preparedProfile', 'coach.profile.preparedProfile', 'coach.sharing.preparedProfile']:
        props.pop(key, None)
    if record.get('uiVerified') and 'ExploreTests#' in row['test']:
        props['coach.explore.preparedProfile'] = 'true'
    if 'ExploreTests#' in row['test']:
        props.setdefault('coach.explore.quickTip.redirect', 'absent' if args.variant == 'her' else 'coach_lesson')
    if 'MobileSharingTests#' in row['test']:
        negative = 'testCoa9490UnconfiguredVideoDoesNotOfferSharing' in row['test']
        props.setdefault('coach.sharing.day', '2' if negative else '1')
        if negative:
            props.setdefault('coach.sharing.unconfiguredLesson', 'Touch That Drives Her Wild')
            props.setdefault('coach.video.inlineTitle', 'Touch Types That Drive Her Wild')
    if record.get('uiVerified') and 'CoachProfileTests#test02' in row['test']:
        props['coach.profile.preparedProfile'] = 'true'
    if 'AndroidEmailReleaseRegression#' in row['test']:
        props['coach.emailRelease.dedicatedDevice'] = args.serial
        props['coach.emailRelease.version'] = VERSIONS[args.variant]
        previous = '2.19.4' if args.variant == 'her' else '1.44.4'
        props['coach.emailRelease.previousVersion'] = previous
        props['coach.emailRelease.previousApk'] = str(APKS[args.variant].with_name(
            'app-' + previous + ('-herProd-release.apk' if args.variant == 'her' else '-manProd-release.apk')))
        props.pop('android.app', None)
        if row['test'] in EMAIL_OTP_TESTS:
            # A fresh 357 anonymous profile reaches E3 through its own cold launches.
            # This prepares OTP data; upgrade cases still create a genuine old-release account.
            props.setdefault('coach.emailRelease.allowE3Preparation', 'true')
            props.setdefault('coach.emailRelease.preparationDismissal', 'cross')
    if row['test'] == 'tests.OnboardingPaywallTests#test04AutoRenewalDisclosureIsExact':
        fixture = ROOT / 'src/test/resources/paywall' / ('android-' + ('female' if args.variant == 'her' else 'male')
                    + '-prod-' + VERSIONS[args.variant] + '.properties')
        if fixture.is_file():
            values = dict(line.strip().split('=', 1) for line in fixture.read_text().splitlines()
                          if line.strip() and not line.lstrip().startswith('#') and '=' in line)
            props.setdefault('coach.paywall.expectedDisclosure', values['expected.disclosure'])
    if row['test'] in FRESH_ENTRY_TESTS:
        props.update({'android.fullReset': 'true', 'android.noReset': 'false'})
    if 'AndroidProgramSelectorTests#' in row['test']:
        props.update({'coach.selector.contract': 'activation-v3', 'coach.programSelection.allowProduction': 'true'})
    if 'AndroidBookmarksTests#tooltipWaitsForFirstNonEmptyEntry' in row['test']:
        props.setdefault('coach.bookmarks.fixtureContentDay', '1')
        if args.variant == 'her': props['coach.bookmarks.lessonTitle'] = 'Awareness and Being in the Moment'
    if args.variant == 'her' and 'AndroidBookmarksTests#bookmarksOpenFromTodayAndExplore' in row['test']:
        props['coach.bookmarks.lessonTitle'] = 'Erogenous Zones'
    if ('MobileNextCasesTests#' in row['test']
            or row['test'] == 'tests.MobileSharingTests#testCoa9470SharePayloadFollowsLesson'):
        props['coach.mobileCases.fixture'] = str(ROOT / 'src/test/resources/mobile-next-cases' /
            ('android-' + ('female' if args.variant == 'her' else 'male') + '-prod-' + VERSIONS[args.variant] + '.properties'))
    if 'MasterclassTests#' in row['test']:
        female = args.variant == 'her'
        props.update({'masterclass.lesson': 'The Art of Sensual Massage' if female else 'The Art of Erotic Massage',
                      'masterclass.nextDay': '2', 'masterclass.lockedMessage': 'Complete Day 1 to unlock',
                      'masterclass.currentDay': 'Day 1 of ' + ('34' if female else '38')})
        if row['test'].endswith('#testUnpaidCourseOpensAndReturns'):
            props.setdefault('masterclass.offerTitle', 'Sensual Massage for Him' if female else 'Sensual Massage')
            props.setdefault('masterclass.price', '$19.99 · one-time · yours to keep')
            props.setdefault('masterclass.purchaseCta', 'UNLOCK ACCESS')
        else:
            props.setdefault('masterclass.webUrl', 'https://masterclass-env-women-alexs-projects-fe7e1b52.vercel.app/'
                             if female else 'https://masterclass-iota-khaki.vercel.app/')
    if args.variant == 'her' and row['test'] == 'tests.DailyPlanTests#test04DailyPlanExerciseOpensAndReturns':
        props['coach.dailyPlan.practiceTitle'] = 'Defining Your Brakes'
    if 'LocalizationTests#' in row['test']:
        params = re.search(r'\[([^]]+)\]', row['test'])
        if params:
            _, language, scenario = params[1].split('/')
            props.update({'localization.locales': language, 'localization.scenarios': scenario})
        baseline = ROOT / 'src/test/resources/localization' / ('android-' + ('female' if args.variant == 'her' else 'male') + '-prod-' + VERSIONS[args.variant] + '.properties')
        if baseline.exists(): props['localization.fixture'] = str(baseline)
    if prepare:
        props.pop('android.app', None)
        props.update({'android.fullReset': 'false', 'android.noReset': 'true', 'coach.android.preparePostAuthQuestionnaire': 'true'})
        goal = record.get('onboardingGoal', props['onboarding.goal'])
        props.update({'onboarding.goal': goal, 'postAuth.questionnaire.goal': goal})
        program = record.get('uiBaseline', {}).get('program')
        if program:
            props.setdefault('coach.fixture.activeProgram', program)
    elif 'android.fullReset' not in props:
        props.update({'android.fullReset': 'false', 'android.noReset': 'true'})
    for value in args.property:
        name, value = value.split('=', 1); props[name] = value
    if props.get('android.fullReset', '').lower() == 'true':
        # Appium needs the APK to reinstall after a full reset. Bind this runner
        # to the requested 357 artifact even when reset was selected on the CLI.
        props['android.app'] = str(APKS[args.variant])
    # Surefire 2.12/JUnit 4 cannot method-filter Parameterized descriptions.
    # The existing locale/scenario properties select exactly one matrix row.
    test = row['test'].split('#', 1)[0] if 'LocalizationTests#' in row['test'] else row['test'].split('[', 1)[0]
    return ['mvn', '-o', '-B', '-ntp', 'test', '-Dtest=' + test] + ['-D' + k + '=' + v for k, v in props.items() if k != 'test']


def execute(row, args, record, registry, prepare=False):
    digest = hashlib.sha256(row['test'].encode()).hexdigest()[:10]
    label = row['test'].split('#')[-1].split('[', 1)[0]
    dest = args.output / args.variant / (label + '-' + digest)
    if (dest / 'result.json').exists() and args.resume: return json.loads((dest / 'result.json').read_text())
    dest.mkdir(parents=True, exist_ok=False)
    pkg = 'com.vamapps.thecoach' + ('.forher' if args.variant == 'her' else '')
    initial = appium_sessions(args.appium_url)
    if target_sessions(initial, args.serial):
        raise RuntimeError('Another Appium session already controls the selected device; close its owner before retrying')
    initial_ids = {session['id'] for session in initial}
    release = ensure_release_installed(args)
    (dest / 'release.json').write_text(json.dumps(release, indent=2))
    snapshot = source_snapshot(args.workdir)
    (dest / 'source-snapshot.json').write_text(json.dumps(snapshot, indent=2))
    if prepare:
        assert 'Success' in adb(args.serial, 'shell', 'pm', 'clear', pkg)
    env = environment(args.variant, record, registry)
    command = command_for(row, args, record, prepare)
    (dest / 'command.json').write_text(json.dumps(command, indent=2))
    started = time.time()
    with (dest / 'run.log').open('w') as log:
        child = subprocess.Popen(command, cwd=args.workdir, env=env, stdout=subprocess.PIPE,
                                 stderr=subprocess.STDOUT, text=True, start_new_session=True)
        previous_sigterm = signal.getsignal(signal.SIGTERM)
        def interrupt(signum, frame): raise KeyboardInterrupt('Retest runner interrupted')
        signal.signal(signal.SIGTERM, interrupt)
        try:
            for line in child.stdout: log.write(redact(line, registry)); log.flush()
            code = child.wait()
        except BaseException as failure:
            signal.signal(signal.SIGTERM, previous_sigterm)
            cleanup = cleanup_interrupted_run(child, args, pkg, initial_ids)
            (dest / 'interrupted.json').write_text(json.dumps({'reason': type(failure).__name__, 'cleanup': cleanup}, indent=2))
            raise
        finally:
            signal.signal(signal.SIGTERM, previous_sigterm)
    for name in ['surefire-reports', 'allure-results', 'screenshots', 'page-source', 'appium-logs']:
        for source in (args.workdir / 'target' / name).glob('*'):
            if source.is_file() and source.stat().st_mtime >= started:
                (dest / name).mkdir(exist_ok=True); shutil.copy2(source, dest / name / source.name)
    cases = []
    for xml in (dest / 'surefire-reports').glob('TEST-*.xml'):
        for case in ET.parse(xml).iter('testcase'):
            fail = next((item for item in case if item.tag in ('failure', 'error', 'skipped')), None)
            cases.append({'test': case.get('classname') + '#' + case.get('name'),
                          'status': 'passed' if fail is None else fail.tag,
                          'message': '' if fail is None else redact(fail.get('message', '').split('Build info:')[0], registry)})
    result = {'originalTest': row['test'], 'variant': args.variant, 'device': args.serial, 'role': args.active_role,
              'exit': code, 'seconds': round(time.time() - started, 2), 'cases': cases, 'sourceSnapshot': snapshot}
    result['selectedTestExecuted'] = selected_test_executed(cases, row['test'])
    if code == 0 and not result['selectedTestExecuted']:
        result['exit'] = code = 2
        result['selectionError'] = 'JUnit did not execute exactly the selected original test'
    if prepare and code == 0:
        baseline = args.workdir / 'target/android-release-fixture.txt'
        assert baseline.exists(), 'Successful preparation did not provide a UI baseline'
        record['uiBaseline'] = dict(line.split('=', 1) for line in baseline.read_text().splitlines() if '=' in line)
        record['onboardingGoal'] = properties(command).get('postAuth.questionnaire.goal', env['POST_AUTH_QUESTIONNAIRE_GOAL'])
        record.update(uiVerified=True, uiVerifiedAt=int(time.time()), uiVerifiedDevice=args.serial)
        current = json.loads(keychain(SERVICE)); assert current[args.active_role]['email'] == record['email']
        current[args.active_role] = record; save(current, service=SERVICE)
        shutil.copy2(baseline, dest / 'baseline.txt')
    (dest / 'result.json').write_text(json.dumps(result, ensure_ascii=False, indent=2))
    print(args.variant, row['test'], 'exit', code, 'cases', [c['status'] for c in cases], result['seconds'], 's', flush=True)
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--variant', choices=VERSIONS, required=True)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--appium-url', required=True)
    parser.add_argument('--manifest', type=Path, default=ROOT / 'target/android-357-analysis/analysis.json')
    parser.add_argument('--baseline-root', type=Path, default=ROOT)
    parser.add_argument('--workdir', type=Path, default=ROOT)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--questionnaire-reader', type=Path, default=ROOT / 'target/android-357/read-questionnaire-text')
    parser.add_argument('--lane', choices=('all', 'root', 'fresh', 'warm'), default='all')
    parser.add_argument('--role')
    parser.add_argument('--test')
    parser.add_argument('--prepare', action='store_true')
    parser.add_argument('--prepare-first', action='store_true',
                        help='Prepare the explicit role and run returning-profile tests under the same device lease')
    parser.add_argument('--plan', action='store_true')
    parser.add_argument('--resume', action='store_true')
    parser.add_argument('--property', action='append', default=[])
    args = parser.parse_args()
    args.output = args.output.resolve(); args.workdir = args.workdir.resolve(); args.baseline_root = args.baseline_root.resolve()
    if not re.fullmatch(r'[A-Za-z0-9_.:-]+', args.serial): parser.error('Select an explicit Android serial')
    if args.prepare_first and (args.prepare or not args.role):
        parser.error('--prepare-first requires one explicit --role and cannot be combined with --prepare')
    if args.prepare_first and args.resume:
        parser.error('--prepare-first requires a new output directory; a previous UI setup cannot be resumed safely')
    args.android_version = adb(args.serial, 'shell', 'getprop', 'ro.build.version.release').strip()
    registry = json.loads(keychain(SERVICE))
    gender = 'female' if args.variant == 'her' else 'male'
    preparation = {'variant': args.variant, 'test': PREPARATION_TEST}
    if args.prepare:
        if not args.role: parser.error('--prepare requires one explicit --role')
        rows = [preparation]
    elif args.test: rows = [row_for_test(json.loads(args.manifest.read_text()), args.variant, args.test)]
    else: rows = select(json.loads(args.manifest.read_text()), args.variant, args.lane, args.baseline_root)
    if args.prepare_first:
        def resets_prepared_profile(row):
            props = properties(command_for(row,args,registry[args.role]))
            return (mode(row,args.baseline_root) == 'fresh' or props.get('android.fullReset','').lower() == 'true'
                    or props.get('android.noReset','true').lower() != 'true')
        if any(resets_prepared_profile(row) for row in rows):
            parser.error('A prepared profile cannot precede a scenario that replaces its installation')
        rows = [preparation] + rows
    if args.plan:
        print(json.dumps([{'test': r['test'], 'variant': r['variant'], 'role': role_for(r, gender, args.role)} for r in rows], indent=2)); return 0
    results = []
    with execution_lease(args.serial, args.workdir):
        registry = json.loads(keychain(SERVICE))
        for row in rows:
            args.active_role = role_for(row, gender, args.role)
            record = registry[args.active_role]
            if record.get('variant') != gender or record.get('realm') != 'production': raise RuntimeError('Fixture app variant/realm mismatch')
            preparing = row is preparation
            result = execute(row, args, record, registry, preparing); results.append(result)
            registry = json.loads(keychain(SERVICE))
            if preparing and result['exit']:
                break  # A failed setup fails the run; no functional PASS can follow invalid prerequisites.
    args.output.mkdir(parents=True, exist_ok=True)
    (args.output / ('summary-' + args.variant + '-' + args.lane + '.json')).write_text(json.dumps(results, ensure_ascii=False, indent=2))
    return 1 if any(r['exit'] for r in results) else 0


if __name__ == '__main__': raise SystemExit(main())
