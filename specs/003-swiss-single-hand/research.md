# Phase 0 Research: Swiss Watch Single Moving Hand

**Feature**: 003-swiss-single-hand | **Date**: 2026-12-14
**Input**: spec.md + Technical Context from plan.md

No NEEDS CLARIFICATION items remain from the specification; every open
question below was resolved against the existing codebase (feature 002
artifacts, `SwissTheme`, the sprite generator) and JDK-built-in APIs
(zero-runtime-dependency constraint, Constitution II).

## R1 — Getting a hands-free watch face: regenerate the master sprite

- **Decision**: Regenerate the master watch-dial PNG from the existing
  procedural generator with **all static hands removed** (hour/minute
  dauphines at 10:10, blued seconds hand, and their drop shadows), while
  keeping everything else pixel-identical — case, bezel, rehaut, sunray
  dial, minute track, applied indices, lugs, strap stubs, crown, crystal
  highlights — and **retaining the polished center cap** so the single live
  hand has a realistic pivot. The new PNG replaces the asset at the same
  classpath path
  (`/de/itoast/pairingtimer/theme/swiss/watch-dial.png`), so the 002
  availability probe (missing/corrupt → theme unavailable → Classic
  fallback) is unchanged.
- **Rationale**: The generator is the single source of truth for the asset
  (002 T018); removing the `drawHands`/`drawHandShadow`/`drawSecondsHand`
  calls is a one-line change with zero risk to the rest of the dial. The
  center cap without hands is exactly how a real watch looks mid-service
  and gives the moving hand a natural mounting point.
- **Alternatives considered**:
  - *Erase/mask the hands from the existing PNG* — rejected: the hands sit
    on top of the sunray texture with soft shadows; inpainting would leave
    smudges, and it forks the asset away from its generator (loss of
    reproducibility).
  - *Keep the static hands and draw the live hand on top* — rejected:
    violates FR-001/FR-003 (more than one hand visible) outright.
  - *Generate a second "hands-free" sprite and choose at runtime* —
    rejected: unnecessary complexity (Constitution I); there is no use
    case for the hands variant anymore.

## R2 — The live hand: a Java2D overlay in `SwissTheme`

- **Decision**: Add a private `drawHand(Graphics2D g, AngleTimer timer,
  Rectangle square)` layer to `SwissTheme.draw`, inserted between the sprite
  (layer 2) and the bezel ring (layer 3). Per frame it draws: (1) a soft
  offset shadow (light from upper-left, matching the sprite's lighting),
  (2) one tapered dauphine-style hand as a filled polygon computed from the
  square geometry, and (3) relies on the sprite's retained center cap for
  the pivot. Geometry is expressed as ratios of `square.width` (hand tip at
  ≈ 0.28·side; the dial radius is 326/1024 ≈ 0.3184·side, so the tip stays
  inside the printed minute track), keeping the hand centered, scaled, and
  aligned at every window aspect (002 T019 geometry rules). Color: a
  constant dark blued-steel tone contrasting the light silver dial, with a
  lighter facet edge; **no** warning-color flashing on the hand — the ring
  and readout already carry the ≤10 s warning semantics (spec edge case).
- **Rationale**: Consistent with the existing overlay pattern (the ring is
  already a Java2D overlay reading the timer read-only); a filled polygon
  is deterministic and cheap, and it produces an exact draw sequence that
  the fake-`Graphics2D` test pattern can assert (Constitution IV).
- **Alternatives considered**:
  - *Color the hand via `determineColorAccordingToRemainingTime`* —
    rejected: the hand would flash red/gray every second in the warning
    phase; noisy, and the spec only requires existing warning behavior to
    be unaffected (it lives on the ring/readout).
  - *Pre-rendered hand sprite rotated per frame (`AffineTransform` +
    `drawImage`)* — rejected: extra asset, resampling artifacts at small
    sizes, and a less assertable draw sequence than a computed polygon.
  - *Draw the hand into the sprite and animate the sprite* — rejected:
    would require re-encoding a PNG per tick; absurd cost for a 1 Hz timer.

## R3 — Angle mapping: 12 o'clock at rest, clockwise one revolution per session

- **Decision**: The hand's Java2D angle is `timer.getAngle() − 90°`. At
  idle (`angle = 0`) the hand points to −90° = **12 o'clock** (spec
  assumption). As the session progresses `angle` grows (PairingTimer adds
  360/seconds per tick), so the hand sweeps **clockwise**, completing
  exactly one revolution per session and returning to 12 o'clock when the
  session resets (`angle` 360 → 0) — no visible jump. The mapping is a
  pure, one-to-one function of `getAngle()` (FR-002, FR-004); the timer is
  never mutated (002 D1 purity).
- **Rationale / noted tension**: The Classic pie and the current bezel ring
  use Java2D start 90° with extent −angle — they fill **counterclockwise
  from 6 o'clock** (Java2D: 0° = 3 o'clock, positive = clockwise on screen).
  Tracking the pie's leading edge exactly (`90 − angle`) would make the
  hand sweep counterclockwise and rest at 6 o'clock — like a broken watch,
  and against the spec's 12-o'clock rest assumption. A watch hand that
  sweeps clockwise from 12 is what users expect from a Swiss wristwatch;
  the FR-002 operative clause — position corresponds one-to-one with
  remaining time — is preserved, and the direction follows watch convention.
  The ring keeps the frozen 002 semantics untouched (contract CS4/CS5).
  Note the hand and the ring's leading edge coincide at 3 and 9 o'clock and
  mirror about the 3–9 axis otherwise; visually this reads fine because the
  ring sits on the bezel and the hand on the dial.
- **Alternatives considered**:
  - *Track the pie's leading edge (`90 − angle`)* — rejected: counterclockwise
    watch hand, 6-o'clock rest, contradicts spec assumption and watch convention.
  - *Hand indicates remaining (not elapsed) time, counterclockwise* —
    rejected: non-standard for watches; users read elapsed sweep.
  - *Add a −90° offset but keep counterclockwise* — rejected: same broken-watch
    problem.

## R4 — Motion cadence: inherit the existing 1 Hz repaint, no animation timer

- **Decision**: The hand updates on every existing repaint — `PairingTimer`
  ticks at 1000 ms and repaints, so the hand advances 360/seconds degrees
  per second: a **quartz tick**. No new `javax.swing.Timer`, no frame
  interpolation, no extra threads.
- **Rationale**: The timer's state itself only changes at 1 Hz; a smoother
  hand would display positions the timer never had, at the cost of a new
  animation loop that must handle pause/resume/cancel correctly (complexity
  against Constitution I, battery cost, and a new failure mode). 1 Hz
  stepping is exactly how a real quartz watch moves, which suits the Swiss
  presentation. FR-006's "no jumps, freezes, or visible stutter relative to
  the existing rendering cadence" is satisfied: the hand moves on every
  repaint, matching the ring's current behavior.
- **Alternatives considered**:
  - *60 fps interpolation timer* — rejected as above; would also need
    pause/resume plumbing through `AngleTimer` (interface change, frozen
    surface).
  - *Accelerometer/smooth easing on session start* — rejected: decoration
    beyond the single purpose (Constitution I).

## R5 — Asset pipeline: commit the generator and probes under `tools/sprite/`

- **Decision**: Move the 002 generator (`/tmp/opencode/GenerateSwissSpriteMaster.java`)
  into the repo at `tools/sprite/GenerateSwissSpriteMaster.java`, remove the
  hand-drawing calls, and commit the pixel-probe harness as
  `tools/sprite/ProbeSwissSprite.java` (extended with **no-hand probes**:
  pixels on the former 10:10 hand axes must now show dial/texture color,
  not hand steel; center-cap probe stays). Both are single-file programs
  run with `java tools/sprite/X.java <out>` — **not** a Gradle source set,
  not shipped in the jar, not a runtime dependency.
- **Rationale**: The 002 feature notes already had to record that the
  generator lived in `/tmp` and is lost — unacceptable for an asset this
  feature modifies. `tools/` keeps dev tooling out of `src/` and the build
  (Constitution II/V untouched); the probes are the executable proof for
  CS1's "sprite contains no hands".
- **Alternatives considered**:
  - *Keep the generator in /tmp* — rejected: reproducibility loss (the
    exact problem 002 hit).
  - *Add a Gradle task/source set for the generator* — rejected: build
    complexity for a dev-only tool; single-file `java` execution is enough
    (Constitution I).

## R6 — Test strategy: sequence assertions + pixel probes, Classic frozen

- **Decision**:
  1. Extend `SwissThemeTest` (fake-`Graphics2D` pattern from
     `TimerPanelTest`): the expected draw sequence gains the hand events
     (shadow fill + hand fill with coordinates computed from the square)
     at idle and counting states, across 400×400, wide, and tall bounds —
     proving exactly one hand is drawn per frame and its position tracks
     the angle (FR-001, FR-002, FR-005).
  2. Add real-`BufferedImage` probes: at idle, pixels on the vertical axis
     **above** the dial center show hand color while the symmetric pixels
     below show dial color (hand rests at 12 o'clock, US1/FR-004); at a
     mid-countdown angle the hand appears along the expected ray.
  3. Sprite-side proof via `tools/sprite/ProbeSwissSprite.java` no-hand
     probes (R5) — run as part of validation, results recorded in the
     quickstart.
  4. Frozen gates unchanged: `TimerPanelTest` recorded draw-call log must
     pass untouched (FR-007/CS4); full suite green (`./gradlew clean build`).
- **Rationale**: Same proven pattern as 002 T020; "exactly one hand" is
  structural (one call site, one pair of fills) and the sequence assertion
  makes any regression (extra hand, missing hand, wrong rest position) fail
  the build headlessly.
- **Alternatives considered**:
  - *Visual-only verification* — rejected: Constitution IV requires a
    headless-testable core; user confirmation remains for the qualitative
    SCs (recognition, legibility) via quickstart.