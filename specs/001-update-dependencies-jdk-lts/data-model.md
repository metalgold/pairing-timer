# Data Model: Update All Dependencies & Java 25 LTS

**Feature**: `specs/001-update-dependencies-jdk-lts` | **Date**: 2026-12-14

This feature has no domain entities (the app is stateless). The "data" it
operates on is **build configuration**. This document models those
entities so the implementation phase has an exact, checkable target state,
and so validation (SC-001..SC-007) can be expressed as field comparisons.

---

## Entity: Dependency

A test/compile-scope library coordinate in `pom.xml`.

| Field | Type | Rules |
|---|---|---|
| groupId | string | required |
| artifactId | string | required |
| version | string | must be an exact stable release (no ranges, no `-M`/`-SNAPSHOT`/alpha unless only version that exists — see osxappbundle) |
| scope | enum `test` | must be `test`; **no compile/runtime-scope dependency may exist** (Constitution II, FR-003) |

**State transitions**: none (single final state).

### Target instances

| # | groupId | artifactId | current | target | scope |
|---|---|---|---|---|---|
| D1 | org.junit | junit-bom | — (absent) | **6.1.3** | import (dependencyManagement) |
| D2 | org.junit.jupiter | junit-jupiter | junit:junit **4.9** | **6.1.3** | test |
| D3 | org.mockito | mockito-core | org.mockito:mockito-all **1.9.0** | **5.25.0** | test |

**Removed instances**: `junit:junit:4.9`, `org.mockito:mockito-all:1.9.0`
(both discontinued/obsolete; removal satisfies FR-002's "up to date").

**Validation rules** (from spec):
- V1: every `<dependency>` has scope `test` (or is a `import` BOM) — no
  runtime scope (FR-003, Constitution II).
- V2: no version contains `-M`, `-rc`, `-SNAPSHOT` (exception:
  osxappbundle `1.0-alpha-2`, the only version above 1.0-alpha-1 in
  existence — see BuildPlugin P5).

## Entity: BuildPlugin

A `<plugin>` coordinate in `pom.xml` (build or profile).

| Field | Type | Rules |
|---|---|---|
| groupId | string | required |
| artifactId | string | required |
| version | string | **must be explicitly pinned** (unpinned = violation of FR-002 reproducibility intent) |

### Target instances

| # | groupId | artifactId | current | target | location |
|---|---|---|---|---|---|
| P1 | org.apache.maven.plugins | maven-compiler-plugin | unpinned | **3.16.0** | build |
| P2 | org.apache.maven.plugins | maven-jar-plugin | unpinned | **3.5.1** | build |
| P3 | org.apache.maven.plugins | maven-surefire-plugin | implicit default | **3.6.1** | build (explicitly added) |
| P4 | com.akathist.maven.plugins.launch4j | launch4j-maven-plugin | unpinned | **2.7.0** | windows profile |
| P5 | org.codehaus.mojo | osxappbundle-maven-plugin | 1.0-alpha-1 | **1.0-alpha-2** | mac profile |

## Entity: CompilerSetting

The Java language level configuration.

| Field | current | target | Rules |
|---|---|---|---|
| `<source>` / `<target>` | 1.7 / 1.7 | — (removed) | replaced by `release` |
| `<maven.compiler.release>` | — | **25** | property in `<properties>`; single source of truth for main + test compile level |
| `project.build.sourceEncoding` | UTF-8 | UTF-8 | unchanged |

## Entity: PackagingSetting

Distribution-affecting configuration inside plugins (Principle V / FR-005).

| Field | current | target | Rules |
|---|---|---|---|
| osxappbundle `<jvmVersion>` | `1.7+` | `25+` (or removed to inherit build JDK) | must not promise an outdated floor |
| launch4j `<jre><minVersion>` | `1.7.0` | **`25`** | exe must refuse JREs below 25 |
| launch4j `<jar>` | `target/ppptimer-1.0-SNAPSHOT.jar` (stale) | `target/PairingTimer.jar` | must match `<finalName>` output; latent bug fixed in scope (R6) |
| jar manifest mainClass | `de.itoast.pairingtimer.App` | unchanged | FR-001 |
| `<finalName>` | `PairingTimer` | unchanged | FR-001 |

## Entity: SourceFileMigrationScope

Defines which sources may change and how (FR-001: main behavior frozen).

| Path | Change allowed | Migration |
|---|---|---|
| `src/main/java/**/*.java` (14 files) | **none** | — |
| `src/test/java/de/itoast/pairingtimer/TimerPanelTest.java` | imports + annotations only | `org.junit.Before`→`BeforeEach`, `org.junit.Test`→Jupiter `@Test`, `junit.framework.Assert.assertEquals`→`org.junit.jupiter.api.Assertions.assertEquals` |

## Entity: ConstitutionAmendment

Governance artifact required by Constitution II + Governance (FR-007).

| Field | current | target |
|---|---|---|
| Version line | 1.0.0 | **2.0.0** (MAJOR: platform guarantee redefined) |
| Principle II title | "Java 7 Baseline, Zero Runtime Dependencies" | "Java 25 Baseline, Zero Runtime Dependencies" |
| Principle II body | Java 7 source/target 1.7 | Java 25, `<maven.compiler.release>25</maven.compiler.release>`; zero-runtime-dep rule unchanged |
| Technology Stack section | Java 7; JUnit 4.9; Mockito 1.9.0 | Java 25; JUnit Jupiter 6.1.3; Mockito 5.25.0; pinned plugins P1–P5 |
| Last Amended | 2026-12-14 | date of amendment; rationale recorded inline |

**Sequencing rule**: the amendment MUST be committed **before or with**
the pom/toolchain change, never after (Constitution: "before it is merged").

## Entity: DocumentationUpdate

| Field | current | target | Rule |
|---|---|---|---|
| `README.md` minimum runtime statement | "any JRE 1.7+" (implied) | **Java 25+** | FR-008; README is authoritative per Constitution Governance |

---

## Cross-entity invariants (validation checklist inputs)

1. **I1 (FR-003)**: ∃ no dependency with compile/runtime scope.
2. **I2 (FR-002)**: ∀ BuildPlugin.version and ∀ Dependency.version ≠ empty.
3. **I3 (FR-001)**: main-source diff = ∅; test diff ⊆ {imports, annotations}.
4. **I4 (SC-002/SC-004)**: `mvn clean test` exits 0 on JDK 25 with the
   migrated suite (test count ≥ current, i.e. no silently dropped tests).
5. **I5 (FR-005)**: jar builds here; mac/windows profiles configured
   per PackagingSetting targets (verified on respective OS at release).
6. **I6 (FR-007)**: ConstitutionAmendment exists at v2.0.0 with rationale.