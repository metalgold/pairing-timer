# Feature Specification: Swiss Watch Single Moving Hand

**Feature Branch**: `003-swiss-single-hand`

**Created**: 2026-12-14

**Status**: Draft

**Input**: User description: "die swiss uhr soll nur einen zeiger haben, der sich bewegt" (the Swiss watch should have only one hand, and that hand must move)

## User Scenarios & Testing *(mandatory)*

### User Story 1 - The single hand tracks the countdown (Priority: P1)

As a user running a pairing session with the Swiss theme active, I want the
watch face to show exactly one hand that moves with the remaining time, so
that I can read the progress of the session from the watch alone, at a
glance, without parsing numbers.

**Why this priority**: This is the core of the request. A single hand that
follows the timer is both the simplification ("only one hand") and the
behavior ("that moves") the user asked for. Without it the feature has no
value.

**Independent Test**: Can be fully tested by launching the app with the Swiss
theme, starting a countdown, and observing that exactly one hand is visible
on the watch face and that its position advances continuously in step with
the remaining time — delivering a readable-at-a-glance progress indicator
even before any other refinement.

**Acceptance Scenarios**:

1. **Given** the Swiss theme is active and the timer is idle, **when** the
   window is displayed, **then** the watch face shows exactly one hand at a
   defined resting position, and no other hand is visible anywhere on the
   dial.
2. **Given** the timer is counting down, **when** remaining time decreases,
   **then** the single hand moves continuously, and at every moment its
   position corresponds to the remaining time using the same progress
   semantics as the Classic display.
3. **Given** a countdown has completed or been reset and a new countdown
   starts, **when** the new countdown runs, **then** the hand starts again
   from the resting position and tracks the new remaining time.
4. **Given** the timer is paused, **when** the pause is active, **then** the
   hand holds its current position (it does not move while the timer is
   paused), consistent with the paused timer state.

---

### User Story 2 - A clutter-free, legible Swiss watch (Priority: P2)

As a user, I want the watch face to remain a realistic Swiss wristwatch but
with a single clean hand, so that the display is uncluttered and the moving
hand is easy to follow against the dial at any window size.

**Why this priority**: The simplification only delivers value if the result
still reads as a Swiss wristwatch and the hand stays legible; otherwise the
change is a regression in recognizability and usability.

**Independent Test**: Can be tested by showing the Swiss theme to reviewers
and by resizing the window: reviewers confirm the watch still looks like a
Swiss wristwatch, and the single hand is clearly visible against the dial at
the smallest and largest supported window shapes (square, wide, tall).

**Acceptance Scenarios**:

1. **Given** the Swiss theme is active at any supported window shape,
   **when** the watch is rendered, **then** exactly one hand is visible and
   it contrasts clearly with the dial (readable at the smallest supported
   window size).
2. **Given** a reviewer familiar with wristwatches, **when** they look at
   the Swiss theme, **then** they still recognize it as a Swiss wristwatch
   (recognition maintained versus the previous release).
3. **Given** the window is resized while the timer runs, **when** the layout
   recomputes, **then** the hand remains centered on and aligned with the
   watch face at every aspect ratio.

---

### User Story 3 - Nothing else changes (Priority: P3)

As a maintainer/user of the Classic theme and of the existing Swiss-theme
features, I want this change to touch only the watch hands, so that the
Classic display, the theme menu, persistence, and mid-session switching all
keep behaving exactly as before.

**Why this priority**: Protective constraint rather than new value; it must
hold for the feature to be shippable, but it is verifiable independently of
Stories 1–2.

**Independent Test**: Can be tested by comparing the Classic theme render
against the previous release (must be unchanged) and by exercising theme
switching, restart persistence, and the remaining-time readout with the new
hand in place.

**Acceptance Scenarios**:

1. **Given** the Classic theme, **when** the app is compared with the
   previous release, **then** its display is visually unchanged.
2. **Given** a countdown running in one theme, **when** the user switches
   themes, **then** the countdown continues without reset or interruption
   (unchanged from the previous release).
3. **Given** the Swiss theme, **when** the app restarts with a persisted
   theme choice, **then** startup, menu, and remaining-time readout behave
   exactly as before.

---

### Edge Cases

- **Timer at full remaining time / just started**: the hand is at the
  resting/start position — the full-remaining state must be visually
  distinguishable as "start", not ambiguous with any mid-run position.
- **Very short countdowns** (e.g., a few seconds): the hand still completes
  its full sweep smoothly; it does not jump or freeze.
- **Window resized during countdown**: the hand stays aligned with the dial
  center and scale at every aspect ratio (square, wide, tall).
- **Warning phase (last seconds)**: the hand keeps moving; any existing
  warning-color behavior for the remaining time is unaffected.
- **Watch face artwork missing or corrupt**: the existing fallback behavior
  (fall back to the Classic theme) is unchanged — the single-hand feature
  introduces no new failure mode.
- **Hand rendering cost**: the moving hand must not degrade the existing
  refresh cadence (no visible stutter compared with the current ring
  animation).

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The Swiss theme MUST display exactly one hand on the watch
  face in every state (idle, counting down, paused, warning); no other hand
  may be visible at any time.
- **FR-002**: The single hand MUST be driven solely by the timer's
  remaining-time state, using the same progress semantics as the Classic
  display, so its position corresponds one-to-one with the remaining time.
- **FR-003**: The watch face MUST NOT show any static hands; the only hand
  on the dial is the single moving hand of FR-001.
- **FR-004**: When the timer is idle or stopped, the hand MUST rest at a
  single, well-defined start position, consistent across every launch and
  theme switch.
- **FR-005**: The hand MUST remain clearly visible against the dial at all
  supported window sizes and aspect ratios (sufficient contrast and scaling;
  legible at the smallest supported size).
- **FR-006**: The hand's motion MUST keep pace with the timer's refresh:
  during a countdown it advances continuously, without jumps, freezes, or
  visible stutter relative to the existing rendering cadence.
- **FR-007**: The Classic theme MUST remain visually unchanged (identical to
  the previous release).
- **FR-008**: All existing Swiss-theme behavior MUST remain unchanged
  unless this feature explicitly replaces it: theme menu, persisted theme
  choice with Classic fallback, non-interruptive mid-session switching, and
  the remaining-time readout.
- **FR-009**: The Swiss theme MUST still be recognizable as a Swiss
  wristwatch after the change (the watch case, dial, and overall styling are
  preserved; only the hands change).

### Key Entities *(include if feature involves data)*

- **Watch hand (single)**: the one visible hand on the Swiss dial; its
  position is derived from the timer state; visual style consistent with the
  existing Swiss watch look.
- **Timer state (read-only source)**: the pairing/pause timer's remaining
  time and phase (idle, counting, paused); the sole input for the hand's
  position — the hand never drives or mutates the timer.
- **Watch face artwork**: the dial image of the Swiss theme, now free of
  hands (the hand is a separate, moving element on top of it).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: In every rendered frame of the Swiss theme (idle, counting,
  paused, any window shape), a reviewer counts exactly one hand — 0 frames
  with zero or two-or-more hands during observation.
- **SC-002**: During a live countdown, the hand's position matches the
  remaining time to the eye: a reviewer spot-checking at several moments
  (start, middle, last 10 seconds) finds the hand in the expected position
  each time, with no perceptible lag beyond the existing refresh cadence.
- **SC-003**: Reviewers still recognize the Swiss theme as a Swiss
  wristwatch (recognition maintained versus the previous release, mirroring
  the recognition standard of feature 002).
- **SC-004**: The hand is legible at the smallest supported window size: a
  reviewer confirms it is clearly distinguishable from the dial without
  straining.
- **SC-005**: The Classic theme shows zero visual differences versus the
  previous release (side-by-side comparison in every state).
- **SC-006**: Switching themes mid-countdown still does not reset or pause
  the countdown (unchanged user-confirmed behavior).

## Assumptions

- "Der sich bewegt" (that moves) means the hand follows the timer's
  countdown progress — the same progression the Classic pie and the current
  Swiss ring overlay use. This app is a pairing timer, not a wall clock, so
  the hand is not a real-time clock hand (no hour/minute/seconds
  timekeeping).
- "Nur einen Zeiger" (only one hand) replaces the static hands currently
  depicted in the watch face artwork; the face is adjusted so no static
  hand remains, and exactly one live hand is shown instead.
- The hand rests at the top (12 o'clock / start) position when the timer is
  idle, matching the timer's start convention.
- The hand's visual style is chosen to match the existing realistic Swiss
  watch look (a single refined hand); the exact style is a design decision
  for the planning phase.
- Existing Swiss-theme overlays that are not hands — the bezel countdown
  ring and the remaining-time readout — are NOT removed by this feature;
  the request concerns the watch hands only. (If the ring later reads as
  redundant next to the moving hand, that is a separate decision.)
- The Classic theme, theme menu, persistence, and switching behavior are
  out of scope and frozen.
- The watch face artwork remains self-generated or license-compatible per
  the project constitution; this feature must not introduce externally
  sourced assets.