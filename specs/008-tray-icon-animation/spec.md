# Feature Specification: Animated Status-Area Icon

**Feature Branch**: `008-tray-icon-animation`

**Created**: 2026-12-17

**Status**: Draft

**Input**: User description: "das try icon soll animiert sein analog zum theme"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - See the countdown live in the status area (Priority: P1)

As a pair programmer working in another application, I want the timer's icon in my operating system's status area (macOS menu bar, Windows notification area, Linux tray) to show the countdown progressing while a session or pause is running, so that I can follow the pairing rhythm at a glance without opening or switching to the app window. Today the icon only changes when a state transition happens; while a countdown runs it stands still.

**Why this priority**: This is the core of the request — the icon becomes a live, at-a-glance progress indicator instead of a static state marker. It delivers standalone value: the app window can stay hidden or minimized and the user still perceives that the timer is running and roughly how far along it is.

**Independent Test**: Start a pairing session with the app window closed (or restored away) and watch the status-area icon for a few minutes: it visibly progresses while the countdown runs. This works with the main window never opened and requires nothing else from this feature.

**Acceptance Scenarios**:

1. **Given** the app is running with the status-area indicator present and a pairing session is counting down, **When** the user looks at the status-area icon, **Then** the icon visibly progresses in step with the countdown (it changes at least once per second) instead of standing still.
2. **Given** a pause is counting down, **When** the user watches the status-area icon, **Then** it likewise progresses while the pause runs, staying distinguishable from the pairing presentation.
3. **Given** the timer is stopped or the configured sequence has ended, **When** the user looks at the status-area icon, **Then** it shows the corresponding resting state (stopped / ended) and does not animate.

---

### User Story 2 - The animation matches the active theme (Priority: P2)

As a user who has chosen a theme (Classic or Swiss), I want the status-area icon's animated presentation to follow the same visual language as the main window's theme — the Classic pie countdown for "Classic", the Swiss watch presentation for "Swiss" — so that the indicator feels like a consistent, miniature extension of the timer rather than an unrelated gadget.

**Why this priority**: The request explicitly asks for the animation to be "analog zum theme". Consistency with the chosen theme is the defining quality that turns a generic progress animation into the requested feature. It depends on Story 1 (something must animate first) but can be evaluated on its own by comparing icon and window under both themes.

**Independent Test**: With the Classic theme active, verify the icon's animated presentation corresponds to the Classic pie countdown shown in the window; switch to Swiss and verify it then corresponds to the Swiss watch presentation — with the timer running throughout. No other capability is needed.

**Acceptance Scenarios**:

1. **Given** the Classic theme is active and a countdown is running, **When** the user compares the status-area icon with the main window, **Then** the icon's animation conveys the same countdown information in the Classic design's visual language.
2. **Given** the Swiss theme is active and a countdown is running, **When** the user compares the status-area icon with the main window, **Then** the icon's animation conveys the same countdown information in the Swiss watch design's visual language.
3. **Given** a countdown is running and the user switches themes in the app, **When** the switch is applied, **Then** the status-area icon immediately adopts the newly selected theme's presentation without interrupting the countdown.

---

### User Story 3 - Robust on every supported platform (Priority: P3)

As a user on any of the three supported platforms, I want the animation to behave gracefully everywhere: legible at the platform's standard status-area size on light and dark appearances, silent where a status-area host cannot render frequent icon updates, and completely stopped once the app is done — so the feature never degrades the reliability of the existing indicator.

**Why this priority**: The status area is the least controllable part of the desktop; animation must degrade safely rather than produce flicker, errors, or a stuck icon. This protects the value delivered by Stories 1–2 and the existing status-bar integration (popup actions, tooltip, lifecycle).

**Independent Test**: Run the app on each supported platform (including a Linux desktop whose status-area host is known not to refresh icons frequently) and on a light and a dark appearance: the icon is legible everywhere, degrades to the static state indicator where animation is not renderable, and no error is ever shown.

**Acceptance Scenarios**:

1. **Given** the app runs on a status-area host that does not render frequently updated icons, **When** a countdown runs, **Then** the app remains fully functional and shows the existing static state indicator without errors, crashes, or broken images.
2. **Given** the app runs with a dark or a light system appearance at the platform's standard status-area size, **When** the animation runs, **Then** the icon stays legible and distinguishable in both appearances.
3. **Given** the sequence has ended and the user exits the app, **When** exit completes, **Then** no icon updates occur afterwards (the animation is fully stopped; nothing keeps running in the background).

---

### Edge Cases

- **Timer stopped or sequence ended**: the icon must settle into the corresponding static resting state and must not keep animating or ticking.
- **Theme switched mid-animation**: the animation must immediately continue in the new theme's presentation; the countdown itself must not be reset, paused, or altered.
- **Rapid state transitions** (e.g. user toggles start/pause repeatedly): the icon must always reflect the current timer state without showing stale or mixed presentations.
- **Status-area host without frequent-update support** (e.g. certain Linux tray hosts): graceful degradation to the static state indicator, no error, no flicker loop.
- **Small icon sizes / HiDPI displays**: the animation must remain legible at the smallest standard status-area sizes (16–20 px) and at scaled (HiDPI) resolutions, keeping the pixel-accurate sizing established by the status-bar integration.
- **Very long sessions**: the animation must keep pace over hours-long sequences without drifting out of sync with the countdown.
- **App exit and indicator removal**: any in-flight animation must stop cleanly; no residual updates, no exception on exit.
- **Tooltip and popup parity**: the existing tooltip (remaining time) and the three popup actions (start/pause toggle, show window, exit) must keep working exactly as before while the icon animates.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: While a pairing or pause countdown is running, the status-area icon MUST visibly progress at least once per second, in step with the countdown, so users can perceive that the timer is running and how far along it is.
- **FR-002**: The animated presentation MUST mirror the progress visualization of the currently active theme — the Classic pie countdown for the "Classic" theme and the Swiss watch presentation for the "Swiss" theme — conveying the same information as the main window.
- **FR-003**: Switching the theme while the animation is running MUST take effect immediately in the status-area icon, without interrupting the countdown or restarting the app.
- **FR-004**: When the timer is not running (stopped, or the configured sequence has ended), the icon MUST show the corresponding static resting state and MUST NOT animate.
- **FR-005**: The animation MUST be legible at each platform's standard status-area size (16–20 px) on both light and dark system appearances, and at HiDPI (scaled) resolutions.
- **FR-006**: On status-area hosts that cannot reliably render frequently updated icons, the app MUST degrade gracefully to the existing static state indicator — no error, no crash, no broken or flickering image.
- **FR-007**: The animation MUST be purely visual: it MUST NOT alter timing, durations, session logic, or any timer state.
- **FR-008**: All existing status-bar indicator behavior MUST be preserved unchanged: the three popup actions (start/pause toggle, show window, exit), the remaining-time tooltip, the availability probe with silent degradation, and the lifecycle rules (indicator survives window close; exit only via the indicator's exit action).
- **FR-009**: When the sequence ends or the app exits, the animation MUST stop completely — no residual or background icon updates after the indicator is stopped.
- **FR-010**: The animated icon MUST stay in sync with the countdown over arbitrarily long sessions without drift.

### Key Entities

- **Status-area icon**: the app's single presence in the operating system's status area (macOS menu bar, Windows notification area, Linux tray). Its presentation is derived from the timer state, the countdown progress, and the active theme; it animates only while a countdown runs.
- **Timer state and progress**: the resting/active states the indicator covers — stopped, pairing countdown, pause countdown, ended — together with the remaining-time progress within the active countdown.
- **Theme**: the user's chosen visual design (Classic, Swiss); it determines the visual language of both the main window and the animated icon presentation.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: While a pairing or pause countdown runs, the status-area icon visibly progresses at least once per second on all three supported platforms (verified by observing the icon at one-second intervals during a live session).
- **SC-002**: In a review with at least 5 representative users, at least 80% can tell from the status-area icon alone — without opening the window — whether the timer is running (pairing or pause), stopped, or ended.
- **SC-003**: Under both themes, the icon's animated presentation is judged a consistent miniature of the main window's presentation by at least 80% of reviewing users.
- **SC-004**: Theme switching during a running animation causes zero timing impact: session and pause durations remain exactly as configured before and after the switch, and the icon adopts the new theme immediately.
- **SC-005**: The icon is legible in 100% of timer states at every supported platform's standard status-area size on light and dark appearances.
- **SC-006**: On a status-area host without frequent-update support, the app starts and remains fully functional with zero errors and shows the static state indicator (no crash, no broken image).
- **SC-007**: The animation causes no perceptible resource impact: during a one-hour session the app stays fully responsive and users perceive no abnormal CPU load, fan noise, or battery drain attributable to the icon.
- **SC-008**: After the sequence ends and after app exit, zero further icon updates are observed; nothing keeps running in the background.

## Assumptions

- "try icon" is interpreted as the status-area (tray) icon introduced by the status-bar integration feature (007); the request is written in German and "try" is read as "Tray".
- "analog zum theme" is interpreted as: the icon animates the same way the main window's theme presentation does — it shows the live countdown progress in the active theme's visual language (Classic pie countdown, Swiss watch presentation), updated at the same per-second cadence as the theme's live display. A smooth sub-second animation is not requested and is out of scope; the one-second cadence of the existing countdown presentation is the reference.
- The animation applies only to the icon's visual content. The popup menu, tooltip, availability probe, pixel-accurate sizing, and lifecycle behavior established by 007 are kept exactly as they are (FR-008).
- The three supported platforms are unchanged from the status-bar integration: macOS menu bar, Windows notification area, Linux tray/panel. Where a platform's status-area host cannot render frequent icon updates, the documented static fallback applies.
- The animation is a presentation concern for the existing pairing/pause timer and stays within the project's single-purpose scope (Constitution Principle I): it makes the existing indicator more informative and adds no new capability beyond how the timer is perceived.
- Out of scope: sounds, animated themes for the main window, user-created themes, and any change to timing or session logic.