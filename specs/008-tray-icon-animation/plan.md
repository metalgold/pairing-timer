# Implementation Plan: Animated Status-Area Icon

**Branch**: `008-tray-icon-animation` *(reported by plan setup; working tree is on `main` with the artifacts uncommitted — same pattern as 007)* | **Date**: 2026-12-17 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/008-tray-icon-animation/spec.md`

**Note**: This plan follows the shape of [007](../007-statusbar-integration/plan.md) (Constitution gate table, project-structure tree, complexity tracking) and its contracts/quickstart/data-model layout.

## Summary

The 007 status-area indicator only changes its icon on state transitions —
while a pairing or pause countdown runs, the icon stands still. This feature
makes the icon animate the live countdown, mirroring the active theme's
visual language (FR-002): the Classic pie wedge for "Classic" (mirroring
`PiePainter`'s `Arc2D(…, 90, −angle, Arc2D.PIE)`), the Swiss dial arc plus
hand for "Swiss" (mirroring `SwissTheme`'s `angle − 90` hand mapping and
its `90, −angle` progress ring). Progress is sourced from the timer's
existing `AngleTimer.getAngle()` and re-rendered through the **existing
1 Hz push path** (timer tick → `panel.repaint` → `TrayRepaintHook` →
`onStateChanged`) — no new scheduler, no new thread, no timer change
(FR-007).

Three focused changes deliver this:

1. `TrayIconRenderer` gains a progress-angle input and theme-mirroring
   glyphs for PAIRING/PAUSE — the Classic wedge, the Swiss arc + hand, and a
   compact pause-badge overlay that keeps pause distinguishable from pairing
   (the main window distinguishes them only by color channel, which the
   icon's fixed theme-glyph color cannot carry);
2. `TrayStatusIndicator` stops caching the theme at construction and reads
   `panel.getTheme()` fresh on every refresh (FR-003 — a mid-run theme
   switch takes effect immediately);
3. the single `App` call site drops the now-removed theme constructor
   argument.

Everything stays headless-testable through the existing seams (pure
renderer + the `installIcon()` test seam with a mocked `TrayIcon`), all 007
behavior is preserved unchanged (FR-008), and there is **no icon-side
animation state**: every refresh is a pure function of the current
(theme, state, angle, size), so drift over long sessions is structurally
impossible (FR-010).

## Technical Context

**Language/Version**: Java 25 (LTS) — unchanged; only `java.desktop` 2D
geometry (`Arc2D`, `Path2D`, `BasicStroke`), already in use by the themes
and the 007 renderer.
**Primary Dependencies**: none added — zero runtime dependencies
(Constitution Principle II). No new library, no native helper, no
subprocess.
**Storage**: none added. The icon presentation is transient; the timer
model (`AngleTimer`, `TimerConfiguration`) remains the single source of
truth.
**Testing**: JUnit 6.1.3 + Mockito 5.25.0, headless — pixel assertions on
`BufferedImage` output (`TrayIconRendererTest`) and a mocked `TrayIcon`
driven through the `installIcon()` seam (`TrayStatusIndicatorTest`); the
existing patterns are extended, no new test infrastructure.
**Target Platform**: unchanged from 007 — macOS 26 (menu bar), Windows 11
(notification area), Ubuntu 24.04 (XEmbed tray).
**Project Type**: single-module desktop application (unchanged; no new
modules, no new classes).
**Performance Goals**: icon refresh at ≥ 1 Hz only while a countdown runs
(FR-001/SC-001); one ≤ 20×20 px `BufferedImage` render per refresh — a
handful of 2D primitives; zero impact on timer timing (FR-007) and no
perceptible resource load over hour-long sessions (SC-007).
**Constraints**: legible at 16–20 px on light/dark appearances and HiDPI
(FR-005) via the existing opaque-dark-tile + lightened-glyph mechanism and
the `effectiveIconSize()` uiScale compensation; graceful degradation on
hosts that ignore frequent `setImage` (FR-006); all 007 behavior preserved
(FR-008); sub-second/smooth animation is explicitly out of scope (spec
Assumptions) — the one-second cadence of the existing countdown
presentation is the reference.
**Scale/Scope**: 3 modified main classes (`TrayIconRenderer`,
`TrayStatusIndicator`, one-line `App` call site), 3 modified test classes
(`TrayIconRendererTest`, `TrayStatusIndicatorTest`, `AppTest`), ~12–15 new
or updated tests. No new classes, no new packages.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*
(constitution v3.1.0)

| Principle | Requirement | Status |
|---|---|---|
| **I. Single Purpose, Small Footprint** | The change keeps the app's scope limited to perceiving the pairing/pause rhythm; unjustified additions removed. | ✅ — the animation makes the existing indicator more informative about the same timer; it adds no capability, no dependency, and **no new class** beyond extending the existing renderer seam; the theme classes and the `Theme` interface stay untouched. |
| **II. Java 25 LTS Baseline, Zero Runtime Dependencies** | Nothing new outside the JDK standard library. | ✅ — only `java.desktop` geometry (`Arc2D`, `Path2D`, `BasicStroke`) already used by `PiePainter`/`SwissTheme`/the 007 renderer; no third-party library, no native helper. |
| **III. Composition over Inheritance** | New behavior built by composing small, collaborating objects; no deep hierarchies. | ✅ — no inheritance introduced; the renderer stays the single pure static seam; the indicator composes the panel as its live source (theme, timer, angle read fresh from it — the same composition pattern the resolver already uses); no new abstraction layers. |
| **IV. Headless-Testable Core** | Logic exercisable without a display; new logic ships with tests; `./gradlew test` green before commit. | ✅ — the renderer remains a pure function `(theme, state, angle, size) → BufferedImage`, headless and pixel-deterministic; all new behavior is testable through the existing seams (`installIcon()` + mocked `TrayIcon`, `BufferedImage` pixel assertions) on CI without a display. |
| **V. Cross-Platform, Zero-Config Launch** | Zero-arg launch and the four distributions keep working; no packaging regression. | ✅ — no launch, argument, or packaging change; the animation is platform-agnostic programmatic drawing; the 007 degradation path (no tray → no indicator) is untouched; CI's three packaging jobs are unaffected. |

**Gate result: PASS** — no violations; see Complexity Tracking below.

**Post-design re-check (Phase 1)**: the design in
[contracts/tray-icon-animation.md](contracts/tray-icon-animation.md) adds
no new classes, no new packages, and no new abstractions beyond one extra
parameter on the existing renderer seam and one removed constructor
parameter on the indicator. The three behavioral risk areas — pause
distinguishability (C4), theme liveness (C5), and non-animating hosts
(C7) — are each mapped to a headless test seam and a degradation path, so
the gate still passes with zero violations.

## Project Structure

### Documentation (this feature)

```text
specs/008-tray-icon-animation/
├── plan.md              # This file
├── spec.md              # Feature specification (Stories 1–3, FR-001..FR-010)
├── research.md          # Phase 0 output (R1–R9 + verified-facts table)
├── data-model.md        # Phase 1: animation inputs + glyph variants
├── quickstart.md        # Phase 1: manual validation paths + SC mapping
├── contracts/
│   └── tray-icon-animation.md  # Phase 1: contracts C1–C8 + FR/SC traceability
└── tasks.md             # Phase 2 output (/speckit.tasks)
```

### Source Code (existing project — unchanged structure, no new classes)

```text
src/main/java/de/itoast/pairingtimer/
├── App.java                     # MODIFIED: createTrayIndicator drops the theme
│                                #   constructor argument (one line, L101)
├── TrayIconRenderer.java        # MODIFIED: progress-aware render seam +
│                                #   theme-mirroring PAIRING/PAUSE glyphs
├── TrayStatusIndicator.java     # MODIFIED: live theme read (no cached field),
│                                #   angle input, guarded per-refresh image update
├── AngleTimer.java              # UNCHANGED: read-only getAngle()/getSecondsLeft()
├── TimerPanel.java              # UNCHANGED: getTheme()/getTimer() fresh-read paths
├── TimerState.java              # UNCHANGED
├── TimerStateResolver.java      # UNCHANGED
├── SystemTrayProbe.java         # UNCHANGED
├── PairingTimer.java            # UNCHANGED: 1 Hz tick + repaint source
├── PauseTimer.java              # UNCHANGED: 1 Hz tick + repaint source
├── PiePainter.java              # UNCHANGED: geometry mirrored by the Classic glyph
├── TimerFrame.java              # UNCHANGED
└── theme/                       # UNCHANGED — Theme interface must not be modified
    ├── Theme.java               #   (007 contract C6 I4); colors via the
    ├── ClassicTheme.java        #   renderer's existing closed instanceof mapping
    ├── SwissTheme.java          #   (hand/arc geometry mirrored, not reused)
    └── …

src/test/java/de/itoast/pairingtimer/
├── TrayIconRendererTest.java    # MODIFIED: progress-glyph pixel assertions,
│                                #   angle-ignored-at-rest, purity retained
├── TrayStatusIndicatorTest.java # MODIFIED: constructor call sites (no theme arg),
│                                #   live-theme-switch, guarded-refresh tests
└── AppTest.java                 # MODIFIED: constructor call sites (L138, L162)
```

### Structure Decision

No new classes and no new packages: the feature extends the two existing
tray classes **in place**. `TrayIconRenderer` remains the single pure
rendering seam (Constitution III/IV) — the progress angle enters as a
parameter, and the theme-mirroring glyph geometry is re-derived inside the
renderer following the same closed-`instanceof` color mapping 007
established; the `Theme` interface and its implementations are not touched
(007 contract C6 I4). `TrayStatusIndicator` keeps its injected-seam
constructor shape, minus the now-redundant `Theme` parameter: the panel is
already the injected live source, so theme, timer, and angle are all read
fresh from it per refresh — extending 007's never-cache principle (C7 I2,
applied to the timer instance) from the timer to the theme (research R5).

## Complexity Tracking

> *No violations above the constitutional minimum → intentionally empty.*

No constitution violations were identified at gate time or at the
post-design re-check, so this section carries no entries. The design's
only non-trivial decisions — reusing the 1 Hz push path instead of adding
a scheduler (R2), the pause badge instead of a color channel the icon
cannot carry (R4), dropping the cached-theme constructor parameter (R5),
and the single four-argument renderer seam (R6) — are recorded in
[research.md](research.md) and justified there by verified facts rather
than by complexity waivers.
