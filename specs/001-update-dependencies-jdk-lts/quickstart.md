# Quickstart: Validation Guide

**Feature**: 001-update-dependencies-jdk-lts | **Date**: 2026-12-14

Runnable scenarios proving the feature works end-to-end. References:
[data-model.md](../data-model.md) (target build state),
[contracts/distribution-artifacts.md](contracts/distribution-artifacts.md)
(C1–C7). Implementation detail lives in `tasks.md`, not here.

## Prerequisites

- **JDK 25** installed (dev machine currently has 21.0.13.1 — install
  before starting; Gradle toolchain may auto-provision, but an explicit
  install keeps builds reproducible).
- **One-time**: a local Gradle 9.x installation to generate the wrapper
  (`gradle wrapper --gradle-version 9.9.4`); after that `./gradlew` is
  self-sufficient (FR-011).
- Linux host used here for Q1–Q3/Q6; Q4 requires the respective OS host
  (documented verification gap, spec Assumptions).

## Q1 — Build-file state (static review)

- **Do**: Inspect the repo root after implementation.
- **Expect**: `build.gradle.kts`, `settings.gradle.kts`, `gradlew`,
  `gradlew.bat`, `gradle/wrapper/*` present (D1–D2); `pom.xml` **absent**
  (D7); `.gitignore` contains `.gradle/` and `build/` (D8); no Maven or
  plugin references remain outside `specs/` and history.

## Q2 — Clean build + test gate

- **Do**:
  ```bash
  ./gradlew clean build
  ```
- **Expect**: Compiles with toolchain 25, full `TimerPanelTest` suite
  passes (same test count as pre-migration, I4), jar produced at
  `build/libs/PairingTimer.jar`. Verify bytecode level:
  ```bash
  javap -verbose -cp build/libs/PairingTimer.jar \
    de.itoast.pairingtimer.App | grep major
  ```
  → `major version: 69` (Java 25). Zero runtime dependencies: jar contains
  only project classes (SC-007, I1).

## Q3 — Jar launch (contracts C1/C2)

- **Do** (with a display available):
  ```bash
  java -jar build/libs/PairingTimer.jar
  java -jar build/libs/PairingTimer.jar 600 300 4 5
  ```
- **Expect**: App starts with defaults (C1); with arguments, the timer
  sequence matches pre-migration behavior (C2, FR-005). Quit cleanly.

## Q3b — No-Maven proof (SC-008)

- **Do**: `command -v mvn` → not found (already true on dev machine);
  run Q2 again from a clean clone/copy.
- **Expect**: Full green build+test with only the wrapper and a JDK — no
  Maven installation involved.

## Q4 — Platform packaging (contracts C4/C5, per-OS hosts)

- **macOS host**: `./gradlew packageMacApp` →
  `current/PairingTimer/PairingTimer.app` exists; double-click launches
  the timer with **no JRE installed** on the machine (C4).
- **Windows host**: `./gradlew packageWindowsApp` →
  `current/PairingTimer/PairingTimer.exe` inside a portable folder;
  double-click launches the timer; no WiX installed on the build machine
  (C5).
- **Linux host**: both tasks must be **absent** from `./gradlew tasks`
  (OS-conditional registration); `./gradlew build` unaffected.
- Where a host OS is unavailable at dev time, record the gap (spec
  Assumptions) — configuration correctness still reviewable via D4.

## Q5 — Governance & docs (contract C7)

- **Do**: Review `.specify/memory/constitution.md` (now v2.0.0: Java 25
  baseline, Gradle 9.9.4/Kotlin DSL, jpackage, JUnit 6.1.3/Mockito 5.25.0,
  rationale recorded — D9) and `README.md` (Java 25+ stated; `./gradlew`
  commands; jar name/path corrected to `build/libs/PairingTimer.jar`;
  packaging outputs + Windows shape change documented — D10).
- **Expect**: FR-007/FR-008 satisfied; no stale `mvn` or
  `ppptimer-1.0-SNAPSHOT.jar` references in README.

## Q6 — Cleanup

- **Do**: `git status` → only intended changes tracked; `.gradle/` and
  `build/` ignored. Confirm legacy `current/3ptimer.exe`,
  `current/ppptimer-1.0-SNAPSHOT.jar`, and `target/` untouched (D7).
- **Expect**: Working tree clean after commits; constitution amendment
  committed before/with the migration (I6).