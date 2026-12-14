# Contract: CI Workflow (`.github/workflows/ci.yml`)

**Feature**: `004-github-ci-pipeline` | **Date**: 2026-12-14
**Status**: Binding contract for Phase 2 implementation (tasks.md) and
review.

This contract defines what the workflow file MUST provide. It is the
"interface" between the repository and GitHub Actions, and between the CI
and the Gradle build.

## C1. File & identity

- Path: `.github/workflows/ci.yml` (FR-010: versioned in-repo).
- Workflow `name`: `CI` (or `ci`; display name only).
- Single file; no reusable workflows, no composite actions.

## C2. Triggers (FR-001)

```yaml
on:
  push:
    branches: [main]
  pull_request:
```

- `pull_request` fires for PRs targeting `main` by default (the PR base
  branch filter is implicit: PRs to other bases do not target `main`).
- No other events (no schedule, no workflow_dispatch required).

## C3. Concurrency (FR-008)

```yaml
concurrency:
  group: ci-${{ github.ref }}
  cancel-in-progress: true
```

- Group per reference; a newer run cancels older queued/in-progress runs.

## C4. Jobs

Exactly two jobs, run in parallel, no `needs:` between them:

| Job id | runs-on | Role |
|--------|---------|------|
| `macos` | `macos-latest` | Test + build + jar artifact + macOS packaging |
| `windows` | `windows-latest` | Test + build + jar artifact + Windows packaging |

Each job:

```yaml
timeout-minutes: 15          # FR-009
steps:
  - uses: actions/checkout@v7
  - uses: actions/setup-java@v6
    with:
      distribution: temurin
      java-version: '25'
      cache: gradle          # R6
  - run: ./gradlew build     # FR-002 + FR-003 (uses committed wrapper)
  - run: <platform packaging task + output existence check>   # FR-005
  - uses: actions/upload-artifact@v7
    if: success()
    with:
      name: pairing-timer-jar-<platform>   # unique per job (R9)
      path: build/libs/PairingTimer.jar
```

- Packaging step (per job):
  - macOS: `./gradlew packageMacApp` then assert
    `current/PairingTimer/PairingTimer.app` exists.
  - Windows: `./gradlew packageWindowsApp` then assert
    `current/PairingTimer/PairingTimer.exe` exists.
  - A failing task OR a missing output fails the job (R10).

## C5. Hard invariants (review checklist)

1. **Zero secrets**: no `secrets.*` references anywhere; works on fork PRs
   with the default token (FR-007, SC-005).
2. **No publishing**: no release/deploy steps; artifacts stay in run
   artifact storage (spec assumption).
3. **Unique artifact names** within the run (upload-artifact v4+ contract).
4. **Full test suite always runs** before any upload; upload only on
   `success()` (FR-002/FR-004, SC-002).
5. **Headless**: no display-dependent step; suite is headless-safe by
   design (R11).
6. **Bounded runtime**: `timeout-minutes: 15` on every job (FR-009).
7. **No new Gradle tasks or build changes** required by this contract; if
   implementation discovers a need, it MUST be surfaced as an explicit task
   with justification against Principle I, not silently added.
8. **Both jobs independent**: one platform's failure does not block the
   other's verification result reporting (each reports its own status; the
   run is overall failure if either fails — FR-005).

## C6. Result visibility (FR-006)

GitHub Actions automatically reports each job's status (checks) on the push
and the PR; no additional configuration in the workflow is required. The
maintainer decision to *require* green checks before merge is a repository
branch-protection setting (spec assumption) — out of scope for this file.
