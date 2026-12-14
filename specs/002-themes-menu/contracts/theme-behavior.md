# Contracts: Theme Menu Behavior

**Feature**: 002-themes-menu | **Date**: 2026-12-14

User-facing and contributor-facing guarantees for the themes feature.
"Pre" = behavior before this feature; "Post" = behavior after. These
contracts MUST NOT regress and are the basis for the quickstart
validation scenarios. References: [data-model.md](../data-model.md)
(D1–D8), [research.md](../research.md) (R1–R7).

## C1 — Theme menu availability & selection (FR-001, FR-002, FR-011)

- **Pre**: No theme choice exists; the timer always renders the original
  design.
- **Post**: A top-level **Theme** menu is present in the menu bar
  alongside Settings. It lists exactly two entries in order — `Classic`,
  `Swiss` — with the active theme indicated (checked). Selecting an
  entry applies that theme immediately, without restarting the app.
- **Regression guard**: The Settings menu and its items are unchanged.

## C2 — Classic rendering freeze (FR-004, SC-004)

- **Pre**: `TimerPanel` renders via `PiePainter`: dark-gray background,
  ellipse ring (stroke 5), pie arc from 90° by `-angle`, Verdana 24
  white remaining-time string at (0, 24).
- **Post**: With the Classic theme active, the rendered output is
  identical — the executable proof is the existing `TimerPanelTest`
  recorded draw-call log passing **unchanged** (same sequence of start
  angles, end angles, and strings). No colors, geometry, fonts, or
  positions may differ.
- **Contributor rule**: `PiePainter` rendering logic stays untouched;
  only its `draw` visibility may widen to `public` (R2).

## C3 — Swiss presentation (FR-005, FR-006, SC-002, SC-005)

- **Post**: With the Swiss theme active, the timer presents a
  photo-realistic Swiss wristwatch (bundled sprite: case + dial) with:
  - remaining time legible at a glance in **every** state — idle, pairing
    countdown, pause countdown, and state transitions;
  - a live countdown progress element driven by `AngleTimer` data,
    preserving the existing ≤10 s warning-color semantics
    (`determineColorAccordingToRemainingTime`);
  - correct proportions at any supported window size (≥400×400 minimum,
    wide or tall bounds), centered like today's pie.
- **Verification**: headless `BufferedImage` renders at multiple sizes +
  the user-recognition review defined in SC-005.

## C4 — Mid-session switching without interruption (FR-003, FR-007,
SC-006; spec edge case "theme change mid-session")

- **Pre**: N/A (no switching).
- **Post**: Switching themes while a session or pause is running:
  - the running `AngleTimer` instance is not cancelled, restarted, or
    replaced;
  - `secondsLeft`, `angle`, and session counts continue exactly as
    configured before and after the switch;
  - the new theme is visible on the next repaint;
  - no beep, no countdown reset. The `ConfiguationChangeListener` /
    `restart()` path is **not** invoked for theme changes.

## C5 — Persistence & defaults (FR-008, FR-009, SC-003)

- **Post**:
  - First launch (no stored value): **Classic** is active.
  - A selected theme survives quit + relaunch (stored via
    `java.util.prefs`, key `selectedTheme`).
  - Stored value missing, unknown, or corrupt: app starts with **Classic**,
    no error dialog, no crash, no log spam beyond at most one diagnostic.

## C6 — Asset fallback (FR-010, SC-007; spec edge case "missing or
broken theme artwork")

- **Post**: If the Swiss sprite cannot be found or decoded (missing
  resource, corrupt PNG), the app:
  - starts and runs normally;
  - resolves the Swiss selection (menu pick or stored preference) to the
    **Classic** presentation;
  - never throws to the user, never blocks startup.
- **Contributor rule**: asset probing is cached; the fallback decision
  lives in `ThemeCatalog` (D4), not scattered across render code.

## C7 — Launch & packaging invariance (Constitution V)

- **Pre/Post**: Zero-argument launch behavior is unchanged (default theme
  Classic = previous behavior). Positional CLI arguments
  (`pairingSeconds pauseSeconds sessionsBeforePause maxSessions`) keep
  their meaning. `./gradlew jar`, `packageMacApp`, and `packageWindowsApp`
  need no changes — sprites ship inside `PairingTimer.jar` as resources.