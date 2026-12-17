# Phase 1 Data Model: Animated Status-Area Icon

**Feature**: `008-tray-icon-animation` | **Date**: 2026-12-17

This feature adds no persistence and **no new classes** (Technical Context,
plan.md). The entities below are the spec's Key Entities (spec.md) made
concrete for this feature: the countdown progress input, the live theme
binding, and the animated glyph variants the renderer produces. The existing
timer model remains the single source of truth — the icon only ever reads
from it. They exist only for the duration of a running app instance; this
document defines what they are, their attributes, and their relationships so
the contracts
([contracts/tray-icon-animation.md](contracts/tray-icon-animation.md)) can
reference them precisely.

## Entity 1: Countdown Progress Angle (new — derived per-refresh input)

The one new value flowing into the renderer: a plain `double` of degrees,
the panel's current timer's `AngleTimer.getAngle()`. It is **derived only** —
never stored, never cached, never accumulated; it is re-read from the
panel's current timer object on every refresh, exactly like the 007 state
projection (007 C7 I2 — `resume()` replaces the timer instance, so
references/values must never be held across refreshes).

| Attribute / aspect | Type / Source | Notes |
|--------------------|---------------|-------|
| value | `double` degrees, `AngleTimer.getAngle()` | Read-only; both themes' progress visuals are already pure functions of it (research R1). |
| semantics | degrees elapsed within the **current** countdown phase | `angle += 360.0/duration` per 1 Hz tick (`PairingTimer`/`PauseTimer`); 0 at phase start, → 360 at phase end; the phase switch (or ENDED) resets it. |
| angular convention | 12 o'clock start, clockwise sweep | Start 90°, sweep `-angle` — the exact `Arc2D` convention of `PiePainter.doDrawPie` and `SwissTheme.drawProgress`/`drawHand` (contract C3). |
| consumed by | `TrayIconRenderer.render(theme, state, angleDegrees, size)` | Meaningful **only** for PAIRING/PAUSE; **ignored** for STOPPED/ENDED (contract C1 I2, FR-004). |
| range in practice | `[0, 360]` | The renderer uses the value as-is (Arc2D semantics, no clamping — contract C1); purity keeps it a pure function. |

**Validation rules**:

- Pure input: the renderer never writes to, advances, cancels, or resumes
  the timer — the angle enters as a parameter only (contract C8 I1, FR-007).
- No icon-side state: there is no frame counter, no last-angle memory, no
  interpolation schedule. Every refresh is a pure function of
  `(theme, state, angle, size)`, so **drift is structurally impossible**
  (contract C8 I2, FR-010 — the contrast case is an icon-internal frame
  animation, deliberately not used, research R9).
- Stale-value immunity: because the angle is re-read per refresh together
  with the state and theme, a rapid toggle (stop → start → pause) can never
  show a mixed presentation — each refresh sees one consistent snapshot
  (spec edge case: rapid state transitions).

**Relationships**: produced read-only by Entity 4's current timer (via
`TimerPanel.getTimer().getAngle()`); consumed by the renderer (Entity 3);
refreshed by the indicator (Entity 5) through the existing 1 Hz push path.

## Entity 2: Theme Binding (changed — cached field → live read)

The spec's "Theme" entity, made concrete for the indicator. **Today**
`TrayStatusIndicator` stores `private final Theme theme`, captured once at
construction from `panel.getTheme()` — a mid-run `TimerPanel.setTheme(...)`
swap therefore never reaches the icon (the FR-003 gap, research R5).
**After this feature** there is no theme field at all: the theme is read
fresh from `panel.getTheme()` on every refresh (`start()` and
`onStateChanged()`).

| Aspect | Before (007) | After (008) |
|--------|--------------|-------------|
| storage | `final Theme theme` field, set once | **no field** — `panel.getTheme()` per refresh |
| constructor | `(TimerPanel, Theme, BooleanSupplier, int)` | `(TimerPanel, BooleanSupplier, int)` — parameter dropped (contract C5) |
| mid-run switch | icon keeps the old theme (bug) | `setTheme` → repaint → hook → next refresh uses the new theme (FR-003) |
| null/unknown theme | renderer falls back to Classic glyph | unchanged (007 C4 tolerance retained as belt-and-braces) |

**Validation rules**:

- The binding is read-only: `setTheme` is verified visual-only (swap field +
  repaint — it never touches the timer), so a theme switch has zero timing
  impact (contract C5 I2, SC-004).
- The `Theme` interface and its implementations are **not modified**
  (007 contract C6 I4): the renderer derives color and glyph geometry from
  the two bundled themes through its existing closed `instanceof` mapping
  (contract C3 I2).
- Call sites updated mechanically: `App.createTrayIndicator` (one line),
  `TrayStatusIndicatorTest`, `AppTest` (contract C5).

**Relationships**: composed into every refresh by the indicator (Entity 5);
interpreted by the renderer (Entity 3) via the closed mapping.

## Entity 3: Animated Glyph Variants (renderer output per state × theme)

The renderer's output set. STOPPED and ENDED keep their **static 007
resting glyphs unchanged** (FR-004, FR-008); PAIRING and PAUSE become
theme-mirroring animated presentations, refreshed at the timer's 1 Hz
cadence (research R2/R3/R4).

| State | Theme | Presentation (contract C3/C4) |
|-------|-------|-------------------------------|
| `STOPPED` | any | Static hollow ring — **007 glyph, unchanged**; angle ignored. |
| `ENDED` | any | Static checkmark — **007 glyph, unchanged**; angle ignored. |
| `PAIRING` | Classic | Thin track ring (the pie's outline ellipse) + filled wedge `Arc2D.Double(x, y, w, h, 90, −angle, Arc2D.PIE)` in the glyph color — the same start, sweep, and shape language as `PiePainter.doDrawPie`. Angle 0 → ring only; angle 360 → full disc. |
| `PAIRING` | Swiss | Guide ring + live arc `Arc2D.Double(cx−r, cy−r, 2r, 2r, 90, −angle, Arc2D.OPEN)` + hand from center at `toRadians(angle − 90)` — the exact mapping of `SwissTheme.drawHand`/`drawProgress`. Icon-scale deviation: the hand is a round-capped line ≤ 0.30·size (the full dauphine kite is illegible at 16 px — contract C3, the only intentional deviation). |
| `PAUSE` | any | The **same mirrored theme presentation** as PAIRING (FR-001 requires the pause countdown to progress too) **plus** a compact two-bar pause badge — 007's own pause language — in the tile's top-right corner, on a tile-colored backing that separates it from the animation (contract C4). |

**Shared invariants**:

- Color: one fixed lightened theme-glyph color per theme
  (`CLASSIC_GLYPH` light gray / `SWISS_GLYPH` light steel blue) on the
  opaque dark tile — the 007 C4 I2 light/dark mechanism (WCAG ≥ 4.5:1)
  unchanged. The window's ≤ 10 s **warning colors are deliberately not
  mirrored** (research R3): the icon's single-color tile guarantee would
  break, and the warning semantics stay a window presentation.
- Geometry: all size-relative (`float` ratios of `size`) with ≥ 1 px
  clamps on strokes/fills (the existing `Math.max(1f, …)` pattern), so
  glyphs are scale-invariant and legible at the 16 px floor on HiDPI
  (contract C2, FR-005).
- Distinguishability: animated PAIRING vs animated PAUSE are always
  pixel-different (the badge), and all four states remain visually
  distinct (007 C4 I3 extended, contract C4 I1, SC-002).

**Relationships**: produced by `TrayIconRenderer` from Entity 1 (angle) +
Entity 2 (theme) + the 007 state projection; installed onto the platform
`TrayIcon` by the indicator (Entity 5).

## Entity 4: Timer Model (existing — read-only source of truth, unchanged)

The app's existing timer objects — identical to 007 data-model Entity 1.
The tray never mutates them; it observes `TimerStateResolver`'s projection
and reads two values fresh per refresh:

| Attribute / member | Type / Source | Role in 008 |
|--------------------|---------------|-------------|
| current timer | `AngleTimer` (`PairingTimer` \| `PauseTimer`) | Unchanged: never cached across transitions (007 C7 I2). |
| `getAngle()` | `AngleTimer` | **New read path**: Entity 1's source. Read-only, already exists — the timer is never modified (FR-007). |
| `isCancelled()` / type | `AngleTimer` | Feeds the 007 state projection (unchanged). |
| 1 Hz tick | `timer.schedule(task, 1000, 1000)` | The existing push source: each tick advances the angle and calls `panel.repaint(...)` → hook → `onStateChanged()` (contract C6). |
| ENDED cancel | `cancel()` on the `java.util.Timer` | Stops the ticks → refreshes stop by themselves (FR-009, contract C8 I3). |

## Entity 5: Status Indicator Item (007 Entity 3 — deltas only)

The single `TrayStatusIndicator` per running app instance. Per FR-008
everything 007 established is preserved unchanged (popup actions, tooltip,
availability probe with silent degradation, pixel mapping with
`effectiveIconSize()`/`setImageAutoSize(false)`, lifecycle, exit ordering).
The 008 deltas:

| Attribute | Change |
|-----------|--------|
| theme binding | cached field removed → live `panel.getTheme()` per refresh (Entity 2). |
| icon image | now progress-aware: rendered with the current angle (Entity 1); PAIRING/PAUSE glyphs animate at the tick cadence (Entity 3). |
| refresh guard | the per-refresh `trayIcon.setImage(...)` is wrapped so a platform `RuntimeException` keeps the previous icon — silent degradation extended from creation time to refresh time (contract C7). |
| everything else | **unchanged**: menu, tooltip, toggle label sync, `start()`/`stop()`/`isRunning()`, `installIcon()` test seam. |

## Update Flow Summary

```
1 Hz tick ──► angle += 360/duration ──► panel.repaint(bounds)
                                            │
                          TrayRepaintHook.addDirtyRegion
                                            │  SwingUtilities.invokeLater
                                            ▼
                          indicator.onStateChanged()          (running?)
                                            │ yes
            state = resolve(panel.getTimer(), panel.getTimerConfiguration())   ← 007, unchanged
            theme = panel.getTheme()                                          ← new: live read (Entity 2)
            angle = panel.getTimer().getAngle()                               ← new: fresh read (Entity 1)
                                            │
            image = TrayIconRenderer.render(theme, state, angle,
                                              effectiveIconSize(size))         (Entity 3)
                                            │
            trayIcon.setImage(image)  ·  tooltip  ·  toggle label              (guarded, contract C7)
```

Refreshes are pushed, never polled (contract C6 I1): no scheduler, no thread,
no timer added anywhere in the tray path. When the sequence reaches ENDED the
timer cancels its own `java.util.Timer`, so ticks — and therefore refreshes —
stop by themselves; `stop()` flips `running = false`, after which
`onStateChanged()` is a no-op (FR-009).

## Persistence Note

No entity in this model is persisted; the animation is transient
presentation. A fresh launch always derives state, theme, and angle from a
fresh `TimerPanel`/`TimerConfiguration` — there is no icon state file, no
last-angle storage, nothing to drift across restarts (FR-010).