# Contracts: Swiss Watch Single Moving Hand

**Feature**: 003-swiss-single-hand | **Date**: 2026-12-14

User-facing and contributor-facing guarantees for this feature. "Pre" =
behavior after feature 002; "Post" = behavior after this feature. The 002
contracts (menu, Classic freeze, persistence, switching, fallback,
packaging) MUST NOT regress. References: [data-model.md](../data-model.md)
(DM1–DM4), [research.md](../research.md) (R1–R6), [spec.md](../spec.md)
(FR-001..FR-009).

## CS1 — Exactly one hand (FR-001, FR-003, SC-001)

- **Pre**: the watch-face sprite depicts three static hands (dauphine
  hour/minute at 10:10, blued seconds); no live hand exists.
- **Post**: the sprite depicts **no hands** (center cap retained); the
  rendered Swiss theme shows **exactly one hand** in every state (idle,
  countdown, paused, warning) and every window shape.
- **Regression guard**: `SwissThemeTest` draw-sequence assertions prove one
  shadow-fill + one hand-fill per frame; `tools/sprite/ProbeSwissSprite.java`
  no-hand probes prove the asset contains no hand pixels.

## CS2 — Hand is timer-driven and read-only (FR-002, 002 D1 purity)

- **Post**: the hand's position is a pure function of
  `AngleTimer.getAngle()` (Java2D degrees = `angle − 90`, DM1). The theme
  MUST NOT mutate the timer or any other state during rendering.
- **Regression guard**: existing purity tests/contracts of 002 unchanged;
  no `AngleTimer` interface change.

## CS3 — Rest position and sweep (FR-004, US1, SC-002)

- **Post**: idle/stopped → hand rests at 12 o'clock; countdown → hand sweeps
  **clockwise**, exactly one revolution per session (360/seconds degrees per
  1 Hz tick — quartz tick, R4); session reset (360→0) shows no visible jump;
  paused → hand holds position. Position corresponds one-to-one with
  remaining time.
- **Note**: direction deliberately follows watch convention (clockwise from
  12), not the Classic pie's counterclockwise-from-6 fill — see R3 for the
  resolved tension; the ring keeps its frozen 002 semantics (CS5).

## CS4 — Classic freeze (FR-007, SC-005)

- **Pre/Post**: identical. With the Classic theme active, output is
  unchanged; the executable proof is the existing `TimerPanelTest` recorded
  draw-call log passing **unchanged**. `PiePainter` stays untouched.

## CS5 — Fallback and existing Swiss behavior (FR-008, FR-009, 002 C6/C4)

- **Post**: missing/corrupt sprite → Swiss theme unavailable → Classic
  resolved (unchanged). Theme menu, persisted choice with Classic fallback,
  non-interruptive mid-session switching, bezel ring, and remaining-time
  readout behave exactly as after 002. The watch still reads as a Swiss
  wristwatch (case/dial/styling preserved; only hands changed) (SC-003).

## CS6 — Legibility at every size (FR-005, SC-004)

- **Post**: all hand geometry is ratios of the centered square, so the hand
  is centered, scaled, and aligned at 400×400, wide, and tall windows; the
  hand contrasts clearly with the light dial at the smallest supported size.
- **Regression guard**: `SwissThemeTest` never-throws/sequence matrix over
  readouts and bounds (002 T020 pattern) extended with hand events.

## CS7 — Packaging invariance (Constitution II/V, 002 C7)

- **Post**: the regenerated sprite keeps its classpath path inside
  `PairingTimer.jar` (`de/itoast/pairingtimer/theme/swiss/watch-dial.png`);
  `build.gradle.kts` unchanged; zero new runtime dependencies; app launches
  zero-arg on all three distributions. `tools/sprite/` is dev-only and not
  shipped.