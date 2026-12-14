# Feature Specification: GitHub CI Pipeline (Test & Build)

**Feature Branch**: `004-github-ci-pipeline`

**Created**: 2026-12-14

**Status**: Draft

**Input**: User description: "erstelle eine github pipeline, die das projekt testet und baut"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Automatic Verification on Every Change (Priority: P1)

As a developer of the pairing-timer app, I want every push to the main
branch and every pull request to be automatically tested and built, so that
I get immediate pass/fail feedback on my changes without having to run the
build locally first.

**Why this priority**: This is the core of the request — the pipeline must
catch broken tests and broken builds before they land on main. Without it,
no other story delivers value.

**Independent Test**: Can be fully tested by submitting a change with a
deliberately failing test and a deliberately broken build, and observing
that the pipeline reports failure and blocks trust in the change; and by
submitting a clean change and observing a successful build. Delivers
immediate, automatic verification for every change.

**Acceptance Scenarios**:

1. **Given** a developer pushes a working change to the main branch, **When** the pipeline runs, **Then** the full test suite executes, the app build completes, and the result is reported as passing.
2. **Given** a developer opens a pull request targeting main, **When** the pipeline runs, **Then** the same test and build verification is executed and reported on the pull request.
3. **Given** a change contains a failing test, **When** the pipeline runs, **Then** the pipeline reports failure and no build artifact is produced or published.
4. **Given** a change fails to compile/build, **When** the pipeline runs, **Then** the pipeline reports failure and no build artifact is produced or published.

---

### User Story 2 - Available Build Artifacts (Priority: P2)

As a maintainer, I want the result of each successful pipeline run to be
downloadable, so that I can inspect and distribute the built app without
reproducing the build myself.

**Why this priority**: Verification (P1) is the gate; artifacts make the
pipeline useful beyond a green/red dot by delivering a usable build.

**Independent Test**: Can be fully tested by completing one successful
pipeline run and downloading the produced app artifact from that run.
Delivers a usable build output per successful change.

**Acceptance Scenarios**:

1. **Given** a successful pipeline run on the main branch, **When** the maintainer views the run, **Then** the built application artifact is listed and downloadable from that run.
2. **Given** a failed pipeline run, **When** the maintainer views the run, **Then** no application artifact is available for download.

---

### User Story 3 - Platform Packaging Regression Protection (Priority: P3)

As a maintainer, I want packaging for each supported desktop platform
verified by the pipeline on that platform's own environment, so that a
change breaking the macOS app bundle or the Windows app-image is caught
before merge — per Constitution Principle V ("a change that breaks either
platform's packaging is a regression").

**Why this priority**: The plain jar is cross-platform, but the native
bundles are produced by platform-conditional build tasks. Verifying them
automatically closes the last gap before code reaches main.

**Independent Test**: Can be fully tested by introducing a break in the
macOS or Windows packaging path and observing the pipeline fail on the
affected platform's job while the other platform's job is unaffected.

**Acceptance Scenarios**:

1. **Given** a change that does not touch packaging, **When** the pipeline runs, **Then** the macOS bundle build succeeds on the macOS environment and the Windows app-image build succeeds on the Windows environment.
2. **Given** a change that breaks macOS packaging, **When** the pipeline runs, **Then** the macOS packaging check fails and the pipeline result is overall failure.
3. **Given** a change that breaks Windows packaging, **When** the pipeline runs, **Then** the Windows packaging check fails and the pipeline result is overall failure.

---

### Edge Cases

- **Concurrent runs on the same branch/PR**: What happens when multiple
  pushes arrive quickly? In-progress runs for the same reference MUST be
  cancelled in favor of the latest run to avoid wasted work.
- **Pipeline execution time**: The verification MUST complete within a
  reasonable window (target: under 15 minutes end to end); runs that hang
  MUST be time-limited and reported as failed rather than left running.
- **Test environment differences**: The pipeline MUST run the same test
  suite in a headless environment; any test that requires a display MUST
  fail there rather than be silently skipped (Constitution Principle IV:
  the full suite is the gate).
- **Forked pull requests**: The pipeline MUST work for external
  contributions without requiring secrets (the project has no runtime
  dependencies and no deployment secrets).
- **Platform-specific build tasks**: The macOS packaging task is only
  registered on macOS hosts and the Windows task only on Windows hosts;
  the pipeline MUST run each on its matching environment and MUST NOT
  expect the other platform's task to exist there.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The project MUST have an automated pipeline on GitHub that
  runs on every push to the main branch and on every pull request
  targeting main.
- **FR-002**: The pipeline MUST execute the full project test suite as part
  of every run, and the run MUST fail if any test fails.
- **FR-003**: The pipeline MUST build the application as part of every run,
  and the run MUST fail if the build fails.
- **FR-004**: On a successful run, the pipeline MUST produce the built
  application artifact and make it downloadable from the run.
- **FR-005**: The pipeline MUST verify native packaging for each supported
  desktop platform (macOS app bundle, Windows portable app-image) in that
  platform's own environment, and a packaging failure on any platform MUST
  fail the overall run.
- **FR-006**: The pipeline result (pass/fail with logs) MUST be visible
  directly on the push or pull request so developers get feedback without
  leaving GitHub.
- **FR-007**: The pipeline MUST operate without any secrets (no deployment
  credentials, no external services).
- **FR-008**: In-progress pipeline runs for the same reference (branch or
  pull request) MUST be cancelled when a newer run starts.
- **FR-009**: The pipeline MUST complete or fail within a bounded runtime
  (time limit per run); runs exceeding it MUST be reported as failed.
- **FR-010**: The pipeline configuration MUST be versioned in the project
  repository alongside the code, so its history evolves with the project.

### Key Entities *(include if feature involves data)*

- **Pipeline run**: A single execution of the pipeline for one reference
  (push or pull request); attributes: reference, trigger, result
  (pass/fail), duration, timestamp.
- **Build artifact**: The output of a successful run (built application);
  belongs to exactly one run; downloadable from that run.
- **Platform verification**: A per-platform packaging check within a run;
  each belongs to one run and one operating-system environment.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of pushes to main and pull requests targeting main
  receive automatic verification feedback.
- **SC-002**: 100% of changes with a failing test or a broken build are
  flagged as pipeline failures; no such change yields a downloadable
  artifact.
- **SC-003**: A complete verification run finishes in under 15 minutes on
  average, so feedback arrives while the developer is still working.
- **SC-004**: Packaging regressions on any supported desktop platform are
  detected by the pipeline before the change reaches main (100% of
  merge-blocking packaging regressions are caught).
- **SC-005**: The pipeline requires zero secrets and zero manual
  intervention from maintainers to operate.

## Assumptions

- GitHub is the hosting platform and the pipeline is implemented with its
  built-in CI service (GitHub Actions); the user's request names GitHub
  explicitly.
- "Baut" (builds) means compiling, testing, and producing the application
  artifact; native bundles are distribution outputs, and per Principle V
  they are verified per platform rather than published from every run
  (release publishing remains a separate, out-of-scope concern; release
  binaries continue to live in `current/`).
- The repository is public or the team has access to GitHub Actions CI
  minutes; no external CI service is assumed.
- The Java 25 toolchain required by the build is available to the CI
  environment (either preinstalled or provisioned by the build tool
  itself); no older Java baseline is supported.
- No deployment, publishing, or notification behavior is in scope for this
  feature; the pipeline's job is verification and artifact availability.
- Branch protection rules that require the pipeline to pass before merge
  may be configured in repository settings; the pipeline itself only needs
  to report its result (enforcement is a repository-setting decision).