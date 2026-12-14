# Contract: Distribution Artifacts & Launch Behavior

**Feature**: `specs/001-update-dependencies-jdk-lts`

The user-facing contracts of 3ptimer that this upgrade MUST NOT regress
(FR-001, FR-005, Constitution V). Each contract states its pre-upgrade
guarantee and its post-upgrade guarantee; validation scenarios in
[`quickstart.md`](../quickstart.md) reference these IDs.

---

## C1 — Zero-argument launch

- **Guarantee (unchanged)**: `java -jar PairingTimer.jar` (or double-click
  bundle/exe) starts the timer UI with sensible defaults: 60s pairing,
  10s pause, no pause between sessions, unlimited sessions.
- **Post-upgrade delta**: requires a **Java 25+** runtime; behavior and
  defaults identical.
- **Validation**: Q3 (jar launch on the dev machine).

## C2 — Positional CLI arguments

- **Guarantee (unchanged)**: positional args
  `<pairingSeconds> <pauseSeconds> <sessionsBeforePause> <totalSessions>`
  are accepted in that order, each optional, parsed exactly as today
  (`TimerConfiguration.configure(args)` — untouched).
- **Post-upgrade delta**: none (no source change).
- **Validation**: Q3b (spot-check with args, e.g. `java -jar target/PairingTimer.jar 30 5`).

## C3 — Plain jar distribution

- **Artifact**: `target/PairingTimer.jar`, executable jar with manifest
  `Main-Class: de.itoast.pairingtimer.App`.
- **Post-upgrade**: same name, same main class, built with
  maven-jar-plugin 3.5.1 targeting Java 25 bytecode (major version 69).
- **Validation**: Q2 (build), Q3 (run).

## C4 — macOS app bundle (mac profile, auto-activated)

- **Artifact**: `.app` bundle produced by
  `org.codehaus.mojo:osxappbundle-maven-plugin` during `package`.
- **Post-upgrade**: plugin bumped to 1.0-alpha-2; `jvmVersion` no longer
  claims 1.7+; bundle requires Java 25+ at runtime.
- **Degradation clause** (research R5): if the alpha plugin cannot build
  on the maintainer's mac with the new toolchain, the jar (C3) remains the
  guaranteed mac artifact and a follow-up issue is filed; the build MUST
  NOT fail the whole `package` run for this alone unless trivially fixable.
- **Validation**: Q4 (release checklist on macOS — outside this Linux
  machine; tracked, not blocking merge per SC-003's jar-first gate).

## C5 — Windows executable (windows profile, auto-activated)

- **Artifact**: `current/PairingTimer.exe` (GUI header type) produced by
  `com.akathist.maven.plugins.launch4j:launch4j-maven-plugin` 2.7.0.
- **Post-upgrade**:
  - plugin pinned 2.7.0 (was unpinned);
  - `<jre><minVersion>` = `25` (was `1.7.0`) — exe refuses older JREs;
  - `<jar>` path fixed to `target/PairingTimer.jar` (was the stale
    `target/ppptimer-1.0-SNAPSHOT.jar` — latent bug, see research R6).
- **Validation**: Q4 (release checklist on Windows — tracked, not
  blocking merge per SC-003's jar-first gate).

## C6 — Headless test seam (developer-facing contract)

- **Guarantee (unchanged)**: `TimerPanel` rendering logic is exercisable
  without a display via the fake `Graphics2D` in `TimerPanelTest`
  (Constitution IV).
- **Post-upgrade**: same seam, now running on JUnit Jupiter 6.1.3 +
  Mockito 5.25.0 under Surefire 3.6.1; `mvn test` green is a merge gate.
- **Validation**: Q2 (test run; test count must not silently drop).

## C7 — Governance contract (constitution)

- **Guarantee**: `.specify/memory/constitution.md` is authoritative for
  the stack; changes to platform guarantees require an amendment with
  version bump + rationale *before* merge.
- **Post-upgrade**: constitution v2.0.0 committed together with (or
  before) the toolchain change; README updated to Java 25+ (FR-008).
- **Validation**: Q5 (diff review of `.specify/memory/constitution.md`
  and `README.md`).