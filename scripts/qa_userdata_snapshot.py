"""Hold an exclusive QA snapshot for the verified mobile profile until the test closes stdin."""
import argparse
import base64
from contextlib import closing, contextmanager
from datetime import datetime
import fcntl
import hashlib
import json
import os
from pathlib import Path
import re
import sqlite3
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.request

from ios_device_evidence import read_identity as physical_ios_uid, url_cache_snapshot
from read_android_email_enforcement import installed_build as android_build, PACKAGES
from read_android_module_content import (NoRedirect, PRODUCTION_HOST, debug_session, installed_build as apk_build,
                                         release_session, verify_installed_apk)
from read_ios_email_enforcement import BUNDLES, copy_data, installed_build, simulator
from read_update_account import PREPROD_HOST, cached_headers


HOSTS = {"preprod": PREPROD_HOST, "prod": PRODUCTION_HOST}
# COA-9950 is served by the QA backend. Production installations share the
# user store, but their public content host does not expose the QA routes.
QA_HOST = PREPROD_HOST


def target_host(args):
    environment = getattr(args, "environment", None)
    if environment is not None and environment not in HOSTS:
        raise ValueError("Unknown QA environment")
    if args.platform == "ios" and args.app in BUNDLES:
        host, _ = BUNDLES[args.app]
        if environment and HOSTS[environment] != host:
            raise ValueError("QA environment differs from the installed iOS bundle")
        return host
    if args.platform == "android" and args.app in PACKAGES:
        # Legacy reviewed debug launches have no environment argument.
        return HOSTS[environment or "preprod"]
    raise ValueError("Unsupported QA installation")


def ios_identity(device, bundle):
    host, gender = BUNDLES[bundle]
    with tempfile.TemporaryDirectory(prefix="coach-qa-userdata-") as temporary:
        folder = Path(temporary)
        build = installed_build(device, bundle, folder)
        if simulator(device):
            database = folder / "identity"
            copy_data(device, bundle, "Library/com.amplitude.database", database)
            with closing(sqlite3.connect(database.as_uri() + "?mode=ro", uri=True)) as db:
                uid, = db.execute("SELECT value FROM store WHERE key='user_id'").fetchone()
            cache = folder / "cache"
            copy_data(device, bundle, f"Library/Caches/{bundle}", cache)
            token = cached_headers(cache / "Cache.db", host, uid, allow_program_catalog=True)["Authorization"].split()[1]
        else:
            uid = physical_ios_uid(device, bundle)
            try:
                with url_cache_snapshot(device, bundle) as cache:
                    token = cached_headers(cache, host, uid, allow_program_catalog=True)["Authorization"].split()[1]
            except (RuntimeError, OSError, sqlite3.Error, subprocess.SubprocessError):
                token = os.environ.get("COACH_IOS_QA_ID_TOKEN", "").strip()
                if not token:
                    raise
    return uid, token, build, gender


def identity(args, *, allow_updated_android=False):
    if args.platform == "android":
        # Reuse the existing exact installed APK and SDK session checks.
        if not os.environ.get("COACH_ANDROID_EVIDENCE_APK_SHA256"):
            os.environ["COACH_ANDROID_EVIDENCE_APK_SHA256"] = os.environ.get(
                "COACH_PROGRAM_SELECTION_ANDROID_APK_SHA256", "")
        os.environ.pop("COACH_EXPECTED_PROGRAM_UID", None)
        updated_sha = os.environ.get("COACH_ANDROID_EVIDENCE_UPDATED_APK_SHA256", "") if allow_updated_android else ""
        gender = PACKAGES[args.app]
        build = (apk_build if target_host(args) == PRODUCTION_HOST else android_build)(args.device, args.app)
        if build.get("debuggable", True):
            os.environ["COACH_ANDROID_EVIDENCE_PACKAGE"] = args.app
            uid, token = debug_session(args.device, allow_anonymous=True, additional_sha=updated_sha)
        else:
            verify_installed_apk(args.device, args.app, updated_sha)
            uid, token = release_session(args.device, args.app, allow_anonymous=True)
    else:
        uid, token, build, gender = ios_identity(args.device, args.app)
    payload = token.split(".")[1]
    claims = json.loads(base64.urlsafe_b64decode(payload + "=" * (-len(payload) % 4)))
    if claims.get("user_id") != uid or claims.get("sub") != uid or claims.get("exp", 0) <= time.time():
        raise ValueError("Current Firebase session does not match the installation")
    return uid, {"Authorization": "FirebaseToken " + token, "AppVersion": build["version"],
                 "BuildVersion": build["build"], "X-Gender": gender, "Language": "en",
                 "Cache-Control": "no-cache"}


def api(host, headers, path, method="GET"):
    request = urllib.request.Request(host + "/api/v1/" + path, headers=headers, method=method)
    with urllib.request.build_opener(NoRedirect()).open(request, timeout=15) as response:
        return json.load(response)


def verify_account(host, headers, expected_email):
    user = api(host, headers, "user/")["userdata"]
    email = user.get("connected_email") or {}
    analytics = user.get("analytics_profile") or {}
    addresses = [address.casefold() for address in (email.get("email"), analytics.get("email")) if address]
    user_id = user.get("user_id")
    if not isinstance(user_id, str) or not user_id:
        raise ValueError("QA backend identity is missing")
    if not expected_email:
        if addresses:
            raise ValueError("A registered account requires an explicit email binding")
    elif (email.get("verified") is not True or email.get("user_confirmed") is not True
          or email.get("email", "").casefold() != expected_email
          or any(address != expected_email for address in addresses)):
        raise ValueError("QA Firebase session does not match the requested QA account")
    return user_id


@contextmanager
def lease(uid, existing=None, *, namespace="account"):
    folder = Path.home() / ".codex/qa-state/the-coach/run-locks"
    folder.mkdir(parents=True, exist_ok=True)
    name = hashlib.sha256((namespace + ":" + uid).encode()).hexdigest() + ".lock"
    if existing is not None:
        if Path(existing.name) != folder / name:
            raise ValueError("The runner lease belongs to another account")
        fcntl.flock(existing, fcntl.LOCK_EX | fcntl.LOCK_NB)
        yield existing
        return
    with (folder / name).open("a") as handle:
        fcntl.flock(handle, fcntl.LOCK_EX | fcntl.LOCK_NB)
        yield handle


def restore(args, uid, backend_id, headers, saved_at):
    host = target_host(args)
    try:
        result = api(QA_HOST, headers, "qa/userdata/restore", "POST")
    except urllib.error.HTTPError as error:
        if error.code not in (401, 403):
            raise
        error.close()
        fresh_uid, fresh_headers = identity(args, allow_updated_android=True)
        if fresh_uid != uid:
            raise ValueError("Account changed before snapshot restoration")
        for backend in dict.fromkeys((host, QA_HOST)):
            if api(backend, fresh_headers, "user/")["userdata"].get("user_id") != backend_id:
                raise ValueError("Backend account changed before snapshot restoration")
        result = api(QA_HOST, fresh_headers, "qa/userdata/restore", "POST")
    restored_at = datetime.fromisoformat(result["saved_at"])
    if abs((saved_at - restored_at).total_seconds()) >= 0.001:
        raise ValueError("The saved snapshot was replaced before restoration")


class PendingSnapshotError(RuntimeError):
    pass


@contextmanager
def preserve(args, expected_email, expected_uid="", existing_lease=None, fresh_android=False, recover=False):
    fingerprint = expected_uid.removeprefix("sha256:") if expected_uid.startswith("sha256:") else None
    if ((expected_email and not re.fullmatch(r"[^\s@]+@[^\s@]+", expected_email))
            or expected_email == "ds@vamapps.com"
            or (fingerprint is not None and not re.fullmatch(r"[a-f0-9]{64}", fingerprint))
            or (expected_uid and fingerprint is None and not re.fullmatch(r"[A-Za-z0-9_-]{20,128}", expected_uid))
            or (fresh_android and (args.platform != "android" or expected_email or expected_uid or recover))
            or not (expected_email or expected_uid or fresh_android)):
        raise ValueError("A dedicated QA account is required")
    host = target_host(args)
    uid, headers = identity(args, allow_updated_android=recover)
    observed = "sha256:" + hashlib.sha256(uid.encode()).hexdigest() if fingerprint is not None else uid
    if expected_uid and observed != expected_uid:
        raise ValueError("Firebase UID differs from the dedicated QA account")
    with lease(uid, existing_lease):
        backend_id = verify_account(host, headers, expected_email)
        if host != QA_HOST and verify_account(QA_HOST, headers, expected_email) != backend_id:
            raise ValueError("Installed app and QA service resolve to different backend profiles")
        # A shared iOS/Android profile may have different Firebase identities.
        # The backend document has only one snapshot across those installations.
        with lease(backend_id, namespace="userdata") as backend_lease:
            pending = Path(backend_lease.name).with_suffix(".pending")
            if recover:
                if not pending.is_file():
                    raise PendingSnapshotError("No pending snapshot for the verified profile")
                marker = pending.read_text(encoding="ascii")
                # Older markers contained only a timestamp and always belonged to preprod.
                environment, _, timestamp = marker.rpartition(" ")
                if HOSTS.get(environment or "preprod") != host:
                    raise PendingSnapshotError("The pending snapshot belongs to a different environment")
                restore(args, uid, backend_id, headers, datetime.fromisoformat(timestamp))
                pending.unlink()
                yield
                return
            if pending.exists():
                raise PendingSnapshotError("Restore the pending snapshot before starting another run")
            saved = api(QA_HOST, headers, "qa/userdata/save", "POST")
            saved_at = datetime.fromisoformat(saved["saved_at"])
            try:
                environment = "prod" if host == PRODUCTION_HOST else "preprod"
                pending.write_text(f"{environment} {saved_at.isoformat()}", encoding="ascii")
                yield
            finally:
                restore(args, uid, backend_id, headers, saved_at)
                pending.unlink(missing_ok=True)


def run(args, expected_email, expected_uid=""):
    with preserve(args, expected_email, expected_uid, fresh_android=getattr(args, "fresh_android", False),
                  recover=getattr(args, "recover", False)):
        if not getattr(args, "recover", False):
            print("SAVED", flush=True)
            sys.stdin.read()
    print("RESTORED", flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--platform", choices=("android", "ios"), required=True)
    parser.add_argument("--environment", choices=tuple(HOSTS))
    parser.add_argument("--device", required=True)
    parser.add_argument("--app", required=True)
    parser.add_argument("--fresh-android", action="store_true")
    parser.add_argument("--recover", action="store_true", help="restore a pending snapshot for the bound QA profile")
    try:
        run(parser.parse_args(), os.environ.get("COACH_SNAPSHOT_EMAIL", "").strip().casefold(),
            os.environ.get("COACH_SNAPSHOT_UID", "").strip())
    except urllib.error.HTTPError as error:
        print(f"FAILED HTTP {error.code}", flush=True)
        return 1
    except Exception as error:
        # Exception messages can contain credentials from device/HTTP parsers.
        print(f"FAILED {type(error).__name__}", flush=True)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
