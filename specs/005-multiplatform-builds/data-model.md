# Phase 1 Data Model: Multiplatform Binary Builds

**Feature**: `005-multiplatform-builds` | **Date**: 2026-12-15

This feature adds no persistent storage (Technical Context: N/A). The entities
below are the spec's Key Entities (spec.md) made concrete — the concepts the
pipeline operates on, the invariants that govern them, and the governance object
this feature must produce. They exist only for the duration of a run in GitHub
Actions; this document defines what they are, their attributes, and their
lifecycles so the contracts (contracts/) can reference them precisely.

## Entity 1: Pipeline Run

One execution of the workflow for one reference (a push or a pull request).

| Attribute | Type / Source | Notes |
|-----------|---------------|-------|
| `run.id` | GitHub-generated | Unique per run; scopes the three artifacts. |
| `reference` | `github.ref` | e.g. `refs/heads/master`, `refs/pull/12/merge`. |
| `trigger` | `push` \| `pull_request` | FR-001: exactly these two, targets the default branch (`master`). |
| `result` | `success` \| `failure` \| `cancelled` | FR-003: failure if **any** platform job fails. |
| `started_at` / `completed_at` | GitHub-generated | Duration feeds SC-003 (< 15 min). |
| `jobs` | set of Platform Job | Exactly three (macOS, Windows, Linux); see Entity 2. |
| `artifacts` | set of Build Artifact | 0 on failure (SC-002); exactly 3 on success (SC-004). |

**Validation rules**:
- A run is `success` only if all three Platform Jobs succeed (FR-003).
- A run exceeding the bounded runtime is reported `failure` (FR-009).
- In-progress runs for the same `reference` are `cancelled` when a newer run
  starts (FR-008, concurrency group `ci-${{ github.ref }}`).

**State transitions**: `queued → in_progress → (success | failure | cancelled)`.

## Entity 2: Platform Job

One per operating-system environment within a run. Each belongs to exactly one
run; the three jobs are independent and run in parallel (no `needs:`).

| Attribute | Type / Source | Notes |
|-----------|---------------|-------|
| `job.id` | GitHub-generated | e.g. the `linux` job. |
| `platform` | `macos` \| `windows` \| `linux` | FR-002: exactly these three. |
| `runner` | runs-on label | `macos-latest`, `windows-latest`, `ubuntu-latest` (R3). |
| `result` | `success` \| `failure` \| `cancelled` | Independent of the other jobs. |
| `steps` | ordered list | checkout → setup-java(25) → `./gradlew build` → packaging task + existence check → upload-artifact. |
| `produced_artifact` | Build Artifact \| null | Null unless the job succeeded (R4). |

**Validation rules**:
- Every job provisions Temurin JDK 25 via `setup-java` (the toolchain that also
  supplies `jpackage`) (R3).
- Every job runs the full test suite via `./gradlew build` before packaging; a
  test/build failure fails the job (FR-002, FR-003).
- Every job is bounded by `timeout-minutes: 15` (FR-009).
- Every job runs headless; a display-requiring test fails the job rather than
  skipping (spec edge case, R8).
- The packaging step for `platform` invokes only that platform's registered
  Gradle task (`packageMacApp` / `packageWindowsApp` / `packageLinuxApp`) and
  asserts that platform's launcher exists (R5).

## Entity 3: Build Artifact (Binary)

The downloadable output of a successful Platform Job. Belongs to exactly one run
and one platform; uniquely named within the run.

| Attribute | Type / Source | Notes |
|-----------|---------------|-------|
| `artifact.name` | workflow-defined | `pairing-timer-macos` \| `pairing-timer-windows` \| `pairing-timer-linux` (R4). |
| `artifact.platform` | derived from owning job | One-to-one with Platform Job. |
| `artifact.path` | upload source | `current/PairingTimer` (the platform's distribution root). |
| `artifact.storage` | GitHub Actions | Run artifact storage; default retention; no external service. |
| `artifact.downloadable` | boolean | True only when the run is `success` (upload gated `if: success()`). |

**Validation rules**:
- Exactly one artifact per platform per successful run; exactly three per
  successful run (SC-004).
- Artifact names are unique within the run (upload-artifact v4+ contract) so the
  three never collide (spec edge case).
- A failed job yields zero artifacts; the run is flagged `failure` and never
  counts as verified (SC-002, per-job gating C2). Healthy sibling jobs still
  publish their own artifacts (C7 job independence).
- No `secrets.*` is used to store or publish an artifact (FR-007).

## Entity 4: Platform Distribution (the binary's form)

The concrete self-contained output each Platform Job packages (FR-005). Each
distribution carries its own runtime; the end user needs no additional
installation.

| Platform | Gradle task | Distribution root | Launcher (existence check) |
|----------|-------------|-------------------|----------------------------|
| macOS | `packageMacApp` | `current/PairingTimer/` | `current/PairingTimer/PairingTimer.app` (directory) |
| Windows | `packageWindowsApp` | `current/PairingTimer/` | `current/PairingTimer/PairingTimer.exe` (file) |
| Linux | `packageLinuxApp` **(new)** | `current/PairingTimer/` | `current/PairingTimer/bin/PairingTimer` (executable) |

**Validation rules**:
- Produced by JDK-built-in `jpackage --type app-image` with a bundled runtime
  (R1, R2); no installer tooling.
- The Linux distribution is new work: no Linux packaging task exists today
  (spec edge case, FR-006).
- A change that breaks any platform's distribution is a regression the pipeline
  must catch before merge (SC-005, Constitution V).

## Entity 5: Constitution Amendment (governance object)

The governance deliverable FR-006 requires before merge.

| Attribute | Value | Notes |
|-----------|-------|-------|
| `file` | `.specify/memory/constitution.md` | Authoritative stack/principles source. |
| `new_version` | `3.0.0` | MAJOR — changed platform guarantee (R7). |
| `amends` | Principle V + Technology Stack | Adds Linux app-image to the supported distributions. |
| `rationale` | recorded in Amendment Record | Governance requires a version line + rationale for every amendment. |
| `precondition` | merged with (or before) the pipeline change | FR-006: surfaced for amendment before merge. |

**Validation rules**:
- The amendment MUST update the version line and record rationale (Governance).
- The amendment is a required part of this feature, not an optional follow-up
  (plan.md Constitution Check, Complexity Tracking).

---

**Relationships**:
- Pipeline Run 1 — 3 Platform Job (exactly one per platform).
- Platform Job 0..1 — 1 Build Artifact (1 only when the job succeeded).
- Build Artifact 1 — 1 Platform Distribution (its packaged form).
- Platform Distribution (Linux) — 1 Constitution Amendment (governance gate).

**Out of model**: Gradle cache entries (setup-java implementation detail),
`build/` intermediates, and the plain jar (produced but not uploaded — R4).