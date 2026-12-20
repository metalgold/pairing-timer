# Contract: CI Workflow (`.github/workflows/ci.yml`) — Multiplatform

**Feature**: `005-multiplatform-builds` | **Date**: 2026-12-15
**Status**: Binding contract for Phase 2 implementation (tasks.md) and review.

This contract defines what the workflow file MUST provide. It is the "interface"
between the repository and GitHub Actions, and between the CI and the Gradle
build. It **extends** the feature-004 contract (which the implemented workflow
only partially honored — see research.md R9): this version adds the Linux job
and the per-platform packaging + artifact-upload behavior for all three jobs.

## C1. File & identity

- Path: `.github/workflows/ci.yml` (FR-010: versioned in-repo).
- Workflow `name`: `CI` (unchanged; display name only).
- Single file; no reusable workflows, no composite actions, no matrix strategy.

## C2. Triggers (FR-001) — unchanged

```yaml
on:
  push:
    branches: [master]   # repo default branch is master (documented deviation from 004 contract C2)
  pull_request:
```

- `pull_request` fires for PRs targeting the default branch.
- No other events (no schedule, no workflow_dispatch).

## C3. Concurrency (FR-008) — unchanged

```yaml
concurrency:
  group: ci-${{ github.ref }}
  cancel-in-progress: true
```

## C4. Jobs

Exactly three jobs, run in parallel, no `needs:` between them:

| Job id | runs-on | Role |
|--------|---------|------|
| `macos` | `macos-latest` | Test + build + macOS packaging + artifact |
| `windows` | `windows-latest` | Test + build + Windows packaging + artifact |
| `linux` | `ubuntu-latest` | Test + build + **Linux packaging (new)** + artifact |

Each job (R3):

```yaml
timeout-minutes: 15          # FR-009
steps:
  - uses: actions/checkout@v7
  - uses: actions/setup-java@v6
    with:
      distribution: temurin
      java-version: '25'
      cache: gradle
  - run: ./gradlew build     # FR-002 + FR-003 (committed wrapper; full test suite)
  - run: <platform packaging task + output-existence check>   # FR-004/FR-005, R5
  - uses: actions/upload-artifact@v7
    if: success()            # SC-002/C2: failed job uploads nothing (per-job gate)
    with:
      name: pairing-timer-<platform>   # unique per job (R4)
      path: current/PairingTimer
```

Packaging + existence-check step per job (R5), run with the job's shell
(`shell: bash` on Windows, as today):

- macOS: `./gradlew packageMacApp` then `test -d current/PairingTimer/PairingTimer.app`
- Windows: `./gradlew packageWindowsApp` then `test -f current/PairingTimer/PairingTimer.exe`
- Linux: `./gradlew packageLinuxApp` then `test -x current/PairingTimer/bin/PairingTimer`

A failing task OR a missing output fails the job (SC-005).

## C5. Hard invariants (review checklist)

1. **Zero secrets**: no `secrets.*` references anywhere; works on fork PRs with
   the default token (FR-007, SC-006).
2. **No publishing**: no release/deploy steps; artifacts stay in run artifact
   storage (spec assumption).
3. **Unique artifact names** within the run; exactly three per successful run
   (FR-004, SC-004). No separate jar artifact (R4).
4. **Full test suite always runs** before any packaging/upload; upload only on
   `success()` (FR-002/FR-004, SC-002).
5. **Headless**: no display-dependent step; a display-requiring test fails the
   job rather than skipping (spec edge case, R8).
6. **Bounded runtime**: `timeout-minutes: 15` on every job (FR-009).
7. **Jobs independent**: one platform's failure does not block the others'
   reporting; the run is overall failure if any job fails (FR-003).
8. **Missing tooling fails loudly**: a platform's packaging task that cannot run
   (e.g. jpackage absent) fails the job; never a silent skip (spec edge case, R3).
9. **Linux task is new**: `packageLinuxApp` does not exist in the current build;
   its registration is a required build change (FR-006, gradle-task-contract G7).

## C6. Result visibility (FR-011)

GitHub Actions automatically reports each job's status (checks) on the push and
the PR; no additional configuration in the workflow is required. Requiring green
checks before merge is a repository branch-protection setting — out of scope for
this file.

## C7. Governance precondition (FR-006)

The workflow that builds/verifies the Linux distribution MUST NOT reach the
default branch without the constitution v3.0.0 amendment (gradle-task-contract
G7 + research.md R7) being part of the same change set.