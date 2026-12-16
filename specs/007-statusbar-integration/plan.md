# Implementation Plan: OS Status Bar Integration

**Branch**: `007-statusbar-integration` *(intended name; branch not created yet)* | **Date**: 2026-12-16 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from `/specs/007-statusbar-integration/spec.md`

**Note**: This plan follows the shape of [006](../006-github-release-action/plan.md) (Constitution gate table, project-structure tree, complexity tracking) and its contracts/quickstart/data-model layout.

## Summary

PairingTimer currently hides completely when its main window is closed and
can only be controlled from that window. This feature gives the app a
persistent presence in each OS's status area — the macOS menu bar, the
Windows notification area, and the Linux tray/panel — using the JDK-stdlib
`java.awt.SystemTray` / `TrayIcon` API only (zero runtime dependencies,
Constitution Principle II).

The tray indicator is a small theme-driven icon whose tooltip and context
menu reflect live timer state. Its menu offers exactly the three actions the
spec resolves (Story 2, Option B): start/pause the timer (full parity with
the main-window toggle via `TimerPanel.toggle()`), restore the main window,
and exit. Closing the main window keeps the app alive in the tray
(Story 3); exit happens only through the tray exit action (or, on
desktops without a status area, through window close — FR-007).

Everything is testable headlessly through three seams: a `SystemTray` probe
wrapper, an icon-renderer interface mirroring the `Theme` seam, and a pure
timer-state projection — all exercised on CI without a display.

## Technical Context

**Language/Version**: Java 25 (LTS) — unchanged; `java.desktop` (`SystemTray`,
`TrayIcon`, `Toolkit.getDefaultToolkit()`) is the only platform surface added.
**Primary Dependencies**: none added. `java.awt.SystemTray` / `java.awt.TrayIcon`
are JDK-stdlib, satisfying Constitution Principle II (zero runtime
dependencies) and the Swing-only rule.
**Storage**: none added. No persistence of tray state; the timer model
(`TimerConfiguration`, `AngleTimer`) remains the single source of truth.
**Testing**: JUnit 6.1.3 + Mockito 5.25.0, headless (`-Djava.awt.headless=true`)
— reuses the `Graphics2D` stub + Mockito seam pattern from `TimerPanelTest`.
**Target Platform**: macOS 26 (menu bar, verified on Temurin 25.0.5.1),
Windows 11 (notification area), Ubuntu 24.04 (AWT tray; xembed path only —
SNI is not in any JDK release, see [research.md](research.md) R4).
**Project Type**: single-module desktop application (unchanged; no new modules).
**Performance Goals**: no measurable impact beyond the existing one-second
tick; tray refresh is push-based on existing repaint notifications.
**Constraints**: icon drawn programmatically (no bundled assets — no native
icons exist in the repo); identical behavior in plain `java -jar` and in the
jpackage-built distribution (FR-008, no packaging changes needed); graceful
degradation on desktops without a status area (FR-007); no full menu parity
with the main window.
**Scale/Scope**: 5 new classes in the existing root package
(`SystemTrayProbe`, `TrayIconRenderer`, `TimerState`, `TimerStateResolver`,
`TrayStatusIndicator`), two call-site edits (`App`, `TimerFrame`), ~10 new tests.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Requirement | Status |
|---|---|---|
| **I. Test-First, Simple** | New behavior specified and implemented test-first; no speculative abstractions. | ✅ — state projection, icon rendering, and lifecycle guarded by tests that fail first (tasks.md Phase 3); tray seam is one interface + one renderer, no factory/registry. |
| **II. Zero Runtime Dependencies** | Nothing new outside the JDK standard library. | ✅ — `java.awt.SystemTray`/`TrayIcon` are `java.desktop` stdlib; no third-party tray library, no native helper, no subprocess. |
| **III. User-Centric Simplicity** | The status area becomes a natural, discoverable place for the app's core controls; no UI clutter beyond the three resolved actions. | ✅ — icon + tooltip + three-item menu only (Story 2 Option B); main window remains the primary UI. |
| **IV. Simplicity Through Technology** | Standard JDK tray API; no custom rendering stack beyond programmatic icon drawing; headless-testable. | ✅ — AWT `SystemTray`/`TrayIcon`; icon rendered into a `BufferedImage` through the same `Theme.draw`-shaped seam as the main UI. |
| **V. Maintainable Codebase** | Single responsibility: tray code isolated in dedicated classes; zero-arg launch unchanged; degradation paths explicit. | ✅ — five new root-package classes (no cross-package seam breakage); `App.loadUIWith` and `TimerFrame` get minimal, guarded wiring; FR-007 fallback keeps close-to-exit behavior when no tray exists. |

**Gate result: PASS** — no violations; see Complexity Tracking below.

**Post-design re-check (Phase 1)**: the design adds no new abstractions beyond
the `SystemTrayProbe`, `TrayIconRenderer`, `TimerStateResolver`, `TimerState`
and `TrayStatusIndicator` classes documented in
[contracts/tray-status-area.md](contracts/tray-status-area.md); the only
behavioral risk areas (macOS lifecycle fix, Linux xembed-only tray,
headless CI) are each mapped to a test seam and a degradation path, so the
gate still passes with zero violations.

## Project Structure

### Documentation (this feature)

```
specs/007-statusbar-integration/
├── plan.md              # This file
├── spec.md              # Feature specification (resolved: Stories 1–3)
├── research.md          # Phase 0 output (R1–R10 + verified facts table)
├── data-model.md        # Phase 1: derived state projection + indicator model
├── quickstart.md        # Phase 1: manual validation paths + SC mapping
├── contracts/
│   └── tray-status-area.md   # Phase 1: interface contracts + invariants
└── tasks.md             # Phase 2 output (/speckit.tasks)
```

### Source Code (existing project — unchanged structure, new classes added)

```
src/main/java/de/itoast/pairingtimer/
├── App.java                     # MODIFIED: create tray after panel+frame exist (guarded)
├── TimerFrame.java              # MODIFIED: HIDE_ON_CLOSE only when tray active; restore()
├── TimerPanel.java              # UNCHANGED: source of toggle()/getToggleText()/repaint hooks
├── AngleTimer.java              # UNCHANGED: read-only input to state projection
├── PauseTimer.java              # UNCHANGED: read-only input to state projection
├── SystemTrayProbe.java         # NEW: SystemTray availability check (seam 1)
├── TrayIconRenderer.java        # NEW: BufferedImage icon rendering (seam 2)
├── TimerState.java              # NEW: derived-only state projection value (R3)
├── TimerStateResolver.java      # NEW: AngleTimer + config → TimerState (seam 3)
├── TrayStatusIndicator.java     # NEW: TrayIcon lifecycle, menu, tooltip, close policy
└── theme/
    └── Theme.java               # UNCHANGED: shape mirrored by TrayIconRenderer
```

### Structure Decision

The tray classes live **in the existing root package** `de.itoast.pairingtimer`,
not in a `tray` sub-package: the indicator must reuse the package-private
`TimeUtil.remainingTimeToString(int)` (research R2, line 131–133), which is
only accessible from classes in this package. A sub-package would force making
that method public or duplicating the formatting logic — both rejected. The
flat layout also matches the app's existing shape (`App`, `TimerFrame`,
`TimerPanel`, `TimerConfiguration` all sit at the root). The seams are separate
top-level classes — `SystemTrayProbe`, `TrayIconRenderer`, `TimerStateResolver`
— so each is independently mockable/stubbable, mirroring how `Theme` separates
rendering from `TimerPanel`; `TrayStatusIndicator` is the composition class.

## Complexity Tracking

> *No violations above the constitutional minimum → intentionally empty.*

No constitution violations were identified at gate time or at the
post-design re-check, so this section carries no entries. The design's only
non-trivial decisions (macOS lifecycle fix via JDK-8365423, xembed-only
Linux tray, push-based refresh instead of polling) are recorded in
[research.md](research.md) R1–R10 and are justified there by verified facts
rather than by complexity waivers.
