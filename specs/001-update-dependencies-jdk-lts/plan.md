# Implementation Plan: Update Dependencies, Upgrade to Java 25 LTS, and Migrate Maven → Gradle

**Branch**: `001-update-dependencies-jdk-lts` (working on `master`) | **Date**: 2026-12-14 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/001-update-dependencies-jdk-lts/spec.md` (incl. Clarifications session 2026-12-14: Gradle migration folded in; jpackage for macOS + Windows; Windows portable app-image)

## Summary

Modernize the 3ptimer toolchain in one change: replace the Maven build with
**Gradle 9.9.4** (Kotlin DSL, committed wrapper), compile and run on
**Java 25 LTS** (toolchain `release 25`), move test libraries to
**JUnit Jupiter 6.1.3** + **Mockito 5.25.0** (migrating the single JUnit 4
test class), and replace the abandoned packaging plugins
(osxappbundle/launch4j) with JDK-built-in **`jpackage`** driven by
OS-conditional Gradle tasks — macOS `.app` and Windows portable
app-image (`PairingTimer.exe`), output to `current/`. Application sources
stay untouched; `pom.xml` is deleted; the constitution is amended to
**v2.0.0** (Java 25 baseline, Gradle, jpackage, updated test stack) before
merge (FR-007), and the README is updated (Java 25+ minimum, new build
commands, corrected jar name) (FR-008). Zero runtime dependencies are
introduced (FR-003/SC-007).

## Technical Context

**Language/Version**: Java 25 LTS — build toolchain and minimum runtime
(latest public update 25.0.5.1, 2026-11-17). Gradle 9.x itself requires
Java 17+ to run; full Java 25 support since Gradle 9.1.0.

**Primary Dependencies**: None at runtime (Constitution II / FR-003). Test
scope only: `org.junit:junit-bom:6.1.3` (import platform),
`org.junit.jupiter:junit-jupiter`, `org.mockito:mockito-core:5.25.0`
(replaces discontinued `mockito-all`).

**Storage**: N/A (stateless app; configuration via positional CLI args).

**Testing**: JUnit Jupiter 6.1.3 via Gradle's native JUnit Platform
support (`test { useJUnitPlatform() }`), Mockito 5.25.0. `TimerPanelTest`
(1509 lines, fake `Graphics2D`, BDD-style mocks) migrates imports and
annotations only.

**Target Platform**: Desktop JVM (Swing) on macOS, Windows, Linux.
Distributions after migration:
- plain jar: `build/libs/PairingTimer.jar` (name preserved from Maven
  `finalName`; location follows Gradle convention),
- macOS app bundle: `jpackage --type app-image` → `current/PairingTimer/PairingTimer.app` (mac build host),
- Windows executable: `jpackage --type app-image` →
  `current/PairingTimer/PairingTimer.exe` (windows build host, portable,
  no WiX),
- jpackage app-image bundles a trimmed JRE runtime → zero-config launch
  (Constitution V) with no JRE installation needed on target machines.

**Project Type**: Single Gradle project (`java` plugin), group
`de.neuland`, artifact `pairing-timer`, version `1.0-SNAPSHOT`, main class
`de.itoast.pairingtimer.App`, archive base name `PairingTimer`.

**Constraints/Goals**: Constitution-conformant; no new runtime
dependencies; app behavior unchanged (FR-001/FR-005); full test suite
green before commit (Principle IV / SC-004); wrapper-committed,
Maven-free build (FR-011, SC-008); README + constitution v2.0.0 updated
(FR-007/FR-008, SC-006).

**Environment notes** (verified 2026-12-14, Linux dev machine):
- Installed JDK: **21.0.13.1** → JDK 25 must be installed (toolchain 25
  for compile/test; Gradle itself may run on 21).
- **Neither Maven nor Gradle installed** → wrapper must be generated once
  with a local Gradle install (or hand-seeded), then `./gradlew` is
  self-sufficient (FR-011).
- `jpackage` binary present (`/usr/bin/jpackage`, JDK 21) — packaging
  tasks are registered per-OS only, so Linux never runs them.
- Repo quirks found: `.gitignore` lacks `.gradle/`+`build/` (must add);
  root `test/` is an empty stray dir (leave); `current/` holds legacy
  `3ptimer.exe` + `ppptimer-1.0-SNAPSHOT.jar` (leave; note in tasks);
  README documents the stale jar name `ppptimer-1.0-SNAPSHOT.jar`
  (fix under FR-008).

## Constitution Check

Gates evaluated against `.specify/memory/constitution.md` v1.0.0:

| Principle | Status | Notes |
|---|---|---|
| I. Single Purpose, Small Footprint | ✅ PASS | No features/abstractions/UI changes. Build config simplified (one pom.xml → standard Gradle layout). jpackage app-images bundle a runtime — larger downloads, but *reduces* end-user setup; justified under Principle V's zero-config promise, documented in amendment. |
| II. Java 7 Baseline, Zero Runtime Dependencies | ⚠️ CONFLICT → RESOLVED BY AMENDMENT | The feature redefines the baseline (Java 25) *and* the build tool (Maven→Gradle) *and* packaging tooling — all named in the constitution. Amendment path is mandated by the constitution itself and scheduled in scope (FR-007, v2.0.0 MAJOR). Zero-runtime-dependency rule preserved: JUnit/Mockito stay test-scope; jpackage runtime is a packaging output, not a project dependency. |
| III. Composition over Inheritance | ✅ PASS | No new abstractions; test keeps its fake-`Graphics2D` composition. |
| IV. Headless-Testable Core | ✅ PASS | Seam unchanged; `./gradlew test` green is the merge gate (SC-004). |
| V. Cross-Platform, Zero-Config Launch | ⚠️ RISK → MITIGATED BY DESIGN | Maven profiles → OS-conditional Gradle tasks; jpackage replaces both dead plugins with one JDK-built-in tool (maintained by Oracle with the JDK, unlike 2008-era osxappbundle). app-image bundles a runtime → launch truly zero-config. Residual risk: packaging verifiable only on each target OS (documented gap, spec Assumptions); jar path verified on Linux (SC-003/SC-008). |

**Gate result**: PROCEED — the only conflicts are the feature's explicit
subject matter, resolved by the scheduled v2.0.0 amendment. No unresolved
clarifications (all three session questions answered in spec).

## Project Structure

### Documentation (this feature)

```text
specs/001-update-dependencies-jdk-lts/
├── plan.md              # this file
├── research.md          # Phase 0: version research & migration decisions
├── data-model.md        # Phase 1: build-config entity model
├── quickstart.md        # Phase 1: validation guide
├── contracts/
│   └── distribution-artifacts.md  # Phase 1: user-facing artifact contracts
└── checklists/
    └── requirements.md  # quality checklist (16/16 pass)
```

### Source Code (this repository)

```text
settings.gradle.kts      # NEW: root project name
build.gradle.kts         # NEW: java plugin, toolchain 25, deps, test config,
                         #      jar naming, OS-conditional jpackage tasks
gradlew, gradlew.bat,    # NEW: Gradle 9.9.4 wrapper (+ sha256 validation)
gradle/wrapper/*
pom.xml                  # DELETED (FR-011: no conflicting second build system)
.gitignore               # MODIFIED: add .gradle/, build/ (keep target/ ignore
                         #   until legacy dirs are pruned)
README.md                # MODIFIED: Java 25+ minimum, ./gradlew commands,
                         #   corrected jar name (FR-008)
src/main/java/…          # UNTOUCHED (FR-001)
src/test/java/de/itoast/pairingtimer/
└── TimerPanelTest.java  # MODIFIED: JUnit 4 → Jupiter (imports/annotations only)
.specify/memory/constitution.md  # AMENDED: v2.0.0 before merge (FR-007)
```

**Structure Decision**: Standard Gradle single-project layout; no new
packages, modules, or source files beyond build scripts and wrapper.

## Phase 0: Research → `research.md`

All unknowns resolved (full rationale in research.md):

- **R1** Java 25 LTS via Gradle toolchain (`languageVersion = 25`,
  `options.release = 25`); dev machine needs JDK 25 installed for
  compile/test (Gradle itself runs on 17+).
- **R2** Gradle **9.9.4** (latest stable, 2026-12-10; sha256-verified
  wrapper) with **Kotlin DSL** (`build.gradle.kts`) — Gradle's recommended
  default; 9.1.0+ fully supports Java 25.
- **R3** Test stack: `junit-bom:6.1.3` platform + `junit-jupiter` +
  `mockito-core:5.25.0`; Gradle native JUnit Platform
  (`useJUnitPlatform()`); mechanical test migration (R4 details).
- **R5** Packaging: JDK `jpackage --type app-image` via two
  OS-conditional Gradle tasks (`packageMacApp`, `packageWindowsApp`)
  writing to `current/`; runtime bundled → zero-config; no WiX; jar staged
  into a jpackage input dir.
- **R6** Migration mechanics: delete `pom.xml`; `.gitignore` += `.gradle/`,
  `build/`; wrapper generated once via local Gradle install; legacy
  `current/` binaries and stray empty `test/` dir left untouched (out of
  scope, noted).
- **R7** Constitution amendment v2.0.0: Principle II → Java 25 baseline;
  Technology Stack → Gradle 9.9.4/Kotlin DSL, jpackage, JUnit 6.1.3,
  Mockito 5.25.0; workflow commands → `./gradlew build|test`; rationale +
  migration note recorded; committed before/with the build change.
- **R8** README updates: minimum runtime Java 25+, `./gradlew` build &
  run commands, corrected artifact name (`PairingTimer.jar`, was stale
  `ppptimer-1.0-SNAPSHOT.jar`).

## Phase 1: Design → `data-model.md`, `contracts/`, `quickstart.md`

- `data-model.md`: entities BuildScript, Wrapper, Dependency, GradleTask,
  CompilerSetting, PackagingSetting, RemovedArtifact,
  ConstitutionAmendment, DocumentationUpdate, IgnoreRule — with
  current→target tables and invariants I1–I7.
- `contracts/distribution-artifacts.md`: C1 zero-arg launch, C2 CLI args,
  C3 jar (`build/libs/PairingTimer.jar`), C4 mac `.app` (jpackage),
  C5 Windows app-image exe (jpackage, no WiX), C6 headless test seam
  (`./gradlew test`), C7 governance.
- `quickstart.md`: Q1 build-file state, Q2 `./gradlew clean build` +
  bytecode check, Q3/Q3b launch & args, Q4 platform packaging (per-OS,
  documented gap on Linux), Q5 governance/docs diff, Q6 cleanup.

## Constitution Check (post-design)

Re-evaluated after design: PROCEED. No runtime dependencies added (I1);
all build tooling pinned and wrapper-committed (I2); main sources frozen
(I3); test gate preserved and strengthened with an explicit platform
check (I4); packaging consolidated onto a JDK-maintained tool with
bundled runtimes, improving Principle V's zero-config promise while
keeping the per-OS verification gap honest (I5); amendment scheduled
before merge (I6); docs updated (I7). No violations → Complexity Tracking
empty.

## Complexity Tracking

No violations requiring justification — runtime behavior and dependency
surface are unchanged; the change replaces unmaintained tooling with
JDK/Gradle-standard mechanisms.