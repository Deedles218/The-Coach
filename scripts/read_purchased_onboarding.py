"""Read the preprod catalog and recommendation for a confirmed purchased profile."""
import argparse
import json
import os
from pathlib import Path

from check_program_selection_api import ROOT, require
from ios_preprod_fixture_session import IOSPreprodFixtureSession


def observe(session, program):
    state = session.snapshot()
    require(state['subscription_active'] is True, 'The selected profile has no active subscription')
    catalog = session.get(ROOT + 'catalog/v4/')['programs']
    expected = [row for row in catalog if row['program_id'] == program]
    require(len(expected) <= 1, 'The purchased program is duplicated in the catalog')
    recommendation = session.get(ROOT + 'onboarding/recommended_program/')
    return {'expected_program': program, 'expected_title': expected[0]['title'] if expected else None,
            'catalog': [{k: row[k] for k in ('program_id', 'title', 'membership_status', 'is_recommended')
                         if k in row} for row in catalog],
            'recommendation': {k: recommendation[k] for k in ('program_id', 'title', 'is_recommended')
                               if k in recommendation}}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--device', required=True)
    parser.add_argument('--bundle', required=True)
    parser.add_argument('--expected-program', required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    session = IOSPreprodFixtureSession(args.device, args.bundle, os.environ.get('COACH_PROGRAM_SELECTION_UID'),
                                       os.environ.get('COACH_EXISTING_PROGRESS_EMAIL'))
    args.output.write_text(json.dumps(observe(session, args.expected_program), ensure_ascii=False, indent=2))


if __name__ == '__main__':
    main()
