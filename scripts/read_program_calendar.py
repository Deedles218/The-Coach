#!/usr/bin/env python3
"""Calendar evidence from the current iPhone response; no network requests or writes to the app."""
import argparse
from contextlib import closing
import datetime
import json
import os
from pathlib import Path
import re
import sqlite3
import sys
import time
import urllib.parse
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError

from ios_device_evidence import copy_file, url_cache_snapshot
from ios_preprod_fixture_session import IOSPreprodFixtureSession
from read_simulator_program_content import (EvidenceError, HOST, ROUTE, _body, _plist,
    _response_time, _route_matches, _stored_filename, read_content)


def calendar_fields(payload, oracle, request, response_time, expected_build):
    items = _plist(request, 'request')
    urls = [x['_CFURLString'] for x in items if isinstance(x, dict) and '_CFURLString' in x]
    if len(urls) != 1:
        raise EvidenceError('Native Today request URL is absent or ambiguous')
    query = urllib.parse.parse_qs(urllib.parse.urlsplit(urls[0]).query, keep_blank_values=True)
    if set(query) != {'date'} or len(query['date']) != 1:
        raise EvidenceError('Calendar evidence requires the default Today request, without a manually selected day')
    try:
        date = datetime.date.fromisoformat(query['date'][0])
    except (TypeError, ValueError):
        raise EvidenceError('Native Today calendar date is invalid') from None
    headers = [x for x in items if isinstance(x, dict) and 'Authorization' in x]
    if len(headers) != 1:
        raise EvidenceError('Native Today headers are ambiguous')
    for key in ('buildversion', 'timezone'):
        if sum(name.lower() == key for name in headers[0]) != 1:
            raise EvidenceError('Native Today calendar headers are ambiguous')
    lower = {key.lower(): value for key, value in headers[0].items()}
    if lower.get('buildversion') != expected_build:
        raise EvidenceError('Native Today response belongs to another app build')
    timezone = lower.get('timezone')
    try:
        zone = ZoneInfo(timezone)
    except (TypeError, ValueError, ZoneInfoNotFoundError):
        raise EvidenceError('Native Today timezone is unavailable') from None
    if datetime.datetime.fromtimestamp(response_time, zone).date() != date:
        raise EvidenceError('Native Today date disagrees with the server date in the device timezone')
    section = payload['program_section']
    section_rows = section.get('daily_sections', [])
    if any(type(item.get('id')) is not int for item in section_rows):
        raise EvidenceError('Native practice section identity is invalid')
    sections = {item['id']: item['title'] for item in section_rows}
    if len(sections) != len(section_rows):
        raise EvidenceError('Native practice sections are duplicated')
    questions = []
    for original, allowed in zip(section['questions'], oracle['questions']):
        completed, mandatory = original.get('completed'), original.get('must_be_completed')
        moved, modifiable = original.get('is_moved_forward', False), original.get('allow_modification')
        if (type(completed) is not bool or type(mandatory) is not bool or type(moved) is not bool
                or modifiable is not None and type(modifiable) is not bool):
            raise EvidenceError('Native practice completion/customization flags are unknown')
        section_id = original.get('section_id')
        name = sections.get(section_id) if type(section_id) is int else None
        if not isinstance(name, str) or not name.strip():
            raise EvidenceError('Native practice section is unavailable')
        questions.append(dict(allowed, completed=completed, mandatory=mandatory,
                              postponed=moved, modifiable=modifiable, section=name))
    result = dict(oracle, questions=questions, requestDate=date.isoformat(), timezone=timezone,
                  responseAtMs=int(response_time * 1000), appBuild=expected_build)
    return result


def read_calendar_cache(database, uid, program, boundary, build, body_loader=_body, now=None):
    """Reuse the existing newest-response/UID/expiry oracle, then add allowlisted calendar fields."""
    now = time.time() if now is None else now
    database = Path(database).resolve()
    captured = {}

    def capture_body(folder, stored, on_filesystem):
        captured['body'] = body_loader(folder, stored, on_filesystem)
        return captured['body']

    oracle = read_content(database, uid, program, boundary, now=now, body_loader=capture_body)
    with closing(sqlite3.connect(database.as_uri() + '?mode=ro', uri=True)) as connection:
        rows = connection.execute('SELECT r.request_key,b.request_object,b.response_object '
            'FROM cfurl_cache_response r JOIN cfurl_cache_blob_data b ON r.entry_ID=b.entry_ID '
            'JOIN cfurl_cache_receiver_data d ON r.entry_ID=d.entry_ID '
            'WHERE r.request_key LIKE ?', ('https://' + HOST + ROUTE + '%',)).fetchall()
    verified = [(_response_time(response, now), request) for url, request, response in rows
                if _route_matches(url)]
    stamp, request = max(verified, key=lambda row: row[0])
    return calendar_fields(captured['body'], oracle, request, stamp, build)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--device', required=True)
    parser.add_argument('--bundle', required=True, choices=(
        'com.vamapps.preprod.The-Coach', 'com.vamapps.preprod.The-Coach-for-her'))
    parser.add_argument('--not-before-ms', required=True, type=int)
    parser.add_argument('--expected-build', required=True)
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    if not re.fullmatch(r'[0-9]+', args.expected_build):
        raise EvidenceError('An explicit reviewed iOS build is required')
    uid = os.environ.get('COACH_PROGRAM_SELECTION_UID')
    session = IOSPreprodFixtureSession(args.device, args.bundle, uid, os.environ.get('COACH_PROGRAM_SELECTION_EMAIL'))
    if session.build != args.expected_build:
        raise EvidenceError('Installed app differs from the reviewed calendar build')
    selection = session.snapshot()
    with url_cache_snapshot(args.device, args.bundle) as database:
        def load_body(cache, stored, on_filesystem):
            if on_filesystem == 1:
                name = _stored_filename(stored)
                copy_file(cache.parents[2], 'Library/Caches/' + args.bundle + '/fsCachedData/' + name,
                          args.device, args.bundle)
            return _body(cache, stored, on_filesystem)
        result = read_calendar_cache(database, uid, selection['active'], args.not_before_ms,
                                     args.expected_build, body_loader=load_body)
    result = {'content': result, 'selection': {k: selection[k] for k in ('main', 'secondary', 'active')}}
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n')
    print('Current native program calendar response verified')


if __name__ == '__main__':
    try:
        main()
    except EvidenceError as error:
        print(str(error), file=sys.stderr)
        sys.exit(1)
    except Exception as error:
        print('Program calendar evidence failed (' + type(error).__name__ + ')', file=sys.stderr)
        sys.exit(2)
