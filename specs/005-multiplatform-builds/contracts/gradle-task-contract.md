# Contract: Gradle Tasks Used by CI — Multiplatform

**Feature**: `005-multiplatform-builds` | **Date**: 2026-12-15

The CI workflow consumes the Gradle build as a black box. This contract lists
the tasks CI depends on, their observable behavior, and the guarantees CI
relies on. **Unlike feature 004, this feature DOES require a build change**: a
new `packageLinuxApp` task registration (G7). Everything else is unchanged.

## G1. `test` — unchanged

- **Runs**: the full JUnit Platform suite (`useJUnitPlatform()`), headless.
- **CI guarantee**: exit code ≠ 0 ⇒ job fails (FR-002).
- **Headless guarantee**: suite passes without a display on all three runners
  (Constitution IV; verified headless-safe — research.md R8).

## G2. `build` — unchanged

- **Runs**: `test` + `jar` (+ assemble). The constitution's documented gate.
- **CI guarantee**: exit code ≠ 0 ⇒ job fails (FR-003).
- **Output**: `build/libs/PairingTimer.jar` (archiveBaseName `PairingTimer`,
  no version suffix, Main-Class `de.itoast.pairingtimer.App`).

## G3. `jar` — unchanged

- **Output**: `build/libs/PairingTimer.jar` — the cross-platform application
  artifact and the input staged into each packaging task.
- **Note**: per research.md R4 / SC-004, the jar is **not uploaded** as a CI
  artifact; the three uploaded binaries are the native distributions (G4–G6).

## G4. `packageMacApp` (macOS hosts only) — unchanged

- **Registered**: only when `OperatingSystem.current().isMacOsX`.
- **Depends on**: `jar`.
- **Output**: `current/PairingTimer/PairingTimer.app` (+ bundled runtime).
- **CI guarantee**: registered on the `macos` job ⇒ available; MUST NOT be
  invoked on the Windows or Linux jobs.

## G5. `packageWindowsApp` (Windows hosts only) — unchanged

- **Registered**: only when `OperatingSystem.current().isWindows`.
- **Depends on**: `jar`.
- **Output**: `current/PairingTimer/PairingTimer.exe` (+ bundled runtime).
- **CI guarantee**: registered on the `windows` job ⇒ available; MUST NOT be
  invoked on the macOS or Linux jobs.

## G6. `JpackageAppImage` task class — reused unchanged

- The existing OS-generic task class stages the jar, resolves the JDK 25
  `jpackage` binary, deletes any stale `current/PairingTimer`, and runs
  `jpackage --type app-image --name PairingTimer`.
- **Guarantee**: the new Linux task reuses this class without modification
  (Principle III: composition/registration over inheritance). If Linux
  packaging later needs a platform-specific flag, that is a new, justified
  change — not a silent edit.

## G7. `packageLinuxApp` (Linux hosts only) — NEW (FR-006)

- **Registered**: only when `OperatingSystem.current().isLinux`, via the
  existing `registerJpackageAppImage(...)` helper — mirroring G4/G5.
- **Depends on**: `jar` (via the helper).
- **Group/description**: `distribution`; description notes Linux hosts only.
- **Output**: `current/PairingTimer/` containing `bin/PairingTimer`
  (executable launcher), `lib/app/` (jar + cfg), `lib/runtime/` (bundled
  runtime) — the jpackage Linux app-image layout (research.md R1).
- **CI guarantee**: registered on the `linux` job ⇒ available; MUST NOT be
  invoked on the macOS or Windows jobs.
- **Governance**: adding this task expands the supported-platform guarantee and
  is delivered together with the constitution v3.0.0 amendment (FR-006,
  ci-workflow C7, research.md R7).

## G8. Wrapper — unchanged

- `./gradlew` (POSIX) / `gradlew.bat` (Windows) are committed and executable;
  CI MUST use the wrapper, never a system Gradle.

## Regression semantics (Constitution V, extended)

A change that breaks any of G1–G7 on its platform is a packaging/build
regression; the pipeline detects it on the affected job before merge (SC-005).
With G7 added, this is the CI-side enforcement of Principle V across **all
three** native distributions plus the cross-platform jar.