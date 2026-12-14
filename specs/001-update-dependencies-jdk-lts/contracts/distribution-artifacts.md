# Contracts: Distribution Artifacts & Build Interfaces

**Feature**: 001-update-dependencies-jdk-lts | **Date**: 2026-12-14

User-facing and contributor-facing guarantees that MUST NOT regress across
the Maven → Gradle / Java 25 migration. "Pre" = current Maven build;
"Post" = new Gradle build. Degradation clauses note accepted, documented
changes (from Clarifications session 2026-12-14).

## C1 — Zero-argument launch

- **Pre**: Double-clicking / running the packaged artifact with no arguments
  starts the timer with built-in defaults (Constitution V zero-config).
- **Post**: Identical. jpackage app-images bundle a trimmed runtime, so
  launch requires no JRE installation on the target machine — the
  zero-config promise is *strengthened*.

## C2 — Command-line arguments

- **Pre**: `java -jar <jar> <arg1> <arg2> <arg3> <arg4>` (four positional
  numeric parameters controlling the timer sequence; see README example
  `600 300 4 5`).
- **Post**: Unchanged argument parsing and semantics (FR-005 behavior
  freeze; `src/main/java/**` untouched, I3). Only the jar *path* in launch
  instructions changes (C3).

## C3 — Plain jar

- **Pre**: `target/PairingTimer.jar` (Maven `finalName PairingTimer`;
  README's `ppptimer-1.0-SNAPSHOT.jar` example is stale — fixed under
  FR-008).
- **Post**: `build/libs/PairingTimer.jar` — same base name, same
  `Main-Class: de.itoast.pairingtimer.App` manifest, zero runtime
  dependencies inside (SC-007). Location follows Gradle convention; the
  rename in docs is part of FR-008.
- **Degradation clause**: Path change is expected and documented; any
  external script pinning `target/PairingTimer.jar` must update (none known
  in-repo).

## C4 — macOS application bundle

- **Pre**: `osxappbundle-maven-plugin` (unmaintained since 2008) → .app via
  Maven windows/mac profiles.
- **Post**: `packageMacApp` task → `jpackage --type app-image` →
  `current/PairingTimer/PairingTimer.app`; launches the timer with bundled
  runtime; mac build host only.
- **Degradation clause**: Bundle now carries a bundled JRE (larger download,
  zero end-user setup). Plugin is replaced, not ported (clarification Q2).
  Verification gap: only runnable on macOS hosts (spec Assumptions).

## C5 — Windows executable

- **Pre**: `launch4j-maven-plugin` windows profile → single exe
  (`target/PairingTimer.exe` intent; actually broken — stale
  `ppptimer-1.0-SNAPSHOT.jar` input path, `minVersion 1.7.0`).
- **Post**: `packageWindowsApp` task → `jpackage --type app-image` →
  `current/PairingTimer/PairingTimer.exe` — **portable app-image folder**
  containing the exe + bundled runtime; windows build host only; **no WiX
  or installer tooling** required on the build machine.
- **Degradation clause (accepted, clarifications Q2/Q3)**: Artifact shape
  changes from a single launcher exe to a portable folder. The exe remains
  double-clickable and launches the timer. The pre-migration exe build was
  already broken, so this is a replacement, not a regression. Must be
  documented in README (FR-008).

## C6 — Headless test seam

- **Pre**: `mvn test` runs the full `TimerPanelTest` suite (fake
  `Graphics2D`, no display required).
- **Post**: `./gradlew test` runs the same suite (same test count, I4) via
  the native JUnit Platform on Jupiter 6.1.3 + Mockito 5.25.0; still
  headless. Green suite is the merge gate (Constitution IV / SC-004).

## C7 — Governance & documentation interfaces

- **Constitution**: v1.0.0 → v2.0.0 amendment committed before/with the
  migration (FR-007, I6); records Java 25 baseline, Gradle, jpackage, test
  stack, rationale.
- **README**: Java 25+ minimum; `./gradlew` commands; corrected jar name
  and path; packaging outputs and Windows shape change documented
  (FR-008, I7, SC-006).
- **Repository hygiene**: wrapper committed; `.gradle/`, `build/` ignored;
  `pom.xml` deleted — no conflicting second build system (FR-011, SC-008).