# Phase 1 Data Model: GitHub CI Pipeline

**Feature**: `004-github-ci-pipeline` | **Date**: 2026-12-14

This feature adds no persistent storage (Technical Context: N/A). The
"entities" below are the spec's Key Entities (spec.md) made concrete as the
concepts the pipeline operates on and the invariants that govern them. They
exist only for the duration of a run in GitHub Actions; this document
defines what they are, their attributes, and their lifecycles so the
workflow contract (contracts/) can reference them precisely.

## Entity 1: Pipeline Run

One execution of the workflow for one reference (a push or a pull request).

| Attribute | Type / Source | Notes |
|-----------|---------------|-------|
| `run.id` | GitHub-generated | Unique per run; identifies artifacts. |
| `reference` | `github.ref` (push) or PR head ref | e.g. `refs/heads/main`, `refs/pull/12/merge`. |
| `trigger` | `push` \| `pull_request` | FR-001: exactly these two trigger types. |
| `result` | `success` \| `failure` \| `cancelled` | FR-008: cancelled runs exist (superseded). |
| `started_at` / `completed_at` | GitHub-generated | Feeds SC-003 (<15 min). |
| `concurrency_group` | `ci-${{ github.ref }}` | FR-008: same group ⇒ newer run cancels older. |

**Lifecycle**: `queued → in_progress → (success | failure | cancelled)`.
A run in `cancelled` state produces no downloadable artifacts (no job
reached `success`).

**Invariants**:
- I1: Every push to `main` and every PR targeting `main` produces exactly
  one run attempt (FR-001, SC-001).
- I2: At most one non-cancelled run per concurrency group is active at a
  time (FR-008).
- I3: A run exceeds `timeout-minutes` (15) only by being killed; it then
  reports `failure` (FR-009).

## Entity 2: Build Artifact

The output of a successful job, downloadable from the run.

| Attribute | Type / Source | Notes |
|-----------|---------------|-------|
| `name` | workflow-declared, unique per job | e.g. `pairing-timer-jar-macos`, `pairing-timer-jar-windows`. Uniqueness is mandatory (upload-artifact v4+). |
| `content` | file(s) from the job filesystem | The plain jar `build/libs/PairingTimer.jar` (FR-004). |
| `run.id` | parent run | An artifact belongs to exactly one run. |
| `available_from` | job completion | Downloadable from the run page while the run is viewable. |

**Lifecycle**: created on successful job completion; immutable thereafter.

**Invariants**:
- I1: An artifact exists only if its job succeeded (FR-004; failed runs
  yield no artifact — SC-002).
- I2: Names are unique within the run (no collision between the two jobs).
- I3: The artifact content is the verified build — the same compilation
  that passed the test suite (no rebuild between test and upload).

## Entity 3: Platform Verification

A per-platform packaging check within a run; belongs to exactly one run and
one OS environment.

| Attribute | Type / Source | Notes |
|-----------|---------------|-------|
| `platform` | `macos` \| `windows` | Runner label: `macos-latest` \| `windows-latest`. |
| `job_name` | workflow-declared | e.g. `macos`, `windows`. |
| `package_task` | Gradle task | `packageMacApp` (macOS job) \| `packageWindowsApp` (Windows job). Registered only on the matching host OS. |
| `expected_output` | path check | macOS: `current/PairingTimer/PairingTimer.app`; Windows: `current/PairingTimer/PairingTimer.exe`. |
| `result` | `passed` \| `failed` | FR-005: failure ⇒ run failure. |

**Lifecycle**: runs inside its job after the main `build` step; the job
fails if the task or the existence check fails.

**Invariants**:
- I1: Each platform task runs ONLY on its matching OS (spec edge case;
  the task does not exist on the other platform's runner).
- I2: A packaging failure on either platform fails the whole run
  (FR-005, SC-004) — jobs do not silently pass a failed packaging step.
- I3: The plain jar (built by `build` on both jobs) is verified
  cross-platform by construction (same sources, both OSes).

## Relationship diagram (textual)

```text
Pipeline Run (1)
├── Build Artifact (macOS job)   — pairing-timer-jar-macos
├── Build Artifact (Windows job) — pairing-timer-jar-windows
├── Platform Verification (macOS)   — packageMacApp
└── Platform Verification (Windows) — packageWindowsApp
```

Both jobs belong to the same run; artifacts and platform verifications are
independent per job; a failure anywhere fails the run.

## What is NOT modeled (and why)

- **Release/publish entities**: out of scope (spec assumption); `current/`
  remains the release location, managed by humans, not the pipeline.
- **Test-case entities**: JUnit already models them; CI consumes the
  aggregate result via the Gradle `test` task's pass/fail, per FR-002.
- **Cache entries**: setup-java's Gradle cache is an implementation detail
  of R6 (research.md), not an entity the pipeline depends on for correctness.
