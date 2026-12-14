# Quickstart: Validating the CI Pipeline

**Feature**: `004-github-ci-pipeline` | **Date**: 2026-12-14

How to verify the pipeline end to end once implemented (Phase 2). This is a
validation guide, not implementation code. Each step maps to a requirement
or success criterion.

## 0. Prerequisites

- Repo hosted on GitHub with Actions enabled; you have push access to the
  target branch (or a fork you can push to).
- The implementation task produced `.github/workflows/ci.yml` (contract:
  contracts/ci-workflow.md).

## 1. Local sanity check (before pushing)

- Parse the YAML (e.g. `python3 -c "import yaml,sys; yaml.safe_load(open('.github/workflows/ci.yml'))"`)
  and eyeball against the contract C1–C6:
  - triggers = push:main + pull_request only,
  - two jobs (`macos`, `windows`), `timeout-minutes: 15`,
  - setup-java temurin 25, `./gradlew build`,
  - per-platform packaging step with output existence check,
  - artifact names unique per job,
  - no `secrets.` anywhere.

## 2. Happy path — green run (FR-001..FR-004, SC-001)

1. Commit the workflow on a working branch and push.
2. Open the Actions tab: the run appears for both jobs in parallel.
3. Expected: both jobs green; the run shows two check entries on the push
   (FR-006).
4. Download the artifacts from the run page: expect
   `pairing-timer-jar-macos` and `pairing-timer-jar-windows`, each
   containing `PairingTimer.jar` (FR-004, SC-002).
5. Spot-check the jar: `unzip -l PairingTimer.jar | head` and confirm
   `Main-Class: de.itoast.pairingtimer.App` in the manifest
   (`unzip -p PairingTimer.jar META-INF/MANIFEST.MF`).
6. Confirm the macOS job log shows `current/PairingTimer/PairingTimer.app`
   created and the Windows job shows `PairingTimer.exe` (FR-005, SC-004).

## 3. Negative path — failing test (FR-002, SC-002)

1. On a scratch branch, add a deliberately failing JUnit test under
   `src/test/java/`.
2. Push; expect both jobs to FAIL at the `./gradlew build` step with the
   test report in the log.
3. Confirm **no artifacts** are downloadable from that run.
4. Revert the test.

## 4. Negative path — broken build (FR-003, SC-002)

1. On a scratch branch, introduce a compile error in `src/main/java/`.
2. Push; expect the jobs to fail at compilation, no artifacts produced.
3. Revert the error.

## 5. Negative path — packaging regression (FR-005, SC-004)

1. Temporarily break one packaging path (e.g. rename the expected output
   or inject a failing jpackage input on the corresponding job) — or
   simulate by checking the existence-check logic catches a missing file:
   run the packaging step manually in the job log context.
2. Expect: the affected platform's job fails; the other platform's job is
   unaffected; the run is overall failure.
3. This validates the per-platform independence required by the spec edge
   case.

## 6. Concurrency — superseded runs (FR-008)

1. Push two commits to the same branch in quick succession.
2. Expect: the second run starts; the first is cancelled (status
   `cancelled`) — check the Actions tab.

## 7. Pull request feedback (FR-001, FR-006)

1. Open a PR from the scratch branch targeting `main`.
2. Expect: the same checks appear on the PR page; both jobs run.
3. If you have fork-PR access, confirm a fork PR also runs with no secret
   errors (FR-007) — default token suffices.

## 8. Runtime budget (SC-003)

- Record the total run duration from the Actions tab; target < 15 minutes.
- The 15-minute `timeout-minutes` is the hard ceiling: a hung job is killed
  and reported as failure (FR-009).

## 9. Clean-up

- Delete scratch branches; confirm `main` history is unaffected by negative
  tests (they ran on scratch branches only).

## Pass criteria (maps to SC-001..SC-005)

- [ ] SC-001: pushes/PRs to main always trigger a run.
- [ ] SC-002: failing test/build ⇒ red, no artifact.
- [ ] SC-003: run completes < 15 min.
- [ ] SC-004: platform packaging regressions caught per-platform.
- [ ] SC-005: zero secrets, zero manual intervention.
