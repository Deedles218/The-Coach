#!/usr/bin/env python3
"""Read E1 diagnostics from an explicitly bound rooted QA emulator, without writes."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PACKAGES = ('com.vamapps.thecoach', 'com.vamapps.thecoach.forher')
COUNTERS = ('numberOpens', 'forceEmailShownCount', 'forceEmailDelayStartOpen')


def varint(data, offset):
    value = 0
    for shift in range(0, 70, 7):
        if offset >= len(data):
            raise ValueError('Truncated protobuf varint')
        byte = data[offset]
        offset += 1
        value |= (byte & 127) << shift
        if byte < 128:
            return value, offset
    raise ValueError('Oversized protobuf varint')


def fields(data):
    offset = 0
    while offset < len(data):
        tag, offset = varint(data, offset)
        number, kind = tag >> 3, tag & 7
        if not number:
            raise ValueError('Invalid protobuf field')
        if kind == 0:
            value, offset = varint(data, offset)
        else:
            if kind == 2:
                length, offset = varint(data, offset)
            elif kind in (1, 5):
                length = 8 if kind == 1 else 4
            else:
                raise ValueError('Unsupported protobuf wire type')
            end = offset + length
            if end > len(data):
                raise ValueError('Truncated protobuf field')
            value, offset = data[offset:end], end
        yield number, kind, value


def counters(data):
    """AndroidX Preferences map<string, Value>; int32 is Value field 3."""
    result = {key: None for key in COUNTERS}
    for number, kind, entry in fields(data):
        if (number, kind) != (1, 2):
            raise ValueError('Unexpected Preferences map field')
        parts = list(fields(entry))
        keys = [value.decode('utf-8') for n, t, value in parts if (n, t) == (1, 2)]
        if len(keys) != 1:
            raise ValueError('Invalid Preferences map key')
        key = keys[0]
        if key not in result:
            continue
        values = [value for n, t, value in parts if (n, t) == (2, 2)]
        if len(values) != 1:
            raise ValueError('Invalid Preferences map value')
        decoded = list(fields(values[0]))
        if len(decoded) != 1 or decoded[0][:2] != (3, 0) or decoded[0][2] > 2147483647:
            raise ValueError('Expected nonnegative int32 E1 counter')
        if result[key] is not None:
            raise ValueError('Duplicate E1 counter')
        result[key] = decoded[0][2]
    return result


def active_config(document, package):
    key = 'abtest_force_connect_email' + ('_for_her' if package.endswith('.forher') else '')
    config = document['configs_key'][key]
    config = json.loads(config) if isinstance(config, str) else config
    enabled, delay = config.get('isEnabled'), config.get('launchesBeforeShow')
    if type(enabled) is not bool or type(delay) is not int or delay < 0:
        raise ValueError('Invalid activated E1 configuration')
    return {'key': key, 'enabled': enabled, 'launchesBeforeShow': delay,
            'metricsId': config.get('metricsId'),
            'templateVersion': document.get('template_version_number_key'),
            'fetchedAtEpochMs': document.get('fetch_time_key')}


def read(device, package, apk):
    if not re.fullmatch(r'emulator-\d+', device) or package not in PACKAGES:
        raise ValueError('Select the explicit QA emulator and Coach package')
    def adb(*args):
        return subprocess.check_output(['adb', '-s', device, *args],
                                       stderr=subprocess.DEVNULL, timeout=30)
    if adb('shell', 'id', '-u').strip() != b'0':
        raise ValueError('The QA emulator must already support root reads')
    paths = adb('shell', 'pm', 'path', package).decode().splitlines()
    if len(paths) != 1 or not re.fullmatch(r'package:/data/app/[A-Za-z0-9_=+.~/-]+/base\.apk', paths[0]):
        raise ValueError('Expected one installed release APK')
    expected = hashlib.sha256(Path(apk).read_bytes()).hexdigest()
    if adb('shell', 'sha256sum', paths[0][8:]).decode().split()[0] != expected:
        raise ValueError('Installed APK differs from the explicitly selected artifact')
    info = adb('shell', 'dumpsys', 'package', package).decode()
    version, build = re.search(r'\bversionName=(\S+)', info), re.search(r'\bversionCode=(\d+)', info)
    if not version or not build or 'DEBUGGABLE' in info:
        raise ValueError('Expected an installed release build')
    base = '/data/user/0/' + package
    names = adb('shell', 'ls', base + '/files').decode().splitlines()
    caches = [n for n in names if re.fullmatch(r'frc_[A-Za-z0-9_:.-]+_firebase_activate\.json', n)]
    if len(caches) != 1:
        raise ValueError('Expected exactly one activated config cache')
    document = json.loads(adb('exec-out', 'cat', base + '/files/' + caches[0]))
    state = counters(adb('exec-out', 'cat', base + '/files/datastore/AccountConfig.preferences_pb'))
    prefs = adb('shell', 'ls', base + '/shared_prefs').decode().splitlines()
    installation = None
    if 'app_installation_prefs.xml' in prefs:
        root = ET.fromstring(adb('exec-out', 'cat', base + '/shared_prefs/app_installation_prefs.xml'))
        matches = [e.get('value') for e in root if e.get('name') == 'is_new_user']
        if len(matches) == 1 and matches[0] in ('true', 'false'):
            installation = matches[0] == 'true'
    return {'at': time.time(), 'device': device, 'package': package, 'version': version[1],
            'build': build[1], 'apkSha256': expected, 'activeE1': active_config(document, package),
            'counters': state, 'isNewUser': installation, 'readOnly': True,
            'scope': 'Exact QA emulator installation only; absent fields remain null; no Samsung inference'}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--device', required=True)
    parser.add_argument('--package', required=True, choices=PACKAGES)
    parser.add_argument('--apk', required=True, type=Path)
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    result = read(args.device, args.package, args.apk)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2))
    print(json.dumps(result, ensure_ascii=False))


if __name__ == '__main__':
    try:
        main()
    except Exception:
        raise SystemExit('Release E1 observation unavailable: verify QA emulator, exact APK and active cache')
