# Feature Specification: OS Status Bar Integration

**Feature Branch**: `007-statusbar-integration` (intended name; not yet created — no `before_specify` hook is configured in this project)

**Created**: 2026-12-16

**Status**: Draft

**Input**: User description: "Jetzt braucht es noch eine Integration in die Statusbar der jeweiligen Betriebssystem." (Integration into the status area of each respective operating system)

## User Scenarios & Testing *(mandatory)*

The app is currently only visible through its own window (menu bar of the window + always-on-top main window). The requested integration places the timer's presence and state into the operating system's own status area: the macOS menu bar, the Windows notification area (system tray), and the Linux tray/panel. This lets pair programmers follow the pairing/pause rhythm while working in other applications (IDE, mail, browser) without switching to the app window.

### User Story 1 - See the timer state at a glance (Priority: P1)

As a pair programmer, I want to see my timer's current state in my operating system's status area without opening or switching to the app window, so that I can follow the pairing/pause rhythm while working in another application.

**Why this priority**: Visibility of the timer alongside the actual work is the core of the request; without it the feature delivers no value on its own. Stories 2 and 3 build on this presence.

**Independent Test**: Start the app on any supported platform; an indicator appears in the OS status area and reflects the current timer phase. Changing the phase (start, session end, pause) updates the indicator. Delivers standalone value: timer state is visible without opening the app.

**Acceptance Scenarios**:

1. **Given** the app is running with a pairing session in progress, **When** I look at my OS status area, **Then** I see an indicator marked "pairing session running".
2. **Given** a pairing session just ended and a pause begins, **When** the transition completes, **Then** the indicator switches to "pause running" with no action from me.
3. **Given** the timer is stopped or not yet started, **When** I look at the status area, **Then** the indicator shows the stopped state.
4. **Given** the full configured sequence of pairing sessions has been reached, **When** the sequence ends, **Then** the indicator shows the ended state rather than the last phase.
5. **Given** my desktop does not provide a status area (e.g. GNOME without tray support, headless environment), **When** the app starts, **Then** the app runs exactly as today, without an indicator and without any error.

---

### User Story 2 - Control the timer from the status area (Priority: P2)

As a pair programmer, I want to act on the timer directly from the status area indicator — at minimum start/pause/resume and restoring the main window — so that I can control the session rhythm without hunting for the window (which may be hidden behind other windows or on another workspace).

**Why this priority**: Control extends the value of visibility; it is the difference between a passive display and a companion control. It depends on Story 1 (an indicator must exist first) but is independently testable once the indicator exists.

**Independent Test**: With the main window hidden behind another window (or minimized), a user performs the actions from the status area indicator and verifies the timer/window responds.

**Acceptance Scenarios**:

1. **Given** the timer is paused and the main window is not visible, **When** I activate the status area indicator, **Then** I can start/resume the pairing or pause session from there and see the state change.
2. **Given** the main window is hidden, **When** I choose the restore action on the indicator, **Then** the main window appears and is focused.
3. **Given** the indicator's actions are invoked, **When** I compare the resulting timer state, **Then** it matches what the same action in the app window would have produced (no divergent behavior).

**Resolved (2026-12-16)**: Option (B). The indicator offers exactly three actions: **start/pause toggle** of the current timer phase, **restore main window**, and **exit app**. Full menu parity (durations, sessions, themes) is explicitly out of scope; the app window remains the place for configuration.

---

### User Story 3 - Timer keeps running when the window is closed (Priority: P3)

As a pair programmer, I want the timer to keep running in the status area after I close the main window, so that closing the window (or tucking it away) does not end my session rhythm unexpectedly.

**Why this priority**: This changes the app's lifecycle behavior (today, closing the window ends the app). It is valuable for daily use but only meaningful if a status area presence exists; it can be decided after Stories 1–2 are settled.

**Independent Test**: Close the main window while a session is running; verify the app (and its indicator) remains alive and the session continues; verify the user can still reach the window and the exit action.

**Acceptance Scenarios**:

1. **Given** a pairing session is running and I close the main window, **When** the window closes, **Then** the session continues and the indicator remains in the status area.
2. **Given** the app is running only via its status area presence, **When** I choose the exit action, **Then** the app terminates cleanly.
3. **Given** the app is running via the plain jar from a terminal, **When** I close the main window, **Then** the terminal process stays attached to the running app (no early exit).

**Resolved (2026-12-16)**: Closing the main window keeps the app alive in the status area (classic tray behavior). The running session and the indicator persist; the window can be restored from the indicator at any time, and exit happens only via the indicator's exit action (or an equivalent quit path). This intentionally supersedes the current "close window = exit" lifecycle semantics.

---

### Edge Cases

- **Desktop without a status area**: GNOME without tray support, minimal/window-manager-only Linux setups, and headless environments must degrade gracefully — no indicator, no error, full app functionality (Story 1, scenario 5).
- **Light vs. dark system appearance**: The indicator must stay legible on light and dark menu bars/trays (macOS dark mode, Windows light/dark theme) and at each platform's standard small status-area size.
- **Very long sequences**: The indicator must stay accurate across many phase transitions and hours of uptime (no drift, no stuck state).
- **Session limit reached**: The indicator must show the ended state, not the last phase, and must not keep animating/refreshing pointlessly.
- **Phase transition while user is away**: The beep at session end stays; the indicator switch happens automatically alongside it.
- **Multiple monitors / virtual desktops**: The status area indicator belongs to the OS, not the window, so it remains reachable regardless of where the app window is.
- **Restart / relaunch**: Relaunching the app after a clean exit yields exactly one indicator; no duplicates or stale icons remain.
- **Packaged vs. command-line launch**: The integration must behave identically in the packaged distributions (macOS app bundle, Windows app-image, Linux app-image) and when launched from the command line.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The system MUST display a status indicator for the timer in the operating system's status area on each supported platform: macOS menu bar, Windows notification area (system tray), and Linux tray/panel.
- **FR-002**: The indicator MUST distinguish at least these timer states: pairing session running, pause running, timer stopped/not started, and full sequence ended (session limit reached).
- **FR-003**: The indicator MUST reflect a state change within one second of the change occurring (including automatic phase transitions).
- **FR-004**: The indicator MUST remain legible under light and dark system appearances and at the standard small size of each platform's status area.
- **FR-005**: The indicator MUST offer these actions: (1) a start/pause toggle for the current timer phase, (2) restore/show the main window, and (3) exit the app. Full menu parity (durations, sessions, themes) is not required; configuration stays in the main window.
- **FR-006**: When a pairing session or pause ends automatically, the indicator MUST switch to the next state without any user action.
- **FR-007**: On platforms/desktops where no status area is available, the app MUST behave exactly as it does today: no indicator, no error, no reduced functionality.
- **FR-008**: The integration MUST work in all packaged distributions (macOS app bundle, Windows app-image, Linux app-image) as well as when the app is launched from the command line (plain jar, with and without positional arguments).
- **FR-009**: The remaining time of the current phase MUST be visible on demand from the indicator (e.g. via its tooltip or context menu), without requiring the main window to be opened.
- **FR-010**: The existing audible signal at the end of a phase MUST remain unchanged; the indicator supplements it, never replaces it.

### Key Entities *(include if feature involves data)*

- **Timer State**: The observable condition of the running app — current phase (pairing / pause), whether it is running, paused, stopped, or ended, and the position within the configured session sequence. The existing timer model remains the single source of truth; the status indicator only observes and mirrors it.
- **Status Indicator Item**: The app's single presence in the OS status area per running app instance. It carries the mirrored state, the on-demand remaining time, and (depending on the clarified interaction set) the available actions.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: On all three supported platforms, a state change (start, automatic phase transition, stop) is visible in the status area within one second of occurring, in 100% of repeated manual checks.
- **SC-002**: A user can run a complete pairing sequence (e.g. 4 sessions with pauses) noticing every phase transition from the status area alone, without switching to the app window at all.
- **SC-003**: On desktops that provide a status area, exactly one indicator is shown per running app instance in 100% of launches; on desktops without status-area support, 0 errors occur and the app remains fully functional.
- **SC-004**: 100% of the control actions defined in FR-005 are reachable from the status area without opening the main window, each within at most 3 activations.
- **SC-005**: The build and full test suite stay green on all three platforms with the integration in place; no platform's packaging regresses.

## Assumptions

- "Statusbar" is interpreted as the operating system's own status area per platform: macOS menu bar status item, Windows notification area (system tray), Linux tray/panel. It is not the app's own in-window UI.
- The indicator is a single, small icon per running app instance; no countdown text is drawn in the status area itself — remaining time is available on demand (FR-009).
- The app expects one instance at a time; multiple concurrent instances and duplicate-icon handling across instances are out of scope.
- The project's existing governance applies to this feature: no new runtime dependencies may be introduced, and the existing stack constraints (including the Swing-only UI rule) must not be violated. How the integration is realized is a planning decision, not a spec constraint.
- Target platforms are exactly the app's existing distribution targets: macOS, Windows, Linux (all three packaged app-images plus the plain jar).
- The user works on a single desktop; multi-user or kiosk scenarios are out of scope.
- German was the request language; the feature itself is platform-agnostic and the spec is written in English, consistent with the existing specs.