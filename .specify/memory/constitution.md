# Pairing Timer (3ptimer) Constitution

## Core Principles

### I. Single Purpose, Small Footprint

The app does exactly one job: alternate pairing sessions and pauses for
pair programming. Every change MUST keep the app's scope limited to this
purpose; features outside pairing/pause timing MUST be rejected or split
into a separate project. Dependencies, abstractions, and UI elements MUST
be justified by the single purpose; unjustified additions MUST be removed.

Rationale: 3ptimer exists because two separate timer apps (Minutes and
Healthier) diverged; its value is one focused tool. Complexity is a
maintenance cost this project cannot afford.

### II. Java 25 LTS Baseline, Zero Runtime Dependencies

The codebase MUST compile and run on Java 25 LTS (Gradle toolchain
`languageVersion = 25`, compiler `options.release = 25`) and Java 25+ is
the minimum end-user runtime. The project MUST NOT introduce runtime
(compile-scope) dependencies. Test-scope libraries (JUnit, Mockito) are
allowed. A new runtime dependency or a Java version bump requires a
constitution amendment before it is merged.

Rationale (amended 2026-12-14, v2.0.0): the previous Java 7 baseline was
set in 2012-era tooling and is no longer obtainable or supportable on
current platforms; Java 25 is the current LTS and the newest baseline
that modern build tooling (Gradle 9.x) fully supports. The
zero-runtime-dependency rule is unchanged: the build ships no runtime
libraries and must stay that way (jpackage-bundled runtimes are
packaging outputs, not project dependencies).

### III. Composition over Inheritance

New behavior MUST be built by composing small, collaborating objects
rather than extending existing classes. The `AngleTimer` interface is the
reference pattern: `PairingTimer` and `PauseTimer` implement it, and
`TimerPanel` consumes any implementation. Deep inheritance hierarchies
MUST NOT be introduced.

Rationale: established by the project's own refactor history
("Composition over inheritance", MenuItem refactor); it keeps timers
interchangeable and testable.

### IV. Headless-Testable Core

Timer logic, configuration, and time formatting MUST live outside Swing
classes and MUST be exercisable without a display, as `TimerPanelTest`
does with a fake `Graphics2D` and mocked `AngleTimer`. The full test
suite (`./gradlew test`) MUST pass before any change is committed. New
logic MUST ship with tests; pure rendering code MAY be exempt only when
no headless seam exists, and creating such a seam is preferred.

Rationale: the README records that the project is not strictly TDD, but
tests exist and a pre-commit gate is part of its history; this principle
keeps that promise testable without mandating test-first ceremony.

### V. Cross-Platform, Zero-Config Launch

The app MUST start with zero arguments using sensible defaults and MUST
accept the documented positional arguments (pairing seconds, pause
seconds, sessions before pause, total sessions). Builds MUST keep working
for all four distributions: plain jar (any OS), macOS app bundle
(`packageMacApp`, registered on mac hosts), Windows portable
app-image (`packageWindowsApp`, registered on windows hosts), and Linux
app-image (`packageLinuxApp`, registered on linux hosts). Native
bundles are produced with JDK-built-in `jpackage` and carry a bundled
runtime, so end users need no JRE installation.

Rationale: the README documents both launch modes; OS-conditional Gradle
tasks (replacing the former Maven profiles) produce native bundles per
OS with a JDK-maintained tool; a change that breaks any platform's
packaging is a regression (amended 2026-12-15, v3.0.0: Linux added).

## Technology Stack & Constraints

- Language: Java 25 LTS (Gradle toolchain + `options.release = 25`),
  UTF-8 source encoding.
- Build: Gradle 9.9.4 (Kotlin DSL, committed wrapper — `./gradlew` is
  self-sufficient), artifact `de.neuland:pairing-timer`, archive base
  name `PairingTimer`, main class `de.itoast.pairingtimer.App`.
- UI: Java Swing only; no additional GUI frameworks.
- Test libraries: JUnit Jupiter 6.1.3 (via `junit-bom`) and Mockito
  5.25.0 (`mockito-core`; test scope only).
- Packaging: the `jar` task for the plain jar
  (`build/libs/PairingTimer.jar`); OS-conditional `packageMacApp`
  (macOS), `packageWindowsApp` (Windows), and `packageLinuxApp`
  (Linux) tasks drive JDK-built-in `jpackage --type app-image`,
  producing native bundles into `current/PairingTimer/` with a bundled
  runtime (Linux layout: `bin/PairingTimer` launcher + `lib/app/` +
  `lib/runtime/`). No WiX or installer tooling required.
- License: GNU GPL v2 (see `LICENSE.md`); all contributed code MUST be
  compatible with GPL v2.
- IDE artifacts (`.idea`, `*.iml`), Gradle state (`.gradle/`), and build
  output (`build/`, legacy `target/`) MUST stay out of version control
  (see `.gitignore`).

## Development Workflow

- Build and verify with Gradle: `./gradlew clean build` (or
  `./gradlew test` for the test gate alone; `./gradlew jar` for the
  plain jar). The suite MUST be green before commit; a pre-commit test
  gate is part of the project's history.
- Continuous integration (features 004/005): GitHub Actions
  (`.github/workflows/ci.yml`) runs the full test suite and build on
  every push to `main` (the repo's default branch) and on every pull
  request, in three parallel jobs (macOS, Windows, Linux). Each job
  also packages its platform's app-image (`packageMacApp`,
  `packageWindowsApp`, `packageLinuxApp`), verifies the output exists,
  and uploads it as the run artifact `pairing-timer-macos` /
  `pairing-timer-windows` / `pairing-timer-linux`. CI extends, not
  replaces, the local gate: a change MUST be green locally before
  commit and MUST stay green in CI; a packaging regression caught by
  CI violates Principle V.
- Changes follow the Spec Kit workflow: specify → plan → tasks →
  implement, with features numbered sequentially (see `.specify/`).
- Each feature's tasks MUST list the constitution principles it touches;
  any added complexity MUST be justified against Principle I.
- Release binaries for the current version are kept in `current/`.
- Review: every change MUST be checked against the Core Principles;
  violations block merge until resolved or amended through Governance.

## Governance

This constitution supersedes all other development practices for this
project. Where a principle conflicts with a convention, habit, or tool
default, the constitution wins unless amended here first.

- Amendments: any change to this file MUST update the version line and
  record its rationale. Reinterpretations that break existing behavior
  require a migration note for the affected code.
- Versioning policy: MAJOR for removed or redefined principles or changed
  platform guarantees; MINOR for new principles or materially expanded
  sections; PATCH for clarifications and wording fixes.
- Compliance review: every feature plan and code review MUST verify
  compliance with the Core Principles; unjustified complexity or principle
  violations MUST be called out explicitly.
- Runtime guidance: this file, together with `README.md` and
  `build.gradle.kts`, is the authoritative source for stack, workflow,
  and launch behavior.

**Version**: 3.1.1 | **Ratified**: 2026-12-14 | **Last Amended**: 2026-12-23

## Amendment Record

### v3.1.1 (2026-12-23) — PATCH: default branch renamed master → main

The repository's default branch was migrated from `master` to `main`
(2026-12); the `master` branch no longer exists on the remote. The
Development Workflow CI bullet and the ci.yml push trigger are updated to
reference `main`, restoring conformance with contract C2 (which specified
`main` from the start; the `master` trigger was a documented deviation that
the migration has now superseded). No principle, platform guarantee, or
workflow behavior changed — trigger semantics (push to the default branch +
every pull request) are identical; only the branch name is corrected. This
is a factual/wording fix (PATCH).

### v3.1.0 (2026-12-16) — MINOR: CI workflow guidance in Development Workflow

**Rationale**: feature `004-github-ci-pipeline` was implemented (workflow
`.github/workflows/ci.yml`), and feature `005-multiplatform-builds`
turned it into a three-job pipeline (macOS, Windows, Linux) in which
each job packages its platform's app-image and uploads exactly one
artifact (`pairing-timer-macos` / `pairing-timer-windows` /
`pairing-timer-linux`) on success. The Development Workflow section did
not reflect this, so its guidance is materially expanded. No principle
was removed, renamed, or redefined and no platform guarantee changed —
hence MINOR.

- Development Workflow: added a "Continuous integration" bullet
  covering push/PR triggers on `master`, the three-platform packaging
  verification gates, artifact upload, and the relationship between the
  local pre-commit gate and the CI run.

### v3.0.0 (2026-12-15) — MAJOR: Linux app-image added to the supported distributions

**Rationale** (feature `005-multiplatform-builds`, FR-006): the CI
pipeline builds, tests, packages, and publishes native distributions for
macOS, Windows, and Linux
(`specs/005-multiplatform-builds/contracts/`). Adding Linux to the
supported distributions changes the platform guarantee, which Governance
classifies as MAJOR. Changes:

- Principle V: supported distributions extended from three to four —
  Linux app-image (`packageLinuxApp`, registered on linux hosts) added;
  the regression rule now covers any platform's packaging.
- Technology Stack (Packaging): `packageLinuxApp` added alongside
  `packageMacApp`/`packageWindowsApp`; the Linux jpackage app-image
  layout is `current/PairingTimer/bin/PairingTimer` + `lib/app/` +
  `lib/runtime/` (bundled runtime, no installer tooling).
- CI: `.github/workflows/ci.yml` runs three parallel jobs (macOS,
  Windows, Linux), each building, testing, packaging, and uploading
  exactly one artifact (`pairing-timer-macos` / `pairing-timer-windows`
  / `pairing-timer-linux`) on success; triggers, concurrency
  cancellation, and 15-minute job timeout unchanged; zero secrets.

**Migration note**: none required — purely additive. The macOS,
Windows, and plain-jar distributions keep their existing behavior; no
existing task, output path, or workflow trigger changes.

### v2.0.0 (2026-12-14) — MAJOR: Java 25 LTS baseline, Maven → Gradle, jpackage

**Rationale** (feature `001-update-dependencies-jdk-lts`, FR-007): the
toolchain had drifted from anything current and supportable — a Java 7
baseline from 2012-era tooling, a Maven build pinned to discontinued
test libraries (JUnit 4.9, `mockito-all` 1.9.0), and packaging plugins
that are unmaintained since 2008 (osxappbundle) or broken (launch4j
profile referenced a stale jar path and a `minVersion 1.7.0` that would
block modern runtimes). This amendment redefines Principle II's baseline
(MAJOR: changed platform guarantee) and the named technology stack:

- Principle II: Java 7 baseline → **Java 25 LTS** baseline (toolchain 25,
  `release 25`); minimum end-user runtime Java 25+. Zero-runtime-
  dependency rule unchanged.
- Build: Maven (`pom.xml`) → **Gradle 9.9.4, Kotlin DSL, committed
  wrapper**. `pom.xml` is deleted; no conflicting second build system.
- Packaging: `osxappbundle-maven-plugin` + `launch4j-maven-plugin`
  (Maven profiles) → **`jpackage` (JDK-built-in)** via OS-conditional
  Gradle tasks `packageMacApp` / `packageWindowsApp`, app-image type,
  bundled runtime, output `current/PairingTimer/`.
- Test stack: JUnit 4.9 + Mockito 1.9.0 → **JUnit Jupiter 6.1.3 +
  Mockito 5.25.0**; `TimerPanelTest` migrated imports/annotations only.
- Workflow commands: `mvn …` → **`./gradlew build|test|jar`**.

**Migration note**: application sources (`src/main/java/**`) are
byte-identical across the migration (behavior freeze, FR-001). The only
source change is the mechanical JUnit 4 → Jupiter migration of
`TimerPanelTest` (imports + annotations; same test count). User-visible
degradations, accepted in the feature's clarification session: the
Windows artifact shape changes from a single launch4j exe (which was
already broken) to a portable app-image folder
(`current/PairingTimer/PairingTimer.exe` + bundled runtime); the macOS
bundle now carries a bundled runtime; the plain jar moves from
`target/PairingTimer.jar` to `build/libs/PairingTimer.jar`.

### v1.0.0 (2026-12-14) — initial ratification

Original baseline: Java 7, Maven, JUnit 4.9/Mockito 1.9.0, launch4j +
osxappbundle packaging. Superseded by v2.0.0 above.