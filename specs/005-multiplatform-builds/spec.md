# Feature Specification: Multiplatform Binary Builds (macOS, Windows, Linux)

**Feature Branch**: `005-multiplatform-builds`

**Created**: 2026-12-15

**Status**: Draft

**Input**: User description: "change the github pipeline, so that it builds mac, windows, linux binaries"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Build & Verify on All Three Desktop Platforms (Priority: P1)

As a maintainer of the pairing-timer app, I want the CI pipeline to build and
test the application on macOS, Windows, **and** Linux, so that every desktop
platform the project targets is verified on its own environment before a change
lands on the main branch.

**Why this priority**: This is the core of the request. The current pipeline
covers macOS and Windows only; a change that breaks the Linux build or runtime
behavior goes undetected until someone manually tries Linux. Extending the
pipeline to all three platforms closes that gap and is the prerequisite for
every other story.

**Independent Test**: Can be fully tested by pushing a change and observing the
pipeline execute build+test on all three platform environments and report a
per-platform pass/fail result. Delivers immediate multi-platform verification.

**Acceptance Scenarios**:

1. **Given** a developer pushes a working change to the main branch, **When** the pipeline runs, **Then** the full test suite and build execute on macOS, Windows, and Linux, and each platform reports its own pass/fail result.
2. **Given** a developer opens a pull request targeting main, **When** the pipeline runs, **Then** the same three-platform verification executes and is reported on the pull request.
3. **Given** a change that breaks the build or tests on one platform only, **When** the pipeline runs, **Then** the affected platform's job fails and the overall run is reported as a failure.
4. **Given** a change that is clean on all platforms, **When** the pipeline runs, **Then** all three platform jobs succeed.

---

### User Story 2 - Downloadable Binary per Platform (Priority: P2)

As a maintainer (or end user), I want each successful pipeline run to produce a
downloadable binary for the platform it ran on, so that I can obtain a usable
build for my operating system without reproducing the build myself.

**Why this priority**: Verification (P1) is the gate; per-platform binaries make
the pipeline produce a concrete, usable output for each supported OS rather than
just a green/red signal.

**Independent Test**: Can be fully tested by completing one successful pipeline
run and downloading the binary produced for each of the three platforms.

**Acceptance Scenarios**:

1. **Given** a successful pipeline run, **When** the maintainer views the run, **Then** a downloadable binary is available for each of the three platforms (macOS, Windows, Linux).
2. **Given** a failed pipeline run, **When** the maintainer views the run, **Then** the run is flagged as failed and the failed platform's job yields no downloadable binary (per-job gating, SC-002/C2; healthy sibling jobs still publish per FR-003 job independence).
3. **Given** a binary downloaded for a given platform, **When** the user runs it on a machine of that platform, **Then** the application starts and functions as expected.

---

### User Story 3 - Linux Distribution Parity (Priority: P3)

As a maintainer, I want Linux to receive the same self-contained distribution
treatment that macOS and Windows already have, so that all three platforms ship
a runnable binary without the end user needing to install anything extra.

**Why this priority**: macOS and Windows already have a native packaging path
(the project's established per-OS distribution approach); Linux currently has
none. The chosen approach (native distribution per platform) makes a native
Linux package the required Linux binary, so this story is confirmed in scope. It
is sequenced after P1/P2 because those deliver the cross-platform
build/verification gate and the downloadable outputs for the two platforms that
already have packaging; this story adds the one missing platform's packaging and
its regression protection, and carries the governance obligation noted in FR-006.

**Independent Test**: Can be fully tested by introducing a break in the Linux
packaging path and observing the pipeline fail on the Linux job while the macOS
and Windows jobs are unaffected; and by confirming a Linux binary is produced on
a successful run.

**Acceptance Scenarios**:

1. **Given** a change that does not touch packaging, **When** the pipeline runs, **Then** the Linux distribution build succeeds on the Linux environment alongside the macOS and Windows distribution builds.
2. **Given** a change that breaks Linux packaging, **When** the pipeline runs, **Then** the Linux packaging check fails and the overall result is failure.
3. **Given** a successful run, **When** the maintainer inspects the Linux binary, **Then** it is a self-contained distribution consistent with the other platforms' outputs.

---

### Edge Cases

- **Linux packaging does not exist yet**: The project currently defines native
  distribution tasks for macOS and Windows only. A native Linux binary is in
  scope (FR-005/FR-006), so a Linux packaging path must be created; this is new
  work, not a re-use of an existing task.
- **Platform guarantee expansion**: The project's governing principles currently
  enumerate the supported distributions as the cross-platform build plus the
  macOS and Windows native bundles. Adding a native Linux distribution expands
  the supported-platform guarantee and, per governance, requires a principles
  amendment before merge; this is an expected, planned consequence of the chosen
  approach, not an optional branch.
- **Build tool availability per platform**: The distribution tooling used for
  macOS and Windows is not automatically available/identical on Linux; the Linux
  job must provision whatever the Linux distribution build requires, and a
  missing-tool condition MUST fail the run rather than silently skip.
- **Concurrent runs on the same branch/PR**: In-progress runs for the same
  reference MUST be cancelled in favor of the latest run (carried over from the
  existing pipeline behavior).
- **Pipeline execution time**: Adding a third platform MUST NOT push the end-to
  -end verification beyond a reasonable window (target: under 15 minutes);
  platform jobs run in parallel so the added platform should not materially
  increase wall-clock time. Runs that hang MUST be time-limited and reported as
  failed.
- **Headless environment**: All three platform jobs run without a display; any
  test that requires a display MUST fail rather than be silently skipped.
- **Forked pull requests**: The pipeline MUST work for external contributions
  without requiring secrets.
- **Artifact name collisions**: The three platforms produce distinct outputs;
  their artifacts MUST be uniquely named so they do not overwrite each other in
  a single run.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The pipeline MUST run on every push to the main branch and on
  every pull request targeting main (unchanged trigger from the existing
  pipeline).
- **FR-002**: The pipeline MUST build the application and execute the full test
  suite on all three platform environments: macOS, Windows, and Linux.
- **FR-003**: A build or test failure on any one platform MUST fail the overall
  pipeline run.
- **FR-004**: On a successful run, the pipeline MUST produce a downloadable
  binary for each of the three platforms, with unique artifact names so the
  three outputs do not collide.
- **FR-005**: Each platform MUST produce a native, self-contained distribution
  as its binary — a macOS app bundle, a Windows app-image, and a Linux package —
  matching the project's established per-OS packaging approach. Each distribution
  carries its own runtime so the end user needs no additional installation.
- **FR-006**: The project MUST gain a Linux packaging path equivalent to the
  existing macOS and Windows ones, and the pipeline MUST build and verify it on
  the Linux environment. Because this adds Linux as a supported platform
  guarantee, the change MUST be surfaced for a governance/principles amendment
  before merge.
- **FR-007**: The pipeline MUST operate without any secrets (no deployment
  credentials, no external services), so forked pull requests work.
- **FR-008**: In-progress pipeline runs for the same reference (branch or pull
  request) MUST be cancelled when a newer run starts.
- **FR-009**: The pipeline MUST complete or fail within a bounded runtime per
  run; runs exceeding the limit MUST be reported as failed.
- **FR-010**: The pipeline configuration MUST remain versioned in the project
  repository alongside the code.
- **FR-011**: The pipeline result (pass/fail with logs, per platform) MUST be
  visible directly on the push or pull request.

### Key Entities *(include if feature involves data)*

- **Pipeline run**: A single execution for one reference (push or pull
  request); attributes: reference, trigger, result (pass/fail), duration,
  timestamp. A run spans the three platform jobs.
- **Platform job**: One per operating-system environment within a run;
  attributes: platform (macOS/Windows/Linux), result, produced artifact. Each
  belongs to exactly one run.
- **Build artifact / binary**: The output of a successful platform job; belongs
  to exactly one run and one platform; downloadable from that run; uniquely
  named per platform.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of pushes to main and pull requests targeting main receive
  automatic verification on all three platforms (macOS, Windows, Linux).
- **SC-002**: 100% of changes with a failing test or a broken build on any of
  the three platforms are flagged as pipeline failures; the failed platform's
  job yields no downloadable artifact, and no failed run ever counts as a
  verified build. Upload gating is per-job (`if: success()`, contracts C2/C7):
  healthy sibling jobs still publish their own artifacts (FR-003 job
  independence).
- **SC-003**: A complete three-platform verification run finishes in under 15
  minutes on average (parallel platform jobs), so feedback arrives while the
  developer is still working.
- **SC-004**: On every successful run, exactly three downloadable binaries are
  available — one per platform — and each is obtainable without reproducing the
  build.
- **SC-005**: Packaging regressions on any of the three platforms are detected
  by the pipeline before the change reaches main (100% of merge-blocking
  packaging regressions are caught).
- **SC-006**: The pipeline requires zero secrets and zero manual intervention
  from maintainers to operate.

## Assumptions

- GitHub is the hosting platform and the pipeline is implemented with its
  built-in CI service; the user's request names GitHub explicitly. This feature
  extends the existing pipeline rather than replacing it.
- The repository's default branch is `master` (as configured in the current
  pipeline); the triggers target that branch and pull requests targeting it.
- "Binaries" means a native, self-contained distribution per platform (macOS app
  bundle, Windows app-image, Linux package), per the resolved FR-005. Each run's
  output for a platform is that platform's distribution, not a single shared
  portable file.
- Delivery is as downloadable artifacts attached to the pipeline run (consistent
  with the existing pipeline's behavior); publishing to a formal release channel
  is assumed out of scope unless the user indicates otherwise.
- The Java 25 toolchain required by the build is available to the CI environment
  on all three platforms (provisioned by the build tool itself); no older Java
  baseline is supported.
- No deployment, publishing, or notification behavior is in scope; the
  pipeline's job is multi-platform verification and per-platform binary
  availability.
- Adding Linux as a supported platform guarantee is a change to the project's
  governance and will be surfaced for a principles amendment during planning; it
  is treated as a planned part of this feature, not an assumption to revisit.