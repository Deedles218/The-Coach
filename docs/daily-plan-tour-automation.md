# Daily Plan navigation tour — COA-9830 / COA-9784

Source cases: [COA-9916–COA-9931](https://the-coach.atlassian.net/browse/COA-9913),
from the chat [«Написать тест-кейсы для COA-9740»](codex://threads/01a2370a-0588-7eb3-8584-115ee63dbe50).
The latest 08.12.2026 hit-area clarification is included. COA-9740/9739 rename
Stage → Day; they do not introduce continuous numbering. The tour has its own
Android/iOS requirements, COA-9830/9784.

## Implementation

`tests.DailyPlanTourTests` contains scenarios for all 16 source cases. The runner
selects one method and one variant per invocation. This is implemented scenario
logic, **not a claim that all 16 cases have passed on devices**.

The common Page Object keeps Android and iOS behavior explicit. Android 1.46.3's
popover text is missing from the captured UIA trees, so it reuses the existing
`read_android_questionnaire_text.swift` Vision reader for popover text/taps.
Ordinary Android controls retain observed resource IDs. iOS uses observed native
labels; dimmed header hit areas use their actual element bounds. No production
code, existing tests, login/recovery defaults or shared locators were modified.
The existing iOS Coach Flow exposes its strict legacy walkthrough closer for
explicit account setup; existing login/recovery callers retain their behavior.
Ordinary switching uses scoped build-specific header adapters while reusing
the existing saved-program chooser and first-switch confirmation helpers.

`read_daily_plan_tour.py` reuses the existing session, build, identity, program
state and active-plan readers. It performs preprod GETs only. SDK UID, API UID,
activated flag, installed version and build are checked. Before/after checks
include program roles, active program, per-program progress, achievements,
activities, completion and unlock state. Tokens and emails are not exported.

The local analytics collector arms before launch, excludes baseline/old events
and other users, and stores event names/timestamps/fingerprints plus hashed
content identities only. Assertions check exact names, order and multiplicity
of the documented shown/action path, the selected final action, absence of
SwitchBack events and successful action events inside blocked-tap intervals.
Unspecified SDK metadata such as ClosedWithoutSwitch remains in the raw trace;
it is not treated as a missing/extra documented UI action. Unknown shown/tapped
events still fail. Local SDK queue evidence
does **not** prove that Amplitude ingested events: server delivery still needs
a separate check in the relevant Amplitude project.

## Case variants and prerequisites

| Case | Implemented scenario | Additional setup / limits |
|---|---|---|
| COA-9916 | First hint, text/counter/action, background ignored, state retained | Eligible ON account before any tracked item opens. Visual spotlight accuracy remains a visual check. |
| COA-9917 | ON + ineligible; independent tracked lesson/Kegel opening; combined-denial smoke | Run lesson and Kegel independently using `--check tracked-open`. That variant needs eligible OFF plus `tracked.item`, `tracked.ready`, `tracked.close`, `daily.ready`. Combined-denial smoke is not the isolated ON case. |
| COA-9918 | Eligible OFF, ordinary program/module/day navigation and restoration | `switch.id`, `switch.confirmation`, `switch.content.ready`, `modules.ready`, `modules.close`, `next.day.ready`. Source day must have an accessible next day. |
| COA-9919 | Selector name, chevron, hint body and OPEN | Four independent runs with `--entry name/arrow/body/button`; saved B must be visible. |
| COA-9920 | Sheet background blocked; body/button continue | Independent runs with `--action body/button`. |
| COA-9921 | Selecting B blocked; A and both programs' state retained | Saved B must be visible. |
| COA-9922 | Repeated program/module/day/tab taps blocked; body/button progression | Current subset covers B, module, both day arrows and Explore. Add-program, lesson-card blocking and measured shake animation are not yet automated. |
| COA-9923 | Ordinary switch A → B → A after closing the tour | Same switch fixture keys as COA-9918. Confirmation follows the reviewed ordinary flow, not a tour-specific confirmation. |
| COA-9924 | Module hint → days directly; module row blocked | Applicable only to a reviewed program/build with `module.step=true`. No Modules list is expected during the tour. |
| COA-9925 | Both day arrows blocked; body/FINISH opens final; state retained | Independent body/button runs. |
| COA-9926 | Required final text and X; no automatic lesson or progress | No assertion about replay after closing X: the requirement is unresolved. Illustration/confetti are not verified by text checks. |
| COA-9927 | Final CTA opens the first content item; no completion; backend lessons revoke eligibility | Exact `lesson.ready` and `daily.ready`. Android client videos additionally require the fresh ProgramVideoPlay item-name hash and LessonOpen nested lesson-ID hash from the pre-action API response. A client video with empty top-level backend lesson_id does not imply eligibility=false. Unknown first content fails CTA preparation without narrowing other cases. iOS retains the existing unfinished-lesson exit/confirmation helper. |
| COA-9928 | Notification order against a reviewed OFF baseline; no overlapping future notifications | Same platform/build/account conditions; `notifications.count`, ordered `notification.N.ready/action`, `daily.ready`. Run equivalent ON and OFF profiles independently; account setup/email entry must already be executable through those reviewed actions. |
| COA-9929 | Reviewed strings and body/button flow, controls reachable | Separate reviewed fixture and prepared device for every locale/text-size combination. `text.first/programs/module/days/completion.0/1/2/3` override title/body/counter/action. Pixel clipping, spotlight geometry and shake animation remain visual checks. |
| COA-9930 | Fresh local SDK sequence and blocked-action windows, start/close branches | Independent `--final start/close` runs. Start needs `lesson.ready`. Account must have SDK queue access; backend Amplitude ingestion is separate. |
| COA-9931 | Typeform opening preserves eligibility | Eligible OFF; real `typeform.item`, `typeform.ready`, `typeform.close`. Follow with COA-9916 on the same still-eligible account assigned ON. Android card availability is still a fixture blocker in the source run. |

All selector keys use the existing `id:` / `xpath:` format. Missing observed
selectors or state fail explicitly; there are no `@Ignore`, retries or known-bug
PASS exceptions. Fill the additional keys from the actual screen/build; do not
invent IDs or substitute another platform's fixture.

## Known defects retained as failing expectations

Checked in Jira on 08.12.2026:

| Defect | State | Affected checks |
|---|---|---|
| [COA-9944](https://the-coach.atlassian.net/browse/COA-9944) | Ready For Development | iOS selector chevron. The source chat also reproduced name/chevron failures on Him #3651 and Her #3653. |
| [COA-9945](https://the-coach.atlassian.net/browse/COA-9945) | Ready For Development | iOS Him background incorrectly dismisses My programs. |
| [COA-9946](https://the-coach.atlassian.net/browse/COA-9946) | Ready For Development | New iOS Her profile can start at 3 of 3. It must not be accepted as FIRST. |
| [COA-9947](https://the-coach.atlassian.net/browse/COA-9947) | Backlog | Android emits aliases instead of NavigationTour events. Aliases are not accepted. |
| [COA-9948](https://the-coach.atlassian.net/browse/COA-9948) | Backlog | Android final description differs from the required copy. |

Other open linked issues remain in TO RELEASE: Android COA-9933/9934/9936
(blocked switching, selector title and final X) no longer reproduce in the
reviewed build 363. iOS Him COA-9940/9942 (day arrow and sheet counter) do not
reproduce in build 3651. COA-9941 (Her tooltip overlaps the day label) did not
reproduce in the manually reviewed native-first screenshot on Her #3653:
Day 1 of 35 remains visible above the hint. Other text sizes were not checked;
text presence alone cannot close visual coverage. Jira status alone is not proof
of behavior on the installed build.

COA-9935's older expectation to open Modules conflicts with the updated cases;
the current tour advances directly from the module hint to days. The iOS
`Day 1 of 60` value in the sample fixture is an **observed baseline locator** for
tour preservation, not an expected renumbering contract; COA-9943 belongs to the
separate Stage → Day checks.

## Running

Use a prepared QA account with A active and B saved, an installed reviewed
preprod build and an Appium server. Keep UID in `COACH_TOUR_UID`; do not put
credentials into properties or commands. The runner acquires the established
device/account locks, Appium/driver/MJPEG ports and a checkout Maven lock. It
attaches with `noReset=true`, `fullReset=false`, no app path and no automatic
permission handling; cleanup preserves the prepared session.

The sample Him/Her properties contain only the observed EN core UI contract. Copy
and review them for the actual baseline; additional scenario keys above must be
supplied separately. The samples do not prepare accounts, toggle flags, restore
eligibility or grant subscriptions. Each entry/action/final variant needs its
own prepared initial state. A completed tour's replay policy must not be assumed
as a fixture reset mechanism.

New accounts are created explicitly by `scripts/prepare_daily_plan_tour.py
--create-account` using the existing native questionnaire and email/OTP flow.
Each unique QA alias and its UID-bound record are stored in macOS Keychain under
`the-coach-daily-plan-tour-accounts`; the output `account.json` contains only its
record reference and identity hash. Supply the app, device, leased ports, goal
and a unique output directory. `--no-secondary` preserves a one-program baseline;
otherwise the new zero-progress profile receives the catalog's observed Sex Is
a Skill program. Program selection is committed before switching tests. This
helper never opens content, grants a subscription or resets server eligibility.
Before iOS account setup it launches without tour arguments, so a preceding
`--ios-first-visit` run cannot force the standard onboarding carousel to replay.

On an existing installation, a new account can inherit local completed-tour
preferences. First-visit preparation must be separate from scenario assertions:
save original values, stop the app, change only reviewed tour keys, verify the
write, and restore the saved keys after the batch. Android uses its dedicated
tour datastore. On these iOS builds the observed keys are
`dailyPlanOnboardingShownKey=false`, `needShowProgramSelectorTooltip=true`,
`hasConfirmedFirstProgramSwitch=false` and the applicable
`needShowNavigationTourStep1aTooltip`, `needShowNavigationTourStep1bTooltip`,
`needShowNavigationTourModuleNameTooltip`, `needShowNavigationTourDaysTooltip`
and `needShowNavigationTourCompletionPopup` flags, all set to true.
The source chat's first-visit launch argument is available through the opt-in
`--ios-first-visit`: it reopens iOS with `-dailyPlanOnboardingShownKey NO`, while
individual hint preferences remain mutable. Android rejects this option.
Ordinary iOS `--reopen` explicitly passes empty launch arguments to clear a
preceding first-visit override. Early prepared runs used the opt-in override;
later Her entry, repeated-tap, switching, EN, analytics and CTA checks used only
the mutable stored flags. The natural first Her display was captured before
either preparation mode and remains an independent failing result.
Record these local preconditions with each variant; they do not establish
automatic replay behavior after finishing or closing the tour.

Outside the notification-order case (COA-9928), identified startup subscription
offers are closed for eligible, ineligible and OFF profiles. Tour hints remain
stop markers. This setup does not finish or dismiss an unexpected tour.

Android first:

```bash
appium --port 4733 --base-path /
python3 scripts/run_daily_plan_tour.py --case COA-9919 --entry arrow \
  --platform android --device RF8RC1A0REN --app com.vamapps.thecoach \
  --fixture src/test/resources/daily-plan-tour/android-him-363.properties \
  --appium-url http://127.0.0.1:4733 --driver-port 8233 --mjpeg-port 9233
```

iOS afterwards, on its separately prepared profile. For an already running
XCTest WDA, forward its actual remote port (the checked prebuilt runner uses
8159) to the leased local port and use `--wda-url`. This avoids terminating the
external runner through the generic helper's `usePreinstalledWDA` setting:

```bash
iproxy -u 00008030-000929442E01802E 8134 8159
appium --port 4734 --base-path /
python3 scripts/run_daily_plan_tour.py --case COA-9919 --entry arrow \
  --platform ios --device 00008030-000929442E01802E \
  --app com.vamapps.preprod.The-Coach \
  --fixture src/test/resources/daily-plan-tour/ios-him-3651.properties \
  --appium-url http://127.0.0.1:4734 --driver-port 8134 --mjpeg-port 9134 \
  --wda-url http://127.0.0.1:8134
```

Appium/WDA must support the selected remote port. Without `--wda-url`, the
general physical preprod attach helper is reused. External-WDA capabilities
are confined to this suite; the existing helper and other platform defaults
are unchanged. A bootstrap failure is an environment failure, not a failed tour
expectation.

Results go to `target/tour-runs/<platform>/<app>/<case>-<variant>-<UTC run>/`.
The runner records revision, dirty working-tree fingerprint, fixture hash,
variant, command outcome and fresh Allure/Surefire/screenshots/source logs.
Keep failed-run directories; a later run gets a new directory.

Device-free checks:

```bash
mvn -q -Punit-contracts -Dtest=tests.DailyPlanTourContractUnitTests test
python3 -m unittest discover -s scripts -p test_daily_plan_tour.py -v
```

The small XML/OCR fixtures under `contracts/` are redacted excerpts of the source
chat's 08.12.2026 iOS Him #3651, Her #3653 and Android 1.46.3 (363) evidence, not live runs.
The Android OCR sample preserves the actually recognized compact `1of3` and
split description lines. These checks validate the oracles and locators only.

## Initial validation

- Compilation: `mvn -q -DskipTests test-compile` passed.
- Native/OCR/state contracts: 15 passed, no skips, including foreground sheet
  state, iOS startup prompts and a neutral first-step background tap.
- Existing MobilePlatformCompatibilityUnitTests: 9 passed, no skips.
- Existing IOSDailyLessonLocatorUnitTests: 14 passed, including unfinished Quit,
  already open confirmation and direct return. Existing IOSAuthorizationDestinationUnitTests: 25 passed. Total targeted Java
  checks: 63, including preservation of every navigation-tour step while the
  explicit account walkthrough adapter is called.
- Python evidence/runner checks: 9 passed, including a dedicated marker input
  stream that cannot be consumed by child ADB/devicectl commands.
- Android Samsung A32 / Android 13 / 1.46.3 (363): combined-denial smoke passed,
  1 test, no skips; both activated tour flag and server eligibility were false.
  Source account/progress/config were retained. This does not validate the
  isolated ON+ineligible branch or eligible OFF/ON behavior.
- iOS Him #3651 and Her #3653 / iPhone 11 / iOS 18.0.1: ON+ineligible branch
  COA-9917 passed on each app, 1 test each, no skips. Active plan, progress,
  completion and config were retained.
- Two initial Him runs failed during driver creation, before the scenario:
  preinstalled WDA startup timeout (60000 ms), then ECONNRESET when that mode
  terminated the externally started XCTest runner. The scoped external-WDA
  mode resolved the environment issue. Original failed-run evidence remains
  under `target/tour-runs/ios/com.vamapps.preprod.The-Coach/`.
- Positive Android Him / Samsung A32 / Android 13 / 1.46.3 (363), on a new
  confirmed zero-progress account: **14 PASS / 4 FAIL out of 18 variants**.
  COA-9926 and COA-9929 fail the final copy contract (COA-9948); COA-9930 fails
  exact NavigationTour event names (COA-9947). COA-9927 opens the first video
  asset and retains zero progress, but eligibility remains true after returning
  to Daily Plan. That tracking/applicability discrepancy is separate from the
  five known bugs above. The API item has an empty `lesson_id`; fresh SDK
  ProgramVideoPlay content identity matches the first API asset.
- Android local cohort keys, fetch settings and tour preferences were restored
  and verified after the batch. No server Remote Config was changed.
- Positive iOS Him / iPhone 11 / iOS 18.0.1 / 1.16.0 (3651): **11 PASS /
  7 FAIL out of 18 variants**, including clean reruns of switching and the final
  CTA after scoped helper fixes. Five failures match selector hit-area/backdrop
  symptoms (COA-9944/9945). COA-9922 exposes an Explore escape from the day hint.
  COA-9930 receives all required names plus undocumented
  `NavigationTourClosedWithoutSwitch`: the strict-sequence failure needs iOS
  analytics-contract clarification, not automatic attribution to Android
  COA-9947. The first lesson opens, unfinished Quit returns to Daily Plan,
  eligibility becomes false and all progress remains zero.
- Positive iOS runs and their per-variant outcomes are recorded separately in
  `target/tour-positive-20261208/report.md`; each app uses its own newly confirmed
  account. The current batch is not a full matrix of notification order,
  Typeform, locale/font sizes or visual effects.
- Positive iOS Her / iPhone 11 / iOS 18.0.1 / 2.3.0 (3653): **7 PASS /
  10 FAIL out of 17 variants**, including the natural first display with only
  program A. That first display starts at 3 of 3 (COA-9946). Prepared A+B runs
  reproduce the name/chevron and sheet-background symptoms, the Explore escape,
  and the extra ClosedWithoutSwitch event. After final X and ordinary selection
  of B, the days hint reappears and blocks return; a repeat without the launch
  override behaves the same. The final CTA opens the exact configured lesson
  and revokes eligibility without completing content, but exiting the lesson
  again displays 3 of 3 over Daily Plan. That return-stage failure remains FAIL;
  the test does not dismiss the unexpected tour to manufacture a pass.
- After explicit empty arguments were added to scoped iOS reopening, the
  15 tour contracts and 9 MobilePlatformCompatibilityUnitTests passed again
  (24 checks, no skips).
- A final Him COA-9917 check passed on the new ineligible profile after native
  cold launch with empty arguments and explicit dismissal of the ordinary
  paywall/special offer. The runner then attached without reopening. Its first
  attempt, blocked by the special offer before reaching Today, is preserved
  separately as a setup failure; it is outside the positive-variant totals.
- A read-only Amplitude check for the new Android profile found the legacy
  ToolTipDailyTour/DailyTourFinishShown names and no NavigationTour names in
  its daily bucket. Daily counts do not establish the order of a single run.
  iOS delivery remains unconfirmed: the all-events positive control returned
  zero, and checking the project binding then required connector
  reauthentication. Local SDK traces remain separate evidence.
- iOS local preferences were restored and verified (9 Him keys, 7 Her keys);
  both apps were stopped, eligibility was not reset, and lessons/exercises/
  streak remained zero. Owned Appium/WDA/proxy processes were stopped and
  the reserved local ports no longer accepted connections.
- No full regression, commits, push, PR or merge was performed.

Base revision: `15107a346164c4836607c61fa8383d2b6763480b`. Every native run's
`run.json` records its own dirty working-tree fingerprint, selected command,
fixture hash and exact app/platform. The final unit checks include the later
Her contract without a module header. The manual visual checks and the additional
case prerequisites listed above remain open; negative UI runs do not close them.

## Follow-up triage (09.12.2026)

The initial 53-variant report is immutable. Follow-up evidence is separate under
`target/tour-triage-20261209/`; its run directories retain each source fingerprint.

- Android #363: COA-9927 now passes with the first Daily item name and nested
  video lesson ID both verified from fresh SDK events. The earlier unconditional
  eligibility=false assertion was inapplicable to this client intro video.
  COA-9917's separate tracked-opening assertion remains strict.
- COA-9922 passes again on Android. COA-9930 remains FAIL for known COA-9947:
  none of the required NavigationTour names is emitted; aliases are rejected.
- The first follow-up CTA identity check incorrectly compared the SDK Daily
  item name with the API asset ID. That failed run is preserved. The corrected
  mapping verifies both ProgramVideoPlay.content_id = questions[0].name and
  LessonOpen.lesson_id = coach_video.lesson_id, using hashes only.
- Current device-free checks: 21 tour contracts, 25 authorization contracts,
  14 iOS unfinished-lesson contracts and 9 platform compatibility contracts:
  69 PASS, no skips. Python evidence/runner checks: 13 PASS.
- The iOS state reader now captures only the reviewed boolean tour preferences;
  the runner also records final preferences after a failure. They are diagnostic
  evidence and are not changed by assertions or used to dismiss a failing UI.
- After the user enabled UI Automation and unlocked the iPhone, WDA started.
  The two earlier bootstrap timeouts remain environment evidence; they are
  outside the resumed scenario totals. Him ran first, then Her, with separate
  new confirmed QA accounts and evidence directories. No executable test source
  changed during this continuation.
- iOS Him 1.16.0 (3651): **4 PASS / 1 FAIL / 0 SKIP**. COA-9930 (final close),
  COA-9927 (exact first backend lesson and unfinished return), and COA-9917 on
  both the old and new ineligible profiles passed. COA-9922 still fails: tapping
  Explore escapes the DAYS overlay; the UI source shows Explore selected.
- iOS Her 2.3.0 (3653): **3 PASS / 4 FAIL / 0 SKIP**. COA-9930 and both
  ineligible cold-launch COA-9917 checks passed. Natural first display on the
  new A+B profile still starts at 3 of 3 (known COA-9946). Prepared COA-9922
  reproduces the Explore escape. COA-9923 selects B in the API but a repeated
  3 of 3 overlay blocks ordinary navigation after final X; replay policy after
  X remains unspecified. COA-9927 opens The Basics of Sexual Desire, revokes
  eligibility and retains zero API progress, then fails because the same overlay
  covers Daily Plan on unfinished return. The unexpected hints are not dismissed.
- COA-9930's corrected oracle passed on both live apps: 10 documented events
  for Him and 8 for Her, in order with correct multiplicity; no SwitchBack or
  successful actions in blocked intervals. ClosedWithoutSwitch remains visible
  as additional metadata. These are local SDK results, not Amplitude delivery.
- Read-only Her traces retain hasCompletedFirstDailyItemEver=true throughout.
  Days/Completion flags become false before the repeat overlay; persisted flags
  do not establish the UI state in memory. The older Her snapshot did not collect
  the Ever key, so its omission cannot justify changing the current native value.
  All runs use ordinary cold reopening with empty launch arguments, without
  `--ios-first-visit`. Local first-visit preparation is recorded separately from
  the natural first-display and ineligible checks; backend eligibility was not reset.
- Resumed run details, primary errors, screenshots, UI sources, SDK traces,
  fixture/source fingerprints and cleanup are in
  `target/tour-triage-20261209/ios-resume-20261209T044108Z/report.md`.
  This targeted rerun does not replace the original 53-variant matrix or prove
  other known bugs fixed. Shared changes have now been exercised on Android,
  iOS Him and iOS Her; the remaining application failures are preserved.
