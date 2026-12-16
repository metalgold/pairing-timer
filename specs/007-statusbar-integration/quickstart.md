# Quickstart: Verify the Status Bar Integration

**Feature**: `007-statusbar-integration` | **Date**: 2026-12-16

How to exercise the new tray integration end-to-end after implementation.
Automated coverage lives in `src/test/java/de/itoast/pairingtimer/`
(`./gradlew test`); the manual paths below validate the parts that only a real
desktop can confirm — the actual status area, light/dark legibility, and the
packaged-distribution parity (FR-008). Run on each supported platform:
macOS 26, Windows 11, Ubuntu 24.04.

## Prerequisites

- JDK 25 (Temurin 25.0.5.1 verified on macOS — research.md R1).
- A desktop session with a status area: macOS menu bar, Windows notification
  area, or a Linux desktop environment with tray support (GNOME/KDE with the
  tray extension enabled).
- `./gradlew build` passing, then `./gradlew run` (or the 005-built app-image)
  for manual checks.
- For the degradation path: a desktop **without** tray support (e.g. GNOME
  with the tray extension disabled) or a headless launch
  (`java -Djava.awt.headless=true -jar …`).

## Happy path 1: the indicator appears and tracks state (US1, SC-001, SC-003)

1. Launch the app (`./gradlew run`).
2. Confirm **exactly one** indicator appears in the status area within a few
   seconds of startup, showing the stopped state (SC-003).
3. Start a pairing session from the main window; confirm the indicator
   switches to the pairing state **within one second** (FR-003, SC-001).
4. Let a phase end (or lower the configured durations to make transitions
   fast); confirm the indicator switches pairing → pause → … automatically
   with no user action (FR-006), and the audible end-of-phase signal still
   fires unchanged (FR-010).
5. Reach the configured session limit; confirm the indicator shows the ended
   state, not the last phase (spec edge case), and stops refreshing.
6. Run a full sequence (e.g. 4 sessions with pauses) watching **only** the
   status area — no window switches (SC-002).

## Happy path 2: control from the status area (US2, SC-004)

1. With the main window hidden behind another window, activate the indicator:
   - **Toggle** — start/pause the timer; confirm the icon, tooltip, and menu
     label switch ("Start timer" ↔ "Stop timer", from
     `TimerPanel.getToggleText()`).
   - **Restore** — confirm the main window appears, focused, normal state
     (contract C6 `restore()`).
   - **Exit** — see happy path 3.
2. Verify each of the three FR-005 actions is reachable in at most 3
   activations from the indicator alone (SC-004).
3. Compare: perform the same toggle in the main window — the resulting state
   must be identical (no divergent behavior; the tray delegates to
   `TimerPanel.toggle()`).

## Happy path 3: tray-alive lifecycle (US3, FR-006)

1. Start a session, then close the main window.
2. Confirm the app keeps running: the indicator stays in the status area and
   the session continues (Story 3 — supersedes close-means-exit).
3. Restore the window from the indicator; confirm it comes back focused.
4. Choose the tray **Exit** action; confirm the icon disappears and the
   process exits cleanly (contract C5 ordering: stop → exit).
5. Relaunch; confirm exactly one indicator — no duplicates or stale icons
   (spec edge case: restart/relaunch).

## Failure path: desktop without a status area (FR-007)

1. Launch on a desktop without tray support (or headless:
   `java -Djava.awt.headless=true -jar <jar>`).
2. Confirm: **no indicator, no error, no reduced functionality** — the app
   starts and behaves exactly as today, including close-window-means-exit
   (contract C6 fallback to `EXIT_ON_CLOSE`).
3. Check the terminal/log: zero exceptions from the tray code paths.

## Conflict paths

- **Packaged vs. command-line launch (FR-008)**: run the same build two ways —
  plain `java -jar` (with and without positional args) and the 005 app-image
  (macOS bundle at `PairingTimer/PairingTimer.app`, Windows/Linux under
  `<dest>/PairingTimer/...`). Tray behavior must be identical in both; no
  classpath-dependent registration.
- **Light vs. dark system appearance (FR-004)**: toggle macOS dark mode /
  Windows light-dark theme; confirm the indicator stays legible at the
  platform's standard small size on both.
- **Multiple monitors / virtual desktops**: the indicator belongs to the OS
  status area, not the window — confirm it stays reachable no matter where
  the app window is (spec edge case).

## Success criteria mapping

| Criterion | Verified by |
|-----------|-------------|
| SC-001 — state change visible within 1 s, 100% of checks | Happy path 1, steps 3–4 (repeat ×10) |
| SC-002 — full sequence watchable from status area alone | Happy path 1, step 6 |
| SC-003 — exactly one indicator per launch; 0 errors when unsupported | Happy path 1, step 2; Failure path |
| SC-004 — all FR-005 actions reachable ≤3 activations | Happy path 2, steps 1–2 |
| SC-005 — build + tests green on all three platforms | `./gradlew test` on each OS; `./gradlew build` per platform |
