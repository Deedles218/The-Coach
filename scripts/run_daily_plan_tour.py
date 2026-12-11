#!/usr/bin/env python3
"""Run one tour case/variant on an explicitly prepared profile, with exclusive resource leases."""
import argparse
import datetime
import fcntl
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
from urllib.parse import urlsplit
from qa_userdata_snapshot import preserve
from read_android_module_content import adb
from read_ios_email_enforcement import simulator

ROOT = Path(__file__).resolve().parents[1]
METHODS = {
    'COA-9916': 'firstShowPreservesDailyPlan',
    'COA-9917': 'ineligibleProfileDoesNotStartTour',
    'COA-9918': 'offGroupRetainsOrdinaryNavigation',
    'COA-9919': 'firstHintOpensProgramsFromEachHitArea',
    'COA-9920': 'programsBackgroundDoesNotDismissSheet',
    'COA-9921': 'programSelectionIsBlockedDuringTour',
    'COA-9922': 'repeatedOutsideTapsCannotBypassTour',
    'COA-9923': 'ordinarySwitchingWorksAfterTour',
    'COA-9924': 'moduleHintAdvancesDirectlyToDays',
    'COA-9925': 'dayArrowsAreBlockedAndFinishPreservesProgress',
    'COA-9926': 'finalCopyAndCloseDoNotStartLesson',
    'COA-9927': 'finalCtaOpensFirstLessonWithoutCompletingIt',
    'COA-9928': 'notificationsKeepTheirReviewedBaselineOrder',
    'COA-9929': 'reviewedLocaleCopyAndActionsRemainReachable',
    'COA-9930': 'analyticsMatchesAllowedAndBlockedActions',
    'COA-9931': 'typeformOpeningKeepsBackendEligibility',
}


def command(args, env):
    first_visit = getattr(args, 'ios_first_visit', False)
    if first_visit and args.platform != 'ios': raise ValueError('The first-visit launch argument is iOS-only')
    method = METHODS[args.case]
    if args.check == 'tracked-open':
        if args.case != 'COA-9917':
            raise ValueError('tracked-open is a COA-9917 variant')
        method = 'openingTrackedItemRevokesEligibilityWithoutCompletion'
    elif args.check == 'combined-guard':
        if args.case != 'COA-9917':
            raise ValueError('combined-guard is a separate COA-9917 smoke subset')
        method = 'disabledOrIneligibleProfileHasNoOverlay'
    cmd = ['mvn', '-q', 'test', '-Dtest=tests.DailyPlanTourTests#' + method,
           '-Dcoach.qa.userdata.enabled=false',
           '-Dplatform=' + args.platform, '-Dcoach.tour.case=' + args.case,
           '-Dcoach.mobileCases.fixture=' + str(args.fixture.resolve()),
           '-Dcoach.tour.entry=' + args.entry, '-Dcoach.tour.action=' + args.action,
           '-Dcoach.tour.final=' + args.final, '-Dappium.url=' + args.appium_url,
           '-Dcoach.tour.driverPort=' + str(args.driver_port),
           '-D' + args.platform + '.udid=' + args.device,
           '-D' + args.platform + '.noReset=true', '-D' + args.platform + '.fullReset=false']
    # Prevent inherited app paths/reset flags from installing a different artifact.
    for key in ('ANDROID_APP', 'IOS_APP', 'IOS_SESSION_BUNDLE_ID', 'IOS_AUTO_ACCEPT_ALERTS', 'IOS_AUTO_DISMISS_ALERTS'):
        env.pop(key, None)
    env.update(TEST_ISOLATION_MODE='logout', COACH_TOUR_LEASED='1', APPIUM_URL=args.appium_url)
    if getattr(args, 'reopen', False) or first_visit: cmd.append('-Dcoach.tour.reopen=true')
    if first_visit: cmd.append('-Dcoach.tour.iosFirstVisit=true')
    if args.platform == 'android':
        cmd += ['-Dandroid.appPackage=' + args.app, '-Dandroid.appActivity=' + args.app + '.MainActivity',
                '-Dandroid.deviceName=' + args.device, '-Dandroid.autoGrantPermissions=false']
    else:
        cmd += ['-Dios.bundleId=' + args.app, '-Dios.deviceName=' + args.device,
                '-Dios.platformVersion=' + args.os_version, '-Dios.useNewWDA=false',
                '-Dios.wdaLocalPort=' + str(args.driver_port), '-Dios.mjpegServerPort=' + str(args.mjpeg_port)]
        if getattr(args, 'wda_url', None):
            cmd.append('-Dcoach.tour.wdaUrl=' + args.wda_url)
    return cmd


def reopen_restored_app(args):
    if args.platform == 'android':
        adb(args.device, 'shell', 'am', 'force-stop', args.app)
        output = adb(args.device, 'shell', 'am', 'start', '-W', '-n', args.app + '/.MainActivity')
        if b'Status: ok' not in output.splitlines():
            raise RuntimeError('Android app did not reopen after QA userdata restoration')
        return
    if simulator(args.device):
        command = ['xcrun', 'simctl', 'launch', '--terminate-running-process', args.device, args.app]
    else:
        command = ['xcrun', 'devicectl', 'device', 'process', 'launch', '--terminate-existing',
                   '--device', args.device, args.app]
    subprocess.run(command, check=True, stdin=subprocess.DEVNULL, capture_output=True, timeout=35)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--case', choices=METHODS, required=True)
    p.add_argument('--platform', choices=('android', 'ios'), required=True)
    p.add_argument('--device', required=True)
    p.add_argument('--app', required=True)
    p.add_argument('--fixture', type=Path, required=True)
    p.add_argument('--appium-url', required=True)
    p.add_argument('--os-version', default='18.0.1')
    p.add_argument('--wda-url', help='Attach to an already running, leased XCTest WDA without terminating it')
    p.add_argument('--driver-port', type=int, default=8233)
    p.add_argument('--mjpeg-port', type=int, default=9233)
    p.add_argument('--entry', choices=('name', 'arrow', 'body', 'button'), default='button')
    p.add_argument('--reopen', action='store_true', help='Reopen an independently prepared eligible profile before measuring; no eligibility reset')
    p.add_argument('--ios-first-visit', action='store_true', help='Use the source run iOS first-visit root launch argument; hint flags remain mutable')
    p.add_argument('--qa-userdata', action='store_true', help=argparse.SUPPRESS)
    p.add_argument('--action', choices=('body', 'button'), default='button')
    p.add_argument('--final', choices=('start', 'close'), default='start')
    p.add_argument('--check', choices=('case', 'tracked-open', 'combined-guard'), default='case')
    args = p.parse_args()
    if args.ios_first_visit and args.platform != 'ios': p.error('--ios-first-visit belongs to an iOS fixture')
    if not args.fixture.is_file():
        p.error('Supply a reviewed platform/build fixture')
    uid = os.environ.get('COACH_TOUR_UID', '')
    if not uid:
        p.error('Bind COACH_TOUR_UID in the environment to the independently prepared QA profile')
    url = urlsplit(args.appium_url)
    if url.hostname not in ('localhost', '127.0.0.1') or not url.port or url.username or url.password:
        p.error('Use an explicit local Appium port without credentials')
    if len({url.port, args.driver_port, args.mjpeg_port}) != 3 or not all(0 < port < 65536 for port in (args.driver_port, args.mjpeg_port)):
        p.error('Appium, driver and MJPEG need distinct valid ports')
    if args.wda_url:
        wda = urlsplit(args.wda_url)
        if args.platform != 'ios' or wda.hostname not in ('127.0.0.1', 'localhost') or wda.port != args.driver_port or wda.username or wda.password:
            p.error('External WDA must use the leased local iOS driver port without credentials')
    apps = {'android': ('com.vamapps.thecoach', 'com.vamapps.thecoach.forher'),
            'ios': ('com.vamapps.preprod.The-Coach', 'com.vamapps.preprod.The-Coach-for-her')}
    if args.app not in apps[args.platform]:
        p.error('Select a supported preprod installation')
    locks = {}
    lock_root = Path.home() / '.codex/qa-state/the-coach/run-locks'
    lock_root.mkdir(parents=True, exist_ok=True)
    resources = ['device:' + args.device, 'account:' + uid, 'appium:' + str(url.port), 'maven:' + str(ROOT),
                 'port:' + str(url.port), 'port:' + str(args.driver_port), 'port:' + str(args.mjpeg_port)]
    try:
        for resource in resources:
            handle = (lock_root / (hashlib.sha256(resource.encode()).hexdigest() + '.lock')).open('a')
            locks[resource] = handle
            fcntl.flock(handle, fcntl.LOCK_EX | fcntl.LOCK_NB)
    except BlockingIOError:
        p.error('Selected device, QA account or Appium port is leased by another run')
    env = os.environ.copy()
    cmd = command(args, env)
    stamp = datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%dT%H%M%S%fZ')
    output = ROOT / 'target/tour-runs' / args.platform / args.app / (args.case + '-' + args.entry + '-' + args.action + '-' + stamp)
    output.mkdir(parents=True)
    env['COACH_TOUR_OUTPUT'] = str(output)
    sha = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip()
    diff = subprocess.check_output(['git', 'diff', 'HEAD', '--binary'], cwd=ROOT)
    untracked = subprocess.check_output(['git', 'ls-files', '--others', '--exclude-standard'], cwd=ROOT, text=True).splitlines()
    digest = hashlib.sha256(diff)
    for path in sorted(untracked):
        digest.update(path.encode()); digest.update((ROOT / path).read_bytes())
    metadata = {'revision': sha, 'working_tree_sha256': digest.hexdigest(), 'platform': args.platform,
                'device': args.device, 'app': args.app, 'case': args.case, 'check': args.check,
                'fixture_sha256': hashlib.sha256(args.fixture.read_bytes()).hexdigest(),
                'entry': args.entry, 'action': args.action, 'final': args.final, 'command': cmd,
                'ios_first_visit': args.ios_first_visit, 'qa_userdata': True,
                'ports': {'appium': url.port, 'driver': args.driver_port, 'mjpeg': args.mjpeg_port}}
    (output / 'run.json').write_text(json.dumps(metadata, indent=2))
    started = datetime.datetime.now().timestamp()
    try:
        email = env.get('COACH_TOUR_EMAIL', '').strip().casefold()
        try:
            with (output / 'maven.log').open('w') as log:
                with preserve(args, email, uid, existing_lease=locks['account:' + uid]):
                    try:
                        result = subprocess.run(cmd, cwd=ROOT, env=env, stdout=log, stderr=subprocess.STDOUT)
                        metadata['maven_exit_code'] = result.returncode
                    except (OSError, subprocess.SubprocessError) as error:
                        metadata['maven_run_failure'] = type(error).__name__
                metadata['qa_userdata_restored'] = True
                exit_code = metadata.get('maven_exit_code', 1)
        except Exception as error:
            # Preserve Maven's result even if save/restore fails. Exception
            # messages from device or HTTP parsers can contain credentials.
            metadata['snapshot_run_failure'] = type(error).__name__
            print('QA userdata run failed; see ' + str(output), file=sys.stderr)
            exit_code = metadata.get('maven_exit_code') or 1
        try:
            from read_daily_plan_tour import config, ios_tour_flags
            metadata['ending_config'] = config(args.device, args.app, args.platform)
        except Exception:
            metadata['ending_config_unavailable'] = True
        if args.platform == 'ios':
            try:
                metadata['ending_local_tour_flags'] = ios_tour_flags(args.device, args.app)
            except Exception:
                metadata['ending_local_tour_flags_unavailable'] = True
        if metadata.get('qa_userdata_restored'):
            try:
                reopen_restored_app(args)
                metadata['post_restore_reopened'] = True
            except Exception as error:
                metadata['post_restore_reopen_failure'] = type(error).__name__
                print('QA app reopen failed; see ' + str(output), file=sys.stderr)
                exit_code = exit_code or 1
        metadata['exit_code'] = exit_code
        for name in ('surefire-reports', 'allure-results', 'screenshots', 'page-source', 'appium-logs'):
            for source in (ROOT / 'target' / name).glob('*'):
                if source.is_file() and source.stat().st_mtime >= started:
                    destination = output / name / source.name
                    destination.parent.mkdir(parents=True, exist_ok=True)
                    shutil.copy2(source, destination)
        (output / 'run.json').write_text(json.dumps(metadata, indent=2))
        print(('PASS' if exit_code == 0 else 'FAILED') + ': ' + args.case + '; evidence: ' + str(output))
        return exit_code
    finally:
        for handle in locks.values():
            handle.close()


if __name__ == '__main__':
    sys.exit(main())
