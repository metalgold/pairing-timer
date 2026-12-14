# Implementation Plan: Update All Dependencies & Upgrade to Java 25 LTS

**Branch**: `001-update-dependencies-jdk-lts` (working on `master`) | **Date**: 2026-12-14 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/001-update-dependencies-jdk-lts/spec.md`

## Summary

Upgrade the 3ptimer build from Java 7 / JUnit 4.9 / mockito-all 1.9.0 to
the latest stable toolchain: Java 25 LTS (`<release>25</release>`), JUnit
Jupiter 6.1.3, Mockito 5.25.0, and current pinned versions of all Maven
build plugins (compiler 3.16.0, jar 3.5.1, surefire 3.6.1, launch4j 2.7.0,
osxappbundle 1.0-alpha-2). Application source is untouched; only the test
class migrates from JUnit 4 / `junit.framework.Assert` to Jupiter
assertions. The constitution (Principle II mandates a Java 7 baseline and
forbids runtime dependencies) conflicts with the feature and MUST be
amended to v2.0.0 **before** merge, per its Governance section (FR-007).
Zero runtime dependencies are introduced (FR-003); all three distribution
paths (jar, macOS bundle, Windows exe) must keep working (FR-005,
Principle V).

## Technical Context

**Language/Version**: Java 25 LTS (build and runtime; current build is
source/target 1.7). Latest public update at plan time: 25.0.5.1 (2026-11-17).

**Primary Dependencies**: None at runtime (Principle II / FR-003 — must
stay that way). Test-scope only: `org.junit:junit-bom:6.1.3` (Jupiter),
`org.mockito:mockito-core:5.25.0` (replaces discontinued `mockito-all`).

**Storage**: N/A (stateless app; configuration via CLI args).

**Testing**: JUnit Jupiter 6.1.3 via maven-surefire-plugin 3.6.1
(native JUnit Platform support), Mockito 5.25.0. Existing
`TimerPanelTest` (1509 lines, fake `Graphics2D`, BDD-style mocks) migrates
to `@BeforeEach` + `org.junit.jupiter.api.Assertions`.

**Target Platform**: Desktop JVM (Swing) on macOS, Windows, Linux;
distributions: plain jar (`target/PairingTimer.jar`), macOS `.app`
(`osxappbundle-maven-plugin`, mac profile), Windows `.exe`
(`launch4j-maven-plugin`, windows profile).

**Project Type**: Single Maven module, `jar` packaging, artifact
`de.neuland:pairing-timer:1.0-SNAPSHOT`, main class
`de.itoast.pairingtimer.App`, `finalName` `PairingTimer`.

**Constraints/Goals**: Constitution-conformant (Principle I–V), no new
runtime dependencies, behavior unchanged (FR-001), all tests green before
commit (Principle IV / SC-004), README states new Java 25 minimum
(FR-008).

**Scale/Scope**: 14 main sources (~793 LOC, untouched), 1 test class
(migrated), 1 `pom.xml`, 1 constitution amendment, 1 README edit.

**Environment notes** (verified 2026-12-14 on the dev machine):
- Installed JDK is **21.0.13.1** — JDK 25 must be installed (e.g. via SDKMAN!
  or system package) before the build can target release 25.
- **Maven is not installed** — must be installed (any recent 3.9.x/4.x).
- `jpackage` is available but is explicitly NOT adopted (out of scope,
  Principle V keeps existing packaging paths).

## Constitution Check

Gates evaluated against `.specify/memory/constitution.md` v1.0.0:

| Principle | Status | Notes |
|---|---|---|
| I. Single Purpose, Small Footprint | ✅ PASS | No features, abstractions, or UI changes. Fewer/updated test libs only. |
| II. Java 7 Baseline, Zero Runtime Dependencies | ⚠️ CONFLICT → RESOLVED BY AMENDMENT | Feature *is* a Java version bump. Constitution itself mandates: "a Java version bump requires a constitution amendment before it is merged" (FR-007). Plan includes amendment to v2.0.0 (MAJOR: platform guarantee "runs on JRE 1.7+" changes to "Java 25+"). Zero-runtime-dependency rule is preserved — JUnit/Mockito stay test-scope. |
| III. Composition over Inheritance | ✅ PASS | No new abstractions. Test keeps its existing fake-`Graphics2D` composition. |
| IV. Headless-Testable Core | ✅ PASS | `TimerPanelTest` remains the headless seam; suite must be green (`mvn test`) before commit. |
| V. Cross-Platform, Zero-Config Launch | ⚠️ RISK | All three distribution paths must keep building and launching with a Java 25 runtime. Risks: osxappbundle plugin is a 2008 alpha; launch4j exe must declare Java 25 JRE requirement. Mitigation in research.md R5/R6; SC-003 requires jar path verified here, bundle/exe paths verified by config + release checklists. |

**Gate result**: PROCEED — the only conflict (Principle II) is the feature's
explicit subject and the constitution provides the amendment path, which is
scheduled as task-group in scope (FR-007). No unresolved clarifications.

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
    └── requirements.md  # quality checklist (all items pass)
```

### Source Code (this repository)

```text
pom.xml                  # MODIFIED: Java 25, dep/plugin version bumps, JUnit 5/6 migration
src/main/java/…          # UNTOUCHED (behavior must not change — FR-001)
src/test/java/de/itoast/pairingtimer/
└── TimerPanelTest.java  # MODIFIED: JUnit 4 → Jupiter, junit.framework.Assert → Assertions,
                         #           @Before → @BeforeEach (imports/annotations only)
.specify/memory/constitution.md  # AMENDED: v2.0.0 (Principle II, stack table, governance note)
README.md                # MODIFIED: minimum runtime = Java 25 (FR-008)
```

**Structure Decision**: No new modules, packages, or files outside the
existing layout; this is a toolchain upgrade, not a structural change.

## Phase 0: Research → `research.md`

All open questions resolved (see research.md for full rationale):

- **R1** Latest Java LTS = 25 (25.0.5.1, Nov 2026); compile with
  `<maven.compiler.release>25</maven.compiler.release>`.
- **R2** Latest test stack: JUnit `6.1.3` (stable line; 6.2.0-M1 is a
  milestone — excluded), via `junit-bom`; Mockito `mockito-core:5.25.0`
  replaces the discontinued `mockito-all:1.9.0`. JUnit 6 requires Java 17+,
  Mockito 5 requires Java 11+ — both satisfied by the Java 25 toolchain.
- **R3** Plugin pins: compiler 3.16.0, jar 3.5.1, surefire 3.6.1
  (explicitly added — unpinned surefire is the current hidden default and
  JUnit Platform discovery depends on a 3.x surefire), launch4j 2.7.0
  (currently unpinned), osxappbundle 1.0-alpha-1 → 1.0-alpha-2 (only newer
  version that exists).
- **R4** Test migration is mechanical: `@Before`→`@BeforeEach`,
  `junit.framework.Assert.assertEquals`→`org.junit.jupiter.api.Assertions.assertEquals`
  (same expected/actual order), `mock(TimerConfiguration.class)` and
  `BDDMockito.given` unchanged in Mockito 5.
- **R5** osxappbundle risk: plugin unmaintained since 2008; keep
  1.0-alpha-2, bump `<jvmVersion>` to 25+, verify on mac; documented
  fallback = keep the jar as the guaranteed artifact (SC-003) and file the
  bundle issue separately.
- **R6** launch4j: bump plugin to 2.7.0, set `<minVersion>25</minVersion>`
  in the JRE block; fix the stale jar path (`target/ppptimer-1.0-SNAPSHOT.jar`
  vs actual `target/PairingTimer.jar` — pre-existing bug, in scope since
  the exe path is part of FR-005).

## Phase 1: Design → `data-model.md`, `contracts/`, `quickstart.md`

- `data-model.md`: models the build configuration entities (dependency
  coordinates, plugin coordinates, compiler settings) with current → target
  values and validation rules from the spec.
- `contracts/distribution-artifacts.md`: the user-facing contracts that must
  not regress — CLI argument contract, zero-config launch, and the three
  distribution artifacts.
- `quickstart.md`: step-by-step validation scenarios (toolchain install,
  `mvn clean test`, `mvn clean package`, launch verification, constitution
  amendment check).

## Constitution Check (post-design)

Re-evaluated after design: still PROCEED. The design adds no runtime
dependencies, no new abstractions, keeps the headless test seam, and
addresses the Principle II conflict via the scheduled v2.0.0 amendment
(documented in `data-model.md` entity "ConstitutionAmendment" and
`quickstart.md` step 5). Principle V risk is mitigated by explicit pinning
of both packaging plugins and a dedicated validation scenario.

## Complexity Tracking

No violations requiring justification — the feature changes no runtime
behavior and adds no dependencies (only removes the abandoned
`mockito-all` and adds nothing at runtime).