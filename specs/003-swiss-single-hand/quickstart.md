# Quickstart: Validation Guide

**Feature**: 003-swiss-single-hand | **Date**: 2026-12-14

Runnable scenarios proving the single-moving-hand feature works
end-to-end. References: [data-model.md](data-model.md) (DM1–DM4),
[contracts/swiss-single-hand.md](contracts/swiss-single-hand.md)
(CS1–CS7), [research.md](research.md) (R1–R6).

## Prerequisites

- JDK 25 toolchain via the committed Gradle wrapper (`./gradlew` —
  self-sufficient, Constitution V).
- For the visual scenarios (Q4–Q6): a display (e.g. `DISPLAY=:0`).
- Headless Linux is sufficient for Q1–Q3 and Q7.

## Q1 — Build + test gate (CS1–CS4, CS6)

```bash
./gradlew clean build
```

**Expected**: BUILD SUCCESSFUL. The suite includes:

- the **frozen** `TimerPanelTest` recorded draw-call log passing unchanged
  (CS4 — Classic freeze);
- the extended `SwissThemeTest`: hand draw-sequence events at idle and
  counting across 400×400 / wide / tall bounds (exactly one shadow-fill +
  one hand-fill per frame — CS1), idle hand-at-12-o'clock pixel probe and
  mid-countdown position probe on a real `BufferedImage` (CS2/CS3), and the
  never-throws matrix (CS6).

## Q2 — Sprite has no hands (CS1, R1)

```bash
java tools/sprite/GenerateSwissSpriteMaster.java build/swiss-watch-dial.png
java tools/sprite/ProbeSwissSprite.java build/swiss-watch-dial.png
```

**Expected**: generator exits 0; probe reports **PASS** on every check,
including the no-hand probes (former 10:10 hand axes show dial/texture
color, not hand steel) and the retained center cap. The regenerated PNG is
then installed over
`src/main/resources/de/itoast/pairingtimer/theme/swiss/watch-dial.png`
(same path — CS5/CS7 fallback and packaging untouched).

## Q3 — Hand tracks the angle headlessly (CS2, CS3)

Covered by Q1's `SwissThemeTest` `BufferedImage` probes; to inspect
intermediate frames directly, render one-off previews headlessly (same
fake-`AngleTimer` pattern as the tests) and check the hand pixels:

**Expected**: at `angle = 0` the hand pixels sit on the vertical axis above
the dial center (12 o'clock); at `angle = 90` on the horizontal axis right
of center (3 o'clock); at `angle = 270` left of center (9 o'clock) — DM1
mapping (`angle − 90`), clockwise sweep.

## Q4 — Live single moving hand (SC-001, SC-002, SC-003 — user eyes)

```bash
./gradlew jar
DISPLAY=:0 java -jar build/libs/PairingTimer.jar 30 10 4 5
```

Select **Theme → Swiss**, start the timer.

**Expected** (user confirms): exactly **one** hand on the dial in every
state; it ticks forward once per second (quartz tick, R4), one revolution
per 30 s session; no static hands remain; the bezel ring and the lower-dial
readout behave as before; the watch still looks like a Swiss wristwatch.

## Q5 — Resize behavior (FR-005, CS6 — user eyes)

During a countdown (Q4), resize the window wide, then tall.

**Expected**: the hand stays centered on and aligned with the dial at every
aspect ratio; legible at the smallest size.

## Q6 — Non-regression of 002 behavior (CS4, CS5 — user eyes)

1. Mid-countdown, switch Classic ↔ Swiss: countdown continues without reset.
2. Quit and relaunch: the chosen theme persists; Classic looks identical to
   the previous release.

**Expected**: unchanged from feature 002's validated behavior (T023).

## Q7 — Packaging invariance (CS7)

```bash
jar tf build/libs/PairingTimer.jar | grep -i swiss
git diff --stat HEAD -- build.gradle.kts   # empty
```

**Expected**: sprite bundled at
`de/itoast/pairingtimer/theme/swiss/watch-dial.png`; no `tools/` entries in
the jar; `build.gradle.kts` unchanged; zero new runtime dependencies.

## Outcome mapping

| Scenario | Proves | Verified by |
|---|---|---|
| Q1 | CS1, CS2, CS3, CS4, CS6 | automated (build gate) |
| Q2 | CS1 (asset side), R1 | automated (probe harness) |
| Q3 | CS2, CS3 | automated (pixel probes) |
| Q4 | SC-001, SC-002, SC-003 | user (display) |
| Q5 | FR-005, CS6 | user (display) |
| Q6 | CS4, CS5 | user (display) + 002 evidence |
| Q7 | CS7 | automated |