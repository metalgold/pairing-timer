---

description: "Task list for feature 001-update-dependencies-jdk-lts"
---

# Tasks: Update Dependencies, Upgrade to Java 25 LTS, Migrate Maven → Gradle

**Input**: Design documents from `specs/001-update-dependencies-jdk-lts/`

**Prerequisites**: plan.md, spec.md (6 user stories), research.md (R1–R8), data-model.md (D1–D11, I1–I7), contracts/distribution-artifacts.md (C1–C7), quickstart.md (Q1–Q6)

**Tests**: No new test tasks requested. The existing `TimerPanelTest` suite is migrated (not extended) per FR-004 — see T005; the green suite is the merge gate (SC-001).

**Organization**: Tasks grouped by user story. Note: this feature's stories share one build file (`build.gradle.kts`), so US1/US3 implementation validates or extends what US6 creates; story phases still have independent test criteria.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1–US6)
- Exact file paths included in every task

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Environment prerequisites and repo hygiene — nothing builds without these.

- [X] T001 Install JDK 25 LTS (latest update, 25.0.5.1 at research time) on the dev machine; verify `java -version` reports 25.x (dev machine currently has 21.0.13.1; Gradle toolchain per research.md R1)
- [X] T002 [P] Install a local Gradle 9.x distribution (one-time, for wrapper generation only; after T006 `./gradlew` is self-sufficient per FR-011 — no Gradle needed afterwards)
- [X] T003 [P] Add `.gradle/` and `build/` to `.gitignore`, keeping existing `.idea`, `target`, `*.iml` entries (data-model.md D8; quickstart.md Q1)

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Governance gate and test-source migration that MUST complete before any story's build can go green.

**⚠️ CRITICAL**: No user story build validation can pass until this phase is complete.

- [X] T004 Amend `.specify/memory/constitution.md` to **v2.0.0** (MAJOR): Principle II baseline Java 7 → Java 25 LTS; Technology Stack Maven → Gradle 9.9.4 (Kotlin DSL, wrapper), launch4j/osxappbundle → jpackage (JDK-built-in), JUnit 4.9/Mockito 1.9 → JUnit Jupiter 6.1.3/Mockito 5.25.0; workflow commands `mvn` → `./gradlew`; record rationale + migration note per governance (data-model.md D9; FR-007; invariant I6: this commit must land before or with the build migration)
- [X] T005 [P] Migrate `src/test/java/de/itoast/pairingtimer/TimerPanelTest.java` from JUnit 4 to Jupiter — imports and annotations only (`org.junit.Before` → `org.junit.jupiter.api.BeforeEach`, `org.junit.Test` → `org.junit.jupiter.api.Test`, `junit.framework.Assert.assertEquals` → `org.junit.jupiter.api.Assertions.assertEquals`, plus any other `junit.framework` stragglers); no test logic, no fake-`Graphics2D` composition changes, zero tests deleted or disabled (research.md R4; data-model.md D11; FR-004; SC-001)

**Checkpoint**: Constitution amended; test source ready for Jupiter — build work can begin.

---

## Phase 3: User Story 6 - Gradle Build System (Priority: P1) 🎯 MVP

**Goal**: The project builds, tests, and packages with Gradle 9.9.4 (Kotlin DSL, committed wrapper); Maven is gone; no conflicting second build system remains.

**Independent Test**: On a clean checkout with JDK 25 installed, `./gradlew clean build` compiles, runs the full test suite, and produces `build/libs/PairingTimer.jar` — with no Maven or pre-installed Gradle present (spec US6; quickstart.md Q2/Q3b; SC-008).

### Implementation for User Story 6

- [X] T006 Generate the Gradle 9.9.4 wrapper via `gradle wrapper --gradle-version 9.9.4` (requires T002); commit `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties` with `distributionUrl` pinned to `gradle-9.9.4-bin.zip` and sha256 `validateDistributionUrl` set (data-model.md D2; research.md R2; FR-011)
- [X] T007 [P] Create `settings.gradle.kts` with `rootProject.name = "pairing-timer"`
- [X] T008 Create `build.gradle.kts` per data-model.md D1/D3/D5: `java` plugin; group `de.neuland`, version `1.0-SNAPSHOT`; `mavenCentral()`; toolchain `languageVersion = 25`; compile `options.release = 25` with explicit UTF-8; `tasks.test { useJUnitPlatform() }`; test dependencies `platform("org.junit:junit-bom:6.1.3")`, `org.junit.jupiter:junit-jupiter`, `org.mockito:mockito-core:5.25.0`; `tasks.jar` with `archiveBaseName = "PairingTimer"` and manifest `Main-Class: de.itoast.pairingtimer.App` (FR-002/FR-003/FR-010; invariant I1: runtime scope stays empty)
- [X] T009 Delete `pom.xml` — only after T008 reproduces the full Maven capability (compile at 25, test suite, jar with same base name + manifest) (data-model.md D7; FR-011; spec edge case "Build-tool migration": no half-migrated state)
- [X] T010 Run `./gradlew clean build`; verify green suite, jar at `build/libs/PairingTimer.jar`, bytecode `major version: 69` via `javap`, and empty runtime classpath; then re-verify from a copy with no Maven installed (`command -v mvn` → not found) (quickstart.md Q2/Q3b; SC-001/SC-007/SC-008; contracts C3)

**Checkpoint**: MVP — working, Maven-free Gradle build on Java 25. STOP and validate before continuing.

---

## Phase 4: User Story 1 - Modern, Supported Build and Runtime Baseline (Priority: P1)

**Goal**: Every declared dependency/plugin verified at latest stable; Java 25 enforced as the baseline; audit trail recorded.

**Independent Test**: Clean build on latest LTS Java passes and the dependency manifest compares clean against latest stable releases (spec US1; SC-002).

### Validation for User Story 1

- [X] T011 [US1] Audit every declared version in `build.gradle.kts` and the wrapper against latest stable releases (Gradle 9.9.4, junit-bom 6.1.3, mockito-core 5.25.0); record any deviation where "latest" is a pre-release or breaks the build, with rationale (FR-002; SC-002; spec edge case "Unstable latest releases"; research.md R2/R3)
- [X] T012 [US1] Verify zero runtime dependencies: `./gradlew dependencies --configuration runtimeClasspath` shows no resolved artifacts, and `build/libs/PairingTimer.jar` contains only project classes (FR-003; SC-007; invariant I1; contracts C3)
- [X] T013 [US1] Verify the full suite passes with zero failures and zero tests skipped or removed for migration reasons; compare test count against the pre-migration `TimerPanelTest` suite (SC-001; FR-004; invariant I4)

**Checkpoint**: Baseline provably modern and dependency-clean.

---

## Phase 5: User Story 2 - Unchanged Experience for End Users (Priority: P1)

**Goal**: App behavior is byte-for-byte and behaviorally identical to pre-upgrade in all launch modes.

**Independent Test**: Launch with and without arguments and verify defaults, four positional arguments, and pairing/pause alternation match the pre-upgrade version (spec US2; SC-003/SC-004).

### Validation for User Story 2

- [X] T014 [US2] Verify `src/main/java/**` is untouched by the migration: `git diff` against the pre-migration commit shows no changes under `src/main/` (FR-001/FR-005; invariant I3; contracts C2)
- [X] T015 [US2] Launch validation on a display host: `java -jar build/libs/PairingTimer.jar` starts with pre-upgrade defaults (C1), and `java -jar build/libs/PairingTimer.jar 600 300 4 5` behaves per README (pairing seconds, pause seconds, sessions before pause, total sessions); observe one full pairing/pause cycle matches pre-upgrade timing/alternation (quickstart.md Q3; SC-003/SC-004; spec edge case "Rendering/timing differences")

**Checkpoint**: End-user experience proven unchanged.

---

## Phase 6: User Story 3 - Working Platform Distributions (Priority: P2)

**Goal**: All three distribution paths work under Gradle: jar (any OS), macOS `.app` and Windows portable app-image via JDK `jpackage`.

**Independent Test**: On each supported platform, the packaging task produces an artifact that launches the timer; on other platforms the tasks are absent and the build is unaffected (spec US3; FR-006).

### Implementation for User Story 3

- [X] T016 [US3] Implement `packageMacApp` task in `build.gradle.kts`, registered only on macOS hosts (`OperatingSystem.current().isMacOsX`): stage the plain jar into a dedicated jpackage input dir, then run `jpackage --type app-image --name PairingTimer --main-jar PairingTimer.jar --input <staged> --dest current` → `current/PairingTimer/PairingTimer.app` with bundled runtime (data-model.md D4; contracts C4; research.md R5; clarifications Q2)
- [X] T017 [US3] Implement `packageWindowsApp` task in `build.gradle.kts`, registered only on Windows hosts: same jpackage app-image pattern → `current/PairingTimer/PairingTimer.exe` (portable folder; no WiX/installer tooling) (data-model.md D4; contracts C5; clarifications Q2/Q3; replaces launch4j incl. its stale-jar-path and `minVersion 1.7.0` bugs per research.md R6)
- [X] T018 [US3] Verify OS-conditional registration on this (Linux) host: `./gradlew tasks` lists neither packaging task and `./gradlew build` is unaffected (quickstart.md Q4; spec edge case "Cross-platform build verification")

### Validation for User Story 3

- [X] T019 [US3] Per-platform validation on the respective hosts: macOS — `./gradlew packageMacApp` then launch `current/PairingTimer/PairingTimer.app` with no JRE installed; Windows — `./gradlew packageWindowsApp` then launch `current/PairingTimer/PairingTimer.exe` from the portable folder with no WiX installed. Where a host OS is unavailable at dev time, record the verification gap (spec Assumptions; contracts C4/C5 degradation clauses) — **gap recorded 2026-12-14: no macOS/Windows host available at dev time; task registration verified OS-conditional (T018), jpackage invocation reviewed against D4/C4/C5; runtime verification deferred to respective hosts**

**Checkpoint**: All three distribution paths intact (invariant I5).

---

## Phase 7: User Story 4 - Governance and Documentation Consistency (Priority: P2)

**Goal**: Constitution (amended in T004) and README truthfully describe the new state.

**Independent Test**: Review amended constitution + README; new baseline, rationale, and minimum runtime recorded consistently (spec US4; SC-006).

### Implementation for User Story 4

- [X] T020 [US4] Update `README.md` per data-model.md D10 (FR-008; contracts C7): state minimum runtime **Java 25+**; replace build/run instructions with `./gradlew build|test|jar`; fix stale launch examples `ppptimer-1.0-SNAPSHOT.jar` → `build/libs/PairingTimer.jar`; document packaging outputs (`current/PairingTimer/…`) and the Windows portable app-image shape change; note macOS/Windows bundles carry a bundled runtime
- [X] T021 [US4] Governance consistency review: constitution v2.0.0 (T004) and README agree with the implemented state (versions, commands, baseline); no stale `mvn` or `ppptimer-1.0-SNAPSHOT.jar` references remain in README (SC-006; quickstart.md Q5; invariant I7)

**Checkpoint**: Governance and docs consistent — merge gate FR-007/FR-008 satisfied (T004 already committed in Foundational per I6).

---

## Phase 8: User Story 5 - Clean Security and Dependency Posture (Priority: P3)

**Goal**: Updated dependency set verified free of known critical/high-severity vulnerabilities.

**Independent Test**: Scan resolved dependency set against known vulnerability records; results recorded (spec US5; SC-005).

### Validation for User Story 5

- [X] T022 [US5] Scan the resolved dependency set (test scope only — junit-bom 6.1.3, junit-jupiter, mockito-core 5.25.0 — plus the Gradle 9.9.4 distribution itself) against known vulnerability records (e.g. OWASP Dependency-Check or advisory lookups); record results; document any unresolved critical/high finding with rationale (FR-009; SC-005; invariant I1 confirms runtime surface is empty)

**Checkpoint**: Security posture closed out.

---

## Phase 9: Polish & Cross-Cutting Concerns

- [X] T023 [P] Run `quickstart.md` validation end-to-end (Q1–Q6) as the final acceptance pass — **all green 2026-12-14**. Note on Q3b: Maven 3.9.12 was installed on the dev machine mid-session (08:06), so the "`command -v mvn` → not found" step no longer applies; SC-008 was instead proven strictly — clean working-tree copy built with a poison-pill `mvn` first on PATH (logs + exits 1 on any invocation): `BUILD SUCCESSFUL`, poison never triggered → build provably Maven-free (wrapper-only, sha256-pinned distribution)
- [X] T024 [P] Commit hygiene: `git status` clean; only intended changes tracked (`.gradle/`, `build/` ignored); legacy `current/3ptimer.exe`, `current/ppptimer-1.0-SNAPSHOT.jar`, `target/`, stray empty `test/` untouched (data-model.md D7; quickstart.md Q6); confirm constitution amendment commit precedes/aligns with migration commit (invariant I6) — verified: `b1185f6` (constitution v2.0.0) is an ancestor of the migration commit `db9ea3f` ✓

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: T001 blocks T010 (build needs JDK 25); T002 blocks T006 (wrapper generation); T003 independent
- **Foundational (Phase 2)**: T004 gates the *merge* (I6), not the build work; T005 blocks T010 (green suite needs migrated test source)
- **US6 (Phase 3)**: T006←T002; T008←T006; T009←T008; T010←T001,T005,T006,T008,T009 — **blocks US1/US2/US3 validation**
- **US1 (Phase 4)**: after US6 (audits the build files it creates)
- **US2 (Phase 5)**: after US6 (needs the built jar)
- **US3 (Phase 6)**: after US6 (extends `build.gradle.kts`); T017 after T016 (shared file/pattern); T019 after T016–T018
- **US4 (Phase 7)**: T021 after T004 + T020; T020 can run in parallel with US2/US3/US5 work (different file)
- **US5 (Phase 8)**: after US6 (needs the final resolved dependency set); parallelizable with US2/US3/US4
- **Polish (Phase 9)**: after all stories

### User Story Dependencies (all P1 stories form the MVP spine)

- **US6 (P1)**: foundation — everything lands on the Gradle build
- **US1 (P1)**: depends on US6 files; validation-only
- **US2 (P1)**: depends on US6 artifact; validation-only
- **US3 (P2)**: depends on US6 build script; adds packaging tasks
- **US4 (P2)**: independent files (README) + T004 gate; validation-only
- **US5 (P3)**: depends on US6 resolved deps; validation-only

### Within Each User Story

- Build/config tasks before validation tasks
- Shared-file tasks (`build.gradle.kts`: T016 → T017) serialize; different files carry [P]

### Parallel Opportunities

- Phase 1: T002 ∥ T003 (T001 is env setup, run first)
- Phase 2: T004 ∥ T005 (different files)
- Phase 3: T006 ∥ T007
- After US6: T020 (README) ∥ T022 (security scan) ∥ US2 validation — all different files/artifacts
- US3 (build.gradle.kts edits) must NOT run parallel with T008-era work or US1 audits of the same file

---

## Parallel Example: User Story 6

```bash
# After T002 (local Gradle) and T001 (JDK 25):
Task: "Generate Gradle 9.9.4 wrapper (T006)"        # gradlew + gradle/wrapper/*
Task: "Create settings.gradle.kts (T007)"           # different file — parallel OK
# Then serialize: T008 (build.gradle.kts) → T009 (delete pom.xml) → T010 (green build)
```

---

## Implementation Strategy

### MVP First (US6 — the build system)

1. Complete Phase 1: Setup (JDK 25, local Gradle, .gitignore)
2. Complete Phase 2: Foundational (constitution amendment, test migration)
3. Complete Phase 3: User Story 6 (wrapper, build script, pom deletion, green Maven-free build)
4. **STOP and VALIDATE**: `./gradlew clean build` green, bytecode 69, jar launches (quickstart Q2/Q3)
5. This alone delivers the core request on a usable build

### Incremental Delivery

1. Setup + Foundational → governance gate + test source ready
2. + US6 → working Gradle/Java 25 build (MVP)
3. + US1 → dependency posture proven (SC-002/SC-007)
4. + US2 → behavior-frozen proven (SC-004)
5. + US3 → all three distribution paths (FR-006)
6. + US4 → docs/governance consistent (SC-006)
7. + US5 → security scan closed (SC-005)
8. Polish → quickstart Q1–Q6 full pass

### Notes

- [P] tasks = different files, no incomplete dependencies
- Commit after each task or logical group; T004 must be committed before/with the migration (I6)
- Watch item (research R3): Mockito 5 agent self-attach warning on JDK 21+ — escalate to explicit `-javaagent` jvmArgs only if JDK 25 turns it into an error
- Stop at any checkpoint to validate independently
