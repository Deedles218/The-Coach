# iOS program regression

These scenarios use a physical iPhone and an installed Him or Her **preprod** build. Reserve the phone, Appium/WDA ports and dedicated QA profile for each run. Pass `-Dplatform=ios`, `-Dios.udid`, `-Dios.bundleId` and `-Dappium.url` to Maven. Set `ios.wdaLocalPort` and `ios.mjpegServerPort` to the reserved ports when using a preinstalled WDA. Use a new local output directory for each run. Screenshots, backend observations and profile checkpoints belong in private run artifacts.

## Purchased onboarding

Use a confirmed paid QA profile for the selected variant. Supply its email and current code through `COACH_EXISTING_PROGRESS_EMAIL` and `COACH_EXISTING_PROGRESS_OTP`. The fresh-login method signs out of the current app profile, then uses the local first-visit launch argument. Use an installation reserved for these profiles. It captures the recommendation, program picker and Learn More page. The expected ID and display title come from the purchase fixture. A missing card fails the test after capturing the catalog.

Run `tests.PurchasedOnboardingScreenshotsTests#loginFreshPurchasedAccountAndCapture` with `-Dcoach.purchaseOnboarding.program`, `-Dcoach.purchaseOnboarding.title` and optionally `-Dcoach.purchaseOnboarding.output`. Select a single method with Maven's `-Dtest`. The other methods support an interactive OTP step or resuming an already authenticated first visit. Resuming binds the active installation to `COACH_PROGRAM_SELECTION_UID`.

A separate API cross-check can verify paid entitlement, the catalog ID and the recommendation. Supply the QA-issued ID token for the same profile through `COACH_IOS_QA_ID_TOKEN` and the expected UID through `COACH_PROGRAM_SELECTION_UID`. The observer checks installed bundle/build and profile ownership. Keep the token in the private runner environment.

## Final program day

Use dedicated completion profiles with `COACH_PROGRAM_COMPLETION_EMAIL`, `COACH_PROGRAM_COMPLETION_UID` and `COACH_IOS_QA_ID_TOKEN`. Select the program and advance the dedicated profile to its final day through the preprod QA day-preparation tool. Reserve a separate profile or restore its documented starting state before changing programs. Set `COACH_COMPLETION_ALLOW_PREPARATION=1` only for a run authorized to change that profile's program selection or reset its progress.

Generate an inventory for the same build, variant and profile. Supply its path using `coach.completion.inventory` and select one program with `coach.completion.program`.

```sh
python3 scripts/program_completion_fixture.py inventory --device "$IOS_UDID" \
  --bundle "$IOS_BUNDLE_ID" --output target/completion-inventory.json
mvn -B -ntp -Dtest=tests.ProgramCompletionTests -Dplatform=ios \
  -Dios.udid="$IOS_UDID" -Dios.bundleId="$IOS_BUNDLE_ID" -Dappium.url="$APPIUM_URL" \
  -Dcoach.completion.inventory=target/completion-inventory.json -Dcoach.completion.program="$PROGRAM_ID" test
```

The test verifies the final-day state before completing a native lesson or practice, then checks the active program, day, visible content and progress before and after cold restart. For the four core continuations the same-day observation stays on the final day. The calendar scenario checks the successor on the next date. S-Mastery uses its designated final activity and the immediate continuation. The last check reads whether the source activity was completed. The explicit fixture reset is a separate preparation command.

## Real calendar rollover

Use `tests.IOSProgramCalendarScenarios` with `COACH_PROGRAM_SELECTION_CASE=COA-9583`, a dedicated `COACH_PROGRAM_SELECTION_UID`, its confirmed `COACH_PROGRAM_SELECTION_EMAIL` and `COACH_IOS_QA_ID_TOKEN`. Set `coach.calendar.build` to the installed build number and `coach.calendar.checkpoint` to a private file path. Recording creates a new checkpoint. Verification reuses that file and the same profile, build and device timezone.

For a postponed practice, pass `coach.calendar.actionId` to `recordPostponedPracticeBeforeCalendarDay`. After the real date change run `verifyPostponedPracticeAfterCalendarDay`. Use `postponeCatchUpAgain` to check the second move through the native UI. For completion, pair `recordCompletedProgramBeforeCalendarDay` with `verifyCompletedProgramAfterCalendarDay`. For Keep It Hard with multiple programs, supply the approved continuation policy via `coach.calendar.keepHardContinuation`.

These preprod suites use COA-9950 by default. The calendar snapshot is
captured after the first verified observation, preserving the prepared
state for the real date change. The repeat postponement is restored after
its UI assertions.

## Recorded device results

| Run | Result |
| --- | --- |
| Final-day completion, 27 Nov 2026, Him 3623 and Her 3625 | 12 of 16 passed. Last Longer, Path to Desire and Menopause changed the active program while Today retained stale content. Keep It Hard remained on day 60. This historical run expected an immediate transition; the next-date check is separate. |
| Purchased onboarding, 30 Nov 2026, Him 3627 and Her 3629 | Both S-Mastery profiles and male Sensual Massage opened the expected program. The paid female massage program was absent from both the UI and the API catalog. |
| Fresh purchased onboarding, 30 Nov 2026, Him 3634 on iPhone 11 | The paid Sensual Massage profile showed the program in the native picker and opened Learn More. Five screenshots were saved in the private run directory. |
| Calendar rollover, 26–28 Nov 2026 | Both postponed practices arrived on day 8, and the second move was observed. Verification of their arrival on day 9 was blocked after the original profile state changed. |
| Fix retest, Him 3631 and Her 3633 | COA-9881, COA-9879 and COA-9883 passed on their applicable variants. |

The dated calendar and retest reports include the original build-specific observations and open questions. [Calendar report](ios-calendar-regression-2026-11-26.md) · [November 30 retest](ios-9881-9879-9883-retest-2026-11-30.md)
