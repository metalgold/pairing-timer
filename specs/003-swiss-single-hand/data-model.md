# Phase 1 Data Model: Single Moving Hand Entities

**Feature**: 003-swiss-single-hand | **Date**: 2026-12-14

The app remains a stateless Swing timer (Constitution I); this feature adds
**no persisted state and no new fields on existing types**. The "entities"
are rendering constructs inside `SwissTheme` plus the regenerated asset.
References: [research.md](research.md) (R1–R6),
[contracts/swiss-single-hand.md](contracts/swiss-single-hand.md) (CS1–CS7).

## DM1 — Watch hand (rendering construct, INSIDE `SwissTheme`)

The single visible hand on the Swiss dial (spec Key Entity "Watch hand").
A private method `drawHand(Graphics2D g, AngleTimer timer, Rectangle
square)` — no new class, no state (R2).

| Aspect | Value | Rule |
|---|---|---|
| Angle source | `timer.getAngle()` (read-only) | Java2D degrees = `angle − 90`; pure function, one-to-one with remaining time (FR-002, CS2). MUST NOT mutate the timer (002 D1 purity). |
| Rest position | `angle = 0` → −90° = 12 o'clock | Idle/stopped/paused states (FR-004, CS3). |
| Sweep | clockwise, 360° per session | `angle` grows 360/seconds per tick; session reset 360→0 shows no jump (CS3). |
| Pivot | square center = dial center | Sprite is centered and the dial is centered in the sprite (002 T019 geometry). |
| Tip radius | ≈ 0.28 · `square.width` | Inside the printed minute track (dial radius 326/1024 ≈ 0.3184·side) (FR-005). |
| Shape | tapered dauphine-style polygon + offset shadow | Computed per frame from square geometry; deterministic draw sequence (R2, R6). |
| Color | constant dark blued steel, light facet edge | No warning flashing on the hand; warning semantics stay on ring/readout (R2). |
| Count | exactly one per frame | Structural: one call site in `draw` (FR-001, CS1). |

All geometry is ratios of `square.width`, so the hand scales/centers at
every window aspect (FR-005, CS6).

## DM2 — Watch face sprite (regenerated asset)

`src/main/resources/de/itoast/pairingtimer/theme/swiss/watch-dial.png` —
same classpath path, same 1024×1024 square, same case/dial/strap styling as
the 002 master, **without any hands**; the polished center cap is retained
as the hand's pivot (R1).

Validation rules (executable via `tools/sprite/ProbeSwissSprite.java`):

- No hand steel on the former 10:10 hand axes (no-hand probes) — CS1.
- Center cap present at the dial center — DM1 pivot.
- Bezel/dial radii unchanged (334..390 / 326 of 1024) — ring geometry
  (002 T019) and hand tip ratio stay valid.
- Missing/corrupt asset → theme unavailable → Classic fallback (002 C6,
  unchanged; CS5).

## DM3 — Timer state (read-only source, EXISTING, untouched)

`AngleTimer.getAngle()` / `getSecondsLeft()` — the sole input for the hand.
No interface change, no new implementation, no mutation from the theme.

Hand-position state transitions (all driven by existing timer behavior;
the hand itself is stateless — it renders whatever the timer reports):

| Timer state | `getAngle()` | Hand |
|---|---|---|
| Idle / stopped | 0 (or 360 just before reset) | rests at 12 o'clock; no visible jump at session reset |
| Pairing countdown | grows 360/seconds per tick | sweeps clockwise from 12, one revolution per session |
| Warning phase (≤10 s) | continues growing | unchanged hand color (ring flashes red/gray — existing behavior) |
| Pause countdown | frozen while paused | holds position (US1 acceptance 4) |
| Session end → next | 360 → 0 | returns to 12 o'clock smoothly (full revolution) |

## DM4 — Asset tooling (dev-only, NEW directory `tools/sprite/`)

| File | Role | Build impact |
|---|---|---|
| `GenerateSwissSpriteMaster.java` | single-file program producing the hands-free master PNG (`java tools/sprite/GenerateSwissSpriteMaster.java out.png`) | none — not a Gradle source set, not shipped (R5) |
| `ProbeSwissSprite.java` | pixel-probe harness incl. no-hand probes; exit code = PASS/FAIL | none (R5/R6) |

Frozen and untouched: `PiePainter`, `ClassicTheme`, `TimerPanel`,
`TimerPanelTest`, `Theme`, `ThemeCatalog`, `ThemeSettings`, menu wiring,
`build.gradle.kts`, `AngleTimer` (CS4/CS7).