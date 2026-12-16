# Research: OS Status Bar Integration

**Feature**: `007-statusbar-integration` | **Date**: 2026-12-16
**Phase**: 0 — resolves all technical unknowns for [plan.md](plan.md)

Both `[NEEDS CLARIFICATION]` items from the specification phase are resolved
in [spec.md](spec.md) (Story 2 → Option B interaction set; Story 3 →
tray-alive lifecycle). Every decision below closes a remaining design
question or records a verified fact the contracts rely on.

## R1. Status-area mechanism per platform (FR-001)

**Decision**: Use the JDK-stdlib `java.awt.SystemTray` / `java.awt.TrayIcon`
API as the single cross-platform seam for all three target platforms:

- macOS → menu bar status item
- Windows → notification area (system tray)
- Linux → tray/panel via the AWT xembed path (best effort, see below)

The tray is created from the JVM's own AWT stack; no native helper, no
third-party library, no subprocess.

**Rationale**: It is the only mechanism that satisfies Constitution Principle
II (zero runtime dependencies) and the Swing-only UI rule while covering all
three distribution targets. `SystemTray` is part of `java.desktop`, which is
already in the module graph the app uses for `javax.swing.*`.

**Platform support matrix** (verified 2026-12-16):

| Platform | Mechanism | Status |
|---|---|---|
| macOS | Menu bar status item (`SystemTray` → `TrayIcon`) | Works, incl. macOS Tahoe |
| Windows | Notification area / system tray | Works (Windows 10/11) |
| Linux (X11 + tray-capable WM/DE) | AWT xembed tray | Best effort |
| Linux (GNOME, Wayland, minimal WM) | none | **Degrades gracefully (FR-007)** |

**Facts verified**:

- *Empirical probe, this machine (Temurin 25.0.5.1, macOS), 2026-12-16*:
  default JVM → `SystemTray.isSupported() == true` and
  `SystemTray.getSystemTray()` returns a tray; with
  `-Djava.awt.headless=true` → `isSupported() == false` and
  `getSystemTray()` throws `java.awt.HeadlessException`. This is the exact
  condition the graceful-degradation guard (R9) must handle.
- *macOS Tahoe (macOS 26)*: OpenJDK/Oracle testing published in Aug 2025
  (Damon Nguyen) confirmed `SystemTray`/`TrayIcon` shows the icon in the menu
  bar on the macOS 26 beta. The menu-bar-related regression JDK-8365423 was
  fixed in JDK 26 b20 and backported to 25.0.4, so any 25.0.4+ runtime —
  including the 25.0.5.1 used for the probe — carries the fix.
- *Linux / SNI*: the openjdk/jdk PR #31439 (AWT `TrayIcon` → StatusNotifierItem,
  addressing JDK-8341144 and JDK-8035556) was **closed unmerged on
  2026-06-19**. Both issues remain **Unresolved**, and SNI is absent from every
  JDK release to date. AWT on Linux is therefore **xembed-only**, which requires
  a legacy XEmbed tray host; GNOME 3+ and current Wayland sessions dropped it.
  JDK-8348675 (skip tray tests on Wayland) has been delivered, confirming the
  JDK itself treats Wayland trays as unsupported.

**Consequence for the spec**: FR-001's "Linux tray/panel" is satisfied where
the desktop provides an XEmbed host and **cannot** be satisfied on GNOME/Wayland
or minimal window managers. Per FR-007 the app must then behave exactly as
today — no indicator, no error. This is recorded as a platform limitation, not
a defect, and is the only FR that cannot be met on every desktop.

**Alternatives considered**:

- SWT/JFace `org.eclipse.swt.widgets.Tray` — rejected: new runtime dependency
  (Principle II), a second UI toolkit (violates the Swing-only rule), and its
  own Linux tray support is no better than AWT's.
- JNI / libappindicator / KStatusNotifierItem bindings — rejected: adds a
  native dependency, per-platform packaging complexity, and breaks the
  zero-dependency guarantee; also cannot run in the plain jar.
- JavaFX `StatusNotifierItem` — rejected: JavaFX is not a runtime dependency
  of this project and would violate Principle II.
- An always-on-top pseudo-window mimicking a tray — rejected: the spec
  explicitly requires the *OS's own* status area, not an in-app window
  (Assumptions section), and it would violate Principle I (small footprint).
- AWT-only but with a hand-rolled notification-area protocol — rejected:
  reimplementing xembed/SNI is far more maintenance than the feature is worth
  (Principle I).

## R2. Icon rendering and theme awareness (FR-004)

**Decision**: Render the status-area glyph **procedurally** into a
`BufferedImage` with `Graphics2D`, with no binary image assets in the repo.
The rendering is exposed through a small interface whose method *shape* mirrors
the existing theme seam:

```java
void draw(Graphics2D g2, /* state source */ , Rectangle bounds, String remainingTime);
```

mirroring `Theme.draw(Graphics2D, AngleTimer, Rectangle, String)`
(`src/main/java/de/itoast/pairingtimer/theme/Theme.java:37`). The existing
`Theme` implementations are **not** reused for the icon; a dedicated
tray-icon renderer is introduced so the two surfaces stay independent.

**Rationale**:

- A procedural glyph is legible at 16×16 px and can be drawn for light and dark
  appearances without shipping two (or more) raster variants, satisfying
  FR-004.
- Mirroring the `Theme` seam shape keeps one rendering abstraction per surface,
  keeps the renderer a pure function (Graphics2D + state → image), and makes it
  testable headlessly against a stub `Graphics2D` — exactly the pattern
  `TimerPanelTest` already uses.
- The renderer reads state read-only (`AngleTimer.getSecondsLeft()`,
  `getAngle()`), so it never mutates the running timer (the same invariant the
  existing `Theme` javadoc states).

**Alternatives considered**:

- Static PNG/SVG resources per state and appearance — rejected: binary assets
  must be maintained in lockstep with the state matrix, light/dark variants
  double the asset count, and resource loading adds a failure path; it also
  duplicates what the codebase already does procedurally for the main window.
- Text or emoji labels in the tray — rejected: font- and platform-dependent,
  illegible at the standard small status-area size, and no control over light
  vs. dark appearance (FR-004).
- Reusing `ClassicTheme`/`SwissTheme` scaled down — rejected: they draw the
  full dial at panel bounds; a 16 px scaling path would be a new, unmaintained
  code path and would couple tray rendering to panel rendering.

**Facts verified**:

- `Theme.draw(Graphics2D, AngleTimer, Rectangle, String)` is the existing
  rendering seam (`Theme.java:37`); `TimerPanel.paintComponent` delegates to it
  with `TimeUtil.remainingTimeToString(timer.getSecondsLeft())`
  (`TimerPanel.java:24`).
- `ClassicTheme` and `SwissTheme` render the full dial for panel bounds;
  neither produces a status-area glyph.
- `TimeUtil.remainingTimeToString(int)` is package-private static
  (`TimeUtil.java:6`) and therefore directly reusable from any tray class in
  `de.itoast.pairingtimer`.

## R3. Timer-state derivation (FR-002, FR-006)

**Decision**: Derive the indicator state from the **existing runtime objects**;
do not add persisted state, do not add a parallel timer model. A small
package-private, derived-only `TimerState` value (four constants: `PAIRING`,
`PAUSE`, `STOPPED`, `ENDED`) is introduced purely as a projection for the
indicator — it is never written to disk and never drives the timer.

Derivation rules, evaluated in this order:

| Condition (evaluated top-down) | State |
|---|---|
| `timer.isCancelled() && config.hasLimitedPairingSessions() && config.hasPairingSessionLimitReached()` | `ENDED` |
| `timer instanceof PauseTimer && !timer.isCancelled()` | `PAUSE` |
| `timer instanceof PairingTimer && !timer.isCancelled()` | `PAIRING` |
| everything else | `STOPPED` |

**Rationale**:

- `ENDED` must be checked **first**: a cancelled timer alone is ambiguous
  between "user stopped" and "sequence finished". `PairingTimer.startOver()`
  (`PairingTimer.java:45-58`) is the only place that cancels due to the
  session limit, and it does so after `incrementPairingSessionCount()`, so
  `hasPairingSessionLimitReached()` is true exactly then.
- The `!isCancelled()` guards are essential: `TimerPanel.toggle()`
  (`TimerPanel.java:56-62`) keeps the *cancelled* instance when stopping, and
  a cancelled `PauseTimer` left over from a stopped session would otherwise be
  misread as `PAUSE` by an `instanceof`-only check.
- No new enum is persisted and no state machine is duplicated: the existing
  `PairingTimer`/`PauseTimer` remain the single source of truth, matching the
  spec's Key Entities ("the existing timer model remains the single source of
  truth; the status indicator only observes and mirrors it").

**Critical implementation note**: the tray must re-read the panel's *current*
timer on every refresh and never cache a reference. Both
`PairingTimer.resume()` and `PauseTimer.resume()` (`PauseTimer.java:86-93`)
return a **new** instance, and `PauseTimer.startPairing()`
(`PauseTimer.java:39-47`) replaces the panel's timer with a fresh
`PairingTimer`. A cached reference would go stale after the first toggle or
phase transition.

**Facts verified**:

- `PairingTimer.startOver()` → `count++`, beep, `incrementPairingSessionCount()`,
  then either `cancel()` (limit reached) or `startPauseTimer()` when
  `count == pairingSessionsBeforePause` (`PairingTimer.java:45-58`).
- `PauseTimer.startPairing()` → beep, `new PairingTimer(...)`,
  `panel.setTimer(timer)`, `timer.start()` (`PauseTimer.java:39-47`).
- `TimerPanel.toggle()` / `getToggleText()` / `restart()`
  (`TimerPanel.java:56-76`); `TimerPanel.getTimer()` exposes the current
  `AngleTimer` for inspection.
- `TimerConfiguration.hasLimitedPairingSessions()` (line 67),
  `hasPairingSessionLimitReached()` (line 77), `incrementPairingSessionCount()`
  (line 81).
- There is **no** existing `TimerState` type in the codebase; the derived
  projection is new and additive.

## R4. State propagation and update latency (FR-003, FR-009)

**Decision**: **Push-based** updates hooked into the existing change points —
no polling loop, no second clock:

1. **Per-second refresh**: both timer tasks already call
   `panel.repaint(panel.getBounds())` once per second
   (`PairingTimer.java:37`, `PauseTimer.java:31`). The tray refresh is piggy-
   backed on the panel's repaint path so the indicator updates within one
   second of any tick, including automatic phase transitions (FR-003, FR-006).
2. **Configuration changes / theme switches**: `TimerFrame` implements
   `ConfiguationChangeListener` (`notifyAboutConfigurationChange()` →
   `timerPanel.restart()`), and `TimerPanel.setTheme(Theme)` is the theme seam.
   The tray renderer/tooltip is rebuilt on those events.
3. **Manual toggle**: the tray action calls the same `TimerPanel.toggle()` as
   the window button; the subsequent repaint refreshes the indicator.

**FR-009 (remaining time on demand)** is served by reading
`AngleTimer.getSecondsLeft()` **fresh at activation time** (when the popup menu
or tooltip is built), formatted with the existing
`TimeUtil.remainingTimeToString(int)`. The value is never cached, so it cannot
go stale.

**Rationale**: Reusing the existing once-per-second tick keeps the indicator
within the one-second bound without adding a thread or a polling timer, and
keeps the refresh idempotent (repaint also fires on resize/activation, so the
refresh must be cheap — a cached image per state suffices).

**Alternatives considered**:

- A fixed-rate `javax.swing.Timer`/`java.util.Timer` polling the panel every
  second — rejected: duplicates the existing clock, risks drift between the two,
  adds a thread, and can fire before a state change has landed.
- Refreshing only on explicit events (toggle, config change) — rejected: misses
  automatic phase transitions (session end → pause), violating FR-006.
- Polling at a higher rate (e.g. 10 Hz) — rejected: unnecessary; 1 s satisfies
  FR-003/SC-001 with margin.

## R5. Tray actions and main-window restore (FR-005, Story 2)

**Decision**: A `TrayIcon` popup menu with **exactly three** items, per the
resolved Option B:

1. **Start/pause toggle** — delegates to `TimerPanel.toggle()`; label reflects
   `TimerPanel.getToggleText()` ("Start timer" / "Stop timer") so the action is
   self-describing.
2. **Restore main window** — shows and focuses the frame (see below).
3. **Exit app** — removes the tray icon, disposes the frame, terminates the JVM.

No duration, session-limit, or theme items: configuration stays in the main
window (spec, resolved 2026-12-16).

**Restore mechanics**: `TimerFrame` gains a small `restore()`/`showFromTray()`
method that calls `setVisible(true)`, `toFront()`, and
`setState(Frame.NORMAL)`. This is required because the frame is hidden (not
disposed) on close (R6) and is `setAlwaysOnTop(true)`, so a plain
`setVisible(true)` alone can leave it behind other windows.

**Exit mechanics**: after disposing the frame and removing the tray icon, the
exit action calls `System.exit(0)`. Disposal alone would not stop the JVM,
because the AWT event-dispatch thread is non-daemon.

**Rationale**: Delegating the toggle to the existing `TimerPanel.toggle()`
guarantees "no divergent behavior" (Story 2 scenario 3, FR-005) — the tray and
the window button execute the identical code path. Three items keep the menu
within SC-004's "at most 3 activations" and avoid re-implementing the
configuration UI.

**Alternatives considered**:

- Full menu parity (durations, sessions, themes in the tray) — rejected:
  explicitly out of scope in the resolved spec; duplicates the main window's
  menus and violates Principle I.
- Double-click-to-restore only, no menu — rejected: FR-005 requires the exit
  action to be reachable, and a double-click is not a discoverable affordance
  for exiting; SC-004 also demands bounded activation counts.
- A separate tray configuration window — rejected: duplicates the main window,
  violates Principle I, and adds a second always-on-top surface.

**Facts verified**:

- `TimerPanel.toggle()` / `getToggleText()` (`TimerPanel.java:56-66`).
- `TimerFrame` sets `setAlwaysOnTop(true)` and currently uses
  `EXIT_ON_CLOSE` (line 30); it implements `ConfiguationChangeListener`.
- `TrayIcon` popup menus are the platform-standard affordance on macOS (menu
  bar) and Windows (notification area).

## R6. Lifecycle: closing the window keeps the app alive (Story 3)

**Decision**: Replace `TimerFrame`'s `EXIT_ON_CLOSE` with
`WindowConstants.HIDE_ON_CLOSE`, **but only when a status-area indicator was
successfully created**. If no tray is available (FR-007 desktops), the current
`EXIT_ON_CLOSE` behavior is preserved verbatim.

**Rationale**:

- Hiding (not disposing) keeps the frame's native peer and construction state
  intact, so `restore()` (R5) is a pure visibility change — no window
  re-creation, no duplicated construction logic.
- The conditional is mandatory: with no tray, hiding the window would leave a
  running app with no visible way to quit, which would violate FR-007
  ("behave exactly as it does today").
- Story 3 scenario 3 (plain jar from a terminal) holds by construction: with
  `EXIT_ON_CLOSE` removed, closing the window leaves the non-daemon AWT
  event-dispatch thread running, so the JVM — and the terminal process
  attached to it — stays alive. This is standard Swing behavior and is exactly
  why the tray exit action must call `System.exit(0)` (R5).

**Alternatives considered**:

- `DO_NOTHING_ON_CLOSE` + a custom `WindowListener` — rejected: functionally
  equivalent to `HIDE_ON_CLOSE` but with more code and no benefit.
- `DISPOSE_ON_CLOSE` — rejected: destroys the frame's native peer, so restoring
  would require rebuilding the window and re-running construction logic; the
  tray restore path would duplicate `App.loadUIWith`'s wiring.
- Keeping `EXIT_ON_CLOSE` and reopening the window on demand — rejected:
  destroys the session rhythm, directly contradicting Story 3.

**Facts verified**:

- `TimerFrame.java:30` currently calls `setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE)`.
- `TimerFrame` sets `setAlwaysOnTop(true)`.
- `App.loadUIWith(TimerConfiguration)` (`App.java:20`) is the single
  composition point where the tray would be attached; `main` calls
  `applyHiDpiScale()` first, then `loadUIWith`.

## R7. Headless-testability seams (Constitution III/IV)

**Decision**: Three seams, all testable without a display:

1. **Pure state resolver** (`TimerStateResolver`) — a static, AWT-free function
   mapping the runtime objects to a `TimerState`. Tests use Mockito stubs of
   `AngleTimer`/`TimerConfiguration` (the pattern `TimerPanelTest` already
   uses) and assert all four states, including the ambiguous cancelled-timer
   cases from R3.
2. **Pure icon renderer** — the `TrayIconTheme` implementations draw into a
   `BufferedImage` (or a stub `Graphics2D`), exactly as `TimerPanelTest` does
   with its `extends Graphics2D` stub overriding `createImage`.
3. **Tray presence behind an interface** (`StatusArea` / `TraySupport`) with a
   no-op implementation for tests and a `SystemTray`-backed implementation for
   production. The app selects the real implementation only when the JVM is not
   headless and `SystemTray.isSupported()` (R9).

**Rationale**: Constitution Principle III requires `./gradlew test` to pass
headlessly and the core to be testable without a display. `SystemTray` cannot
be instantiated in a headless JVM (verified: `HeadlessException`), so any design
that touches `SystemTray` directly from application logic is untestable. The
seams keep every rule — state derivation, icon rendering, degradation — unit-
testable, and they make the FR-007 degradation path testable rather than
merely assumed.

**Facts verified**:

- `TimerPanelTest`'s headless stub pattern: a class extending `Graphics2D`
  with `createImage` overridden, plus Mockito 5.25.0 / JUnit 6.1.3.
- The existing `Theme` javadoc already states the headless-safety invariant
  ("safe to construct and draw without a display (Constitution IV)"), which the
  tray renderer inherits by mirroring the seam.
- Headless probe (R1): `isSupported() == false`, `getSystemTray()` throws
  `java.awt.HeadlessException`.

## R8. Packaging: packaged vs. plain-jar parity (FR-008)

**Decision**: **No packaging changes are required.** The tray is created at
runtime from the single composition point `App.loadUIWith()`, so every launch
mode — macOS app bundle, Windows app-image, Linux app-image, plain jar with and
without positional arguments — takes the identical code path. No `--no-tray`
flag and no system-property toggle is introduced (out of scope; would add a
configuration surface contrary to Principle I).

**Rationale**: FR-008 is satisfied by construction because the integration is
runtime, not build-time. The only per-platform difference is whether the desktop
provides a status area (R1), which is handled by the degradation guard (R9),
not by the build.

**Facts verified**:

- `App.main` → `applyHiDpiScale()` → `loadUIWith(TimerConfiguration.configure(args))`
  (`App.java:13-18`); positional-argument parsing lives entirely in
  `TimerConfiguration.configure` and is untouched by this feature.
- jpackage layouts (from 005/006): on macOS the bundle sits at
  `current/PairingTimer/PairingTimer.app`; Windows and Linux nest under
  `<dest>/PairingTimer/...`. None of these layouts affects tray creation.
- The packaged runtimes are the same JDK 25+ baseline as the plain jar, so
  `SystemTray` behaves identically.

## R9. Graceful degradation and error handling (FR-007)

**Decision**: A single guarded creation sequence at startup, with **no dialog
and no exception propagation**:

1. `if (!GraphicsEnvironment.isHeadless() && SystemTray.isSupported())` →
   attempt `SystemTray.getSystemTray()`, build the icon,
   `tray.add(icon)`.
2. Any `AWTException`, `HeadlessException`, `IllegalArgumentException`, or
   `AWTError` from `add()` (the xembed path can fail late) → report to stderr,
   leave the app fully functional, and **keep `EXIT_ON_CLOSE`** so the user is
   not stranded without a quit path (see R6).
3. The tray icon is removed on exit (`remove(icon)`) to avoid stale icons on
   relaunch (spec edge case: "Restart / relaunch").

**Rationale**: FR-007 requires "no indicator, no error, no reduced
functionality". A startup failure in the tray must never prevent the app from
running. The xembed path in particular can report success at
`isSupported()`/`getSystemTray()` time and fail at `add()` time on desktops
without an XEmbed host, so the guard must wrap `add()` as well.

**Alternatives considered**:

- Surfacing a dialog or logging an error to the user — rejected: violates
  FR-007 ("no error") and would alarm users on perfectly normal GNOME setups.
- Failing fast when the tray is unavailable — rejected: breaks the app on
  supported-but-tray-less desktops, violating FR-007 and SC-003.

**Facts verified**:

- `TrayIcon.add(TrayIcon)` declares `AWTException`; the xembed/SNI absence on
  modern Linux makes late failure realistic.
- Headless probe: `getSystemTray()` throws `HeadlessException` when
  `java.awt.headless=true`.

## R10. Facts verified for the contracts

The contracts in `contracts/` rely on these exact, re-verified facts:

| Fact | Source |
|---|---|
| `Theme.draw(Graphics2D, AngleTimer, Rectangle, String)` is the rendering seam shape | `theme/Theme.java:37` |
| `TimeUtil.remainingTimeToString(int)` is package-private static, reusable in-package | `TimeUtil.java:6` |
| `TimerPanel.toggle()` / `getToggleText()` / `restart()` / `getTimer()` | `TimerPanel.java:56-76, 42-49` |
| `TimerPanel.paintComponent` delegates to `theme.draw(...)` per repaint | `TimerPanel.java:23-25` |
| `PairingTimer.resume()` returns a **new** instance | `PairingTimer.java` |
| `PauseTimer.resume()` returns a **new** `PauseTimer` | `PauseTimer.java:86-93` |
| `PauseTimer.startPairing()` replaces the panel timer with a fresh `PairingTimer` | `PauseTimer.java:39-47` |
| `PairingTimer.startOver()` cancels only on session-limit reached | `PairingTimer.java:45-58` |
| `TimerConfiguration.hasLimitedPairingSessions()` / `hasPairingSessionLimitReached()` | `TimerConfiguration.java:67, 77` |
| `ConfiguationChangeListener.notifyAboutConfigurationChange()` | `ConfiguationChangeListener.java:4` |
| `TimerFrame` uses `EXIT_ON_CLOSE` and `setAlwaysOnTop(true)` | `TimerFrame.java:30` |
| `App.loadUIWith` is the single composition point; `main` order | `App.java:13-20` |
| `SystemTray` headless behavior (`HeadlessException`) | empirical probe, 2026-12-16 |
| Linux SNI absent from all JDKs; PR #31439 closed unmerged 2026-06-19 | openjdk/jdk |

## Observations (out of scope, flagged for the maintainer)

- **Linux indicator availability**: because SNI is absent from every JDK
  release and PR #31439 was closed unmerged, Linux users on GNOME/Wayland will
  see no indicator until a future JDK ships it. Worth tracking JDK-8341144 /
  JDK-8035556. This is a platform limitation, not a bug in this feature.
- **macOS status-item lifetime**: if the JVM is killed abruptly (not via the
  exit action), the menu bar icon may linger until the next interaction. No
  cross-process cleanup is possible; relaunch yields one icon per running
  instance (spec assumption: one instance at a time).
- **No single-instance enforcement**: the app does not currently prevent
  concurrent instances; two instances would each show an indicator. Out of
  scope per the spec's Assumptions.
- **`Toolkit.getDefaultToolkit().beep()` is untouched** (FR-010): the audible
  end-of-phase signal remains exactly as today; the indicator supplements it.
- **Wayland note**: JDK-8348675 (tray test skip on Wayland) confirms the JDK
  itself does not support Wayland trays; this reinforces the xembed-only
  conclusion in R1.
