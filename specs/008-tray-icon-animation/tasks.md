---

description: "Task list for feature 008-tray-icon-animation"
---

# Tasks: Animated Status-Area Icon

**Input**: Design documents from `specs/008-tray-icon-animation/`

**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/

**Tests**: Included — Constitution Principle IV gates every task on `./gradlew test` staying green; the renderer stays headless and pixel-deterministic (`TrayIconRendererTest`), the indicator is driven through its `installIcon()` seam with a mocked `TrayIcon` (`TrayStatusIndicatorTest`).

**Organization**: Tasks are grouped by user story. The renderer seam change (four-argument `render`) is foundational because every story consumes it; Story 1 adds the animated geometry, Story 2 the live theme read (FR-003 gap), Story 3 the degradation guard and robustness verification. No new classes, no new packages, no `Theme`-interface change (007 C6 I4).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

Single-project Gradle layout. The feature modifies exactly three production files — `TrayIconRenderer.java`, `TrayStatusIndicator.java`, and one call-site line in `App.java` — plus three test files (`TrayIconRendererTest.java`, `TrayStatusIndicatorTest.java`, `AppTest.java`). Everything stays in `de.itoast.pairingtimer`; the renderer stays headless (no `Toolkit`, no `SystemTray`).

---

## Phase 1: Setup (shared groundwork)

**Goal**: confirm the workspace is ready; no production files yet.

- [X] T001 [P] Branch is ready: create/check out `008-tray-icon-animation` (artifacts currently sit uncommitted on `main`); working tree contains the `specs/008-tray-icon-animation/` delta only; `./gradlew test` is green on the starting revision.

---

## Phase 2: Foundational (blocking seam change)

**Goal**: the four-argument renderer seam every story builds on — angle input plumbed, no behavior change yet (PAIRING/PAUSE still render their static 007 glyphs, so the suite must stay green with identical visuals).

**Dependency note**: T002 (signature) precedes T003/T004 (call sites + tests).

**Checkpoint**: seam changed, `./gradlew test` green, zero observable difference from 007.

- [X] T002 Change the render seam in `src/main/java/de/itoast/pairingtimer/TrayIconRenderer.java` per contract **C1**: `render(Theme, TimerState, double angleDegrees, int size)` replaces the three-argument form (removed, no overload — C1 I4). Retain all 007 tolerances verbatim: null state → STOPPED glyph, null/unknown theme → Classic glyph, non-positive `size` → `IllegalArgumentException`. STOPPED/ENDED branches stay byte-identical to the 007 resting glyphs and must not vary with `angleDegrees` (C1 I2). The `angleDegrees` parameter is accepted but unused in this phase; the renderer never calls back into the timer (C1 I3, FR-007).
- [X] T003 Update `src/test/java/de/itoast/pairingtimer/TrayIconRendererTest.java` to the four-argument seam (existing 007 assertions preserved unchanged in meaning), and add angle-independence coverage: for STOPPED and ENDED, two distinct angle values (e.g. 0 and 200) yield byte-identical images (C1 I2).
- [X] T004 Update the two render call sites in `src/main/java/de/itoast/pairingtimer/TrayStatusIndicator.java` (`start()` and `onStateChanged()`) to pass the angle read fresh per refresh — `panel.getTimer().getAngle()` at call time, never cached, no icon-side state of any kind (data-model.md Entity 1 "value"/"no icon-side state"; contract **C8** I2, FR-010 drift-freedom is structural from here on). No other indicator change in this phase. `./gradlew test` green with pixel-identical output to 007.

**Checkpoint**: foundation ready — user-story work can begin.

---

## Phase 3: User Story 1 — See the countdown live in the status area (Priority: P1) 🎯 MVP

**Goal**: while a pairing or pause countdown runs, the icon visibly progresses at least once per second, mirroring each theme's progress presentation, with pause distinguishable and resting states static (FR-001, FR-004).

**Dependency**: Phase 2 complete. Touches only `TrayIconRenderer.java` + its test — the indicator-side angle plumbing already landed in T004, and the cadence needs no code (research R2: the tick → repaint → hook → `onStateChanged()` push path already exists; contract C6 adds no scheduler).

**Independent test**: start a pairing session with the window closed and watch the status area: the icon progresses ≥ 1 Hz (Classic wedge / Swiss hand sweep per the active theme); pause keeps animating with a visible badge; stopped/ended stay static and stop updating on their own.

### Implementation for User Story 1

- [X] T005 [US1] Implement the animated PAIRING/PAUSE presentation in `src/main/java/de/itoast/pairingtimer/TrayIconRenderer.java` per contracts **C2/C3/C4** and data-model.md Entity 3:
  - **Classic**: thin track ring (pie outline ellipse) + filled wedge `Arc2D.Double(x, y, w, h, 90, −angleDegrees, Arc2D.PIE)` — the exact `PiePainter.doDrawPie` convention (90° start at 12 o'clock, clockwise sweep, one revolution per phase; data-model.md Entity 1 "angular convention", C3 I1). Angle 0 → ring only; 360 → full disc.
  - **Swiss**: guide ring + live arc `Arc2D.Double(cx−r, cy−r, 2r, 2r, 90, −angleDegrees, Arc2D.OPEN)` + hand from center at `toRadians(angleDegrees − 90)` per `SwissTheme.drawHand`/`drawProgress`; the round-capped hand line ≤ 0.30·size inside the ring is the documented sole icon-scale deviation (C3).
  - **PAUSE**: the same mirrored presentation as PAIRING **plus** 007's two-bar pause badge in the tile's top-right corner on a `TRAY_BACKGROUND`-colored backing, always pixel-different from PAIRING at every theme × angle × size (C4 I1/I2).
  - All new geometry is size-relative (`float` ratios of `size`) with `Math.max(1f, …)` clamps (C2 I1); colors come from the existing closed `instanceof` mapping only — no new colors, no new transparency reliance (C2 I2/I3, C3 I2); warning colors are deliberately **not** mirrored (C3); geometry is re-derived in the renderer — theme classes untouched, their drawing code not reused (C3 I4).
- [X] T006 [US1] Extend `src/test/java/de/itoast/pairingtimer/TrayIconRendererTest.java` (headless `Graphics2D`-stub pixel pattern): wedge/arc/hand visibly grow across angles 0/90/180/359/360 for both themes (C3 I3); PAIRING vs PAUSE pixel-difference asserted across the full theme × angle × size grid (C4 I1); STOPPED/ENDED byte-identical to 007 at any angle (C4 I3, FR-004/FR-008); legibility floor — non-degenerate clamped strokes at size 16 and proportions stable 16→20 (C2 I1, FR-005); purity — identical inputs pixel-identical (C1 I1).
- [ ] T007 [US1] `./gradlew test` green, then manual verification per `quickstart.md` happy path 1 on this workstation: stopped rests static → pairing animates ≥ 1 Hz → pause animates with badge → ENDED shows the static checkmark and stops updating on its own (FR-001/FR-004/FR-009, SC-001/SC-002); one long run shows no drift (FR-010, SC-007).

**Checkpoint**: Story 1 fully functional and testable independently — the MVP ships here.

---

## Phase 4: User Story 2 — The animation matches the active theme (Priority: P2)

**Goal**: the icon adopts the theme's presentation language and switches themes mid-run within one second with zero timing impact (FR-002, FR-003, SC-003, SC-004) — closing the cached-`theme` gap (research R5).

**Dependency**: Phase 3 complete (something must animate first). Touches `TrayStatusIndicator.java`, `App.java` (one line), and the two indicator/App test files — do NOT run in parallel with Story 3 (same files).

**Independent test**: with a session running, switch Classic → Swiss in the app: within one second the icon becomes the Swiss guide-ring + arc + hand presentation, the countdown continues untouched, and the phase ends exactly on its configured schedule.

### Implementation for User Story 2

- [X] T008 [US2] Close the FR-003 gap in `src/main/java/de/itoast/pairingtimer/TrayStatusIndicator.java` per contract **C5** and data-model.md Entity 2: delete the `private final Theme theme` field and the `Theme` constructor parameter — the constructor becomes `(TimerPanel panel, BooleanSupplier availability, int size)` with the same validation (non-null panel/availability, positive size). `start()` and `onStateChanged()` read `panel.getTheme()` fresh on every refresh (C5 I1 — nothing that can go stale exists; extends 007's never-cache principle from the timer to the theme).
- [X] T009 [US2] Update the mechanical call sites (C5): the `App.createTrayIndicator` construction line in `src/main/java/de/itoast/pairingtimer/App.java` (drop the `panel.getTheme()` argument, ~line 101), plus the constructor call sites in `src/test/java/de/itoast/pairingtimer/AppTest.java` (~lines 138, 162) and `src/test/java/de/itoast/pairingtimer/TrayStatusIndicatorTest.java` (~lines 57, 67, 92, 102–110). No other test-logic changes yet.
- [X] T010 [US2] Extend `src/test/java/de/itoast/pairingtimer/TrayStatusIndicatorTest.java` for FR-003/C5 via the `installIcon()` seam with mocked `TrayIcon`: swap the panel's theme while a session runs → the next `onStateChanged()` renders with the new theme (image captured/compared per theme); a theme swap never touches the running timer — durations/timer object untouched (C5 I2, SC-004 zero timing impact); the renderer's null/unknown-theme fallback still applies on the fresh-read path (C5 I3).
- [ ] T011 [US2] `./gradlew test` green, then manual verification per `quickstart.md` happy path 2: Classic icon reads as the window's pie miniaturized; live switch to Swiss (and back) adopts within one second with the countdown uninterrupted and phase boundaries exact; pause badge survives a theme switch; the icon keeps its single glyph color while the window shows its ≤ 10 s warning colors (FR-002/FR-003, SC-003/SC-004).

**Checkpoint**: Stories 1 + 2 complete — full theme-mirroring animation with live switching.

---

## Phase 5: User Story 3 — Robust on every supported platform (Priority: P3)

**Goal**: legible everywhere (light/dark/HiDPI), silent on non-animating hosts, fully stopped after end/exit — never degrading the 007 indicator (FR-005–FR-009, SC-005–SC-008).

**Dependency**: Phase 4 complete. Touches `TrayStatusIndicator.java` + its test (overlapping with Story 2's files — sequential).

**Independent test**: on a light and a dark appearance and a HiDPI display, every state is legible at the platform's standard size; a host that ignores frequent `setImage` updates keeps the static indicator with zero errors; after ENDED and after exit, zero further icon updates.

### Implementation for User Story 3

- [X] T012 [US3] Add the active degradation guard in `src/main/java/de/itoast/pairingtimer/TrayStatusIndicator.java` per contract **C7** and data-model.md Entity 5 "refresh guard": wrap the per-refresh `trayIcon.setImage(...)` in `onStateChanged()` so a platform `RuntimeException` keeps the **previous** icon — no user-visible error, no EDT crash — extending 007's silent-degradation pattern from creation time to refresh time (C7 I1/I2). Passive degradation needs no code: a host ignoring frequent updates simply keeps the last/static image (C7, FR-006).
- [X] T013 [US3] Extend `src/test/java/de/itoast/pairingtimer/TrayStatusIndicatorTest.java`: mocked `TrayIcon` whose `setImage` throws → `onStateChanged()` neither propagates nor breaks the indicator, and the previous image stays installed (C7 I1); clean-stop verification — after `stop()` and after an ENDED transition, zero further `setImage` calls on the mock (C8 I3, FR-009, SC-008; nothing is scheduled, so there is nothing to cancel — C6 I1/I3).
- [ ] T014 [US3] Legibility/HiDPI verification (FR-005, SC-005, contract **C2**): confirm the `effectiveIconSize()` + `setImageAutoSize(false)` pixel-mapping path is untouched by the 008 diff; manual pass per `quickstart.md` happy path 3 on macOS 26 / Windows 11 / Ubuntu 24.04 — all four states legible on light and dark appearances, crisp at HiDPI physical sizes, proportions matching the 16 px floor.
- [ ] T015 [US3] `./gradlew test` green, then degradation verification per `quickstart.md` failure path (FR-006, SC-006): on a non-frequent-update status-area host (or the automated guard test where no such host is at hand) a full session runs with zero errors, no flicker loop, and a functional static state indicator; check the log for zero tray exceptions.

**Checkpoint**: all stories complete; feature is demoable.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Goal**: prove 007 preservation and the structural guarantees, final gate.

- [ ] T016 [P] FR-008 preservation diff review: `git diff` against the branch base shows exactly `TrayIconRenderer.java`, `TrayStatusIndicator.java`, one `App.java` call-site line, and the three test files — the entire 007 suite unchanged and green; popup actions, tooltip, availability probe, pixel mapping, and lifecycle untouched; `Theme` interface and theme classes untouched (007 C6 I4).
- [ ] T017 [P] FR-010/SC-007 structural check: confirm the diff contains no icon-side animation state — no frame counter, no last-angle memory, no interpolation schedule, no new `Timer`/`Thread`/`SwingTimer` in the tray path (C6 I1, C8 I2) — so drift is structurally impossible; optional one-hour observation per `quickstart.md` happy path 1 step 6.
- [ ] T018 Final gate: full `./gradlew test` green in both modes (display-backed and headless); complete the remaining `quickstart.md` validation paths (conflict paths: theme switch mid-pause, rapid toggling, exit during animation, packaged vs. command-line launch).

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: no dependencies — start immediately
- **Foundational (Phase 2)**: blocks all stories (the four-argument seam is the shared contract)
- **Story 1 (Phase 3)**: depends on Phase 2 — renderer animation only
- **Story 2 (Phase 4)**: depends on Phase 3 (spec: something must animate first)
- **Story 3 (Phase 5)**: depends on Phase 4
- **Polish (Phase 6)**: depends on all stories complete

### User Story Dependencies

- **US1 (P1)**: after Phase 2 — touches only `TrayIconRenderer.java` + its test; independently shippable as the MVP.
- **US2 (P2)**: after US1 — indicator theme-read change.
- **US3 (P3)**: after US2 — degradation guard.
- **⚠️ US2 and US3 MUST NOT run in parallel**: both modify `TrayStatusIndicator.java` + `TrayStatusIndicatorTest.java`.

### Within Each Story

- Implementation before its test extension (T005→T006, T008→T010 pattern)
- Test file updated for compile-breaking signature changes first (T009), then extended with new behavior tests (T010)
- Each task ends with `./gradlew test` green (Constitution Principle IV)

### Parallel Opportunities

- **Phase 6**: T016 and T017 are independent verification tasks — parallelizable
- **Phase 2**: none — T002's signature precedes T003/T004 call-site updates
- Across stories: none in practice (US1 → US2 → US3 sequential by dependency and file overlap)

---

## Parallel Execution Examples

### Foundational

```text
T002 render(Theme, TimerState, double, int) signature
  ├─► T003 TrayIconRendererTest.java updated to 4-arg seam
  └─► T004 TrayStatusIndicator.java call sites pass fresh angle
```

### Polish

```text
T016 FR-008 diff review ─┐
                         ├─► T018 final gate
T017 FR-010 structural ──┘
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1 Setup → Phase 2 Foundational (seam change, zero behavior change)
2. Phase 3 Story 1 → validate the countdown animates live in the status area
3. STOP HERE: a working animated icon (static resting states, no-drift by construction) is shippable on its own

### Incremental Delivery

1. Setup + Foundational → seam ready, suite green, no observable change
2. Story 1 → live animation (both themes' geometry, pause badge) → MVP demo
3. Story 2 → live theme read → mid-run theme switching works (FR-003)
4. Story 3 → degradation guard + robustness verification
5. Phase 6 → preservation + structural guarantees + final gate

### Commit Strategy

- One commit per task group (Constitution Principle II): `refactor(tray): four-arg renderer seam`, `feat(tray): animated pairing/pause icon`, `fix(tray): live theme read for mid-run switches`, `feat(tray): guarded icon refresh`, `docs(spec): 008 tasks`
- Spec artifacts land in a single `docs(spec): 008-tray-icon-animation` commit on the feature branch (they are already complete)
- Intended branch: `008-tray-icon-animation` (created at T001; artifacts currently uncommitted on `main`)

### Notes

- [P] = different files, no dependency (parallel-safe)
- [US1]/[US2]/[US3] = the user story being advanced
- Cadence: zero new scheduling — the animation rides the existing tick → `panel.repaint` → `TrayRepaintHook` → `onStateChanged()` push path (research R2, contract C6); ENDED stops ticks by themselves
- Drift-freedom is structural: every refresh re-reads `(theme, state, angle, size)` from live sources — there is no icon state for drift to accumulate in (research R9, C8 I2)
- The Swiss hand's icon-scale simplification (round-capped line ≤ 0.30·size) is the only intentional deviation from the window's geometry — documented in contract C3 so it is not "fixed" later
- Warning colors stay a window presentation; the icon keeps one fixed lightened glyph color per theme (research R3, C3)
- `Theme` implementations are never reused for icon drawing — geometry is re-derived in the renderer (007 R2, C3 I4)
