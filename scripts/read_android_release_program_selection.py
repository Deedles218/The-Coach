#!/usr/bin/env python3
"""Observe a bound production Android QA profile without writing account state."""
import argparse
import json
import os
from pathlib import Path
import re
import urllib.request

from check_program_selection_api import Session, ROOT, require
from read_android_module_content import adb, session, PRODUCTION_HOST, NoRedirect, gender_header

PACKAGES = {'com.vamapps.thecoach': 'male', 'com.vamapps.thecoach.forher': 'female'}


class ReleaseSession(Session):
    def __init__(self, device, package, allow_production_read=False):
        require(allow_production_read, 'Production Android observations require explicit opt-in')
        require(package in PACKAGES and re.fullmatch(r'emulator-\d+', device),
                'Release observations require the explicit rooted test emulator and Coach package')
        self.expected_email = os.environ.get('COACH_EXISTING_PROGRESS_EMAIL', '')
        expected_uid = os.environ.get('COACH_EXPECTED_ACCOUNT_UID', '')
        expected_apk = os.environ.get('COACH_RELEASE_APK_SHA256', '')
        require(self.expected_email and re.fullmatch(r'[A-Za-z0-9_-]{20,128}', expected_uid)
                and re.fullmatch(r'[a-f0-9]{64}', expected_apk), 'Release QA email, UID and APK bindings are required')
        info = adb(device, 'shell', 'dumpsys', 'package', package).decode()
        require('DEBUGGABLE' not in info, 'Use the separate debug evidence reader for debug artifacts')
        version = re.search(r'\bversionName=(\S+)', info)
        build = re.search(r'\bversionCode=(\d+)', info)
        require(version and build, 'Installed release version is unavailable')
        paths = adb(device, 'shell', 'pm', 'path', package).decode().splitlines()
        require(len(paths) == 1 and re.fullmatch(r'package:/data/app/[A-Za-z0-9_=+.~/-]+/base\.apk', paths[0]),
                'Expected one installed release APK')
        actual_sha = adb(device, 'shell', 'sha256sum', paths[0][8:]).decode().split()[0]
        require(actual_sha == expected_apk, 'Installed APK differs from the requested release')
        self.uid, token = session(device, package=package)
        require(self.uid == expected_uid, 'Current Firebase identity differs from the QA binding')
        self.host, self.read_only = PRODUCTION_HOST, True
        self.opener = urllib.request.build_opener(NoRedirect())
        self.headers = {'Authorization': 'FirebaseToken ' + token, 'AppVersion': version[1],
                        'BuildVersion': build[1], 'X-Gender': gender_header(package), 'Language': 'en',
                        'User-Agent': 'TheCoach-Automation/' + version[1] + ' okhttp', 'Cache-Control': 'no-cache'}
        self.require_fixture_identity()

    def require_fixture_identity(self):
        user = self.get('/api/v1/user/')['userdata']
        connected = user.get('connected_email') or {}
        addresses = [v for v in (connected.get('email'), (user.get('analytics_profile') or {}).get('email')) if v]
        require(addresses and all(v.casefold() == self.expected_email.casefold() for v in addresses),
                'Production API email differs from the QA binding')
        require(isinstance(user.get('user_id'), str) and user['user_id'], 'API identity is unavailable')
        return user


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('operation', choices=('observe',))
    parser.add_argument('--device', required=True)
    parser.add_argument('--bundle', required=True, choices=PACKAGES)
    parser.add_argument('--platform', choices=('android',), default='android')
    parser.add_argument('--allow-production-read', action='store_true')
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    try:
        observer = ReleaseSession(args.device, args.bundle, args.allow_production_read)
        result = {'original': observer.snapshot(), 'catalog': observer.get(ROOT + 'catalog/v4/')['programs'],
                  'read_only': True, 'result': 'PASS', 'source': 'UID/APK-verified production GET after UI action'}
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2))
    except Exception:
        raise SystemExit('Release program observation failed: verify APK, QA identity, session and API availability')


if __name__ == '__main__':
    main()
