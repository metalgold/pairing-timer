# Quickstart: Validation Guide

**Feature**: 002-themes-menu | **Date**: 2026-12-14

Runnable scenarios proving the themes feature works end-to-end.
References: [data-model.md](data-model.md) (D1–D8),
[contracts/theme-behavior.md](contracts/theme-behavior.md) (C1–C7),
[research.md](research.md) (R1–R7). Implementation detail lives in
`tasks.md`, not here.

## Prerequisites

- **JDK 25** available to the Gradle toolchain (as for feature 001;
  `./gradlew` is self-sufficient via the committed wrapper).
- A display for the manual scenarios Q2–Q5 (Q1 and Q6 are headless).
- Before Q3/Q4, note the current theme preference location is managed by
  the JDK (`java.util.prefs`); no manual cleanup is required for a fresh
  validation run — first launch defaults to Classic (C5).

## Q1 — Build + test gate (headless) — C2, C3, C5, C6

- **Do**: `./gradlew clean build`
- **Expect**: BUILD SUCCESSFUL. The full suite passes, including:
  - the pre-existing `TimerPanelTest` draw-call log **unchanged**
    (executable proof of the Classic freeze, C2);
  - new theme tests: `ThemeIdTest`, `ThemeSettingsTest` (round-trip +
    missing/corrupt → Classic), `ThemeCatalogTest` (order + fallback),
    `ClassicThemeTest`, `SwissThemeTest` (asset load, headless render at
    400×400/wide/tall, missing-asset fallback) — D2–D6.

## Q2 — Zero-config launch defaults to Classic — C1, C5, C7

- **Do**: `./gradlew jar && java -jar build/libs/PairingTimer.jar`
  (first run on a machine that never picked a theme).
- **Expect**: App starts with no errors. The timer looks exactly like the
  pre-feature design (C2). The menu bar has a **Theme** menu next to
  Settings, listing `Classic` and `Swiss` in that order, with `Classic`
  checked (C1). Positional-argument launch (`java -jar … 600 300 4 5`)
  still works with identical semantics (C7).

## Q3 — Switch to Swiss mid-session without interruption — C3, C4

- **Do**: Start the timer (Settings → Start timer) with a short pairing
  duration (e.g., launch with `java -jar build/libs/PairingTimer.jar 30
  10 4 5`). Once the countdown is running, open **Theme → Swiss**.
- **Expect**: The timer display switches to the photo-realistic Swiss
  wristwatch immediately (next repaint). The countdown **continues from
  the same remaining time** — no reset, no beep, no flicker of stale
  frames (C4). Remaining time stays legible on the dial, and the
  progress element reflects the countdown; with ≤10 s left the warning
  color semantics appear (C3). Resize the window wide and tall: the watch
  stays centered and correctly proportioned (C3, spec edge case).

## Q4 — Persistence across restarts — C5

- **Do**: With Swiss active (from Q3), quit the app (window close) and
  relaunch it with zero arguments.
- **Expect**: The app starts directly in the **Swiss** theme; the Theme
  menu shows `Swiss` checked (C5, FR-008). Switch back to Classic, quit,
  relaunch: Classic is active and checked.

## Q5 — Fallback behavior (corrupt preference / missing artwork) — C5, C6

- **Do (corrupt preference)**: With the app closed, set the stored value
  to garbage (e.g., via `jshell`:
  `java.util.prefs.Preferences.userNodeForPackage(...).put("selectedTheme", "banana")`
  — or delete the value entirely), then launch the app.
  **Do (missing artwork, optional)**: run from a classpath build where
  `theme/swiss/watch-dial.png` is absent, or verify via the
  `SwissThemeTest` missing-asset case from Q1.
- **Expect**: The app starts normally with **Classic** active — no error
  dialog, no crash (C5). Selecting Swiss from the menu with missing
  artwork still leaves the app fully functional, rendering Classic (C6).

## Q6 — Packaging invariance — C7

- **Do**: `./gradlew jar` and inspect the artifact:
  `jar tf build/libs/PairingTimer.jar | grep -i swiss`
  On a macOS/Windows host respectively: `./gradlew packageMacApp` /
  `./gradlew packageWindowsApp`.
- **Expect**: The jar contains the Swiss sprite(s) under
  `de/itoast/pairingtimer/theme/swiss/`. The jpackage app-image builds
  succeed on the respective host with no build-file changes; launching
  the packaged app behaves as in Q2–Q4 (bundled runtime, assets inside
  the jar).

## Outcome mapping

| Scenario | Contracts | Spec coverage |
|---|---|---|
| Q1 | C2, C3, C5, C6 | FR-004, FR-005/006, FR-008/009, FR-010 |
| Q2 | C1, C2, C5, C7 | FR-001, FR-002, FR-004, FR-011 |
| Q3 | C3, C4 | FR-003, FR-005/006, FR-007 |
| Q4 | C5 | FR-008 |
| Q5 | C5, C6 | FR-009, FR-010, SC-007 |
| Q6 | C7 | Constitution V; FR-002 (assets shipped) |

Success criteria SC-001 (switch < 10 s) and SC-005 (user recognition
review ≥80%) are validated alongside Q3/Q4 (timing) and by a short user
review session after implementation.