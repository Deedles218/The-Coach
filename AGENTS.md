# Mobile automation project rules

## Repository freshness and Git safety

- At the start of a new code-change task, when resuming after a long break,
  and before preparing a PR, inspect the repository root, current branch
  (including detached HEAD), worktrees, and staged/unstaged/untracked changes.
  Run `git fetch origin` before choosing a base or claiming the checkout is current.
- If fetch fails, report that remote freshness is unverified. Do not apply
  automatic updates using stale remote-tracking refs.
- After fetch, compare the current HEAD with `origin/main` and, if configured,
  the current branch's upstream. Distinguish remote-tracking refs, local branches,
  and the files actually checked out; report any ahead/behind commits.
- Automatically fast-forward only an already checked-out `main`, and only when
  the index and working tree are clean (including untracked files), no Git
  operation is in progress, HEAD is an ancestor of `origin/main`, and no other
  active chat is using that checkout. If exclusive use cannot be confirmed,
  report the proposed update instead of applying it. Use only
  `git merge --ff-only --no-overwrite-ignore origin/main`; never overwrite ignored files.
- With local changes, divergent history, a feature branch, or detached HEAD,
  limit automatic synchronization to fetch and a status report. Merge, rebase,
  switching branches, or restoring local changes requires a task that explicitly
  authorizes that operation.
- Start new independent implementation tasks on a `codex/...` branch based on
  freshly fetched `origin/main`, unless continuing a specified branch or PR.
  Use a separate worktree for parallel tasks; reuse a suitable task-owned worktree
  when available. Do not move an existing task or its changes without a request.
- Never switch branches in another active chat's checkout or move a branch
  checked out in another worktree. Do not automatically stash/pop, reset/clean,
  force-push, or delete backups; these operations require explicit authorization.
- Commit, push, open a PR, and merge into remote `main` only when requested.
- Git synchronization alone never authorizes running tests, starting apps or
  devices, reinstalling/resetting apps, or changing test accounts or their progress.

## Test architecture

- Follow the existing Page Object / Screen Object architecture.
- Reuse existing fixtures, helpers, drivers, waits, and test-data utilities.
- Do not duplicate existing functionality.
- Keep tests independent and deterministic.
- Avoid hard-coded sleeps.
- Use the project's existing explicit wait strategy.
- Do not change production application code unless explicitly requested.

## Existing tests

- Never delete existing tests.
- Never disable or skip existing tests to make a run pass.
- Preserve existing test behavior unless the task explicitly changes it.

## iOS / Android

Before adding platform-specific logic:
1. Check whether an abstraction already exists.
2. Share behavior only where the verified Android and iOS contracts agree.
3. Add platform branching only where behavior genuinely differs.

### Preserve the other platform's contract

- Before editing, classify the change as Android-only, iOS-only, or shared.
  Inspect both platforms' callers, factories, overrides, fixtures, and relevant
  tests for every affected shared method. A platform-specific task or class name
  does not prove that a helper has only one platform as a consumer.
- Treat base test classes, driver configuration, account/session helpers, shared
  Page Objects, test classes, runners, and fixture loaders as shared unless their
  consumers prove otherwise. State which behavior each platform must retain.
- Put a platform-only fix in the existing platform implementation or adapter.
  Reuse the common scenario and assertions. Where no adapter exists, make the
  platform distinction explicit and preserve the other branch's behavior.
  Do not duplicate an entire suite to avoid inspecting a shared dependency.
- Do not change the other platform's defaults, login/recovery behavior, reset or
  cleanup policy, navigation expectations, locators, or test data as a side effect
  of making the requested platform pass. A genuinely shared behavior change must
  have requirements and validation for both platforms.
- Never replace a shared file with an older copy from another worktree or branch.
  During an authorized integration, preserve both platforms' changes when resolving
  conflicts; do not accept an entire shared file with `ours` or `theirs` without
  reviewing the lost changes. A conflict-free Git merge is not proof of behavioral
  compatibility.

### Verify shared changes on both platforms before merging

- Run the smallest relevant unit/contract checks for both platform branches when
  executable shared code changes. Preserve or add meaningful coverage of the
  behavior that must remain unchanged on the other platform.
- If a shared change affects UI flow, authentication, setup/teardown, recovery,
  or driver behavior, also run the affected scenario on Android and iOS against
  suitable builds and data. Use targeted scenarios; a full regression is not
  automatically required.
- If the other platform cannot be checked, record the exact validation gap and
  keep the shared change out of `main` until verified, unless the user explicitly
  accepts that documented gap. A request to fix Android or iOS alone does not
  waive verification of the other platform.
- Before publication, review the final diff against freshly fetched `origin/main`
  for unintended changes to either platform. Record the source revision (and a
  working-tree fingerprint when dirty), builds, commands, and results per platform
  in the PR. One platform's passing run does not validate the other; absent CI
  checks and known-bug continuation runs are not passing compatibility checks.
- Documentation-only changes require consistency and diff checks, not device runs.

### Isolate parallel development, test state, and evidence

- Parallel Android and iOS work must use separate worktrees and build/output
  directories. Never edit or synchronize sources into another active task's
  checkout, or run concurrent Maven processes in the same working directory.
- Before a state-changing run, reserve its device, Appium session/ports, and QA
  account for that run. Use distinct accounts or an exclusive lease when runs can
  change the same progress, subscription, email, or program selection. Separate
  worktrees alone do not isolate a shared backend account.
- Bind fixtures to platform, app variant, environment, and required account state.
  Do not substitute Android data or expectations for iOS, or vice versa, without
  validating the contract. Do not overwrite another run's account record or state.
- Keep logs, screenshots, page sources, and reports separate by platform, variant,
  build, test, and run. Preserve the original failure and source revision; cleanup
  or a later rerun must not replace another platform's or an earlier run's evidence.

### QA profile snapshots (COA-9950)

- On both iOS and Android, use COA-9950 on **prod and preprod** for
  dedicated QA profiles. The same accounts can be used on either backend.
  Reserve the shared profile exclusively across devices and environments.
  COA-9950 is hosted on preprod even for a production app. Verify the same
  backend user ID on both hosts before any QA write for a production build.
- Reuse `AccountUserDataSnapshot` and `scripts/qa_userdata_snapshot.py`.
  Verify the installed app, environment and signed-in QA identity, save once
  before changing user data, and restore the same snapshot even on failure.
  Recover a pending snapshot before saving again. See `docs/test-accounts.md`.
- COA-9950 restores the user document only. Daily Plans, workout history,
  AI chats and local app state require separate checks. This permission
  covers QA save/restore only and does not authorize payments, real user
  accounts or other production writes. Keep credentials out of the repository
  and reports.

## Test failures

For a failing test, determine whether the likely source is:

- application behavior;
- locator;
- synchronization/wait;
- test data;
- environment;
- driver/Appium;
- platform-specific behavior;
- test implementation.

Do not immediately rewrite the test just because it failed.

## Test execution

Run targeted tests first.

Prefer:
single test
→ affected test class/suite
→ affected feature suite
→ full regression only when justified.

## Reporting

For a failed run, report:

- failed test;
- failure stage;
- relevant error;
- likely cause;
- evidence;
- whether the failure is product/test/environment related;
- recommended next investigation step.
