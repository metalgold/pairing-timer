# Contract: Animated Status-Area Icon — Tray Icon Animation

**Feature**: `008-tray-icon-animation` | **Date**: 2026-12-17

This contract defines the observable behavior 008 adds on top of the 007
status-area integration. It modifies **two existing classes** (`TrayIconRenderer`,
`TrayStatusIndicator`) plus one call-site line (`App`) — no new classes, no new
packages, no change to the `Theme` interface (007 C6 I4). Every clause is
written so it is checkable by the headless test suite (Constitution Principle
IV: `TrayIconRendererTest` pixel assertions, `TrayStatusIndicatorTest` via the
`installIcon()` seam with a mocked `TrayIcon`) and by the manual paths in
[quickstart.md](../quickstart.md).

## C1. Renderer progress seam (FR-001, FR-002, FR-004)

The single render seam becomes
`TrayIconRenderer.render(Theme theme, TimerState state, double angleDegrees, int size)`
— replacing the three-argument form; the old signature is removed, not kept as
an overload (one seam, nothing to keep in sync — research R6):

- Returns a non-null `BufferedImage` of exactly `size × size` pixels, type
  `TYPE_INT_ARGB`: the **opaque dark tile** (`TRAY_BACKGROUND`) with the
  theme's lightened glyph color on top (007 C4 I2 unchanged).
- Identical inputs → pixel-identical output; the function stays pure,
  deterministic, and headless (no `Toolkit`, no `SystemTray`, no display, no
  timer mutation).
- **Angle semantics**: `angleDegrees` is used as-is (Arc2D semantics; no
  clamping, no normalization). It is meaningful only for PAIRING/PAUSE and is
  **ignored** for STOPPED/ENDED, whose glyphs must not vary with the angle.
- Retained 007 tolerances: `null` state → STOPPED glyph; `null`/unknown theme
  → Classic glyph, never throws; non-positive `size` →
  `IllegalArgumentException`, never a silent 0×0 image.

### Invariants

- **I1**: pure function — same inputs, pixel-identical output; runs on CI
  without a display.
- **I2**: STOPPED/ENDED renderings are **angle-independent** — any angle
  value yields the byte-identical 007 resting glyph (FR-004).
- **I3**: the renderer never calls back into the timer — no `resume()`, no
  `cancel()`, no field writes; the angle is an input parameter only (FR-007).
- **I4**: the three-argument form no longer exists; all call sites
  (`TrayStatusIndicator.start()`/`onStateChanged()`, tests) use the
  four-argument seam.

## C2. Legibility and HiDPI sizing (FR-005, SC-005)

The animation is designed **within** 007's proven legibility mechanisms,
which are reused unchanged:

- **Scale-invariant geometry**: all new glyph shapes are size-relative
  (`float` ratios of `size`) with ≥ 1 px clamps on every stroke/fill
  (the existing `Math.max(1f, …)` pattern), so the glyphs are legible at the
  16 px floor and stay proportionally correct at 20 px and at every
  `effectiveIconSize()` render size.
- **HiDPI**: the render size stays `effectiveIconSize(size)` — the
  `sun.java2d.uiScale` compensation and `setImageAutoSize(false)` pixel
  mapping from 007 contract C1 are untouched; the animation inherits them.
- **Light/dark**: the opaque dark tile + lightened glyph colors (007 C4 I2,
  WCAG ≥ 4.5:1 contrast) are retained verbatim; the animated glyphs add no
  new colors — only shapes in `CLASSIC_GLYPH`/`SWISS_GLYPH` plus the
  tile-colored badge backing (C4).

### Invariants

- **I1**: every new geometry constant is a ratio of `size` — rendering at
  any positive size produces the same proportions (scale invariance).
- **I2**: both glyph colors keep WCAG contrast ≥ 4.5:1 against the tile
  (unchanged from 007 — no new color is introduced).
- **I3**: no transparency is relied on anywhere in the new glyphs (the
  XEmbed constraint from the 007 platform notes still holds).

## C3. Theme-mirroring glyph geometry (FR-002, SC-003)

For PAIRING (and the base presentation of PAUSE, C4), the renderer mirrors
each theme's progress presentation at icon scale, keeping the window's angle
conventions **exactly** (research R3):

- **Classic**: a thin track ring (the pie's outline ellipse) plus the filled
  wedge `Arc2D.Double(x, y, w, h, 90, −angleDegrees, Arc2D.PIE)` — the same
  90° start (12 o'clock), the same clockwise sweep (`−angle`), and the same
  `Arc2D.PIE` shape language as `PiePainter.doDrawPie`. Angle 0 → ring only;
  angle 360 → full disc.
- **Swiss**: a guide ring plus the live arc
  `Arc2D.Double(cx−r, cy−r, 2r, 2r, 90, −angleDegrees, Arc2D.OPEN)` plus a
  hand from the center at `toRadians(angleDegrees − 90)` — the exact
  mapping of `SwissTheme.drawHand`/`drawProgress` (angle 0 rests at 12
  o'clock, growing angle sweeps clockwise, one revolution per phase).
- **The only intentional deviation** (documented here so it is not "fixed"
  later): at the 16 px floor the full dauphine kite is illegible, so the
  Swiss hand is an icon-scale adaptation — a round-capped line, ≤ 0.30·size
  long, inside the ring.
- **Warning colors are deliberately not mirrored**: the window's ≤ 10 s
  red/gray (pairing) and red/gray/green (pause) alternation stays a window
  presentation; the icon uses one fixed lightened theme-glyph color on the
  tile (C2 I2). The icon conveys the same *countdown information*, not the
  same warning semantics (spec FR-002 scope).

### Invariants

- **I1**: angle convention identical to the window — 12 o'clock start,
  clockwise sweep, one revolution per phase (SC-003: the icon reads as the
  window's presentation miniaturized).
- **I2**: glyph color and presentation derive from the closed `instanceof`
  mapping in the renderer; the `Theme` interface and its implementations are
  not modified (007 C6 I4).
- **I3**: at angle 0 the presentation is still legible (track/guide ring
  visible); at angle 360 the sweep is complete (full wedge/arc).
- **I4**: the renderer never reuses the theme classes' drawing code for the
  icon — the geometry is re-derived inside the renderer (007 R2: themes draw
  the full dial for panel bounds and are never reused for the icon).

## C4. Pause distinguishability (FR-001, US1 scenario 2)

The main window distinguishes pause from pairing **only** by the color
channel of `determineColorAccordingToRemainingTime` (verified — the geometry
is identical), and the icon's fixed glyph color cannot carry that channel
(C3). Therefore:

- **PAUSE** animates the same mirrored theme presentation as PAIRING (FR-001
  requires the pause countdown to progress too) **plus** a compact two-bar
  pause badge — 007's own pause language — placed in the tile's top-right
  corner, on a **tile-colored backing** (`TRAY_BACKGROUND`) that separates
  the bars from the animation underneath so they stay readable at every
  angle. Badge geometry is size-relative with ≥ 1 px clamps (C2), keeping
  the bars legible at the 16 px floor.
- **PAIRING** carries no badge. **STOPPED/ENDED** keep their static 007
  resting glyphs — byte-identical to 007 (FR-008; C1 I2).

### Invariants

- **I1**: animated PAIRING and animated PAUSE are **always pixel-different**
  — for every theme, every angle, every supported size (SC-002: users can
  tell the two apart from the icon alone).
- **I2**: the badge uses 007's two-bar pause shape language — the pause
  vocabulary is consistent across window and icon.
- **I3**: the STOPPED/ENDED renderings are unchanged from 007 (FR-004,
  FR-008).

## C5. Live theme read (FR-003, SC-004)

`TrayStatusIndicator` stops caching the theme (the FR-003 gap — research R5):

- The `private final Theme theme` field and the `Theme` constructor parameter
  are **removed**; the constructor becomes
  `(TimerPanel panel, BooleanSupplier availability, int size)` with the same
  validation (non-null panel/availability, positive size).
- The theme is read fresh from `panel.getTheme()` on **every** refresh —
  `start()` and `onStateChanged()` — extending 007's never-cache principle
  (C7 I2, applied to the timer) from the timer to the theme.
- A mid-run switch rides the existing push path: `TimerPanel.setTheme(...)`
  (verified visual-only — it never touches the timer) repaints →
  `TrayRepaintHook` → `onStateChanged()` → the next render uses the new
  theme **immediately**, with the countdown untouched.
- Call sites updated mechanically: `App.createTrayIndicator` (one line),
  `TrayStatusIndicatorTest`, `AppTest` (×2). The renderer's null/unknown
  theme fallback (C1) is retained as a belt-and-braces tolerance.

### Invariants

- **I1**: no theme field exists on the indicator — there is nothing that can
  go stale.
- **I2**: a theme switch has **zero timing impact** — durations and the
  running timer are byte-for-byte unaffected (SC-004; `setTheme` verified
  visual-only).
- **I3**: the renderer's `null`/unknown-theme fallback still applies on the
  fresh-read path (defensive; production always passes a real theme).

## C6. Refresh cadence — reuse the 1 Hz push path (FR-001, FR-009, SC-001, SC-007)

No scheduler, no `SwingTimer`, no thread, no polling is added anywhere
(research R2). The icon is refreshed exactly as 007 does it:

- The timer's one-second tick (`timer.schedule(task, 1000, 1000)`) advances
  the angle and calls `panel.repaint(...)`; `TrayRepaintHook` forwards every
  panel repaint via `SwingUtilities.invokeLater(indicator::onStateChanged)`.
  008 only makes that render progress-aware — the cadence plumbing is
  already in place end-to-end.
- While a countdown runs (pairing **or** pause), refreshes arrive at ≥ 1 Hz
  (FR-001, SC-001). Incidental repaints (resize, activation) may cause extra
  refreshes; they are idempotent (pure render) and harmless.
- When the sequence reaches ENDED, the timer cancels its `java.util.Timer` —
  ticks, repaints, and refreshes stop **by themselves** (FR-009; no
  cancellation code needed). `stop()` flips `running = false`, after which
  `onStateChanged()` is a no-op.
- Per-refresh work: one ≤ 20×20 px `BufferedImage` render (a handful of 2D
  primitives) at the cadence the app already pays for the window — no
  perceptible resource load over hour-long sessions (SC-007).

### Invariants

- **I1**: no new `Timer`/`Thread`/`SwingTimer`/polling loop exists in the
  tray path — the animation piggybacks on the existing tick/repaint
  notifications (007 C7 I1 extended).
- **I2**: the refresh count is unchanged from 007 — one render per
  notification, no extra renders.
- **I3**: after `stop()`, `onStateChanged()` performs no tray work at all.

## C7. Graceful degradation on non-animating hosts (FR-006, SC-006)

Two layers, both cheap (research R7):

- **Passive**: a status-area host that ignores frequent `setImage` calls
  simply keeps showing the last (or initial) image — which *is* the existing
  007 static state indicator. The app neither detects nor works around this;
  no error path is added.
- **Active guard**: the per-refresh image update in `onStateChanged()` is
  wrapped so a `RuntimeException` from the platform `setImage` call keeps the
  **previous** icon and produces no user-visible error and no EDT crash.
  This extends 007's established silent-degradation pattern (`start()`
  catches `AWTException | RuntimeException`) from creation time to refresh
  time.
- **No flicker loop**: refreshes are bounded by the tick cadence (≤ ~1 Hz
  plus incidental repaints) and each render is a few primitives into a tiny
  buffer — there is no animation loop to spin (C6 I1).

### Invariants

- **I1**: a throwing `setImage` never propagates out of `onStateChanged()` —
  the indicator keeps the previous icon and stays functional.
- **I2**: degradation is invisible: no error dialog, no log noise beyond
  007's silent pattern, no broken or flickering image (FR-006, SC-006).
- **I3**: on a host without any status area, 007's behavior is untouched —
  no indicator, no error (unchanged from 007 C2/C6).

## C8. Zero timing impact, drift-freedom, clean stop (FR-007, FR-009, FR-010, SC-004, SC-008)

The animation is purely visual and stateless:

- **Zero timing impact (FR-007)**: the renderer takes the angle as an input
  parameter and never calls back into the timer (C1 I3); the indicator only
  reads (`getTheme()`, `getTimer().getAngle()`, `getSecondsLeft()` for the
  unchanged tooltip). No duration, session logic, or timer state is
  touched anywhere in the 008 delta.
- **Drift-freedom (FR-010)**: there is **no icon-side animation state** — no
  frame counter, no last-angle memory, no scheduled interpolation. Every
  refresh is a pure function of the current `(theme, state, angle, size)`,
  re-read from the live sources, so the icon can never drift out of sync
  over arbitrarily long sessions — there is no state for drift to
  accumulate in (research R9).
- **Clean stop (FR-009, SC-008)**: nothing is scheduled (C6), so there is
  nothing to cancel: after ENDED the ticks stop by themselves; after
  `stop()`/exit no `setImage` call can occur (`running = false` →
  `onStateChanged()` no-op; icon removed from the tray). Zero residual or
  background icon updates.
- **007 preservation (FR-008)**: the popup actions (toggle/restore/exit),
  the remaining-time tooltip, the availability probe with silent
  degradation, the pixel mapping (`effectiveIconSize()` +
  `setImageAutoSize(false)`), and the lifecycle rules (indicator survives
  window close; exit only via the guarded exit action) are all unchanged —
  008 deltas are exactly C1 (seam), C4 (badge/resting glyphs), C5 (theme
  read), C7 (refresh guard).

### Invariants

- **I1**: no timer mutation from any 008 code path — the tray stays a pure
  observer of the timer model.
- **I2**: no icon-internal animation state exists — every refresh re-reads
  all inputs from the live sources (structurally drift-free).
- **I3**: after ENDED or `stop()`: zero further `setImage` calls — verified
  by the mocked-`TrayIcon` test seam.

## FR / SC traceability

| Requirement | Contract(s) | Headless test seam |
|-------------|-------------|--------------------|
| FR-001 — ≥ 1 Hz visible progress (pairing + pause) | C1, C3, C4, C6 | Renderer pixel tests per angle; indicator refresh tests via `installIcon()` + mocked `TrayIcon` |
| FR-002 — theme-mirroring presentation | C1, C2, C3 | Renderer: Classic wedge vs Swiss arc+hand per theme, per angle |
| FR-003 — immediate mid-run theme switch | C5, C6 | Indicator: theme read fresh per refresh (no cached field) |
| FR-004 — static resting states | C1 (I2), C4 (I3) | Renderer: angle-independent STOPPED/ENDED glyphs, byte-identical to 007 |
| FR-005 — legible 16–20 px, light/dark, HiDPI | C2 | Renderer: size-relative geometry + ≥ 1 px clamps at the 16 px floor |
| FR-006 — graceful degradation | C7 | Indicator: guarded refresh with throwing `setImage` |
| FR-007 — zero timing impact | C1 (I3), C5 (I2), C8 (I1) | Renderer purity tests; no timer mutation (read-only seam) |
| FR-008 — all 007 behavior preserved | C4 (I3), C5, C8 | Existing 007 test suite unchanged and green; resting glyphs byte-identical |
| FR-009 — clean stop on end/exit | C6 (I3), C8 (I3) | Indicator: no `setImage` after `stop()`/ENDED |
| FR-010 — no drift over long sessions | C8 (I2) | Structural: no icon-side state; every refresh re-reads inputs |
| SC-001 — visible progress ≥ 1 Hz, all platforms | C6 + quickstart happy path 1 | Manual per platform |
| SC-002 — users tell running/stopped/ended (and pairing/pause) apart | C3, C4 (I1) | Renderer: four distinct state renderings; pause badge pixel-difference |
| SC-003 — consistent miniature under both themes | C3 (I1) | Manual: icon vs window comparison per theme |
| SC-004 — theme switch: zero timing impact + immediate | C5, C8 | Indicator refresh test; `setTheme` verified visual-only |
| SC-005 — legible in 100% of states | C2 + manual | Renderer floor tests; manual light/dark/HiDPI |
| SC-006 — degradation host: zero errors, static indicator | C7 | Guarded-refresh test; manual on a no-frequent-update host |
| SC-007 — no perceptible resource impact | C6 | Manual one-hour session observation |
| SC-008 — zero updates after end/exit | C8 (I3), C6 (I3) | Indicator: mocked-`TrayIcon` call-count tests |