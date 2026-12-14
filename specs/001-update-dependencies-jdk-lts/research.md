# Research: Update All Dependencies & Java 25 LTS

**Feature**: `specs/001-update-dependencies-jdk-lts` | **Date**: 2026-12-14

All NEEDS CLARIFICATION / unknowns from the Technical Context resolved here.
Version data verified against Maven Central / official docs on 2026-12-14.

---

## R1 — Java target: Java 25 LTS

- **Decision**: Compile and target Java 25 via
  `<maven.compiler.release>25</maven.compiler.release>` (replaces
  `<source>1.7</source><target>1.7</target>`). Document Java 25+ as the
  minimum runtime (FR-008).
- **Rationale**: Java 25 is the current LTS (Oracle: "JDK 25 is the latest
  Long-Term Support release"; latest CPU update 25.0.5.1, 2026-11-17;
  support to Sep 2030+). JDK 26/27 exist but are non-LTS, and the spec
  decided "latest JDK LTS" = 25. `release` (not `source`/`target`) is the
  modern, JDK-API-safe way to pin the language/platform level and has been
  supported since JDK 9.
- **Alternatives considered**:
  - Stay on Java 21 (installed on the dev machine): rejected — not the
    latest LTS, and the spec explicitly asks for the latest LTS.
  - Move to non-LTS 26/27: rejected — spec says LTS; LTS gives multi-year
    security updates.
  - `--enable-preview` or latest non-LTS features: rejected — out of scope,
    behavior must not change (FR-001).

## R2 — Test stack: JUnit 6.1.3 (Jupiter) + Mockito 5.25.0

- **Decision**:
  - Replace `junit:junit:4.9` with `org.junit:junit-bom:6.1.3` (import
    scope) + `org.junit.jupiter:junit-jupiter` (test scope).
  - Replace discontinued `org.mockito:mockito-all:1.9.0` with
    `org.mockito:mockito-core:5.25.0` (test scope).
- **Rationale**: JUnit 6.1.3 is the latest stable release (6.2.0-M1 is a
  milestone, excluded per "latest stable" decision). BOM keeps Jupiter
  versions coherent. `mockito-all` was discontinued after 1.x (shaded fat
  jar, no maintenance); `mockito-core` is the maintained successor and the
  de-facto standard. JUnit 6 requires Java 17+, Mockito 5 requires Java 11+
  — both satisfied by the Java 25 toolchain (and even the current JDK 21).
  `BDDMockito.given(...)` and `Mockito.mock(...)` used by `TimerPanelTest`
  are unchanged public API in Mockito 5.
- **Alternatives considered**:
  - JUnit 5.14.x line: rejected — 6.1.3 is the newer stable generation and
    the spec says "latest".
  - Keep JUnit 4 via `junit-vintage-engine`: rejected — vintage is for
    incremental migration; the spec's FR covers migrating the suite off
    JUnit 4 entirely, and the test class is a single file.
  - `mockito-junit-jupiter` extension: not needed — the test uses plain
    `mock()` + `given()`, no annotations; keeping the dependency surface
    minimal (Principle I spirit).
  - AssertJ/other assertion libs: rejected — unnecessary new dependency.
- **Note (Mockito 5 on JDK 21+)**: Mockito self-attaches its inline mock
  maker agent and prints a warning on JDK 21+ ("will no longer work in
  future releases"). Acceptable for now; if JDK 25 turns the warning into
  an error, add the `mockito-core` agent via
  `-javaagent:${settings.localRepository}/org/mockito/mockito-core/5.25.0/mockito-core-5.25.0.jar`
  in surefire `argLine`, or pin `mockito-subclass` behavior. Flagged as a
  watch item, not a blocker.

## R3 — Build plugin versions (pin everything)

- **Decision** (latest stable, Maven-3-compatible):

  | Plugin | Current | Target |
  |---|---|---|
  | maven-compiler-plugin | unpinned (implicit default) | **3.16.0** |
  | maven-jar-plugin | unpinned | **3.5.1** |
  | maven-surefire-plugin | implicit default | **3.6.1** (explicitly added) |
  | launch4j-maven-plugin (com.akathist) | unpinned | **2.7.0** (Launch4j 3.50 inside) |
  | osxappbundle-maven-plugin | 1.0-alpha-1 | **1.0-alpha-2** |

- **Rationale**: The spec requires *all* dependencies and build plugins on
  latest stable. Unpinned plugins are themselves a defect (reproducible
  builds); pinning is part of FR-002. Surefire **must** be pinned to 3.x:
  JUnit Platform (JUnit 5/6) discovery requires a modern surefire; the
  Maven-default surefire would otherwise silently run zero or fail tests.
  maven-jar-plugin 4.x requires Maven 4 and is beta — 3.5.1 is the latest
  stable Maven-3 release.
- **Alternatives considered**:
  - Maven 4 + jar-plugin 4.x: rejected — toolchain churn beyond scope;
    Maven 3.9.x/4.x both run the pinned 3.x plugins fine.
  - `versions-maven-plugin` automation: optional helper, not adopted —
    only 5 plugins/3 deps here; manual pinning is cheaper and reviewable.

## R4 — TimerPanelTest migration is mechanical

- **Decision**: Migrate `src/test/java/de/itoast/pairingtimer/TimerPanelTest.java`
  (1509 lines) with these edits only:
  - `import org.junit.Before` → `org.junit.jupiter.api.BeforeEach`;
    `import org.junit.Test` → `org.junit.jupiter.api.Test`;
  - `import static junit.framework.Assert.assertEquals` →
    `org.junit.jupiter.api.Assertions.assertEquals` (same
    `(expected, actual)` argument order — JUnit 3 `junit.framework.Assert`
    and Jupiter agree);
  - `@Before` → `@BeforeEach`;
  - `mock(TimerConfiguration.class)` / `BDDMockito.given(...)` unchanged.
  - Class keeps `extends Graphics2D` (fake renderer — Constitution IV
    seam). `Graphics2D` has not gained abstract methods since Java 9, so
    the 100+ stub overrides remain complete on JDK 25; compilation on the
    new toolchain is the verification (SC-002/quickstart step 3).
- **Rationale**: No behavioral test changes; the diff stays confined to
  imports/annotations, keeping review trivial and honoring FR-001.
- **Alternatives considered**:
  - Rewriting the fake as a Mockito mock of `Graphics2D`: rejected —
    the fake *records* paint operations (paintingResult StringBuilder);
    a mock would be a rewrite, out of scope.
  - Splitting the test file: rejected — out of scope (Principle I).

## R5 — macOS bundle: osxappbundle-maven-plugin risk

- **Decision**: Bump `1.0-alpha-1` → `1.0-alpha-2` (the only newer version
  that exists; Maven Central metadata last updated 2008), update
  `<jvmVersion>1.7+</jvmVersion>` → `1.8+` or drop it to inherit the
  bundling JDK, and **verify on a mac during the release checklist**. If
  the alpha-2 plugin fails on modern macOS/JDK 25, fall back to shipping
  the plain jar as the guaranteed artifact for mac users (SC-003) and
  file a follow-up issue — do NOT expand scope to jpackage migration.
- **Rationale**: Principle V requires the mac bundle path to keep working,
  but the plugin is unmaintained; a scope-creeping replacement (jpackage)
  would violate the "existing three distributions" contract and FR-003's
  spirit. Documented degradation path keeps the gate honest.
- **Alternatives considered**:
  - `sdumitriu/osxappbundle-maven-plugin` community fork: considered,
    rejected for now (unverified maintenance level); revisit only if
    alpha-2 breaks.
  - jpackage-based bundling: rejected — changes the distribution contract.

## R6 — Windows exe: launch4j bump + two pre-existing defects

- **Decision**: Pin `launch4j-maven-plugin` to **2.7.0**; in the `<jre>`
  block set `<minVersion>25</minVersion>` (was `1.7.0`) so the exe
  refuses to start on old JREs; fix the stale jar reference
  `target/ppptimer-1.0-SNAPSHOT.jar` → `target/PairingTimer.jar` (the
  `finalName` has been `PairingTimer` for years — the current path is a
  latent bug that would break the exe build).
- **Rationale**: FR-005 requires the windows path to keep working; a Java
  25-targeted jar cannot legally run on a 1.7 JRE, so the exe's JRE
  floor must move with the toolchain. The jar-path fix is required for the
  path to function at all and is the minimal in-scope repair.
- **Alternatives considered**:
  - Bundling a JRE with the exe (launch4j `bundledJre`): rejected — adds
    megabytes, violates single-purpose/small-footprint spirit (Principle I).
  - Leaving the jar-path bug alone: rejected — FR-005 gate would fail on
    any Windows build.

## R7 — Constitution amendment (Principle II conflict)

- **Decision**: Amend `.specify/memory/constitution.md` to **v2.0.0**
  (MAJOR — platform guarantee changes from "runs on any JRE 1.7+" to
  "runs on Java 25+"):
  - Principle II retitled: "Java 25 Baseline, Zero Runtime Dependencies";
    body updated (source/target → release 25; zero-runtime-dep rule and
    test-scope exception unchanged).
  - Technology Stack table: Java 25, JUnit Jupiter 6.1.3, Mockito 5.25.0,
    pinned plugin list.
  - Governance: amendment rationale recorded; migration note ("existing
    Java 7 bytecode consumers: none — this is an application, not a
    library").
- **Rationale**: The constitution's own Governance clause *requires* an
  amendment before a Java bump merges; FR-007 makes this part of the
  feature, not a separate change.
- **Alternatives considered**:
  - PATCH/MINOR version bump: rejected — this redefines a core platform
    guarantee → MAJOR per the versioning policy in the file.

## R8 — Build environment prerequisites

- **Decision**: Dev machine needs (a) **JDK 25** installed (current:
  21.0.13.1) and (b) **Maven** installed (currently absent). Both are
  environment setup, not repo changes; `quickstart.md` step 1 covers it.
  `jpackage` exists on the machine but is deliberately not used.
- **Rationale**: `<release>25</release>` cannot compile on JDK 21;
  nothing in the repo can be validated without a build tool.
- **Alternatives considered**: Maven wrapper (`mvnw`) adoption: tempting
  for reproducibility but adds committed binaries/config — out of scope
  per FR-003's minimalism; noted as a possible follow-up.