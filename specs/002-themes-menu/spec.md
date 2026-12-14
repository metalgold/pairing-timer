# Feature Specification: Theme Menu — Classic & Swiss Watch Designs

**Feature Branch**: `002-themes-menu`

**Created**: 2026-12-14

**Status**: Draft

**Input**: User description: "add a themes menu, keep the old design as \"classic\" and add a new design \"swiss\" that resembles a high fidelity swiss watch using sprites and real graphics, photo realistic"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Switch the timer's look via a Themes menu (Priority: P1)

As a user running a pairing session, I want to pick the timer's visual design from a Themes menu so that the app looks the way I prefer while it runs. The app ships with two designs: "Classic" (the existing look) and "Swiss" (a new, realistic wristwatch look).

**Why this priority**: The Themes menu is the entry point of this feature. Without it, neither design can be reached. It delivers value on its own: users gain an immediate choice between two timer designs.

**Independent Test**: Launch the app, open the Themes menu, select "Swiss", and confirm the timer renders in the Swiss design. Select "Classic" and confirm the original design returns. This works with the timer running or stopped and requires nothing else from this feature.

**Acceptance Scenarios**:

1. **Given** the app was just launched for the first time, **When** the user opens the Themes menu, **Then** both "Classic" and "Swiss" are listed and "Classic" is indicated as the active theme.
2. **Given** the Classic theme is active, **When** the user selects "Swiss" from the Themes menu, **Then** the timer display switches to the Swiss design immediately, without restarting the app or interrupting a running session.
3. **Given** the Swiss theme is active, **When** the user selects "Classic" from the Themes menu, **Then** the timer display switches back to the original design immediately.

---

### User Story 2 - The chosen theme is remembered (Priority: P2)

As a regular user of the pairing timer, I want my chosen theme to be kept across app restarts so that I don't have to re-select it every time I start a session.

**Why this priority**: Pairing sessions are run repeatedly through the day. Re-selecting the theme on every launch is friction, but the app remains fully usable without persistence (the menu still works; the choice just resets).

**Independent Test**: Select "Swiss", quit the app, launch it again, and confirm "Swiss" is still the active theme. Also confirm that on a fresh install with no prior selection, "Classic" is active.

**Acceptance Scenarios**:

1. **Given** the user selected "Swiss" and quit the app, **When** they launch it again, **Then** "Swiss" is the active theme.
2. **Given** the user has never changed the theme, **When** they launch the app, **Then** "Classic" is the active theme by default.
3. **Given** the saved theme preference is missing or unreadable, **When** the app launches, **Then** it falls back to "Classic" and starts normally without errors.

---

### User Story 3 - The Swiss theme looks like a real Swiss wristwatch (Priority: P3)

As a user who picked the Swiss theme, I want the timer to be presented as a high-fidelity Swiss wristwatch — a photo-realistic dial with realistic materials and details — so that long pairing sessions are pleasant to look at and the app feels premium.

**Why this priority**: This is the defining quality of the new design. It depends on the Themes menu (P1) to be reachable, but it can be evaluated on its own: the Swiss design must look like a real Swiss wristwatch in every timer state.

**Independent Test**: Activate the Swiss theme and inspect the timer in each state (idle, pairing countdown, pause countdown, session transition). Verify the watch presentation is photo-realistic, legible at a glance, and updates correctly as states change.

**Acceptance Scenarios**:

1. **Given** the Swiss theme is active and the timer is idle, **When** the user looks at the timer, **Then** it is presented as a realistic Swiss wristwatch face (dial, markers, hands, realistic metal/glass appearance) rather than a flat diagram.
2. **Given** the Swiss theme is active and a pairing or pause session is running, **When** the user watches the countdown, **Then** the remaining time is clearly conveyed and legible at a glance from a normal viewing distance.
3. **Given** the Swiss theme is active, **When** the session state changes (e.g., a pairing session ends and a pause begins), **Then** the watch presentation updates accordingly without visual glitches.

---

### Edge Cases

- **Missing or broken theme artwork**: If a theme's graphics cannot be loaded, the app must fall back to the Classic theme and remain fully functional.
- **Theme change mid-session**: Switching themes while a session or pause is running must not reset, pause, or alter the countdown; timing continues exactly as configured.
- **First launch / no preference**: With no saved theme preference, the app must default to Classic.
- **Invalid saved preference**: If the stored theme value is unknown or corrupted, the app must default to Classic without errors.
- **Rapid theme switching**: Switching back and forth quickly must leave the display in a consistent state showing the last-selected theme, with no stale or mixed rendering.
- **Varying window sizes and display resolutions**: The watch presentation must stay correctly proportioned and legible at any window size or display resolution the app supports.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The app MUST provide a Themes menu that lists all available themes and lets the user pick one.
- **FR-002**: The app MUST ship with exactly two themes: "Classic" and "Swiss".
- **FR-003**: Selecting a theme MUST apply it to the timer display immediately, without restarting the app or interrupting an in-progress session.
- **FR-004**: The Classic theme MUST reproduce the existing visual design exactly, so current users see no change in look or behavior.
- **FR-005**: The Swiss theme MUST present the timer as a high-fidelity, photo-realistic Swiss wristwatch, with realistic dial, markers, hands, and material rendering (metallic surfaces, glass highlights) consistent with a fine Swiss timepiece.
- **FR-006**: The Swiss theme MUST convey the remaining time clearly and legibly in every timer state (idle, pairing session, pause, and state transitions).
- **FR-007**: Both themes MUST support every timer state and countdown behavior identically; themes are purely visual and MUST NOT alter timing, durations, or session logic.
- **FR-008**: The app MUST remember the user's selected theme across restarts.
- **FR-009**: The app MUST default to the Classic theme on first launch or when no valid saved preference exists.
- **FR-010**: If a theme's visual assets are missing or fail to load, the app MUST fall back to the Classic theme and remain fully functional.
- **FR-011**: The Themes menu MUST indicate which theme is currently active.

### Key Entities

- **Theme**: A named visual design for the timer presentation. Key attributes: identifier, display name, visual presentation. Two exist at launch: Classic and Swiss.
- **Theme preference**: The user's chosen theme, remembered across sessions. Defaults to Classic.
- **Timer state**: The presentation states a theme must cover — idle, pairing-session countdown, pause countdown, and transitions between them.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Users can switch themes in under 10 seconds from any running state (open Themes menu → select → new design visible).
- **SC-002**: Both themes render correctly in 100% of timer states (idle, pairing, pause, transitions), verified by inspecting each state in each theme.
- **SC-003**: The selected theme is retained in 100% of tested restart scenarios.
- **SC-004**: The Classic theme is visually indistinguishable from the current design in a side-by-side comparison (no look or behavior differences).
- **SC-005**: In a review with at least 5 representative users, at least 80% identify the Swiss theme as resembling a Swiss wristwatch.
- **SC-006**: Theme switching causes zero timing impact: session and pause durations remain exactly as configured before and after a switch.
- **SC-007**: Missing theme artwork or a corrupted saved preference never produces an error or crash; the app always falls back to Classic and starts normally.

## Assumptions

- The Themes menu is accessible from the app's existing menu bar, alongside the current settings options.
- "Swiss watch" refers to the general aesthetic of high-end Swiss timepieces (clean dial, applied markers, refined metal hands); no specific brand is referenced, and no brand logos or trademarks are used.
- The user's request for "sprites and real graphics, photo realistic" is treated as an outcome requirement: the Swiss theme must look photographic/realistic rather than flat or schematic. How that is achieved is an implementation decision.
- Theme artwork is self-contained within the app; no network access or downloads are required to use any theme.
- Themes govern the timer's visual presentation; the rest of the app chrome (menus, dialogs) is not restyled by this feature.
- The theme preference is a single global setting, not per-session or per-timer.
- Out of scope: user-created/custom themes, themes beyond Classic and Swiss, animated themes, and per-theme sounds.
- This feature is a presentation concern for the existing pairing/pause timer and stays within the project's single-purpose scope (Constitution Principle I); it adds no capability beyond choosing how the timer looks.