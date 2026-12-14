# Feature Specification: Update All Dependencies to Latest and Upgrade to Latest Java LTS

**Feature Branch**: `001-update-dependencies-jdk-lts` (not yet created — no branch hook is configured; work currently on `master`)

**Created**: 2026-12-14

**Status**: Draft

**Input**: User description: "update all dependencies so they are up to date, update to the latest java jdk lts"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Modern, Supported Build and Runtime Baseline (Priority: P1)

As a project maintainer, I want the project to build, test, and run on the
latest Long-Term-Supported Java release and on the latest versions of every
library and build tool it uses, so the codebase stays secure, supported, and
approachable for future contributors.

**Why this priority**: This is the core of the request. The current baseline
(Java 7-era language level and 2011-era test libraries) is long out of
support, carries unpatched known issues, and blocks any future development.

**Independent Test**: Run a clean build and the full test suite on a machine
with the latest LTS Java installed; verify every declared dependency and
build plugin resolves to its latest stable version. Delivers a working,
modernized build on its own.

**Acceptance Scenarios**:

1. **Given** a checkout of the updated project, **When** the maintainer runs
   the standard build on a machine with the latest LTS Java installed,
   **Then** the build completes successfully and produces the application.
2. **Given** the updated dependency manifest, **When** its declared versions
   are compared against the latest stable releases, **Then** every declared
   dependency and build plugin is at its latest stable version.
3. **Given** the updated project, **When** the full test suite is executed,
   **Then** all tests pass.

---

### User Story 2 - Unchanged Experience for End Users (Priority: P1)

As an end user of the timer app, I want the app to behave exactly as it did
before the upgrade, so my pairing and pause routines are not disrupted.

**Why this priority**: This is a maintenance upgrade; any user-visible change
would be a regression. The app's single purpose (pairing/pause timing) must
be preserved untouched (Constitution Principle I).

**Independent Test**: Launch the app with and without arguments and verify
the behavior matches the pre-upgrade version: same defaults, same argument
handling, same session/pause alternation.

**Acceptance Scenarios**:

1. **Given** the upgraded app, **When** it is launched without arguments,
   **Then** it starts with the same default configuration as before.
2. **Given** the upgraded app, **When** it is launched with the documented
   positional arguments (pairing seconds, pause seconds, sessions before
   pause, total sessions), **Then** it behaves as documented in the README.
3. **Given** a running pairing cycle, **When** sessions and pauses elapse,
   **Then** the alternation and timing match the pre-upgrade behavior.

---

### User Story 3 - Working Platform Distributions (Priority: P2)

As a user on macOS or Windows, I want the platform-specific builds (app
bundle, executable) to keep working after the upgrade, so I can install the
app the way I always have.

**Why this priority**: The project promises three distribution paths (plain
jar, macOS app bundle, Windows executable). Dependency and Java upgrades are
a common cause of broken native packaging tooling, so this must be verified,
not assumed.

**Independent Test**: On each supported platform, run the packaging build
and verify the produced bundle/executable launches the timer correctly.

**Acceptance Scenarios**:

1. **Given** the updated project on macOS, **When** the package build runs,
   **Then** a working app bundle is produced that launches the timer.
2. **Given** the updated project on Windows, **When** the package build
   runs, **Then** a working executable is produced that launches the timer.
3. **Given** any platform, **When** the plain application archive is built
   and run with an up-to-date Java runtime, **Then** the app starts.

---

### User Story 4 - Governance and Documentation Consistency (Priority: P2)

As a project steward, I want the project constitution and the user-facing
documentation updated to reflect the new Java baseline, so governance and
user expectations stay truthful.

**Why this priority**: The project constitution currently mandates a Java 7
baseline and explicitly requires a constitutional amendment *before* a Java
version bump may be merged. Without this step the change would violate the
project's own governance.

**Independent Test**: Review the amended constitution and the README; verify
the new baseline, its rationale, and the minimum required runtime are
recorded consistently.

**Acceptance Scenarios**:

1. **Given** the upgrade request, **When** the change is prepared for merge,
   **Then** the constitution has been amended (version bumped, rationale
   recorded) to permit the new Java baseline and dependency policy.
2. **Given** the upgraded release, **When** a user reads the documentation,
   **Then** the minimum required Java version is clearly stated.

---

### User Story 5 - Clean Security and Dependency Posture (Priority: P3)

As a maintainer, I want the updated dependency set verified free of known
critical security issues, so neither the shipped app nor the build chain is
exposed to known problems.

**Why this priority**: Bringing dependencies up to date is also a security
hygiene measure; verifying the outcome closes the loop on the request.

**Independent Test**: Scan the resolved dependency set against known
vulnerability records and record the results.

**Acceptance Scenarios**:

1. **Given** the updated dependency set, **When** it is checked against
   known vulnerability records, **Then** no unresolved critical or
   high-severity findings remain, or any that remain are documented with
   rationale.

---

### Edge Cases

- **Test framework API changes**: Moving test libraries to their latest
  generation may change the test APIs. Existing tests must be migrated and
  keep passing, with their verification value preserved; silent deletion or
  disabling of tests is not acceptable.
- **Java language/API removals**: If any API the app uses is removed or
  changed in the new Java version, the code must be adapted while preserving
  behavior; the upgrade must not introduce workarounds that change semantics.
- **Packaging tooling incompatibility**: The macOS bundling and Windows
  executable tooling may not support the new baseline. They must be updated
  or replaced; a distribution path must never be silently dropped.
- **Rendering/timing differences on the new runtime**: Visual or timing
  differences in the UI or timers on the new Java version would be
  regressions and must be detected and fixed.
- **Unstable "latest" releases**: If the newest release of a dependency is a
  pre-release or breaks the build, the latest *stable* release that works is
  used, and the deviation is documented.
- **Older runtimes in the wild**: After the upgrade the app will not run on
  Java versions older than the new baseline. This consequence must be
  documented (new minimum runtime requirement) rather than discovered by
  users.
- **Cross-platform build verification**: Platform packaging profiles activate
  per operating system; where a target platform cannot be verified at
  development time, the build configuration must remain correct and the
  verification gap must be noted.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The project MUST compile, build, and run on the latest Java LTS
  release (Java 25 as of the spec date, 2026-12-14), and the build MUST
  enforce this as the minimum supported Java version.
- **FR-002**: Every declared dependency and build plugin MUST be updated to
  the latest stable version available at implementation time.
- **FR-003**: The project MUST NOT introduce any new runtime (compile-scope)
  dependencies; only test-scope libraries are permitted (preserves the
  constitution's zero-runtime-dependency rule).
- **FR-004**: Test libraries MUST be updated to their latest stable
  generation; existing tests MUST be migrated as needed so the full test
  suite passes with equivalent or greater coverage of the same logic.
- **FR-005**: The app's user-visible behavior MUST remain unchanged:
  zero-argument launch with defaults, the four documented positional
  arguments, and pairing/pause session alternation.
- **FR-006**: All three distribution paths (plain jar, macOS app bundle,
  Windows executable) MUST continue to build and produce working artifacts.
- **FR-007**: The project constitution MUST be amended before merge to
  reflect the new Java baseline and dependency policy, with a version bump
  and recorded rationale, per its governance rules.
- **FR-008**: User-facing documentation (README) MUST state the new minimum
  Java runtime requirement.
- **FR-009**: The updated dependency set MUST be checked for known
  critical/high-severity vulnerabilities; any unresolved findings MUST be
  documented with rationale.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of automated tests pass on the new baseline, with zero
  failures and zero tests skipped or removed for migration reasons.
- **SC-002**: 100% of declared dependencies and build plugins are at their
  latest stable version at implementation time (zero outdated entries).
- **SC-003**: A clean build on the latest LTS Java produces working
  artifacts, and the app launches and completes a full pairing/pause cycle
  identically to the pre-upgrade version.
- **SC-004**: Post-upgrade behavior matches pre-upgrade behavior in all
  documented launch modes (verified by side-by-side comparison of defaults
  and argument handling).
- **SC-005**: Zero unresolved critical or high-severity security findings in
  the dependency set.
- **SC-006**: Constitution and documentation are consistent with the new
  state (amended constitution ratified, minimum Java version documented),
  verified by review.
- **SC-007**: The shipped artifact contains zero runtime dependencies
  (verified by inspecting the built artifact/dependency tree).

## Assumptions

- "Latest Java JDK LTS" refers to Java 25, the current LTS release as of the
  spec date (2026-12-14); the upgrade targets this release.
- "Update all dependencies so they are up to date" is interpreted literally:
  the latest **stable** release of every dependency and build plugin,
  including cross-major-version updates of test libraries (JUnit 4 → current
  JUnit generation; the discontinued `mockito-all` artifact → its maintained
  successor).
- Test-code migration required by the library updates is in scope; test logic
  and coverage are preserved.
- The constitutional amendment mandated by Principle II ("a Java version bump
  requires a constitution amendment before it is merged") is part of this
  feature's scope and is ratified together with the change.
- Runtime behavior and the UI are intentionally unchanged; this is a
  modernization/maintenance change, not a feature addition (Principle I).
- No new runtime dependencies are introduced (Principle II preserved).
- Platform packaging (macOS bundle, Windows executable) is verified on the
  corresponding platform; where that is not possible at development time, the
  build configuration is kept correct and the gap is documented.
- After the upgrade the app requires the new LTS Java runtime; end users on
  older runtimes must upgrade their Java. This is an accepted consequence of
  the explicit request and is communicated through documentation.
- The project keeps Maven as its build tool; replacing the build system is
  out of scope.