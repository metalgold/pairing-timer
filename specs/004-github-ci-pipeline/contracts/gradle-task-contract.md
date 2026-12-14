# Contract: Gradle Tasks Used by CI

**Feature**: `004-github-ci-pipeline` | **Date**: 2026-12-14

The CI workflow consumes the existing Gradle build as a black box. This
contract lists the tasks CI depends on, their observable behavior, and the
guarantees CI relies on. **No build change is planned**; any violation of
these guarantees is a regression the pipeline would (and must) catch.

## G1. `test`

- **Runs**: the full JUnit Platform suite (`useJUnitPlatform()`), headless.
- **CI guarantee**: exit code ≠ 0 ⇒ job fails (FR-002). Test results land
  in `build/test-results/test/*.xml` (not uploaded by this feature; debug
  artifact out of scope).
- **Headless guarantee**: suite passes without a display (Constitution IV;
  verified: `TimerPanelTest` fake Graphics2D, `SwissThemeTest`
  BufferedImage probes).

## G2. `build`

- **Runs**: `test` + `jar` (+ assemble). This is the constitution's
  documented gate.
- **CI guarantee**: exit code ≠ 0 ⇒ job fails (FR-003).
- **Output**: `build/libs/PairingTimer.jar` (archiveBaseName `PairingTimer`,
  no version suffix, Main-Class `de.itoast.pairingtimer.App`).

## G3. `jar`

- **Output**: `build/libs/PairingTimer.jar` — the cross-platform
  application artifact uploaded per job (FR-004).
- **CI guarantee**: identical bytes regardless of host OS (same sources,
  deterministic archive naming; content is not OS-dependent).

## G4. `packageMacApp` (macOS hosts only)

- **Registered**: only when `OperatingSystem.current().isMacOsX`.
- **Depends on**: `jar`.
- **Output**: `current/PairingTimer/PairingTimer.app` (+ bundled runtime).
- **CI guarantee**: registered on the `macos-latest` job ⇒ available;
  MUST NOT be invoked on the Windows job (task does not exist there).

## G5. `packageWindowsApp` (Windows hosts only)

- **Registered**: only when `OperatingSystem.current().isWindows`.
- **Depends on**: `jar`.
- **Output**: `current/PairingTimer/PairingTimer.exe` (+ bundled runtime).
- **CI guarantee**: registered on the `windows-latest` job ⇒ available;
  MUST NOT be invoked on the macOS job.

## G6. Wrapper

- `./gradlew` (POSIX) / `gradlew.bat` (Windows) are committed and
  executable; CI MUST use the wrapper, never a system Gradle.

## Regression semantics (Constitution V)

A change that breaks any of G1–G5 on its platform is a packaging/build
regression; the pipeline detects it on the affected job before merge
(SC-004). This is the CI-side enforcement of Principle V.
