# Phase 1 Data Model: Theme Entities

**Feature**: 002-themes-menu | **Date**: 2026-12-14

The "domain" of this feature is theme selection and rendering. The app
remains a stateless Swing timer (Constitution I); the only persisted state
is the user's theme choice (one key via `java.util.prefs`). Entities below
reference decisions R1–R7 in [research.md](research.md) and contracts
C1–C6 in [contracts/theme-behavior.md](contracts/theme-behavior.md).

## D1 — `Theme` (interface, NEW — `theme/Theme.java`)

The rendering seam consumed by `TimerPanel` (R1; mirrors the `AngleTimer`
pattern).

| Member | Type | Contract |
|---|---|---|
| `draw(Graphics2D g2, AngleTimer timer, Rectangle bounds, String remainingTime)` | method | Renders one frame of the timer in this theme's presentation. Pure rendering: MUST NOT mutate `timer` or any state (FR-007). |

Implementations: `ClassicTheme` (D5), `SwissTheme` (D6). `TimerPanel`
holds exactly one current `Theme`; `setTheme(Theme)` swaps it and repaints
(R5). Implementations MUST be safe to construct and draw headlessly
(Principle IV).

## D2 — `ThemeId` (enum, NEW — `theme/ThemeId.java`)

The stable identifier of a theme, used for persistence and menu wiring.

| Constant | String id | Display name | Notes |
|---|---|---|---|
| `CLASSIC` | `"classic"` | `Classic` | Default; existing design, frozen (FR-004). |
| `SWISS` | `"swiss"` | `Swiss` | Photo-realistic wristwatch (FR-005). |

Validation rules:

- `fromString(String)` is tolerant: exact id match → constant; anything
  else (null, empty, unknown, wrong case handled as unknown) → `CLASSIC`
  (FR-009/FR-010, edge cases "invalid saved preference", "missing artwork").
- Ids are lowercase ASCII; the persisted value is the id string only
  (D3). Display names are UI strings, not persisted.

## D3 — `ThemeSettings` (NEW — `theme/ThemeSettings.java`)

Persistence of the selected theme across restarts (FR-008; R4).

| Aspect | Value | Notes |
|---|---|---|
| Backend | `java.util.prefs.Preferences` | JDK-built-in; OS-native storage; zero dependencies. |
| Node | user node for the app package | Injected via constructor for testability (mock/isolated node). |
| Key | `selectedTheme` | Single key; value = `ThemeId` id string (D2). |
| `load()` → `ThemeId` | reads key; missing/unknown/corrupt → `CLASSIC` | Never throws to the caller (FR-009, SC-007). |
| `save(ThemeId)` | writes id string | Called on menu selection; failure to write MUST NOT break the running app (best-effort, logged at most). |

State transitions: none — `ThemeSettings` is a value gateway, not a state
machine.

## D4 — `ThemeCatalog` (NEW — `theme/ThemeCatalog.java`)

Ordered registry of available themes; the single source for menu order and
resolution (R1/R6).

| Member | Behavior |
|---|---|
| `list()` | Themes in menu order: `Classic`, `Swiss` (FR-002: exactly these two). |
| `resolve(ThemeId)` | Returns the `Theme` instance for the id. If the requested theme is unavailable (e.g., Swiss sprite missing/unreadable — FR-010), returns the Classic theme instead. |
| Availability probe | Swiss sprite loadability is checked at construction/first use via classloader resource lookup (`ImageIO.read` result non-null); result cached. Classic is always available (pure code, no assets). |

Resolution rules: `resolve` never returns null and never throws for a
valid `ThemeId` (FR-010, SC-007).

## D5 — `ClassicTheme` (NEW — `theme/ClassicTheme.java`)

Composition wrapper freezing the existing design (R2; FR-004).

| Aspect | Value | Notes |
|---|---|---|
| Composition | holds one `PiePainter` instance | Delegates `draw` with identical arguments; `PiePainter.draw` visibility widened to `public` (only existing-class change). |
| Output guarantee | Byte-identical to pre-feature rendering | Existing `TimerPanelTest` recorded draw-call log must pass unchanged — executable proof of the freeze (SC-004). |
| Availability | always available | No assets, no IO. |

## D6 — `SwissTheme` (NEW — `theme/SwissTheme.java`)

Photo-realistic wristwatch presentation (R3/R7; FR-005/FR-006).

| Layer | Content | Source of dynamics |
|---|---|---|
| 1. Background | Panel background consistent with the app (dark, as today) | static |
| 2. Watch sprite | Photo-realistic case + dial master PNG (≥1024×1024), centered square scale-to-fit, bicubic interpolation | static asset |
| 3. Progress overlay | Countdown element driven by `AngleTimer.getAngle()`; color via `AngleTimer.determineColorAccordingToRemainingTime(g2)` so the ≤10 s warning semantics carry over | live, read-only |
| 4. Readout | Remaining-time string (the `TimeUtil` value passed into `draw`), legible font/position on the dial | live text |

| Aspect | Value | Notes |
|---|---|---|
| Asset | `resources/de/itoast/pairingtimer/theme/swiss/watch-dial.png` | GPL v2-compatible or self-generated (license clause); loaded via classloader. |
| Missing/corrupt asset | Theme reports unavailable → catalog resolves Classic (D4) | FR-010, SC-007; app remains fully functional. |
| Scaling | Fits 400×400 minimum up to large windows, wide and tall bounds | Spec edge case "varying window sizes". |
| Mutation | None — reads `AngleTimer` only | FR-007; timer instances are never altered by rendering. |

## D7 — `ThemeMenuItem` (NEW — `menus/ThemeMenuItem.java`)

UI binding between menu and theme state (R6; FR-001/FR-003/FR-011).

| Aspect | Value | Notes |
|---|---|---|
| Type | `JRadioButtonMenuItem` in a `ButtonGroup` | Mirrors `menus/PauseDurationMenuItem` pattern. |
| `getText()` | Theme display name (D2) | `Classic`, `Swiss`. |
| `isSelected()` | True iff this item's theme is the panel's current theme | FR-011 active indicator. |
| Action | `ThemeSettings.save(id)` → `ThemeCatalog.resolve(id)` → `TimerPanel.setTheme(theme)` + repaint | Rendering-only; never calls `restart()` (R5). |

## D8 — Persisted state (the only stored data)

| Key | Location | Value | Default |
|---|---|---|---|
| `selectedTheme` | `Preferences` user node (D3) | `"classic"` \| `"swiss"` (D2) | `"classic"` on first launch or invalid value (FR-009) |

No other data is added or changed: `TimerConfiguration` and its
restart-notifying setters are untouched (R4 rejection note), and CLI
positional arguments keep their existing meaning (Constitution V).