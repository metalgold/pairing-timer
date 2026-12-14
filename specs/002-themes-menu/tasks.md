---

description: "Task list for themes menu feature (002-themes-menu)"
---

# Tasks: Theme Menu — Classic & Swiss Watch Designs

**Input**: Design documents from `/specs/002-themes-menu/`

**Prerequisites**: plan.md (required), spec.md (required — user stories P1–P3), research.md (R1–R7), data-model.md (D1–D8), contracts/theme-behavior.md (C1–C7), quickstart.md (Q1–Q6)

**Tests**: Test tasks ARE included — the feature plan's project structure and quickstart Q1 gate explicitly require the theme test suite (`ThemeIdTest`, `ThemeSettingsTest`, `ThemeCatalogTest`, `ClassicThemeTest`, `SwissThemeTest`) plus the existing `TimerPanelTest` draw-call log as the executable proof of the Classic freeze (C2). Java note: a test file must compile against its class under test, so test tasks are listed after the implementation they cover and carry an explicit "(after Txxx)" prerequisite; write each test immediately after its implementation (red→green within the same increment).

**Organization**: Tasks are grouped by user story (spec.md: US1 Themes menu P1, US2 Persistence P2, US3 Swiss look P3) so each story can be implemented, tested, and delivered independently.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: US1 / US2 / US3 — user story phase tasks only (Setup, Foundational, Polish have no story label)
- Exact file paths are included in every description

## Path Conventions

Single Gradle module at repository root: `src/main/java/de/itoast/pairingtimer/`, `src/main/resources/de/itoast/pairingtimer/`, `src/test/java/de/itoast/pairingtimer/` (per plan.md Project Structure). New code lives in the `theme` subpackage; the menu item in the existing `menus` subpackage.

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Directory scaffolding for the new theme package, its tests, and the Swiss asset folder (plan.md Project Structure).

- [X] T001 Create directory scaffolding: `src/main/java/de/itoast/pairingtimer/theme/`, `src/test/java/de/itoast/pairingtimer/theme/`, and `src/main/resources/de/itoast/pairingtimer/theme/swiss/` (add `.gitkeep` files where directories are initially empty). No existing file is modified.

**Checkpoint**: Package and resource directories exist; build still green (`./gradlew test`).

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Pure-domain theme primitives consumed by every user story. No Swing rendering, no menu — those are story tasks.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete.

- [X] T002 [P] Create the `Theme` rendering interface per data-model.md D1 in `src/main/java/de/itoast/pairingtimer/theme/Theme.java`: single method `draw(Graphics2D g2, AngleTimer timer, Rectangle bounds, String remainingTime)` mirroring `PiePainter.draw`'s parameter shape (research R1). Document D1's contracts in Javadoc: pure rendering — MUST NOT mutate the `AngleTimer` or any state (FR-007); implementations MUST be safe to construct and draw headlessly (Constitution IV).
- [X] T003 [P] Create the `ThemeId` enum per data-model.md D2 in `src/main/java/de/itoast/pairingtimer/theme/ThemeId.java` plus `src/test/java/de/itoast/pairingtimer/theme/ThemeIdTest.java`. Implement the D2 table exactly: `CLASSIC` (id `"classic"`, display name `Classic`, default) and `SWISS` (id `"swiss"`, display name `Swiss`); lowercase ASCII ids only. Implement D2's validation rule for `fromString(String)`: exact id match → constant; anything else (null, empty, unknown, wrong case) → `CLASSIC` (FR-009/FR-010). Tests cover id/display-name mapping and every `fromString` fallback branch.
- [X] T004 Create `ThemeSettings` per data-model.md D3 in `src/main/java/de/itoast/pairingtimer/theme/ThemeSettings.java` plus `src/test/java/de/itoast/pairingtimer/theme/ThemeSettingsTest.java`. Backend `java.util.prefs.Preferences` with the node constructor-injected so tests can supply a mock/isolated node (D3; Constitution IV). Key `selectedTheme`, value = the `ThemeId` id string (D3; persisted state per data-model.md D8). `load()` reads the key and returns `CLASSIC` on missing/unknown/corrupt value, never throwing to the caller (D3; FR-009, SC-007). `save(ThemeId)` writes the id string best-effort; a write failure MUST NOT break the running app (D3). Tests: save/load round-trip for both themes, missing → `CLASSIC`, corrupt → `CLASSIC` (mocked `Preferences`). Depends on T003.

**Checkpoint**: Foundation ready — `Theme`, `ThemeId`, `ThemeSettings` compile with passing tests; user story implementation can now begin.

---

## Phase 3: User Story 1 - Switch the timer's look via a Themes menu (Priority: P1) 🎯 MVP

**Goal** (spec US1): A top-level **Theme** menu lists exactly `Classic` and `Swiss` in that order with the active theme checked (FR-001, FR-002, FR-011). Selecting a theme applies immediately without restarting the app or interrupting a running session (FR-003); Classic reproduces the existing design exactly (FR-004); themes are purely visual and never alter timing (FR-007). Covers spec edge cases "Theme change mid-session" and "Rapid theme switching".

**Independent Test** (spec US1 + quickstart Q2/Q3-mechanics): Launch with zero args → Theme menu sits next to Settings, lists `Classic` then `Swiss`, `Classic` checked, timer pixel-identical to the pre-feature design. Start a countdown, switch to Swiss → display changes on the next repaint and the countdown continues from the same remaining time (no reset, no beep); switch back → original design returns. Resize wide and tall → presentation stays centered and proportioned. `./gradlew test` green with the existing `TimerPanelTest` draw-call log unchanged.

### Implementation for User Story 1

- [X] T005 [P] [US1] Widen `PiePainter.draw(...)` visibility from package-private to `public` in `src/main/java/de/itoast/pairingtimer/PiePainter.java` — the ONLY permitted change to existing rendering code (contracts C2 contributor rule, research R2). Zero behavior/rendering change; run `./gradlew test` and confirm the existing `TimerPanelTest` recorded draw-call log passes unchanged (executable proof of the FR-004/SC-004 freeze).
- [X] T006 [P] [US1] Create the first-pass `SwissTheme` per data-model.md D6 and research R3/R7 in `src/main/java/de/itoast/pairingtimer/theme/SwissTheme.java` plus a functional first-pass watch-face sprite at `src/main/resources/de/itoast/pairingtimer/theme/swiss/watch-dial.png` (simple but genuine watch face; the photo-realistic master is US3 task T018 and replaces this asset): load the sprite via `ImageIO.read` from the classpath, centered square scale-to-fit with `KEY_INTERPOLATION_BICUBIC` + antialiasing (R7), progress overlay driven read-only by `AngleTimer.getAngle()` using `AngleTimer.determineColorAccordingToRemainingTime` colors (≤10 s warning semantics carry over), remaining-time readout from the `remainingTime` parameter; cached asset-availability probe (missing/corrupt sprite → theme reports unavailable, D6/FR-010); never mutates the `AngleTimer` (D6). Depends on T002.
- [X] T007 [US1] Create `ClassicTheme` per data-model.md D5 in `src/main/java/de/itoast/pairingtimer/theme/ClassicTheme.java`: hold one `PiePainter` instance and delegate `draw` with identical arguments — byte-identical output guarantee by construction (FR-004/SC-004, research R2); always available (no assets, no IO, D5). Depends on T002, T005.
- [X] T008 [US1] Create `ThemeCatalog` per data-model.md D4 in `src/main/java/de/itoast/pairingtimer/theme/ThemeCatalog.java`: `list()` returns themes in menu order `Classic`, `Swiss` (FR-002 — exactly these two); `resolve(ThemeId)` never returns null and never throws for a valid id (D4); Swiss sprite loadability probed at construction/first use via classloader resource lookup with the result cached, Classic always available (D4); `resolve(SWISS)` falls back to the Classic theme when Swiss is unavailable (FR-010, SC-007, contract C6). Depends on T003, T006, T007.
- [X] T009 [US1] Add theme support to `src/main/java/de/itoast/pairingtimer/TimerPanel.java` (research R1/R5): hold exactly one current `Theme`; the existing single-argument `TimerPanel(TimerConfiguration)` constructor keeps working and defaults to Classic (preserves `TimerPanelTest`); `setTheme(Theme)` swaps the theme and repaints; `paintComponent` delegates to the current `Theme` instead of calling `PiePainter` directly. Existing `TimerPanelTest` expectations MUST pass unchanged (C2 regression guard). Depends on T002, T007.
- [X] T010 [US1] Create `ThemeMenuItem` per data-model.md D7 in `src/main/java/de/itoast/pairingtimer/menus/ThemeMenuItem.java`, mirroring the `menus/PauseDurationMenuItem` pattern (research R6): `JRadioButtonMenuItem` (grouped later via `ButtonGroup`); `getText()` returns the theme display name (D2); `isSelected()` returns true iff this item's theme is the panel's current theme (FR-011, D7); action performs `ThemeCatalog.resolve(id)` → `TimerPanel.setTheme(theme)` + repaint — rendering-only, NEVER calls `restart()` or the `ConfiguationChangeListener` path (R5, contract C4). Persistence (`ThemeSettings.save`) is added by US2 task T015. Depends on T004, T008, T009.
- [X] T011 [US1] Wire the Themes menu into `src/main/java/de/itoast/pairingtimer/TimerFrame.java` (research R6): new `addThemeMenuTo(menuBar)` called from `addMenuBarTo(JFrame)` — a top-level `JMenu("Theme")` sibling of Settings holding one `ThemeMenuItem` per `ThemeCatalog.list()` entry in a `ButtonGroup`, in order Classic → Swiss (FR-001/FR-002); active theme checked (FR-011); selection applies immediately (FR-003). The Settings menu and all its items stay untouched (C1 regression guard). No `App.java` change in this story — the panel's Classic default covers startup. Depends on T008, T010.

### Tests for User Story 1

- [X] T012 [P] [US1] Create `ClassicThemeTest` in `src/test/java/de/itoast/pairingtimer/theme/ClassicThemeTest.java` (after T007): headless render-equivalence — render one frame via `ClassicTheme` and via `PiePainter` directly into `BufferedImage`s with identical timer state and arguments (fake `Graphics2D`/`BufferedImage` pattern from `TimerPanelTest`), assert the outputs are identical (FR-004/SC-004, contract C2).
- [X] T013 [P] [US1] Create `ThemeCatalogTest` in `src/test/java/de/itoast/pairingtimer/theme/ThemeCatalogTest.java` (after T008): `list()` order is `[Classic, Swiss]` (FR-002); `resolve(CLASSIC)` returns the Classic theme; `resolve(SWISS)` returns Swiss when the sprite is available; `resolve` with unavailable Swiss falls back to Classic (D4; FR-010, C6) — exercise the fallback through the catalog's cached availability probe; `resolve` never null/throws.
- [X] T014 [P] [US1] Create `ThemeSwitchingTest` in `src/test/java/de/itoast/pairingtimer/theme/ThemeSwitchingTest.java` (after T009, T011): mid-session and rapid-switching regression (contract C4; FR-003/FR-007/SC-006; spec edge cases "Theme change mid-session", "Rapid theme switching"): with a running `PairingTimer`, switching themes via the panel/menu path leaves the SAME `AngleTimer` instance in place, `secondsLeft`/`angle` continue exactly as before, no `restart()`/`ConfiguationChangeListener` invocation occurs, and after rapid back-and-forth switches the display shows the last-selected theme consistently (no stale/mixed rendering).

**Checkpoint**: US1 fully functional and testable independently — MVP! Menu + both themes selectable + frozen Classic + non-interruptive switching. Validate with quickstart Q2 and Q3 (switching mechanics; Swiss is the first-pass look until US3).

---

## Phase 4: User Story 2 - The chosen theme is remembered (Priority: P2)

**Goal** (spec US2): The selected theme persists across app restarts (FR-008); first launch or no valid saved preference defaults to Classic (FR-009); missing/unreadable preference falls back to Classic and the app starts normally without errors (FR-009, SC-007, contract C5).

**Independent Test** (spec US2 + quickstart Q4/Q5): Select Swiss → quit → relaunch → Swiss active and checked; select Classic → quit → relaunch → Classic active. With a corrupt stored value (e.g. `"banana"` via `jshell`) or no stored value → app starts with Classic, no error dialog, no crash. `ThemeSettingsTest` (T004) green.

### Implementation for User Story 2

- [X] T015 [P] [US2] Add persistence to the `ThemeMenuItem` action in `src/main/java/de/itoast/pairingtimer/menus/ThemeMenuItem.java` per data-model.md D7: call `ThemeSettings.save(id)` on selection (FR-008), best-effort — a failed write must not break the running app or the visual switch (D3; contract C5). Depends on T010 (US1).
- [X] T016 [P] [US2] Add startup theme resolution in `src/main/java/de/itoast/pairingtimer/App.java` (`loadUIWith`): load the saved preference via `ThemeSettings.load()`, resolve it through `ThemeCatalog.resolve`, and apply it to the `TimerPanel` via `setTheme` before the frame is shown; missing/unknown/corrupt value yields Classic with no error dialog, no crash, and at most one diagnostic (FR-009, SC-007, contract C5; default per data-model.md D8). Positional CLI arguments keep their existing meaning (C7). Depends on T004, T008, T009, T011 (US1).
- [X] T017 [US2] Run the persistence validation scenarios: quickstart Q4 (Swiss → quit → relaunch → Swiss active + checked; Classic round-trip) and Q5 (corrupt preference via `jshell` `put("selectedTheme", "banana")` → launch → Classic, no errors; delete value → launch → Classic); confirm `ThemeSettingsTest` (T004) already covers the round-trip/missing/corrupt mechanics headlessly. Fix any deviation before proceeding. Depends on T015, T016.

**Checkpoint**: US2 complete — theme choice survives restarts; defaults and corrupt-preference fallback verified. Independent of US3 (works with the first-pass Swiss look).

---

## Phase 5: User Story 3 - The Swiss theme looks like a real Swiss wristwatch (Priority: P3)

**Goal** (spec US3): With Swiss active, the timer presents a high-fidelity, photo-realistic Swiss wristwatch (FR-005) whose remaining time is legible at a glance in every state — idle, pairing, pause, transitions (FR-006, SC-002) — updating without visual glitches, correctly proportioned at any supported window size.

**Independent Test** (spec US3 + quickstart Q3-full/Q6): Activate Swiss and inspect every state (idle, pairing countdown, pause countdown, session transition): the presentation reads as a realistic Swiss watch face (dial, markers, hands, metal/glass appearance — not a flat diagram); remaining time legible from normal viewing distance; ≤10 s warning colors appear; transitions are glitch-free; resizing wide/tall keeps proportions. `SwissThemeTest` green; jar contains the sprite.

### Implementation for User Story 3

- [X] T018 [P] [US3] Generate the photo-realistic master sprite at `src/main/resources/de/itoast/pairingtimer/theme/swiss/watch-dial.png`, replacing the T006 first-pass asset: square PNG ≥1024×1024 showing a Swiss wristwatch case + dial with realistic metallic surfaces and glass highlights, applied markers, and refined metal hands (FR-005; research R3). Constraints: no brand logos or trademarks (spec assumption); self-generated (image-generation tooling available in this environment) or GPL v2-compatible (Constitution license clause). Keep the same file path so the classpath probe (D4/D6) is unchanged.
- [X] T019 [US3] Refine `SwissTheme` in `src/main/java/de/itoast/pairingtimer/theme/SwissTheme.java` for photo-realism per data-model.md D6 and research R7: bicubic scale-to-fit stays crisp and correctly proportioned from the 400×400 window minimum up to large windows, for both wide and tall bounds (spec edge case "Varying window sizes and display resolutions"); the remaining-time readout is legible at a glance in EVERY state — idle, pairing countdown, pause countdown, and state transitions (FR-006, SC-002, US3 acceptance scenarios 1–3); state changes update without visual glitches (panel is double-buffered); countdown progress keeps the ≤10 s warning-color semantics via `AngleTimer.determineColorAccordingToRemainingTime` (C3); rendering reads the `AngleTimer` only, never mutates it (FR-007, D6). Depends on T006, T018.
- [X] T020 [US3] Create `SwissThemeTest` in `src/test/java/de/itoast/pairingtimer/theme/SwissThemeTest.java` (after T019): sprite loads from the classpath and the theme reports available; headless `BufferedImage` renders at 400×400, wide, and tall bounds with draw activity asserted (fake-`Graphics2D` pattern from `TimerPanelTest`); missing/corrupt asset path → theme unavailable → `ThemeCatalog.resolve(SWISS)` returns Classic (FR-010, SC-007, contract C6; D4/D6).
- [ ] T021 [US3] Conduct the SC-005 recognition review: a session with at least 5 representative users who identify the Swiss theme; ≥80% must recognize it as resembling a Swiss wristwatch (quickstart outcome mapping); record the result in the feature notes/PR description. Depends on T019.

**Checkpoint**: All three user stories independently functional — full feature complete.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: End-to-end verification gates that span all stories.

- [X] T022 Run the full build + test gate: `./gradlew clean build` — entire suite green, including the pre-existing `TimerPanelTest` draw-call log UNCHANGED (C2/FR-004 freeze proof) and all new theme tests (`ThemeIdTest`, `ThemeSettingsTest`, `ThemeCatalogTest`, `ClassicThemeTest`, `SwissThemeTest`, `ThemeSwitchingTest`) per quickstart Q1.
- [X] T023 Run quickstart.md scenarios Q1–Q6 end-to-end in order; fix any deviation before reporting completion (outcome mapping table in quickstart.md).
- [X] T024 [P] Verify packaging invariance (contract C7, Constitution II/V): `jar tf build/libs/PairingTimer.jar | grep -i swiss` shows the sprite bundled at `de/itoast/pairingtimer/theme/swiss/`; `build.gradle.kts` is unchanged (jar + `packageMacApp`/`packageWindowsApp` stage the jar, resources ride inside); zero new runtime dependencies were introduced.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — start immediately.
- **Foundational (Phase 2)**: Depends on Setup. T002 ∥ T003; T004 after T003. BLOCKS all user stories.
- **US1 (Phase 3)**: Depends on Foundational. Internal order: T005 ∥ T006 → T007 → T008 → T009 → T010 → T011; tests T012/T013/T014 after their implementations.
- **US2 (Phase 4)**: Depends on US1 completion (menu + panel + ThemeMenuItem must exist). T015 ∥ T016 → T017.
- **US3 (Phase 5)**: Depends on US1 completion (menu + SwissTheme first-pass pipeline). T018 → T019 → T020; T021 after T019. **US2 and US3 are independent of each other** and can proceed in parallel once US1 is done.
- **Polish (Phase 6)**: Depends on all desired stories. T022 → T023; T024 ∥ T023 (after T022).

### User Story Dependencies

- **US1 (P1)**: Foundational only — the entry point; no dependencies on other stories.
- **US2 (P2)**: Needs US1's menu/panel/ThemeMenuItem; otherwise independent (persistence works with the first-pass Swiss look).
- **US3 (P3)**: Needs US1's menu + SwissTheme rendering pipeline; otherwise independent (visual quality only, no timing/persistence changes).

### Within Each User Story

- Implementation before its tests (Java compilation constraint — see Tests note in header); write each test immediately after its implementation task.
- Core classes before catalog/panel integration, integration before menu wiring, wiring before end-to-end tests.
- A story is complete when its Independent Test passes and its checkpoint is verified.

### Parallel Opportunities

- Foundational: T002 ∥ T003 (different new files).
- US1: T005 ∥ T006 (PiePainter visibility vs. SwissTheme+asset); after implementations, tests T012 ∥ T013 ∥ T014 (three different test files).
- US2: T015 ∥ T016 (ThemeMenuItem vs. App.java — different files).
- US3: T018 (asset generation) can run while US2 work is in flight; T020 ∥ T021 (automated test vs. manual review).
- Across stories: US2 and US3 can be staffed in parallel after US1.

---

## Parallel Example: User Story 1

```text
# After Foundational completes, launch the two independent US1 tracks together:
Task: T005 "Widen PiePainter.draw visibility" (src/main/java/de/itoast/pairingtimer/PiePainter.java)
Task: T006 "First-pass SwissTheme + sprite" (src/main/java/de/itoast/pairingtimer/theme/SwissTheme.java, src/main/resources/.../swiss/watch-dial.png)

# Once T007–T011 are implemented, the three test files are independent:
Task: T012 "ClassicThemeTest" (src/test/java/de/itoast/pairingtimer/theme/ClassicThemeTest.java)
Task: T013 "ThemeCatalogTest" (src/test/java/de/itoast/pairingtimer/theme/ThemeCatalogTest.java)
Task: T014 "ThemeSwitchingTest" (src/test/java/de/itoast/pairingtimer/theme/ThemeSwitchingTest.java)
```

## Parallel Example: User Stories 2 & 3 (after US1)

```text
Task: T015 "ThemeMenuItem save" (src/main/java/de/itoast/pairingtimer/menus/ThemeMenuItem.java)
Task: T016 "App startup resolution" (src/main/java/de/itoast/pairingtimer/App.java)
Task: T018 "Photo-realistic master sprite" (src/main/resources/de/itoast/pairingtimer/theme/swiss/watch-dial.png)
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup (T001).
2. Complete Phase 2: Foundational (T002–T004) — CRITICAL, blocks all stories.
3. Complete Phase 3: User Story 1 (T005–T014).
4. **STOP and VALIDATE**: quickstart Q2 + Q3 switching mechanics; `./gradlew test` green with `TimerPanelTest` unchanged.
5. Demo-ready: Theme menu, frozen Classic, both themes selectable, non-interruptive switching (Swiss in first-pass look).

### Incremental Delivery

1. Setup + Foundational → foundation ready.
2. + US1 → MVP: the feature's entry point; every FR of US1 verified.
3. + US2 → choice persists; defaults/fallback verified (Q4/Q5).
4. + US3 → the defining photo-realistic Swiss presentation (Q3-full, SC-005 review).
5. + Polish → full validation gates (Q1–Q6, packaging invariance).

Each story adds value without breaking previous stories; commit after each task or logical group.

---

## Notes

- [P] tasks = different files, no dependencies on incomplete tasks.
- Story labels: US1 = Themes menu (P1), US2 = Persistence (P2), US3 = Swiss look (P3).
- C2 contributor rule: `PiePainter` rendering logic stays untouched — only `draw` visibility may widen (T005).
- C4/R5 rule: theme switching NEVER calls `restart()`/`ConfiguationChangeListener`; rendering-only path.
- Constitution II: zero new runtime dependencies — JDK APIs only (Swing/AWT, `ImageIO`, `java.util.prefs`).
- Constitution license clause: the Swiss sprite must be self-generated or GPL v2-compatible (T018).
- Stop at any checkpoint to validate the story independently; verify tests fail before implementation where feasible.