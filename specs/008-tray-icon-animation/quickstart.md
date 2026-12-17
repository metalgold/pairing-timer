# Quickstart: Verify the Animated Status-Area Icon

**Feature**: `008-tray-icon-animation` | **Date**: 2026-12-17

How to exercise the animated tray icon end-to-end after implementation.
Automated coverage lives in `src/test/java/de/itoast/pairingtimer/`
(`./gradlew test`) — renderer pixel/geometry assertions and indicator refresh
tests via the `installIcon()` seam with a mocked `TrayIcon`. The manual paths
below validate the parts only a real desktop can confirm: actual status-area
hosts, light/dark legibility, HiDPI scaling, mid-run theme switching, and
degradation on a non-animating host. Run on each supported platform:
macOS 26, Windows 11, Ubuntu 24.04.

## Prerequisites

- JDK 25 (Temurin 25.0.5.1 verified on macOS — 007 research R1).
- A desktop session with a status area (macOS menu bar, Windows notification
  area, or a Linux tray; 007 prerequisites apply unchanged).
- `./gradlew test` green, then `./gradlew run` (or the 005-built app-image)
  for manual checks.
- For the degradation path: a status-area host that ignores frequent
  `setImage` updates (SC-006) — observe a real host where the icon stays
  static, or verify via the automated guarded-refresh test.

## Happy path 1: the icon animates a live countdown (US1, FR-001, SC-001)

1. Launch the app (`./gradlew run`). Confirm the resting state is the
   **static** stopped ring glyph (FR-004, FR-008) — no animation while
   stopped.
2. Start a pairing session. Confirm the icon now visibly progresses at least
   once per second (SC-001): the Classic wedge grows / the Swiss hand sweeps,
   in the same direction and from 12 o'clock as the window (SC-003).
3. Toggle to pause (from the window or the tray toggle). Confirm:
   - the animation **continues** — the pause countdown progresses too
     (FR-001);
   - a small two-bar pause badge appears in the icon's top-right corner,
     making pairing vs. pause distinguishable from the icon alone
     (contract C4 I1, SC-002).
4. Let phases run through a full sequence (pairing → pause → …) watching
   only the status area; confirm every running state animates and every
   resting state (stopped, ended) stays static, with no mixed or stale
   presentations across transitions.
5. Reach the session limit. Confirm the icon switches to the **static**
   ended checkmark and then stops updating on its own — zero further icon
   changes (FR-009, SC-008).
6. Start a fresh session and let it run for at least one hour (or lower
   durations and run an equivalent-length sequence): confirm the icon stays
   in sync with the window's progress with no visible drift, and the app
   remains responsive (FR-010, SC-007).

## Happy path 2: theme mirroring and mid-run switch (US2, FR-002, FR-003, SC-003, SC-004)

1. With a pairing session running under the **Classic** theme, compare icon
   and window: the icon must read as the window's pie presentation
   miniaturized — same clockwise sweep, same 12-o'clock start (SC-003).
2. Switch to the **Swiss** theme while the session runs (main window theme
   picker). Confirm **within one second** the icon changes to the Swiss
   guide-ring + arc + hand presentation, with the countdown continuing
   uninterrupted (FR-003, SC-004).
3. Confirm the switch has zero timing impact: the phase ends exactly when
   the configured duration says it would, before and after the switch
   (SC-004).
4. Repeat step 2 in the other direction (Swiss → Classic), and under the
   pause state — the pause badge must survive the theme switch.
5. Let a phase approach its final 10 seconds: confirm the **window** shows
   its warning colors while the icon keeps its single lightened glyph color
   (deliberate — contract C3; warning semantics stay a window presentation).

## Happy path 3: legibility across states and platforms (US3, FR-005, SC-005)

1. In each timer state (stopped, pairing, pause, ended) and under both
   themes, confirm the glyph is legible at the platform's standard
   status-area size on **light and dark** system appearances
   (macOS dark mode, Windows light/dark) — 100% of states (SC-005).
2. On a HiDPI display (e.g. a Retina Mac or a 150% Windows scaling setup),
   confirm the animation is crisp and correctly proportioned at the
   platform's physical pixel size (the `effectiveIconSize()` path).
3. Compare the 16 px floor rendering (CI/headless sizes covered by the
   renderer tests) with the platform render: proportions must match — the
   geometry is size-relative (contract C2 I1).

## Failure path: host without frequent-update support (FR-006, SC-006)

1. On a status-area host that ignores frequent icon updates (or, for the
   creation path, a desktop without tray support — 007 failure path), run a
   full session.
2. Confirm: the app starts, the session runs normally, there is **no error,
   no crash, no flicker loop** (SC-006), and the indicator remains a
   functional static state indicator — the animated updates degrade
   silently to it.
3. Check the terminal/log: zero exceptions from the tray code paths — the
   guarded refresh (contract C7) swallows platform `RuntimeException`s and
   keeps the previous icon.

## Conflict paths

- **Theme switch mid-pause (FR-003 edge)**: pause the session, switch
  themes, resume — the icon adopts the new theme on the next tick with the
  pause badge intact and no timing impact.
- **Rapid toggling**: stop → start → pause → toggle repeatedly during a
  running session; confirm the icon never shows a mixed presentation (e.g.
  a pause badge over a stopped glyph) — every refresh reads one consistent
  snapshot (data-model Entity 1, stale-value immunity).
- **Exit during animation (FR-009, SC-008)**: with a session running, use
  the tray **Exit** action; confirm the icon disappears and the process
  exits cleanly with zero residual background updates.
- **Packaged vs. command-line launch**: repeat happy path 1 via the 005
  app-image and via `java -jar`; the animation must be identical
  (007 FR-008 parity).

## Success criteria mapping

| Criterion | Verified by |
|-----------|-------------|
| SC-001 — visible progress ≥ 1 Hz on all platforms, pairing + pause | Happy path 1, steps 2–3 (repeat ×10 per platform) |
| SC-002 — running/stopped/ended (and pairing/pause) tellable from icon alone | Happy path 1, steps 3–4; automated C4 I1 pixel-difference tests |
| SC-003 — consistent miniature under both themes | Happy path 2, step 1 (and Swiss variant in step 2) |
| SC-004 — theme switch: immediate adoption, zero timing impact | Happy path 2, steps 2–3 |
| SC-005 — legible in 100% of states, light/dark, HiDPI | Happy path 3, steps 1–2 |
| SC-006 — degradation host: zero errors, static indicator | Failure path; automated guarded-refresh test |
| SC-007 — no perceptible resource impact over an hour | Happy path 1, step 6 |
| SC-008 — zero updates after end/exit | Happy path 1, step 5; Conflict paths (exit during animation) |