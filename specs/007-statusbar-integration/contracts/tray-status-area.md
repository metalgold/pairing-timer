# Contract: OS Status Bar Integration — Tray Status Area

**Feature**: `007-statusbar-integration` | **Date**: 2026-12-16

This contract defines the observable behavior the five new root-package
classes plus the two call-site edits (`App`, `TimerFrame`) MUST guarantee.
All classes live in `de.itoast.pairingtimer` (research.md R2 — they reuse the
package-private `TimeUtil.remainingTimeToString`). The contract is written so
every clause is checkable by the headless test suite (Constitution Principle
IV) and by the manual paths in [quickstart.md](../quickstart.md).

## C1. Tray status indicator — composition and presence (FR-001, FR-002, FR-009)

`TrayStatusIndicator` is the single composition class. Its constructor takes
injected seams — `(TimerPanel panel, Theme theme, BooleanSupplier
availability, int size)` — so no unit test ever touches the real `SystemTray`.

- **Creation**: `start()` creates the `TrayIcon` (image from `TrayIconRenderer`),
  adds it to the system tray, and attaches the popup menu and tooltip. If
  `availability.get()` returns `false`, `start()` is a silent no-op: no icon,
  no exception, no partial state (FR-007).
- **Pixel mapping**: the icon is installed with image autosizing **disabled**
  (`TrayIcon.setImageAutoSize(false)`) and rendered at `size / uiScale`
  pixels, so the tray host blits exactly `size × size` device pixels into its
  slot. Two JDK behaviors would otherwise magnify and clip the glyph on
  XEmbed hosts: the default autosize stretches the image onto the fixed 24×24
  tray canvas, and the tray canvas's `Graphics` carries the
  `sun.java2d.uiScale` transform, blitting the image again at `uiScale ×`
  size (platform notes below).
- **Popup menu**: exactly three items, in order — (1) start/pause toggle,
  (2) restore main window, (3) exit app (FR-005, Story 2 Option B). No other
  menu item exists.
- **Toggle label**: mirrors `TimerPanel.getToggleText()` ("Start timer" /
  "Stop timer") — never a duplicated string.
- **Tooltip**: current remaining time from
  `TimeUtil.remainingTimeToString(timer.getSecondsLeft())`, refreshed on every
  state change; the empty string returned at 0 seconds is rendered as an empty
  or state-only tooltip (never a crash, never "null").

### Invariants

- **I1**: exactly one indicator exists per running app instance; a second
  instance would create a second indicator (out of scope — spec assumption).
- **I2**: the availability check never throws; `false` degrades to "no
  indicator" on every platform and desktop (FR-007).
- **I3**: the popup menu contains exactly three actions; full menu parity with
  the main window is never added.
- **I4**: state is never cached across updates — every refresh re-resolves it
  from the panel's current timer object (`resume()` replaces the instance).

## C2. SystemTrayProbe — availability check (FR-007)

`SystemTrayProbe.available()` is the single availability seam for the whole
app:

- Returns `SystemTray.isSupported() && SystemTray.getSystemTray() != null`.
- Never throws on any platform or in any environment (including headless CI).
- Never creates the tray, never adds icons, never has side effects — it is a
  pure query.
- No other class calls `SystemTray.isSupported()` directly; `App` asks this
  probe, and only `TrayStatusIndicator` touches the real `TrayIcon` add path.

### Invariants

- **I1**: returns `false` on headless JVMs, GNOME without tray support, and
  any desktop without a status area — and the app then behaves exactly as
  today with no error anywhere (FR-007).
- **I2**: returns `true` exactly when the platform's status area can accept an
  AWT tray icon (macOS menu bar, Windows notification area, xembed Linux tray).

## C3. TimerStateResolver — derived state projection (FR-002, FR-006)

`TimerStateResolver.resolve(AngleTimer timer, TimerConfiguration config)` is a
pure function mapping the live timer model onto the four states of
`TimerState`. Derivation order (first match wins — research.md R3):

| # | Condition | Result |
|---|-----------|--------|
| 1 | `timer.isCancelled() && config.hasLimitedPairingSessions() && config.hasPairingSessionLimitReached()` | `ENDED` |
| 2 | `timer instanceof PauseTimer && !timer.isCancelled()` | `PAUSE` |
| 3 | `timer instanceof PairingTimer && !timer.isCancelled()` | `PAIRING` |
| 4 | everything else | `STOPPED` |

`null` timer or `null` config returns `STOPPED` (never throws, never returns
`null`). The order matters: `ENDED` must win over the phase checks, and the
`instanceof` checks must not rely on any state stored in the timer object.

### Invariants

- **I1**: deterministic and side-effect-free — same inputs, same output, no
  mutation of the timer or config.
- **I2**: `ENDED` takes precedence over any phase state (spec edge case: the
  indicator shows ended, not the last phase).
- **I3**: the result is never `null`; every input maps to exactly one state.
- **I4**: the resolver reads only `AngleTimer`/`TimerConfiguration` public
  read methods — it never advances, cancels, or resumes anything.

## C4. TrayIconRenderer — icon rendering seam (FR-004)

`TrayIconRenderer.render(Theme theme, TimerState state, int size)` mirrors the
`Theme.draw(Graphics2D, ...)` seam shape so icons are theme-aware and
headless-testable:

- Returns a non-null `BufferedImage` of exactly `size × size` pixels: an
  **opaque dark tile** (`TRAY_BACKGROUND`) with the glyph drawn on top (ARGB).
  Transparency is not used — XEmbed tray hosts composite the image onto an
  opaque canvas fill and clip it to a fixed square slot, so an explicit tile is
  the deterministic light/dark mechanism (platform note below).
- Draws the glyph in a **lightened** variant of the theme's signature accent
  (`CLASSIC_GLYPH` light gray, `SWISS_GLYPH` light steel blue), each keeping a
  WCAG contrast of at least 4.5:1 against the tile; the four states are
  visually distinguishable at status-area sizes (16–20 px on macOS/Windows,
  standard Linux tray size).
- `size` must be positive; a non-positive `size` is rejected (exception or
  documented fallback — never a silent 0×0 image).
- A `null` theme falls back to the Classic glyph and never throws
  (mirrors the tolerance `ThemeCatalog.resolve` already has).
- Uses no `Toolkit`, no `SystemTray`, no display — renders into an offscreen
  `BufferedImage` only.

### Invariants

- **I1**: pure function — identical inputs produce pixel-identical output;
  runs on CI without a display.
- **I2**: output is always a square ARGB image with an opaque dark tile
  background and a lightened accent glyph (legible on light and dark status
  areas — FR-004, spec edge cases).
- **I3**: the four `TimerState` values map to four distinct renderings.

## C5. Lifecycle guard and exit ordering (FR-006)

The indicator's lifecycle is guarded so the app never leaves a stale icon or
exits with a dangling tray registration:

- `stop()` removes the icon from the system tray and disposes it. Calling
  `stop()` twice is safe (idempotent — no double-remove exception, no NPE).
- The exit action runs `stop()` to completion **before** `System.exit(0)`:
  icon removal first, process exit last (research.md R5 — the AWT EDT is
  non-daemon, so the JVM would otherwise hang or exit with the icon still
  registered).
- No other code path calls `System.exit`; exit happens only through this
  guarded action (Story 3).

### Invariants

- **I1**: `stop()` is idempotent — repeated calls never throw.
- **I2**: `System.exit` is invoked only after the icon has been removed from
  the tray.
- **I3**: after a clean exit and relaunch, exactly one indicator appears — no
  duplicates, no stale icons (spec edge case: restart/relaunch).

## C6. Call-site policy — App and TimerFrame (FR-001, FR-007, Story 3)

`TimerFrame` gains one optional collaborator and one new method:

- Constructor accepts a nullable `TrayStatusIndicator` (in addition to the
  existing `TimerPanel` + `TimerConfiguration` parameters).
- New `restore()` method: `setVisible(true)` + `toFront()` +
  `setState(Frame.NORMAL)` — the window becomes visible, focused, and
  un-minimized.
- Default close operation: `HIDE_ON_CLOSE` **only when a tray indicator was
  created successfully**; otherwise the frame keeps today's `EXIT_ON_CLOSE`
  (FR-007 degradation path).
- `setAlwaysOnTop(true)`, the menu bar, and `notifyAboutConfigurationChange()`
  → `timerPanel.restart()` are unchanged.

`App.loadUIWith` gains the guarded wiring:

- After creating `TimerPanel`, it probes `SystemTrayProbe.available()`; when
  available it creates the `TrayStatusIndicator` (current theme, panel,
  injected availability) and passes it to `TimerFrame`; otherwise it passes
  `null` and the app behaves exactly as today.
- It registers the state-change listener that drives the indicator's
  `onStateChanged()` (contract C7).
- The zero-arg launch path keeps working unchanged (Constitution Principle V);
  `TimerConfiguration.configure(args)` is untouched.

### Invariants

- **I1**: with a `null` indicator, `TimerFrame` and `App` behave byte-for-byte
  as today — same close operation, same menus, same startup (FR-007).
- **I2**: with an indicator present, closing the window hides the frame and
  the app keeps running (Story 3 — supersedes close-means-exit).
- **I3**: `restore()` always makes the frame visible, focused, and in the
  normal state, regardless of how it was hidden.
- **I4**: no call-site edit changes any existing public method signature that
  other code or tests depend on.

## C7. Update propagation (FR-003, FR-006, SC-001)

State changes reach the indicator through push, never polling:

- The indicator's `onStateChanged()` re-resolves the state via
  `TimerStateResolver`, re-renders the icon via `TrayIconRenderer`, and
  refreshes the tooltip — invoked on every timer transition (user toggle,
  automatic phase change, restart, configuration change).
- Propagation latency is bounded by the existing one-second tick for automatic
  transitions and is immediate for user actions (FR-003, SC-001: visible
  within one second in 100% of checks).
- Once the state is `ENDED`, no further refresh work is required or scheduled
  (spec edge case: no pointless refresh after the sequence ends).
- The audible end-of-phase signal is untouched — the indicator supplements it,
  never replaces it (FR-010).

### Invariants

- **I1**: no polling loop, no extra background thread for tray refresh — the
  tray piggybacks on the existing tick/transition notifications.
- **I2**: every update re-reads the panel's *current* timer instance —
  `resume()` returns a new object, so cached references would drift.
- **I3**: the existing sound path fires unchanged on phase end.

## Platform notes (XEmbed Linux trays, verified 2026-12-16)

Findings from live probing on this GNOME Shell/XWayland host (JDK 25), which
the C1 pixel-mapping clause and the C4 opaque tile exist to absorb:

- **Fixed canvas, fixed slot**: the JDK renders tray icons onto a hard-coded
  24×24 canvas (`TRAY_ICON_WIDTH/HEIGHT` in `sun.awt.X11.XTrayIconPeer`), and
  with the default `imageAutoSize=true` the image is stretched onto it. The
  XEmbed host meanwhile enforces a 16×16 slot for the embedded frame
  (measured: `JavaEmbeddedFrame 16x16` in the X tree), so any magnified render
  is clipped from the origin — only the upper-left fraction of the glyph
  remained visible. `setImageAutoSize(false)` stops the canvas stretch.
- **HiDPI canvas transform (the 2× zoom)**: `IconCanvas.paint()` blits the
  image-sized buffer through the canvas's own `Graphics`
  (`g.drawImage(bufImage, 0, 0, curW, curH, null)`), which carries the
  `sun.java2d.uiScale` value as its default transform — measured 2.0 on this
  host (`Xft.dpi: 192` → `App.applyHiDpiScale()` sets `uiScale=2`; probe:
  `Canvas.getGraphics().getTransform()` → Scale 2.0 on `:0`). A 16×16 image
  is therefore blitted as 32×32 device pixels into the 16×16 slot: exactly
  the observed "too large / zoomed, clipped glyph" — and `setImageAutoSize
  (false)` alone does **not** fix it. The indicator compensates by rendering
  at `size / uiScale` (8×8 here), so the transform scales it back to exactly
  16×16 device pixels; on uiScale=1 hosts the render size is unchanged.
  (Known JDK issue family: Launchpad #2085020, JDK-8300280, JDK-8150176.)
- **No transparency over XEmbed**: `IconCanvas.paint()` fills the render
  buffer with an opaque background color before drawing the image — an ARGB
  image with transparent areas shows as an opaque square (white on the default
  canvas background). An explicit opaque dark tile with lightened glyphs
  (C4 I2) is therefore the only deterministic rendering across appearances.
- **Tray-host restart can kill the app (JDK bug)**: when the tray host goes
  away, the JDK's `eframeXED` ReparentNotify handler schedules icon removal on
  the EDT via `SystemTray.getSystemTray()`; if the tray selection is
  momentarily unavailable, that call throws `UnsupportedOperationException`
  uncaught on the EDT, which then dies and the app exits. This path is inside
  the JDK and cannot be guarded from app code — the documented mitigation is
  a relaunch after a tray-host restart. Observed live on this host during the
  007 verification (tray selection owner changed from `0x200045` to
  `0x200054`).
