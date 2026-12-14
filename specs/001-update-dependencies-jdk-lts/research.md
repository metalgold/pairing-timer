# Phase 0 Research: Dependency Modernization, Java 25 LTS, Maven → Gradle

**Feature**: 001-update-dependencies-jdk-lts | **Date**: 2026-12-14
**Input**: spec.md (incl. Clarifications session 2026-12-14) + Technical Context unknowns

All versions verified against live sources on 2026-12-14.

## R1 — Java baseline: 25 (LTS)

- **Decision**: Compile and run on Java 25 LTS; Gradle toolchain
  `languageVersion = JavaLanguageVersion.of(25)`, `options.release = 25`.
  Latest public update at research time: **25.0.5.1** (2026-11-17).
- **Rationale**: Java 25 is the current LTS (Oct 2025 GA); spec names "latest
  JDK LTS". `--release 25` guarantees bytecode/API conformance to 25. Gradle
  itself requires Java 17+ to run but fully supports Java 25 since 9.1.0
  (release notes) — so the build JVM and the toolchain JDK can differ.
- **Environment fact (verified)**: dev machine has JDK **21.0.13.1** and no
  Gradle/Maven install. JDK 25 must be installed before implementation;
  Gradle toolchain resolution can auto-provision it, but an explicit local
  install keeps builds reproducible offline.
- **Alternatives considered**: Java 21 (current LTS-predecessor) — rejected,
  spec explicitly asks for the *latest* LTS; Temurin vs Oracle JDK builds —
  any JDK 25 works, Gradle toolchain is distribution-agnostic.

## R2 — Build system: Gradle 9.9.4, Kotlin DSL, committed wrapper

- **Decision**: Migrate to **Gradle 9.9.4** (latest stable, released
  2026-12-10 per gradle/gradle releases) using the **Kotlin DSL**
  (`build.gradle.kts`), wrapper (`gradlew`, `gradlew.bat`,
  `gradle/wrapper/*` + `gradle-wrapper.properties` with sha256 validation)
  committed to the repository. `pom.xml` deleted (FR-011).
- **Rationale**: Spec/clarification 2026-12-14 puts Gradle in scope.
  Kotlin DSL is Gradle's recommended default (better IDE support, typed
  API); Groovy DSL is the fallback if the maintainer prefers it — flagged
  here, not a clarification (implementation-method level per spec
  Assumptions). Wrapper committed → no pre-installed Gradle needed (FR-011).
  Wrapper generation: run `gradle wrapper --gradle-version 9.9.4` once with
  a local Gradle 9.x install (none present on dev machine).
- **Alternatives considered**: Gradle 9.9.3 (superseded by 9.9.4 two days
  later); Gradle 8.x LTS-ish line (lacks full Java 25 support); Groovy DSL
  (viable but not default); sbt/Millage (wrong ecosystem for a plain Java
  Swing app).

## R3 — Test stack: JUnit 6.1.3 (Jupiter) + Mockito 5.25.0

- **Decision**: Test dependencies via Gradle BOM import
  `testImplementation platform("org.junit:junit-bom:6.1.3")` +
  `testImplementation "org.junit.jupiter:junit-jupiter"` +
  `testImplementation "org.mockito:mockito-core:5.25.0"`; test task uses
  `useJUnitPlatform()`.
- **Rationale**: JUnit **6.1.3** is the latest stable BOM (6.2.0-M1
  excluded: milestone, not stable). Mockito **5.25.0** replaces the
  discontinued `mockito-all:1.9.0` (last release 2012); `mockito-core` is
  the maintained artifact. Gradle has first-class JUnit Platform support
  (no surefire plugin needed — replaces the Maven surefire concern 1:1).
- **Watch item**: Mockito 5's inline mock maker self-attaches an agent and
  prints a warning on JDK 21+. If JDK 25 turns this into an error, mitigate
  with a surefire-free Gradle equivalent: `test { jvmArgs("-javaagent:...") }`
  or `mockito-subclass` mock maker. Only escalate if the suite breaks.
- **Alternatives considered**: JUnit 5.x line (superseded by 6.x, no reason
  to pin old); Mockito 4.x (EOL); TestNG (no migration pressure to justify).

## R4 — Test migration scope: mechanical only

- **Decision**: `TimerPanelTest.java` (1509 lines) changes imports and
  annotations only: `org.junit.Before` → `org.junit.jupiter.api.BeforeEach`,
  `org.junit.Test` → `org.junit.jupiter.api.Test`,
  `junit.framework.Assert.assertEquals` →
  `org.junit.jupiter.api.Assertions.assertEquals` (plus any other
  `junit.framework` stragglers found by the compiler). No test logic, no
  fake-`Graphics2D` composition changes (Constitution III preserved).
- **Rationale**: Jupiter is API-compatible for the subset used (basic
  assertions, lifecycle annotations); Mockito APIs used are unchanged
  between the 1.x stub/verify surface and 5.x.
- **Gate**: full suite green under `./gradlew test` before commit
  (Constitution IV / SC-004).

## R5 — Packaging: jpackage app-image on both platforms (clarified)

- **Decision**: Replace `osxappbundle-maven-plugin` (unmaintained since
  2008) and `launch4j-maven-plugin` with JDK-built-in **`jpackage`**, as
  Gradle tasks that shell out to the `jpackage` executable:
  - `packageMacApp` (only on macOS hosts): `jpackage --type app-image`
    → `current/PairingTimer/PairingTimer.app`.
  - `packageWindowsApp` (only on Windows hosts): `jpackage --type app-image`
    → `current/PairingTimer/PairingTimer.exe` — **portable app-image**, no
    WiX/installer tooling on the build machine (clarification Q3).
  - Both stages the plain jar into a jpackage input dir, sets
    `--main-jar`/`--main-class` (`de.itoast.pairingtimer.App`),
    `--name PairingTimer`, `--dest current`.
  - Tasks are registered conditionally per OS (matching the old Maven
    profile activation) so `./gradlew build` never fails on the wrong host.
- **Rationale**: One JDK-maintained tool for both platforms; app-image
  bundles a trimmed runtime → end-user zero-config launch (Constitution V)
  with no JRE installation. jpackage requires building on the target OS,
  which matches the existing per-OS reality (verified: `jpackage` binary
  present under the installed JDK).
- **Consequences (documented, not hidden)**: Windows artifact shape changes
  from a single launch4j exe to a portable folder containing
  `PairingTimer.exe` (clarification Q2/Q3 accepted); macOS bundle also now
  carries a bundled runtime. Both noted in README under FR-008.
- **Alternatives considered**: porting launch4j via a CLI wrapper task
  (keeps exe shape but keeps dead tooling — rejected by clarification Q2);
  jpackage installers (need WiX on Windows — rejected by Q3); keeping
  Maven for packaging only (violates FR-011 no-conflicting-build-system).

## R6 — Migration mechanics & repo hygiene

- **Decision**: Delete `pom.xml` in the migration commit. Add `.gradle/`
  and `build/` to `.gitignore` (keep `target/` entry until legacy dirs are
  pruned separately). Standard layout: `src/main/java`, `src/test/java`
  already match Gradle conventions — zero source moves.
- **Latent-bug notes (fixed by the migration, in scope via FR-006)**:
  - Old windows profile referenced stale jar path
    `target/ppptimer-1.0-SNAPSHOT.jar` while `finalName` was `PairingTimer`
    — the exe build was broken before it could break under Gradle.
  - Old `<minVersion>1.7.0</minVersion>` would have blocked Java 25 runtimes.
- **Legacy artifacts left untouched** (out of scope): `current/3ptimer.exe`,
  `current/ppptimer-1.0-SNAPSHOT.jar`, stray empty `test/` dir, `target/`.
  New jpackage output lands under `current/PairingTimer/` — distinct from
  the legacy files.
- **Rationale**: FR-011 forbids a half-migrated state; deleting pom.xml in
  the same change as the working Gradle build guarantees no window where two
  build systems conflict.

## R7 — Constitution amendment v2.0.0 (before merge)

- **Decision**: Amend `.specify/memory/constitution.md` to **v2.0.0**
  (MAJOR per governance) in the same merge:
  - Principle II: "Java 7 baseline" → Java 25 LTS baseline; zero-runtime-
    dependency rule unchanged.
  - Technology Stack: Build Maven → **Gradle 9.9.4 (Kotlin DSL, wrapper)**;
    packaging launch4j/osxappbundle → **jpackage (JDK-built-in)**;
    test stack JUnit 4.9/Mockito 1.9 → JUnit Jupiter 6.1.3/Mockito 5.25.0.
  - Workflow commands: `mvn …` → `./gradlew build|test|jar` (+ jpackage
    tasks for packaging).
  - Rationale + migration note recorded per governance.
- **Rationale**: FR-007 requires amendment before merge; Q1 clarification
  puts Gradle under the same single amendment (constitution names Maven and
  both packaging plugins).
- **Sequencing**: amendment commit lands before or together with the build
  migration commit.

## R8 — README updates (FR-008)

- **Decision**: Update README.md: minimum runtime **Java 25+**; build/run
  commands via `./gradlew` (`./gradlew build`, `./gradlew test`, run via
  `java -jar build/libs/PairingTimer.jar`); fix the stale jar name
  `ppptimer-1.0-SNAPSHOT.jar` in the launch examples; note the new
  packaging outputs (`current/PairingTimer/…`) and the Windows app-image
  shape change.
- **Rationale**: SC-006 (docs reflect the new baseline) and the launch4j
  README examples currently reference a filename the build never produced.

## Resolved unknowns summary

| Unknown | Resolution |
|---|---|
| Latest Gradle stable | 9.9.4 (2026-12-10) |
| Gradle × Java 25 compatibility | Full support since Gradle 9.1.0 |
| Build script language | Kotlin DSL (default; Groovy viable fallback) |
| Wrapper generation | `gradle wrapper` once with local Gradle 9.x; commit wrapper |
| Surefire equivalent | Built-in `test { useJUnitPlatform() }` |
| Packaging replacement | jpackage app-image both platforms (clarified Q2/Q3) |
| WiX needed? | No — app-image type only |
| Source layout moves | None — already Gradle-standard |
| Dev env prerequisites | Install JDK 25 (have 21.0.13.1); one-time local Gradle for wrapper gen |

## Security scan results (T022 — US5, 2026-12-14)

Scope: the resolved test-scope dependency set (the runtime surface is
empty per invariant I1, so no third-party code ships) plus the Gradle
9.9.4 distribution itself.

Resolved test tree (`./gradlew dependencies --configuration
testRuntimeClasspath`): junit-bom + jupiter api/engine/params 6.1.3,
junit-platform engine/commons/launcher 6.1.3, opentest4j 1.3.0,
mockito-core 5.25.0, byte-buddy + byte-buddy-agent 1.18.17.

Findings (advisory lookups, Snyk + CVE records):

| Item | Result |
|---|---|
| junit-jupiter 6.1.3 | No known vulnerabilities. CVE-2025-53103 affects 5.12.0–5.13.1 only — not our range. |
| mockito-core 5.25.0, byte-buddy(-agent) 1.18.17 | No known vulnerabilities (latest releases at scan time). |
| opentest4j 1.3.0, junit-platform 6.1.3 | No known vulnerabilities. |
| Gradle 9.9.4 | Current stable (released 2026-12-10); the committed wrapper pins `distributionSha256Sum` and sets `validateDistributionUrl=true`, so distribution integrity is verified at every download. |
| JDK 25 | Java4Shell (CVE-2026-114938, OpenJDK RCE) is fixed in 25.0.5.1; both installed JDKs are 25.0.5.1 (patched). |
| Unrelated advisories ruled out | CVE-2026-150259 (ngx-cookie-service, npm) and CVE-2026-149638 (Vaadin Flow) do not apply to this Java/Gradle stack. |

**Conclusion**: no unresolved critical/high findings. The test-scope
surface is small and current; the runtime surface is empty (I1), so the
shipped jar carries no third-party code.
