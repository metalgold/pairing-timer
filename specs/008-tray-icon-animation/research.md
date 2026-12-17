# Research: Animated Status-Area Icon

**Feature**: `008-tray-icon-animation` | **Date**: 2026-12-17
**Phase**: 0 — resolves all technical unknowns for [plan.md](plan.md)

The specification phase completed with zero `[NEEDS CLARIFICATION]`
markers (validated checklist, 16/16), so this phase closes the remaining
design questions and records the verified facts the contracts in
[contracts/tray-icon-animation.md](contracts/tray-icon-animation.md) rely
on. Every decision below is backed by a fact from the current sources —
the verified-facts table at the end lists each one with its location.

## R1. Progress input: `AngleTimer.getAngle()` (FR-001, FR-002)

**Decision**: the renderer receives the countdown progress as a plain
`double` — the value of `AngleTimer.getAngle()` (degrees), read fresh from
the panel's current timer on every refresh.

**Rationale**: both themes' progress visualizations are already pure
functions of the angle: the Classic pie is
`Arc2D.Double(x, y, w, h, 90, -angle, Arc2D.PIE)` (`PiePainter`), and the
Swiss presentation is a ring arc `Arc2D.Double(…, 90, -angle, Arc2D.OPEN)`
plus a hand at `toRadians(angle - 90)` (`SwissTheme`). Passing the same
value into the renderer makes the icon a direct miniature of the window —
"analog zum theme" — with no intermediate representation to drift.

**Alternatives rejected**: `getSecondsLeft()` (integer seconds — coarser
than the themes use, and it would require re-deriving an angle anyway);
a progress fraction object (new abstraction for one double — rejected by
Principle I). The timer itself is never modified or extended (FR-007):
`getAngle()` already exists and is read-only.

## R2. Refresh cadence: reuse the existing 1 Hz push path (FR-001, FR-009, SC-001, SC-007, SC-008)

**Decision**: add **no** scheduler, no `SwingTimer`, no thread, no polling.
The icon is refreshed exactly as 007 does it: the timer's one-second tick
calls `panel.repaint(...)`, the `TrayRepaintHook` forwards every panel
repaint into `indicator.onStateChanged()`, which re-renders and calls
`trayIcon.setImage(...)`. 008 only makes that render progress-aware.

**Verified facts**: both timers schedule `timer.schedule(task, 1000, 1000)`
and each task advances `angle += 360.0/duration` then calls
`panel.repaint(panel.getBounds())` — so a refresh is pushed at ≥ 1 Hz for
as long as a countdown runs, on both pairing and pause timers. When the
sequence reaches ENDED the timer cancels its `java.util.Timer`, so ticks —
and therefore refreshes — stop by themselves. Incidental repaints (resize,
activation) may cause extra refreshes; they are idempotent (pure render)
and harmless.

**Consequences**: SC-007 (no perceptible resource impact) holds by
construction — the work per refresh is one ≤ 20×20 px image with a handful
of 2D primitives, at the cadence the app already pays for the window.
FR-009 (clean stop) needs no cancellation code: there is nothing
scheduled; `stop()` already flips `running = false`, after which
`onStateChanged()` is a no-op.

## R3. Theme-mirroring glyph geometry (FR-002, SC-003)

**Decision**: the renderer mirrors each theme's progress presentation at
icon scale, keeping the window's angle conventions exactly:

- **Classic (PAIRING)** — a thin track ring (the pie's outline ellipse)
  plus the filled wedge `Arc2D.Double(x, y, w, h, 90, -angle, Arc2D.PIE)`
  in the theme glyph color: the same start (90° = 12 o'clock), the same
  clockwise sweep (`-angle`), and the same `Arc2D.PIE` shape language as
  `PiePainter.doDrawPie`. Angle 0 → ring only; angle 360 → full disc.
- **Swiss (PAIRING)** — a guide ring plus the live arc
  `Arc2D.Double(cx-r, cy-r, 2r, 2r, 90, -angle, Arc2D.OPEN)` stroked in
  the theme glyph color, plus a hand from the center at
  `toRadians(angle - 90)` — the exact mapping of `SwissTheme.drawHand`
  (DM1: angle 0 rests at 12 o'clock, growing angle sweeps clockwise). At
  16 px the full dauphine kite is illegible, so the hand is an
  icon-scale adaptation: a round-capped line, ≤ 0.30·size long, inside the
  ring — documented in contract C3 as the only intentional deviation.

Both glyphs share the 12-o'clock-start/clockwise convention, which is what
makes the icon read as "the same presentation, miniaturized" (SC-003).

**Deliberately not mirrored**: the ≤ 10 s warning colors
(`determineColorAccordingToRemainingTime` — red/gray for pairing, red/green
for pause). The icon uses one fixed lightened theme-glyph color on the
opaque dark tile (007 C4 I2 — the deterministic light/dark mechanism with
WCAG ≥ 4.5:1 contrast); the window's color channel does not transfer, and
importing it would break the tile's contrast guarantee. The warning
semantics stay a window presentation.

## R4. Pause distinguishability: badge overlay (US1 scenario 2)

**Decision**: PAUSE animates the same mirrored theme presentation (FR-001
requires the pause countdown to progress too), plus a compact two-bar
pause badge — 007's own pause language — in the tile's top-right corner,
separated from the animation by a tile-colored backing. PAIRING carries no
badge; STOPPED/ENDED keep their static 007 resting glyphs (FR-004).

**Rationale**: the main window distinguishes pause from pairing *only* by
the color channel of `determineColorAccordingToRemainingTime` (verified:
red/gray vs red/green) — the geometry is identical. The icon's glyph color
is a fixed theme accent (R3), so that channel cannot carry over; without a
marker, an animated pause would be indistinguishable from an animated
pairing, violating US1 scenario 2. Reusing the two-bar glyph from 007
keeps the pause language consistent across window and icon. The exact
geometry is pinned in contract C4.

## R5. Live theme read: drop the cached field and the constructor parameter (FR-003, SC-004)

**Verified gap**: `TrayStatusIndicator` holds `private final Theme theme`,
captured once at construction — `App.createTrayIndicator` passes
`panel.getTheme()` a single time. The theme menu calls
`TimerPanel.setTheme(...)`, which repaints → hook → `onStateChanged()` —
but the refresh re-renders with the **stale** cached theme. FR-003
(immediate mid-run theme switch) fails against the current code.

**Decision**: remove the cached `theme` field and the `Theme` constructor
parameter entirely; the indicator reads `panel.getTheme()` fresh on every
refresh (`start()` and `onStateChanged()`). The constructor becomes
`(TimerPanel panel, BooleanSupplier availability, int size)`.

**Rationale**: this extends 007's established never-cache principle (C7
I2 — the timer instance is never cached because `resume()` replaces it)
from the timer to the theme: the panel is already the injected live
composition root, so a fresh read is the simplest correct seam.
`setTheme()` repaints, so the switch rides the existing push path and
lands on the next refresh — immediately, with the countdown untouched
(`setTheme` is verified visual-only: it swaps the field and repaints,
never touching the timer). The renderer's null/unknown-theme tolerance
(007 C4) is retained as a belt-and-braces fallback.

**Alternatives rejected**: a `Supplier<Theme>` seam (dead indirection —
`panel.getTheme()` already *is* the live seam and the panel is injected;
Principle I); keeping the parameter but ignoring it (a dead parameter is
worse than none). Call-site updates: `App` (one line), `TrayStatusIndicatorTest`,
`AppTest` — all in-repo, all mechanical.

## R6. Renderer seam shape: one four-argument seam (contract C1)

**Decision**: the single render seam becomes
`render(Theme theme, TimerState state, double angleDegrees, int size)` —
replacing the three-argument form (test call sites updated mechanically).
The angle is meaningful only for PAIRING/PAUSE and is **ignored** for
STOPPED/ENDED (FR-004 — resting glyphs are angle-independent). All 007
tolerances are retained: null state → STOPPED glyph; null/unknown theme →
Classic glyph; non-positive size → `IllegalArgumentException`; identical
inputs → pixel-identical output; headless, no timer mutation.

**Alternatives rejected**: keeping the 3-arg overload as a "static glyph"
seam — that would split state-dependent behavior across two methods with
overlapping semantics (confusing API, two things to keep in sync); a
mutable render-context object (new abstraction for two values —
Principle I). The angle is used as-is (Arc2D semantics; no clamping),
keeping the function pure and deterministic.

## R7. Degradation on hosts that cannot render frequent updates (FR-006, SC-006)

**Decision**: two layers, both cheap:

1. **Passive**: a host that ignores `setImage` simply keeps showing the
   last (or initial) image — which *is* the existing static state
   indicator. The app neither detects nor works around this; there is no
   error path to add.
2. **Active guard**: the per-refresh image update in `onStateChanged()`
   is wrapped so a `RuntimeException` from the platform `setImage` call
   keeps the previous icon and produces no user-visible error and no EDT
   crash. This extends 007's established silent-degradation pattern
   (`start()` catches `AWTException | RuntimeException`) from creation
   time to refresh time.

**No flicker loop**: refreshes are bounded by the tick cadence (≤ ~1 Hz
plus incidental repaints) and each render is a few primitives into a tiny
buffer — there is no animation loop to spin (R2).

## R8. Legibility and HiDPI at 16–20 px (FR-005, SC-005)

**Decision**: reuse 007's mechanisms unchanged and design the new glyphs
within them:

- **Sizing**: `App.TRAY_ICON_SIZE = 16` and the `effectiveIconSize()`
  uiScale compensation stay as they are (scale 2 → render at 8 px, blit
  at 16 device pixels). All new geometry is size-relative (`float`
  ratios of `size`) with ≥ 1 px clamps on strokes/fills — the existing
  `Math.max(1f, …)` pattern — so glyphs are scale-invariant and legible
  down to the smallest standard slot.
- **Light/dark**: the opaque dark tile + lightened glyph colors (007 C4
  I2, WCAG ≥ 4.5:1) are retained verbatim; the animated glyphs add only
  shapes in those same two colors (plus the tile-colored badge backing,
  R4).
- Contract C2–C4 pin the geometry at the 16 px floor so the headless
  pixel tests can prove legibility-critical invariants (non-empty glyph
  area, distinct state renderings) without a display.

## R9. Zero timing impact and drift-freedom (FR-007, FR-010, SC-004)

**Decision**: the animation is a pure function per refresh —
`render(theme, state, panel.getTimer().getAngle(), size)` — with **no
icon-side accumulation** (no frame counter, no last-angle memory, no
scheduled interpolation).

**Consequences**: FR-007 holds because the renderer takes the angle as an
input parameter and never calls back into the timer (no `resume()`, no
`cancel()`, no field writes); the indicator only reads. FR-010 holds
*structurally*: because every refresh re-reads the timer's current angle,
the icon can never drift — there is no state for drift to accumulate in
(the contrast case is an icon-internal frame animation, deliberately not
used). SC-004's timing half holds because the theme switch (R5) is
verified visual-only. The refresh count is unchanged from 007, so an
hour-long session adds no measurable load beyond what the window already
pays (SC-007).

## Verified facts

| # | Fact | Location |
|---|------|----------|
| 1 | 1 Hz tick that advances the angle and repaints the panel: `timer.schedule(task, 1000, 1000)`; task does `secondsLeft--`, `angle += 360.0/seconds`, `panel.repaint(...)` | `PairingTimer.java` L28, L35–37; `PauseTimer.java` L30–31, L49–51 |
| 2 | Push path to the indicator: `TrayRepaintHook.addDirtyRegion` → `SwingUtilities.invokeLater(indicator::onStateChanged)`; hook installed before any component is created | `App.java` L46–47, L128–137 |
| 3 | `getAngle()` exists on the `AngleTimer` interface and both implementations (read-only) | `AngleTimer.java` L6; `PairingTimer.java` L71–73; `PauseTimer.java` L54–56 |
| 4 | Pause vs pairing differ in the window **only** by color channel (`determineColorAccordingToRemainingTime`: red/gray vs red/green); geometry is identical | `PairingTimer.java` L75–85; `PauseTimer.java` L63–73; `TimerPanel.paintComponent` L23–25 |
| 5 | `setTheme` is visual-only (swap + repaint, timer untouched) | `TimerPanel.java` L32–35 |
| 6 | The theme is cached stale today: `private final Theme theme` set once at construction from `panel.getTheme()`; refreshes use the cached field | `TrayStatusIndicator.java` L79, L136, L212; `App.java` L101 |
| 7 | Classic pie geometry: outline ellipse + `Arc2D.Double(x, y, width, height, 90, -angle, Arc2D.PIE)` | `PiePainter.java` L51–54 |
| 8 | Swiss geometry: hand at `toRadians(getAngle() - 90)`; progress ring `Arc2D.Double(…, 90, -angle, Arc2D.OPEN)` + guide circle | `SwissTheme.java` L166, L219–235 |
| 9 | The renderer is progress-agnostic today: `render(theme, state, size)` switches on state only | `TrayIconRenderer.java` L107–129, L147–184 |
| 10 | HiDPI compensation: `effectiveIconSize()` divides by `sun.java2d.uiScale` (≥ 1); `TRAY_ICON_SIZE = 16`; scale set pre-AWT-load on Linux | `TrayStatusIndicator.java` L346–357; `App.java` L18, L157–175 |
| 11 | ENDED stops the ticking: session-limit reached → `cancel()` on the `java.util.Timer` → no further ticks/repaints/refreshes | `PairingTimer.java` L53–54 |
| 12 | Renderer call sites: only `TrayStatusIndicator.start()`/`onStateChanged()` (+ `TrayIconRendererTest`) | `TrayStatusIndicator.java` L136, L212 |
| 13 | Constructor call sites to update for R5: `App.createTrayIndicator`, `TrayStatusIndicatorTest`, `AppTest` (×2) | `App.java` L101; `TrayStatusIndicatorTest.java` L57, L67, L92, L102 (+); `AppTest.java` L138, L162 |
| 14 | The `Theme` interface must not be modified; the renderer derives colors via a closed `instanceof` mapping (Swiss → steel blue, else Classic gray) | 007 contract C6 I4; `TrayIconRenderer.java` L139–144 |
| 15 | Headless test seam: `installIcon(TrayIcon)` marks the indicator running so the full refresh path runs against a mocked `TrayIcon` | `TrayStatusIndicator.java` L386–389 |
| 16 | Static resting glyphs to preserve: STOPPED hollow ring, ENDED checkmark (007 C4 I3) | `TrayIconRenderer.java` L149–155, L173–182 |
