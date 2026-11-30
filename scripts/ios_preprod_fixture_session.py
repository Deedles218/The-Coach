"""Read preprod evidence with a QA-issued Firebase ID token for the selected profile."""
import os
from pathlib import Path
import tempfile
import urllib.request

from check_program_selection_api import Session, gender_header, require, session_host
from ios_device_evidence import read_identity
from read_android_module_content import NoRedirect
from read_ios_email_enforcement import installed_build


class IOSPreprodFixtureSession(Session):
    def __init__(self, device, bundle, uid, email):
        self.host = session_host(bundle)
        token = os.environ.get('COACH_IOS_QA_ID_TOKEN', '').strip()
        require(bool(token) and not any(c.isspace() for c in token), 'Supply the issued preprod QA ID token')
        require(bool(uid) and bool(email), 'Bind the QA fixture to its expected UID and email')
        self.device, self.bundle = device, bundle
        self.expected_uid, self.expected_email = uid, email
        self.uid = read_identity(device, bundle)
        require(self.uid == uid, 'Device session differs from the selected QA profile')
        self.read_only = True
        self.opener = urllib.request.build_opener(NoRedirect())
        with tempfile.TemporaryDirectory() as folder:
            build = installed_build(device, bundle, Path(folder))
        self.build = build['build']
        self.headers = {'Authorization': 'FirebaseToken ' + token,
                        'AppVersion': build['version'], 'BuildVersion': self.build,
                        'X-Gender': gender_header(bundle), 'Language': 'en',
                        'User-Agent': 'TheCoach-Automation/' + build['version'] + ' CFNetwork',
                        'Cache-Control': 'no-cache', 'Content-Type': 'application/json'}
        self.require_fixture_identity()
