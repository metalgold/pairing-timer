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

### II. Java 7 Baseline, Zero Runtime Dependencies

The codebase MUST compile and run on Java 7 (source/target 1.7) and MUST
NOT introduce runtime (compile-scope) dependencies. Test-scope libraries
(JUnit, Mockito) are allowed. A new runtime dependency or a Java version
bump requires a constitution amendment before it is merged.

Rationale: the distribution targets (macOS bundle, Windows exe, plain
jar) promise "runs on any JRE 1.7+ machine"; the current build ships no
runtime libraries and must stay that way.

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
suite (`mvn test`) MUST pass before any change is committed. New logic
MUST ship with tests; pure rendering code MAY be exempt only when no
headless seam exists, and creating such a seam is preferred.

Rationale: the README records that the project is not strictly TDD, but
tests exist and a pre-commit gate is part of its history; this principle
keeps that promise testable without mandating test-first ceremony.

### V. Cross-Platform, Zero-Config Launch

The app MUST start with zero arguments using sensible defaults and MUST
accept the documented positional arguments (pairing seconds, pause
seconds, sessions before pause, total sessions). Builds MUST keep working
for all three distributions: plain jar, macOS app bundle (auto-activated
on mac), and Windows executable (launch4j, auto-activated on windows).

Rationale: the README documents both launch modes and the pom profiles
produce native bundles per OS; a change that breaks either platform's
packaging is a regression.

## Technology Stack & Constraints

- Language: Java 7 (`source`/`target` 1.7), UTF-8 source encoding.
- Build: Maven (`pom.xml`), artifact `de.neuland:pairing-timer`, final
  name `PairingTimer`, main class `de.itoast.pairingtimer.App`.
- UI: Java Swing only; no additional GUI frameworks.
- Test libraries: JUnit 4.9 and Mockito 1.9.0 (test scope only).
- Packaging: `maven-jar-plugin` for the jar; `osxappbundle-maven-plugin`
  (macOS profile) and `launch4j-maven-plugin` (Windows profile) produce
  native bundles into `current/`.
- License: GNU GPL v2 (see `LICENSE.md`); all contributed code MUST be
  compatible with GPL v2.
- IDE artifacts (`.idea`, `*.iml`) and build output (`target/`) MUST stay
  out of version control (see `.gitignore`).

## Development Workflow

- Build and verify with Maven: `mvn clean package` (or `mvn test` for the
  test gate alone). The suite MUST be green before commit; a pre-commit
  test gate is part of the project's history.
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
- Runtime guidance: this file, together with `README.md` and `pom.xml`,
  is the authoritative source for stack, workflow, and launch behavior.

**Version**: 1.0.0 | **Ratified**: 2026-12-14 | **Last Amended**: 2026-12-14
