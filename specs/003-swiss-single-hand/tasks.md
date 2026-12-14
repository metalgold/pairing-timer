---

description: "Task list for the single moving watch hand feature (003-swiss-single-hand)"
---

# Tasks: Swiss Watch Single Moving Hand

**Input**: Design documents from `/specs/003-swiss-single-hand/`

**Prerequisites**: plan.md (required), spec.md (required — user stories P1–P3), research.md (R1–R6), data-model.md (DM1–DM4), contracts/swiss-single-hand.md (CS1–CS7), quickstart.md (Q1–Q7)

**Tests**: Test tasks ARE included — the feature plan's project structure and quickstart Q1 gate explicitly require the extended `SwissThemeTest` (draw-sequence + `BufferedImage` pixel probes) and the `tools/sprite/ProbeSwissSprite.java` no-hand probes as the executable proofs of CS1–CS3/CS6, plus the existing `TimerPanelTest` recorded draw-call log as the Classic-freeze gate (CS4). Java note: a test file must compile against its class under test, so test tasks are listed after the implementation they cover and carry an explicit "(after Txxx)" prerequisite.

**Organization**: Tasks are grouped by user story (spec.md: US1 Single hand tracks the countdown P1, US2 Clutter-free legible watch P2, US3 Nothing else changes P3) so each story can be implemented, tested, and delivered independently.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: US1 / US2 / US3 — user story phase tasks only (Setup, Foundational, Polish have no story label)
- Exact file paths are included in every description

## Path Conventions

Single Gradle module at repository root: `src/main/java/de/itoast/pairingtimer/`, `src/main/resources/de/itoast/pairingtimer/`, `src/test/java/de/itoast/pairingtimer/` (per plan.md Project Structure). This feature adds one new dev-only directory `tools/sprite/` (data-model.md DM4 — not a Gradle source set, not shipped, not a runtime dependency).

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Bring the 002 sprite tooling into the repo so the asset this feature modifies stays reproducible (research R5, data-model.md DM4). The 002 generator lived in `/tmp` and is lost on reboot — unacceptable for an asset 003 changes.

- [X] T001 Create `tools/sprite/` and commit the dev-only tooling: copy `/tmp/opencode/GenerateSwissSpriteMaster.java` → `tools/sprite/GenerateSwissSpriteMaster.java` and `/tmp/opencode/ProbeMaster.java` → `tools/sprite/ProbeSwissSprite.java` (class name `ProbeSwissSprite`, unmodified copies for now). Confirm both run as single-file programs (`java tools/sprite/GenerateSwissSpriteMaster.java /tmp/opencode/check.png`; `java tools/sprite/ProbeSwissSprite.java <png>`) and that `./gradlew test` stays green (nothing in the build references `tools/`). No `src/` file is touched.

**Checkpoint**: Generator and probe harness exist in-repo and execute; build unaffected.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: The hands-free watch-face asset. Every user story renders on top of this sprite, so it MUST be complete before any story work. FR-003 (no static hands) is a property of the asset.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete.

- [X] T002 Regenerate the master sprite without hands per research R1 and data-model.md DM2: in `tools/sprite/GenerateSwissSpriteMaster.java`, remove the static-hand drawing (the `drawHands(g)` call and the hour/minute/seconds hand rendering it invokes: `drawHandShadow`, `drawSecondsHand`, `handShape`), but **retain `drawCenterCap`** — the polished center cap is the live hand's pivot (DM1). Everything else (case, bezel, rehaut, sunray dial, minute track, indices, lugs, strap stubs, crown, crystal highlights) must stay pixel-identical. Run `java tools/sprite/GenerateSwissSpriteMaster.java <out.png>` and install the result over `src/main/resources/de/itoast/pairingtimer/theme/swiss/watch-dial.png` (same classpath path — CS5/CS7 fallback and packaging untouched).
- [X] T003 (after T002) Extend `tools/sprite/ProbeSwissSprite.java` with the no-hand and invariant probes per data-model.md DM2 and research R5: (a) pixels on the former 10:10 hand axes show dial/texture color, not hand steel; (b) the seconds-hand position (45 s / 9 o'clock axis) shows dial color; (c) the center cap is still present at the dial center; (d) bezel/dial radii unchanged (334..390 / 326 of 1024) so the 002 ring geometry and the DM1 hand-tip ratio stay valid. Run against the regenerated sprite; every check must report PASS (executable proof of CS1's asset side and quickstart Q2).

**Checkpoint**: Sprite in `src/main/resources/.../watch-dial.png` contains no hands, keeps its center cap and all other dial geometry; probe harness PASSes; `./gradlew test` green (002 availability probe still finds the asset). User story work can now begin.

---

## Phase 3: User Story 1 - The single hand tracks the countdown (Priority: P1) 🎯 MVP

**Goal** (spec US1): Exactly one hand on the Swiss dial in every state — idle, counting down, paused, warning (FR-001, FR-003); its position is a pure, one-to-one function of the timer's remaining time (FR-002), resting at 12 o'clock when idle (FR-004), sweeping clockwise one revolution per session on the existing 1 Hz cadence (FR-006, research R3/R4). Covers spec edge cases "Timer at full remaining time", "Very short countdowns", and "Warning phase".

**Independent Test** (spec US1 + quickstart Q1/Q3/Q4): `./gradlew test` green with the extended `SwissThemeTest`; live app on `DISPLAY=:0` with Swiss theme shows exactly one hand ticking once per second, one revolution per session, resting at 12 o'clock when idle, holding position while paused, returning to 12 without a jump at session reset.

### Implementation for User Story 1

- [X] T004 Implement the live hand per data-model.md DM1 (Watch hand) and contracts CS1–CS3 in `src/main/java/de/itoast/pairingtimer/theme/SwissTheme.java`: add a private `drawHand(Graphics2D g, AngleTimer timer, Rectangle square)` layer called from `draw` between the sprite layer and the bezel ring — exactly one call site, so exactly one hand per frame (FR-001, CS1). Constraints (canonical source: data-model.md DM1 — cite, do not restate): angle source `timer.getAngle()` read-only, Java2D degrees = `angle − 90` (rest at 12 o'clock, clockwise sweep, one revolution per session); tip radius ≈ 0.28 · `square.width` (inside the printed minute track); all geometry as ratios of `square.width` (centered/scaled at every aspect); shape = tapered dauphine-style filled polygon + offset soft shadow (light from upper-left, matching the sprite); color = constant dark blued steel with a lighter facet edge — **no** warning-color flashing on the hand (warning semantics stay on ring/readout). MUST NOT mutate the timer or any state (CS2, 002 D1 purity). No new class, no new thread, no animation timer (research R2/R4).
- [X] T005 (after T004) [US1] Extend `src/test/java/de/itoast/pairingtimer/theme/SwissThemeTest.java` with hand draw-sequence assertions using the existing fake-`Graphics2D` pattern from `TimerPanelTest`: at idle and at counting states, across 400×400, wide, and tall bounds, the expected sequence gains exactly one shadow-fill + one hand-fill per frame with coordinates computed from the square geometry (FR-001, FR-005, CS1, CS6); keep the never-throws/readout matrix from 002 T020 passing. Also assert the timer is never mutated during draw (CS2).
- [X] T006 (after T005) [US1] Add `BufferedImage` pixel probes to `src/test/java/de/itoast/pairingtimer/theme/SwissThemeTest.java` proving the DM1 angle mapping headlessly (CS2, CS3, quickstart Q3): at `angle = 0` hand pixels sit on the vertical axis **above** the dial center (12 o'clock) while the symmetric pixels below show dial color (FR-004); at `angle = 90` hand pixels lie right of center (3 o'clock); at `angle = 270` left of center (9 o'clock); at a mid-countdown angle the hand appears along the expected ray.
- [X] T007 [US1] Run the full gate `./gradlew clean build`: the extended `src/test/java/de/itoast/pairingtimer/theme/SwissThemeTest.java` passes and the **frozen** `src/test/java/de/itoast/pairingtimer/TimerPanelTest.java` recorded draw-call log passes **unchanged** (CS4 — Classic freeze is not touched by this phase). Commit the hand overlay + tests.

**Checkpoint**: US1 fully functional — exactly one timer-driven hand at every state, headlessly proven; MVP demo-able via quickstart Q4.

---

## Phase 4: User Story 2 - A clutter-free, legible Swiss watch (Priority: P2)

**Goal** (spec US2): The watch face stays a realistic Swiss wristwatch with a single clean, legible hand at every window size (FR-005, FR-009; SC-001, SC-003, SC-004). Covers spec edge case "Window resized during countdown".

**Independent Test** (spec US2 + quickstart Q4/Q5): smallest-size and resize probes in `SwissThemeTest` pass; on a display, reviewers count exactly one hand in every state, still recognize the watch as a Swiss wristwatch, and confirm the hand stays centered/aligned and legible at square, wide, and tall shapes.

### Implementation for User Story 2

- [X] T008 (after T006) [US2] Add legibility and alignment probes to `src/test/java/de/itoast/pairingtimer/theme/SwissThemeTest.java`: (a) contrast probe — at the smallest supported square size the hand's rendered pixels differ clearly from the dial pixels along the hand ray (FR-005, SC-004, CS6); (b) resize-alignment probe — at wide and tall bounds the hand's pivot pixels coincide with the dial center and the hand stays along the expected ray (FR-005, US2 acceptance 3). Both headless per Constitution IV.
- [X] T009 [US2] User-confirmed visual validation on `DISPLAY=:0` (quickstart Q4/Q5, results recorded): `./gradlew jar` then `DISPLAY=:0 java -jar build/libs/PairingTimer.jar 30 10 4 5`, Theme → Swiss, start countdown — confirm exactly one hand in every state (SC-001), Swiss-wristwatch recognition maintained vs. the previous release (SC-003), hand legible at the smallest size (SC-004), and hand stays centered/aligned while resizing wide/tall mid-countdown. Record confirmations in the commit message or feature notes.
  - Confirmed 2026-12-14 by the user ("T009 alles gut"): Q4 and Q5 all pass — one hand per state, Swiss recognition, legibility at 400×400, resize alignment.

**Checkpoint**: US2 validated — clean, legible, recognizable Swiss watch; hand geometry proven at all sizes.

---

## Phase 5: User Story 3 - Nothing else changes (Priority: P3)

**Goal** (spec US3): Classic theme pixel-identical (FR-007, SC-005); theme menu, persistence, non-interruptive mid-session switching, bezel ring, and remaining-time readout behave exactly as after 002 (FR-008, CS4, CS5, SC-006); packaging invariant (CS7).

**Independent Test** (spec US3 + quickstart Q6/Q7): frozen `TimerPanelTest` log passes unchanged; existing 002 suite green; jar contains the sprite at its classpath path and no `tools/` entries; `build.gradle.kts` diff empty; on a display, mid-session switching does not reset the countdown and the persisted theme survives restart.

### Verification for User Story 3

- [X] T010 [US3] Automated non-regression gate (quickstart Q1/Q7): `./gradlew clean build` with the `TimerPanelTest` recorded draw-call log **unmodified on disk** (`git diff --exit-code src/test/java/de/itoast/pairingtimer/TimerPanelTest.java` must be empty — CS4); run `jar tf build/libs/PairingTimer.jar | grep -i swiss` (sprite bundled at `de/itoast/pairingtimer/theme/swiss/watch-dial.png`, no `tools/` entries — CS7); `git diff --exit-code build.gradle.kts` (empty — zero build/dependency change, CS7). Any failure here blocks the feature.
- [ ] T011 (after T010) [US3] User-confirmed behavioral validation on `DISPLAY=:0` (quickstart Q6, results recorded): (a) mid-countdown switch Classic ↔ Swiss — countdown continues without reset or interruption (SC-006); (b) quit and relaunch — chosen theme persists, startup/menu/readout behave as before (FR-008); (c) Classic side-by-side vs. previous release — visually unchanged (SC-005).

**Checkpoint**: All three stories complete; 002 behavior provably non-regressed.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Final validation and documentation across stories.

- [ ] T012 Run the full quickstart validation (Q1–Q7 of `specs/003-swiss-single-hand/quickstart.md`) and record outcomes in the outcome-mapping table; fix anything red before committing.
- [ ] T013 Write `specs/003-swiss-single-hand/feature-notes.md` following the 002 pattern (deviations from plan, resolved tensions — notably R3's clockwise-from-12 decision vs. the pie's counterclockwise fill, commit chain), then commit the feature complete.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately.
- **Foundational (Phase 2)**: Depends on Setup (T001) — T002→T003 sequential (probe runs against the regenerated sprite). **BLOCKS all user stories.**
- **User Story 1 (Phase 3)**: Depends on Foundational — renders on the hands-free sprite.
- **User Story 2 (Phase 4)**: Depends on US1 implementation (T004) and its probes (T006) — legibility/alignment tests extend the same test file; US2 acceptance still validated independently of US3.
- **User Story 3 (Phase 5)**: Depends on US1 completion (the freeze/non-regression gates only make sense with the hand in place).
- **Polish (Phase 6)**: Depends on all user stories complete.

### User Story Dependencies

- **US1 (P1)**: After Foundational. No dependencies on other stories.
- **US2 (P2)**: After US1's hand overlay + base probes exist (same test file); otherwise independently testable.
- **US3 (P3)**: After US1; verification-only, adds no production code.

### Within Each User Story

- Implementation before its tests (Java compile constraint; tests listed after with "(after Txxx)").
- Automated proof before user-confirmed visual validation.
- Story complete (checkpoint) before moving to the next priority.

### Parallel Opportunities

- T003 authoring could start while T002's regeneration finishes, but its PASS run requires T002's output — kept sequential for a clean executable proof.
- T010 and T011 are independent of each other (automated gate vs. display validation) but T011 is gated on T010 passing, per CS4-blocking semantics.
- Across stories: none — US1→US2→US3 share `SwissThemeTest.java`/`SwissTheme.java` and the freeze gates; sequential execution is the safe default for a single implementer.

---

## Parallel Example: after Foundational

```bash
# US1 is the only story with production-code work; US2/US3 extend or verify it.
# If two developers were available, they could still NOT parallelize US1+US2
# (shared file src/test/java/de/itoast/pairingtimer/theme/SwissThemeTest.java),
# so the realistic parallel split is only within a story:

# Within US1, after T004:
Task: "Draw-sequence assertions in src/test/.../SwissThemeTest.java"        # T005
# then sequentially:
Task: "BufferedImage angle probes in src/test/.../SwissThemeTest.java"     # T006 (same file)
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup (T001).
2. Complete Phase 2: Foundational (T002–T003) — CRITICAL, blocks all stories.
3. Complete Phase 3: User Story 1 (T004–T007).
4. **STOP and VALIDATE**: quickstart Q1/Q3/Q4 — one moving hand, headlessly proven and visually demo-able.
5. Demo if ready.

### Incremental Delivery

1. Setup + Foundational → hands-free sprite ready.
2. Add US1 → single moving hand → MVP demo.
3. Add US2 → legibility/recognizability validated → polished demo.
4. Add US3 → non-regression proven → shippable.
5. Polish → quickstart recorded, feature notes, commit.

---

## Notes

- [P] tasks = different files, no dependencies on incomplete tasks.
- [Story] label maps task to its user story for traceability.
- Data-model constraints live canonically in `data-model.md` (DM1 Watch hand fields, DM2 sprite invariants, DM3 read-only timer state, DM4 tooling); implementing tasks cite `data-model.md DMn` instead of restating them. Task-specific narrowing (e.g., T004's "no warning flashing on the hand") is called out explicitly and does not contradict the canonical rule.
- The `TimerPanelTest` recorded draw-call log is the frozen Classic pixel-identity gate — it must never be edited in this feature.
- Commit after each task or logical group; stop at any checkpoint to validate independently.
- Avoid: editing `PiePainter`, `ClassicTheme`, `TimerPanel`, `ThemeCatalog`, `ThemeSettings`, menu wiring, `build.gradle.kts`, or the `AngleTimer` interface (frozen — CS4/CS7).