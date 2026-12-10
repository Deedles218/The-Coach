#!/usr/bin/env python3
"""Collect fresh, UID-bound tour event names until stdin closes; never export event payloads."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import select
import sqlite3
import sys
import time

from observe_android_event import events, fingerprint
from observe_simulator_event import event_key
from ios_device_evidence import amplitude_snapshot
from read_android_email_enforcement import session


def command_stream():
    # ADB/devicectl readers otherwise inherit fd 0 and can consume the parent's
    # marker commands before select() sees them. Keep a private, non-inherited pipe.
    channel = os.fdopen(os.dup(sys.stdin.fileno()), 'r', encoding='utf-8')
    with open(os.devnull) as empty:
        os.dup2(empty.fileno(), sys.stdin.fileno())
    return channel


def fresh(rows, uid, boundary, baseline):
    result = []
    for item, key in rows:
        timestamp = item.get('time', item.get('timestamp'))
        if (item.get('user_id') == uid and isinstance(item.get('event_type'), str) and isinstance(timestamp, (int, float))
                and timestamp >= boundary and key not in baseline):
            event = {'name': item.get('event_type'), 'timestamp': timestamp, 'fingerprint': key}
            identity_field = {'ProgramVideoPlay': 'content_id', 'LessonOpen': 'lesson_id'}.get(item['event_type'])
            if identity_field:
                identity = (item.get('event_properties') or {}).get(identity_field)
                if isinstance(identity, str) and identity:
                    event[identity_field + '_sha256'] = hashlib.sha256(identity.encode()).hexdigest()
            result.append(event)
    return result


def collect(platform, device, app, output):
    commands = command_stream()
    uid = os.environ['COACH_TOUR_UID']
    def read():
        if platform == 'android':
            if session(device, app, uid)[0] != uid:
                raise RuntimeError('Analytics account changed')
            os.environ['COACH_ANDROID_EVIDENCE_PACKAGE'] = app
            return [(e, fingerprint(e)) for e in events(device)]
        with amplitude_snapshot(device, app) as path:
            with sqlite3.connect(Path(path).as_uri() + '?mode=ro', uri=True) as db:
                row = db.execute("SELECT value FROM store WHERE key='user_id'").fetchone()
                if not row or row[0] != uid:
                    raise RuntimeError('Analytics account changed')
                return [(json.loads(payload), event_key(payload)) for _, payload in db.execute('SELECT id,event FROM events ORDER BY id')]
    baseline = {key for _, key in read()}
    boundary = int(time.time() * 1000)
    captured = {}
    markers = []
    output.parent.mkdir(parents=True, exist_ok=True)
    print('READY', flush=True)
    deadline = time.monotonic() + 600
    finish_at = None
    while time.monotonic() < deadline:
        for event in fresh(read(), uid, boundary, baseline):
            captured[event['fingerprint']] = event
        ready, _, _ = select.select([commands], [], [], .2)
        if ready and finish_at is None:
            line = commands.readline()
            if not line or line.strip() == 'FINISH':
                finish_at = time.monotonic() + 3
            else:
                markers.append({'label': line.strip(), 'timestamp': int(time.time() * 1000)})
                print('MARKED', flush=True)
        rows = sorted(captured.values(), key=lambda e: e['timestamp'])
        output.write_text(json.dumps({'armed_at': boundary, 'events': rows, 'markers': markers}, indent=2))
        if finish_at is not None and time.monotonic() >= finish_at:
            return
    raise RuntimeError('Tour event collector exceeded its bounded run')


if __name__ == '__main__':
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--platform', choices=('android', 'ios'), required=True)
    p.add_argument('--device', required=True)
    p.add_argument('--app', required=True)
    p.add_argument('--output', type=Path, required=True)
    a = p.parse_args()
    try:
        collect(a.platform, a.device, a.app, a.output)
    except Exception:
        raise SystemExit('Tour analytics capture failed: verify leased UID and readable SDK queue')
