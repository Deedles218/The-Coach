#!/usr/bin/env python3
"""Read fresh, UID-bound tour eligibility/config and program state. No writes."""
import argparse
import hashlib
import json
import os
import plistlib
from pathlib import Path
import re
import sqlite3
import tempfile
import urllib.request

from check_program_selection_api import Session, ROOT, require, NoRedirect
from read_android_email_enforcement import installed_build as android_build, session as android_session
from read_android_module_content import adb
from read_ios_email_enforcement import copy_data, installed_build
from read_update_account import PREPROD_HOST
from program_completion_fixture import safe_daily


def enabled(value):
    if isinstance(value, (str, bytes)):
        value = json.loads(value)
    if isinstance(value, dict):
        value = value.get('isEnabled')
    require(type(value) is bool, 'Tour flag is missing or has an unknown type')
    return value


def first_content(data):
    questions = data['program_section'].get('questions', [])
    if not questions:
        return {'kind': 'unreviewed', 'backend_tracked': None}
    item = questions[0]
    links = item.get('link_type', {})
    if links.get('coach_lesson'):
        # This item opens the backend lesson route. Keep the tracked-open assertion.
        return {'kind': 'coach_lesson', 'title': item['headline'], 'backend_tracked': True}
    video = links.get('coach_video')
    if not isinstance(video, dict) or not all(isinstance(value, str) and value for value in
                                             (item.get('name'), video.get('lesson_id'), video.get('content_id'))):
        # Other tour cases may have a form/empty plan first. Only the CTA needs
        # a reviewed lesson/video; do not narrow the shared state reader.
        return {'kind': 'unreviewed', 'title': item.get('headline'), 'backend_tracked': None}
    return {'kind': 'coach_video', 'title': item['headline'],
            'backend_tracked': bool(links.get('lesson_id')),
            # Android ProgramVideoPlay.content_id is the Daily item name;
            # LessonOpen.lesson_id is the nested video lesson ID, not its asset ID.
            'target_sha256': hashlib.sha256(item['name'].encode()).hexdigest(),
            'lesson_id_sha256': hashlib.sha256(video['lesson_id'].encode()).hexdigest(),
            'asset_id_sha256': hashlib.sha256(video['content_id'].encode()).hexdigest()}


def ios_tour_flags(device, app):
    with tempfile.TemporaryDirectory() as folder:
        path = Path(folder) / 'preferences.plist'
        copy_data(device, app, 'Library/Preferences/' + app + '.plist', path)
        preferences = plistlib.loads(path.read_bytes())
    names = {'dailyPlanOnboardingShownKey', 'needShowProgramSelectorTooltip',
             'hasConfirmedFirstProgramSwitch', 'hasCompletedFirstDailyItemEver'}
    return {key: value for key, value in preferences.items()
            if (key.startswith('needShowNavigationTour') or key in names) and type(value) is bool}


def config(device, app, platform):
    key = 'abtest_daily_plan_navigation_tour' + ('_for_her' if app.endswith(('.forher', '-for-her')) else '')
    with tempfile.TemporaryDirectory() as folder:
        if platform == 'android':
            files = adb(device, 'shell', 'run-as', app, 'ls', 'files').decode().splitlines()
            names = [n for n in files if re.fullmatch(r'frc_[A-Za-z0-9_:.-]+_firebase_activate\.json', n)]
            require(len(names) == 1, 'Expected one activated Remote Config file')
            data = json.loads(adb(device, 'exec-out', 'run-as', app, 'cat', 'files/' + names[0]))
            value = data['configs_key'].get(key)
        else:
            path = Path(folder) / 'config'
            copy_data(device, app, 'Library/Application Support/Google/RemoteConfig', path)
            with sqlite3.connect((path / 'RemoteConfig.sqlite3').as_uri() + '?mode=ro', uri=True) as db:
                row = db.execute('SELECT value FROM main_active WHERE key=?', (key,)).fetchone()
            require(row is not None, 'Activated tour flag is absent')
            value = row[0]
    return {'key': key, 'enabled': enabled(value)}


class TourSession(Session):
    def __init__(self, device, app, platform):
        uid = os.environ.get('COACH_TOUR_UID', '')
        require(bool(re.fullmatch(r'[A-Za-z0-9_-]{20,128}', uid)), 'Bind COACH_TOUR_UID to the leased QA profile')
        self.expected_uid = uid
        if platform == 'ios':
            require(app in ('com.vamapps.preprod.The-Coach', 'com.vamapps.preprod.The-Coach-for-her'),
                    'Use the installed preprod iOS app')
            # The existing reader checks current SDK UID, token expiry and cache host.
            super().__init__(device, app)
            with tempfile.TemporaryDirectory() as folder:
                self.build = installed_build(device, app, Path(folder))
        else:
            self.build = android_build(device, app)
            self.uid, token = android_session(device, app, uid)
            self.host = PREPROD_HOST
            self.opener = urllib.request.build_opener(NoRedirect())
            self.headers = {'Authorization': 'FirebaseToken ' + token,
                            'AppVersion': self.build['version'], 'BuildVersion': self.build['build'],
                            'X-Gender': 'female' if app.endswith('.forher') else 'male',
                            'Language': 'en', 'Cache-Control': 'no-cache',
                            'User-Agent': 'TheCoach-Automation/' + self.build['version'] + ' okhttp'}
        self.read_only = True
        self.require_fixture_identity()

    def require_fixture_identity(self):
        require(self.uid == os.environ.get('COACH_TOUR_UID'), 'Device identity differs from the leased QA profile')
        user = self.get('/api/v1/user/')['userdata']
        require(user.get('user_id') in (self.uid, 'ios_' + self.uid), 'API and SDK identities differ')
        return user

    def daily(self):
        # This GET reads the active plan only; it never opens a content endpoint.
        request = urllib.request.Request(PREPROD_HOST + '/api/v1/daily_program/v2/', headers=self.headers)
        with self.opener.open(request, timeout=15) as response:
            data = json.load(response)
        result = safe_daily(data)
        result['first_content'] = first_content(data)
        return result


def observe(session, flag):
    user = session.require_fixture_identity()
    eligible = user.get('should_show_daily_plan_navigation')
    require(type(eligible) is bool, 'Backend tour eligibility is missing')
    state = session.snapshot()
    # Do not export user fields, credentials, email or analytics properties.
    result = {'eligible': eligible, 'config': flag, 'state': state,
              'identity': hashlib.sha256(session.uid.encode()).hexdigest(), 'build': session.build,
              'daily': session.daily()}
    if session.build.get('platform') == 'iphoneos':
        result['local_tour_flags'] = ios_tour_flags(session.device, session.bundle)
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--platform', choices=('android', 'ios'), required=True)
    parser.add_argument('--device', required=True)
    parser.add_argument('--app', required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    try:
        result = observe(TourSession(args.device, args.app, args.platform),
                         config(args.device, args.app, args.platform))
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(result, indent=2))
    except Exception:
        raise SystemExit('Tour evidence unavailable: verify leased UID, preprod build, token, flag and API access')


if __name__ == '__main__':
    main()
