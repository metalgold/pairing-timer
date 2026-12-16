---

description: "Task list for feature 007-statusbar-integration"
---

# Tasks: OS Status Bar Integration

**Input**: Design documents from `specs/007-statusbar-integration/`

**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/

**Tests**: Included — Constitution Principle IV gates every task on `./gradlew test` staying green.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story. The two call-site edits (`App`, `TimerFrame`) are split so Story 1 ships first (tray visible, state read-only), Story 2 adds the toggle/restore actions, Story 3 the tray-alive lifecycle.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

Single-project Gradle layout: sources under `src/main/java/de/itoast/pairingtimer/` (package root — see research.md R2), tests under `src/test/java/de/itoast/pairingtimer/`. All new classes are headless-testable: they must not touch `SystemTray` except through the injected seam (`SystemTrayProbe`).

---

## Phase 1: Setup (shared groundwork)

**Goal**: confirm the workspace is ready; no new files yet.

- [X] T000 [P] Branch is ready: working tree contains the untracked `specs/007-statusbar-integration/` delta only; `./gradlew test` is green on the starting revision.

---

## Phase 2: Foundational (blocking primitives)

**Goal**: the five root-package classes that every story builds on — derived state, icon rendering, availability probe. No call-site edits yet, so the tray never appears until Phase 3.

**Dependency note**: T004/T005/T006 (icon + probe + state plumbing) can be written in parallel; T007 (indicator composition) depends on all three.

**Checkpoint**: all new code exists and is unit-tested; the application still starts and behaves exactly as before (no observable change).

- [X] T001 [P] Add `TimerState` enum with exactly the four states `STOPPED, PAIRING, PAUSE, ENDED` in `src/main/java/de/itoast/pairingtimer/TimerState.java` (data-model.md, Entity 2; no methods, plain enum).
- [X] T002 [P] Create the derived-state resolver in `src/main/java/de/itoast/pairingtimer/TimerStateResolver.java` implementing contract **C3** exactly: `resolve(AngleTimer, TimerConfiguration)` → `TimerState`; derivation order `ENDED` → `PAUSE` → `PAIRING` → `STOPPED`; `null` timer or `null` config returns `STOPPED`.
- [X] T003 [P] Add resolver unit tests in `src/test/java/de/itoast/pairingtimer/TimerStateResolverTest.java` covering all five contract rows: cancelled limited-pairing-session-reached → `ENDED`; `PauseTimer` not cancelled → `PAUSE`; `PairingTimer` not cancelled → `PAIRING`; everything else → `STOPPED`; null inputs → `STOPPED`. Use the existing `AngleTimer` fakes/mocks (research.md R3).
- [X] T004 [P] Create the icon renderer in `src/main/java/de/itoast/pairingtimer/TrayIconRenderer.java` implementing contract **C4** exactly: `render(Theme, TimerState, int size)` → `BufferedImage` (non-null; draws the theme's accent color on a transparent background; `size` > 0).
- [X] T005 [P] Add renderer unit tests in `src/test/java/de/itoast/pairingtimer/TrayIconRendererTest.java` using the `Graphics2D`-stub headless pattern from `TimerPanelTest.java`: non-null image at 16×16, transparent background, accent-colored pixels present, null theme → no exception.
- [X] T006 [P] Create the availability probe in `src/main/java/de/itoast/pairingtimer/SystemTrayProbe.java` implementing contract **C2** exactly: `static boolean available()` wrapping `SystemTray.isSupported() && SystemTray.getSystemTray() != null`; no exception escapes; no static tray creation.
- [X] T007 Compose the tray status indicator in `src/main/java/de/itoast/pairingtimer/TrayStatusIndicator.java` implementing contract **C1** exactly, with a constructor taking `(TimerPanel, Theme, java.util.function.BooleanSupplier availability, int size)` (injected availability — the seam that keeps unit tests headless): `start()` creates the `TrayIcon` (popup = start/restore/exit menu, tooltip = remaining time via `TimeUtil.remainingTimeToString`), `onStateChanged()` re-reads state through `TimerStateResolver` and re-renders the icon, `stop()` removes the icon and disposes it, `exitRequested`/`toggleRequested`/`restoreRequested` callbacks exposed for the caller. Icon tooltip/label must handle `TimeUtil.remainingTimeToString(0)` returning an empty string (data-model.md validation rule).
- [X] T008 Add indicator unit tests in `src/test/java/de/itoast/pairingtimer/TrayStatusIndicatorTest.java` driving the indicator through every contract C1 invariant with mocked `TrayIcon`/injected fake availability: unavailable → no icon, no exception; state change → icon re-rendered for the new state; popup contains the three actions; `stop()` removes the icon and is safe to call twice.

**Checkpoint**: `./gradlew test` green; no production code path calls any new class yet.

---

## Phase 3: Story 1 — Presence in every status area (P1) 🎯

**Goal**: after launch, an indicator with the current timer state is visible on macOS/Windows and on xembed-capable Linux; unsupported desktops stay silent per FR-007.

**Dependency**: Phase 2 complete. `App.java` and `TimerFrame.java` edits happen here (both files are in this phase — do them sequentially, `TimerFrame` first since `App` depends on its new constructor parameter).

**Independent test**: launch the app on any supported OS — the tray icon appears within a few seconds of the window; state is correct; closing is still exit-on-close (Story 3 changes this in Phase 5).

- [X] T009 [US1] Edit `src/main/java/de/itoast/pairingtimer/TimerFrame.java` per contract **C6**: add `restore()` (setVisible(true) + toFront() + setState(NORMAL)), accept an optional `TrayStatusIndicator` via the constructor, and replace `EXIT_ON_CLOSE` with `HIDE_ON_CLOSE` only when the indicator was created successfully; otherwise keep `EXIT_ON_CLOSE`. Do not change `setAlwaysOnTop(true)`, menus, or `notifyAboutConfigurationChange()`.
- [X] T010 [US1] Edit `src/main/java/de/itoast/pairingtimer/App.java` per contract **C6**: in `loadUIWith` (lines 20–29), after creating `TimerPanel`, probe availability via `SystemTrayProbe.available()`; when available, create the `TrayStatusIndicator` (current theme + current panel state) and pass it to `TimerFrame`; otherwise pass `null` and behave exactly as today. Register the panel's state-change listener (research.md R4 — the panel has no notification hook; contract C7) so the indicator's `onStateChanged()` runs after every `TimerPanel` transition. Keep the zero-arg launch path working (Principle V).
- [X] T011 [US1] Update the `TimerFrame` unit test(s) (if present under `src/test/java/de/itoast/pairingtimer/`) or add `TimerFrameTest.java` covering the C6 lifecycle: with a null indicator the frame closes on close (`EXIT_ON_CLOSE`); with an indicator, `restore()` makes the frame visible and normal; `notifyAboutConfigurationChange()` still calls `timerPanel.restart()`.
- [X] T012 [US1] Add `App`-level regression coverage: `src/test/java/de/itoast/pairingtimer/AppTest.java` asserting `TimerConfiguration.configure(args)` + the load path still resolves a theme and creates a panel without throwing when the availability supplier is faked unavailable (headless-safe; no `SystemTray` call).
- [X] T013 [US1] `./gradlew test` green, then run `./gradlew run` (or `./gradlew shadowJar && java -jar …`) manually on this workstation and verify FR-002: the indicator is visible and reflects the initial `STOPPED` state; clicking a state change updates the icon. *(Suite green incl. headless run. Correction 2026-12-16: this GNOME/Wayland host **does** have a tray — XEmbed via GNOME Shell, `SystemTray.isSupported()=true`; the earlier "`false`" note was wrong. The user visually confirmed the icon in the top bar (screenshot), but it rendered magnified and clipped (JDK autosize 16→24 onto the host's 16×16 slot) — fixed by T025 (incl. the uiScale canvas-transform compensation); re-verified live 2026-12-16 with the user: full glyph on the dark tile, state-change click updates icon + tooltip.)*

**Checkpoint**: Story 1 is fully functional and testable independently of Stories 2–3.

---

## Phase 4: Story 2 — Tray indicator as a control (P2) 🎯

**Goal**: the indicator can start/pause the timer and restore the window; full parity with `TimerPanel.toggle()`/`getToggleText()` (research.md R5).

**Dependency**: Phase 3 complete. Touches `TrayStatusIndicator` (wire callbacks) + `TimerFrame`/`App` wiring only.

**Independent test**: with the timer running, click the tray toggle → timer pauses and the icon switches to the pause appearance; click restore → the window comes to front.

- [X] T014 [US2] Wire the toggle action in `src/main/java/de/itoast/pairingtimer/TrayStatusIndicator.java`: the popup's "Start/Stop timer" item invokes `TimerPanel.toggle()` (not duplicated logic — research.md R5), then refreshes icon, tooltip, and menu text from `TimerPanel.getToggleText()`/current state.
- [X] T015 [US2] Wire the restore action in `TrayStatusIndicator.java`: the popup's "Show window" item invokes the injected restore callback (which calls `TimerFrame.restore()` per contract C6).
- [X] T016 [US2] Extend `src/test/java/de/itoast/pairingtimer/TrayStatusIndicatorTest.java` for Story 2: activating the toggle invokes `TimerPanel.toggle()` exactly once and re-renders for the new derived state; activating restore invokes the restore callback exactly once; the toggle menu item label matches `TimerPanel.getToggleText()`.
- [X] T017 [US2] `./gradlew test` green, then manual verification: start from the tray, let a phase change, confirm icon + tooltip track `PAIRING` → `PAUSE` → (after limit) `ENDED`; FR-009 satisfied — tooltip shows remaining time on demand. *(Suite green incl. headless; the headless tests cover the full toggle/restore/tooltip/label logic. Tray availability on this host corrected 2026-12-16 (see T013 note); the visible-tray half of the phase tracking confirmed live 2026-12-16 with the user after the T025 rendering fix.)*

**Checkpoint**: Stories 1 + 2 complete. No behavior change on unsupported desktops (FR-007 still degrades silently).

---

## Phase 5: Story 3 — Lifecycle (P3) 🎯

**Goal**: closing the main window keeps the app alive in the tray; exit only via the tray's exit action (FR-006).

**Dependency**: Phase 4 complete. Touches `TimerFrame` (exit flow), `TrayStatusIndicator` (exit callback), and `App` (exit callback wiring).

**Independent test**: close the window → the app keeps running in the tray; tray exit → icon disappears and the process exits.

- [X] T018 [US3] Edit `src/main/java/de/itoast/pairingtimer/TimerFrame.java` exit flow: when an indicator exists, the window-closing event hides the frame instead of disposing/exiting (the frame's close button is now a hide action); when no indicator exists, keep the original exit-on-close behavior (contract C6, FR-007 degradation path). *(Satisfied by T009's `closeOperationFor`: HIDE_ON_CLOSE when a running indicator exists, EXIT_ON_CLOSE otherwise; empirically verified that dispatching WINDOW_CLOSING hides the frame under HIDE_ON_CLOSE and the JVM survives.)*
- [X] T019 [US3] Wire the tray exit action end-to-end: `TrayStatusIndicator`'s exit menu item triggers `stop()` (remove icon, dispose) followed by `System.exit(0)` via the exit callback — order per contract C5 (research.md R5: AWT EDT is non-daemon, so exit only after cleanup). *(App.wireTrayActions injects `System.exit(0)` behind an injectable seam; the indicator's handleExit already runs stop() to completion before firing the callback.)*
- [X] T020 [US3] Extend `src/test/java/de/itoast/pairingtimer/TrayStatusIndicatorTest.java` + `TimerFrameTest.java` for Story 3: exit callback removes the icon before exit; double-exit is safe (no double dispose); hidden-with-indicator frames do not exit on window close. *(Plus an App-level end-to-end chain test: exit item → stop() completed → injected exit target fires once; refresh stays disabled afterwards.)*
- [X] T021 [US3] `./gradlew test` green, then manual verification of FR-006: close window → app still in tray; tray exit → clean exit; on an unsupported desktop (e.g. headless X-less session) the close button still exits the process (FR-007). *(Suite green incl. headless; the headless tests cover the full hide/exit policy and the C5 exit ordering. Tray availability on this host corrected 2026-12-16 (see T013 note); the visible-tray half confirmed live 2026-12-16 with the user: window close kept the app in the tray, tray "Exit" terminated the process cleanly (exit code 0, `stop()` → `System.exit(0)`). Note: a tray-host restart can kill the app via a JDK EDT bug (contract platform notes) — not preventable from app code.)*

**Checkpoint**: all stories complete; feature is demoable.

---

## Phase 6: Polish & cross-cutting concerns

**Goal**: packaging parity and final validation (FR-008, FR-010).

- [X] T022 [P] Verify FR-008: build the distributable (`./gradlew jpackage`-equivalent or the 005 workflow) and confirm tray behavior is identical to the plain-jar run on the target platform (no classpath-dependent tray registration). *(Verified on this host: `./gradlew packageLinuxApp` rebuilt `current/PairingTimer/bin/PairingTimer` from the current jar; the packaged jar contains all tray classes with the same Main-Class manifest; both launch paths run identically. Correction 2026-12-16: this GNOME/Wayland host **does** have a tray (XEmbed via GNOME Shell — the earlier "no tray" claim was wrong, and the app's degradation path was only exercised while the tray selection owner was momentarily down); the five new classes import only JDK + project theme classes, so tray support is a host-desktop property, not classpath-dependent. Visible-tray confirmation is covered by the T013/T017/T021 manual flags and T026.)*
- [X] T023 [P] Verify FR-010: end-of-phase audible signal unchanged — the sound still fires on transitions to `ENDED` after tray integration (no regression in `TimerPanel`/sound path). *(The beep lives in `PairingTimer.startOver()` (line 50) and `PauseTimer` (line 42); neither file — nor `TimerPanel` — appears in the feature diff (merge-base `7b134d8`), and the tray integration only observes panel repaints read-only. Full suite green in both modes; the ENDED resolution feeding the tray icon is covered by `TimerStateResolverTest`.)*
- [X] T024 Run the full `./gradlew test` suite one last time and confirm zero failures; review the diff against plan.md's "5 new classes + two call-site edits" scope. *(97 tests: display-backed 0 skipped, headless 10 skipped (display-gated), 0 failures/errors in both. Diff vs merge-base: exactly the 5 new classes (`TimerState`, `TimerStateResolver`, `TrayIconRenderer`, `SystemTrayProbe`, `TrayStatusIndicator`), the 2 call-site edits (`App`, `TimerFrame`), 6 test files, and tasks.md — `TimerPanel` untouched, zero runtime dependencies added.)*

---

## Phase 7: Tray rendering fix (follow-up, 2026-12-16)

**Goal**: fix the too-large/broken tray icon on XEmbed hosts (magnified, clipped glyph on a white square) and correct the spec's transparency assumption (C4 I2).

- [X] T025 [US1] Fix the XEmbed tray rendering: install the icon with `setImageAutoSize(false)` and render at `size / uiScale` (HiDPI compensation, C1 pixel mapping), and render an opaque dark tile (`TRAY_BACKGROUND`) with a lightened theme-accent glyph (`CLASSIC_GLYPH`, `SWISS_GLYPH`; WCAG ≥ 4.5:1 against the tile) instead of a transparent background; update `TrayIconRendererTest` + `TrayStatusIndicatorTest` (opaque tile corners, glyph colors, contrast guard, uiScale compensation), contract C1/C4 + platform notes, and data-model Entity 3. *(Two stacked root causes, from OpenJDK source + live probing: (1) the default `imageAutoSize` stretches the image onto the JDK's fixed 24×24 tray canvas while the XEmbed host clips the embedded frame to its 16×16 slot, and `IconCanvas` fills the buffer opaquely before drawing, so transparency can never survive XEmbed; (2) the decisive 2× zoom — `IconCanvas.paint()` blits the image-sized buffer through the canvas's `Graphics`, which carries `sun.java2d.uiScale` (=2 here, `Xft.dpi: 192`) as its default transform, so a 16×16 image lands as 32×32 device pixels into the 16×16 slot; `setImageAutoSize(false)` alone did **not** fix the symptom. The indicator now renders at `size / uiScale` (8×8 here → exactly 16×16 device pixels; 1× hosts unchanged). Suite green in both modes: 101 tests, 0 failures — display run: 2 assumption-skips because this tray-capable host has a status area, headless run: 10 display-gated skips.)*
- [X] T026 [US1] Manual re-verification on this host: relaunch the app, confirm the top-bar icon shows the full 16×16 glyph at the right proportions on a dark tile (no white square, no clipping, no 2× zoom), that it updates on state changes (completes T013), that phase tracking works (completes T017), and that the hide/exit policy works (completes T021); then check off those flags. *(Verified live 2026-12-16 with the user after the T025 fix: icon look confirmed (full glyph, right proportions, dark tile), state-change click, phase tracking, and hide/exit policy all checked off by the user; the app was then terminated via the tray's "Exit" with a clean exit code 0.)*

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: no dependencies — start immediately
- **Foundational (Phase 2)**: blocks all stories (shared `TimerState`/resolver/renderer/probe)
- **Story 1 (Phase 3)**: depends on Phase 2; delivers the visible-but-read-only indicator
- **Story 2 (Phase 4)**: depends on Phase 3 (needs the indicator wired into the frame)
- **Story 3 (Phase 5)**: depends on Phase 4 (needs the full action set before changing lifecycle)
- **Polish (Phase 6)**: depends on all stories complete

### User Story Dependencies

- **Story 1 (P1)**: can start after Phase 2 — no other story dependency
- **Stories 2 & 3 (P2/P3)**: strictly sequential (control actions → lifecycle). If parallelization is desired, Stories 2 and 3 touch overlapping files (`TimerFrame`, `TrayStatusIndicator`, tests) and MUST NOT run in parallel.

### Within Each Story

- Tests written before or alongside their implementation task (T002→T003, T004→T005 pattern)
- Call-site edits (`TimerFrame` before `App`) are sequential by construction
- Each task ends with `./gradlew test` green before the next begins

### Parallel Opportunities

- **Phase 2**: T001, T002, T004, T006 are independent files — all parallelizable; T007 depends on all four
- **Phase 6**: T022 and T023 are independent verification tasks — parallelizable
- Across phases: none (strict story order)

---

## Parallel Execution Examples

### Phase 2

```text
T001 TimerState.java ─┐
T002 TimerStateResolver.java ─┼─► T007 TrayStatusIndicator.java ─► T008
T004 TrayIconRenderer.java   ─┤
T006 SystemTrayProbe.java ────┘
(+ T003, T005 test tasks alongside their implementations)
```

### Story 1 → Polish

```text
T009 TimerFrame ─► T010 App ─► T011/T012 tests ─► T013 manual check
                                                      │
                                              Phase 6: T022 ─┐
                                                     T023 ───┴─► T024
```

---

## Implementation Strategy

### MVP First (Story 1 Only)

1. Phase 1 Setup → Phase 2 Foundational
2. Phase 3 Story 1 → validate the indicator appears and tracks state
3. STOP HERE: a working, visible tray indicator with graceful degradation is shippable on its own

### Incremental Delivery

1. Setup + Foundational → foundation ready
2. Story 1 → tray visible (read-only) → independent validation
3. Story 2 → control actions → independent validation
4. Story 3 → tray-alive lifecycle → independent validation
5. Phase 6 → packaging parity + final gate

### Commit Strategy

- One commit per task group (Constitution Principle II — one logical change each): `feat(tray): derived state + renderer + probe`, `feat(tray): indicator visible in status area`, `feat(tray): toggle and restore actions`, `feat(tray): tray-alive lifecycle`
- Spec artifacts land in a single `docs/spec: 007-statusbar-integration` commit on the feature branch (they are already complete)
- Intended branch: `007-statusbar-integration` (create when starting implementation; do not create during planning)

### Notes

- [P] = different files, no dependency (parallel-safe)
- [US1]/[US2]/[US3] = the user story being advanced
- Each task ends with `./gradlew test` green (Constitution Principle IV)
- `TimeUtil.remainingTimeToString` is package-private — every new class stays in `de.itoast.pairingtimer` (research.md R2)
- `SystemTray` is touched only inside `SystemTrayProbe` and `TrayStatusIndicator` behind injected suppliers — keeps the headless test gate meaningful
