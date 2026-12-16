# Phase 1 Data Model: OS Status Bar Integration

**Feature**: `007-statusbar-integration` | **Date**: 2026-12-16

This feature adds no persistence (Technical Context: no storage; tray state is
not saved). The entities below are the spec's Key Entities (spec.md) made
concrete — the existing timer model (single source of truth), the derived
state projection, and the status indicator item. They exist only for the
duration of a running app instance; this document defines what they are, their
attributes, and their relationships so the contracts
([contracts/tray-status-area.md](contracts/tray-status-area.md)) can reference
them precisely.

## Entity 1: Timer Model (existing — read-only source of truth)

The app's existing timer objects. The tray never mutates them directly; it
observes them through `TimerStateResolver` and acts only through
`TimerPanel`'s existing public API.

| Attribute / member | Type / Source | Notes |
|--------------------|---------------|-------|
| current timer | `AngleTimer` (`PairingTimer` \| `PauseTimer`) | Owned by `TimerPanel`; `resume()` returns a **new instance** — references must never be cached across transitions (contract C7, I2). |
| `isCancelled()` | `AngleTimer` | `true` = phase ended/cancelled; combined with config decides `ENDED`. |
| `getSecondsLeft()` | `AngleTimer` | Input to the tooltip remaining time (FR-009). |
| pairing duration / pause duration | `TimerConfiguration` | Not read by the tray; configuration stays in the main window (FR-005 scope). |
| `hasLimitedPairingSessions()` | `TimerConfiguration` | Gate for the `ENDED` derivation (contract C3, row 1). |
| `hasPairingSessionLimitReached()` | `TimerConfiguration` | Gate for the `ENDED` derivation (contract C3, row 1). |

**Relationships**: consumed read-only by `TimerStateResolver` and
`TrayStatusIndicator` (tooltip). Mutated only via `TimerPanel.toggle()` /
`restart()` — the tray delegates to those, never reimplements them (research.md
R5).

## Entity 2: TimerState (new — derived projection value)

A plain enum in the root package with exactly four values. It is **derived
only** — it is never stored, never persisted, and recomputed from Entity 1 on
every refresh.

| Value | Meaning | Derived when (contract C3 order) |
|-------|---------|----------------------------------|
| `ENDED` | Full configured sequence ended (session limit reached) | 1st: cancelled + limited sessions + limit reached |
| `PAUSE` | A pause session is running | 2nd: `PauseTimer`, not cancelled |
| `PAIRING` | A pairing session is running | 3rd: `PairingTimer`, not cancelled |
| `STOPPED` | Stopped / not yet started / fallback | 4th: everything else |

**Validation rules**:

- The projection is a pure function of `(AngleTimer, TimerConfiguration)` —
  same inputs, same state, no side effects (contract C3, I1).
- `ENDED` takes precedence over phase states; a cancelled limited-limit timer
  is never reported as `PAIRING`/`PAUSE` (contract C3, I2; spec edge case).
- `null` timer or `null` config yields `STOPPED` — never `null`, never an
  exception (contract C3, I3/I4).

**Relationships**: produced by `TimerStateResolver` from Entity 1; consumed by
`TrayIconRenderer` (rendering input, contract C4) and by the tooltip
label/refresh logic (contract C7).

## Entity 3: Status Indicator Item (new — the app's status-area presence)

The single `TrayStatusIndicator` per running app instance (spec assumption:
one instance at a time). It mirrors Entity 2 and exposes the FR-005 actions.

| Attribute | Type / Source | Notes |
|-----------|---------------|-------|
| presence | `TrayIcon` in the OS status area | Created in `start()` only when availability is `true`; exactly one per instance (contract C1, I1). |
| mirrored state | derived `TimerState` (Entity 2) | Re-read on every update, never cached (contract C1, I4). |
| icon image | `BufferedImage` from `TrayIconRenderer` | Square ARGB: opaque dark tile background, lightened theme accent glyph; render edge is `size / uiScale` so the host blits exactly `size × size` device pixels (contract C1 pixel mapping, C4; platform notes). |
| tooltip | `TimeUtil.remainingTimeToString(...)` | Refreshed with every state change; empty string at 0 s handled gracefully (contract C1). |
| popup actions | 3 menu items | Toggle (label from `TimerPanel.getToggleText()`), restore, exit — in that order (contract C1, I3). |
| lifecycle | create at startup / stop at exit | `stop()` removes + disposes the icon, idempotently; exit ordering guarded (contract C5). |

**Validation rules**:

- Availability `false` → no indicator, no error, app unchanged (contract C2,
  C1 I2; FR-007).
- Tooltip never renders `null` or a crash string; the 0-second empty string is
  absorbed (data-model + contract C1).
- After `stop()`, no tray registration remains; relaunch shows exactly one
  indicator (contract C5, I3).

**Relationships**: observes Entity 1 via Entity 2; delegates all timer
mutation to `TimerPanel`; delegates window restore to `TimerFrame.restore()`
(contract C6); exits only via the guarded exit action (contract C5).

## Lifecycle Summary

```
startup ──► App.loadUIWith ──► SystemTrayProbe.available()?
                                  │ yes                    │ no
                                  ▼                        ▼
                    TrayStatusIndicator.start()      no indicator (FR-007)
                    (icon added, menu, tooltip)
                                  │
                    every transition ──► onStateChanged() ──► resolve + render + tooltip
                                  │
                    window close ──► HIDE_ON_CLOSE (indicator alive)
                    tray exit    ──► stop() ──► System.exit(0)
```

No entity in this model is persisted; a fresh launch always derives state from
a fresh `TimerPanel`/`TimerConfiguration`.
