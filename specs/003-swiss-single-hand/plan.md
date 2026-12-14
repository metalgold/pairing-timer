# Implementation Plan: Swiss Watch Single Moving Hand

**Branch**: `003-swiss-single-hand` (spec directory; no branch hook configured, work continues on `master`) | **Date**: 2026-12-14 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/003-swiss-single-hand/spec.md`

## Summary

The Swiss theme's watch face currently bakes three static hands (dauphine
hour/minute at 10:10, blued seconds) into the master sprite PNG, while the
live progress is shown only by the bezel ring and the numeric readout. This
feature replaces the hands with **exactly one hand that moves with the
timer**: the sprite is regenerated without any hands (center cap retained as
the hand's pivot), and `SwissTheme` gains a hand overlay driven read-only by
`AngleTimer.getAngle()` — resting at 12 o'clock when idle and sweeping
clockwise, one revolution per session, like a quartz watch hand. Everything
else (Classic theme, bezel ring, readout, menu, persistence, switching,
fallback behavior) stays frozen. The sprite generator is committed under
`tools/sprite/` so the asset stays reproducible.

## Technical Context

**Language/Version**: Java 25 LTS (Gradle toolchain `languageVersion = 25`, `options.release = 25`)

**Primary Dependencies**: None at runtime (Constitution II). Java2D/Swing only for rendering; the sprite remains a self-generated PNG. Test scope: JUnit Jupiter 6.1.3, Mockito 5.25.0 (unchanged).

**Storage**: N/A — no new persisted state. The theme choice (`java.util.prefs` key `selectedTheme`, feature 002) is untouched.

**Testing**: `./gradlew test` gate (JUnit 6.1.3); fake-`Graphics2D` draw-sequence assertions and real `BufferedImage` pixel probes (headless, Constitution IV); frozen `TimerPanelTest` recorded log as the Classic-freeze regression gate.

**Target Platform**: Linux/macOS/Windows desktop (plain jar + jpackage bundles); headless-capable core.

**Project Type**: Desktop Swing app (single-purpose pairing timer).

**Performance Goals**: Hand overlay adds negligible cost per frame — a few filled shapes on the existing 1 Hz repaint cycle; no new threads, no animation timer.

**Constraints**: Classic theme pixel-frozen (FR-007); zero new runtime dependencies; sprite stays self-generated per Constitution license clause; existing 002 contracts (menu, persistence, switching, fallback) must not regress.

**Scale/Scope**: One overlay method + one regenerated asset + test extensions; ~5 files touched.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Assessment |
|---|---|
| I. Single Purpose, Small Footprint | PASS — refines the existing Swiss theme's presentation only; no new feature, no new abstraction, no new dependency. The one addition outside `src/` is `tools/sprite/` (dev-only asset generator/probe, not a Gradle source set, not shipped, not a runtime dependency) — justified by asset reproducibility (the 002 generator lived in `/tmp` and would be lost). |
| II. Java 25 LTS, Zero Runtime Dependencies | PASS — Java2D only; `build.gradle.kts` unchanged; dependencies stay test-only. |
| III. Composition over Inheritance | PASS — `Theme` interface untouched; the hand is a private rendering method of `SwissTheme` composing with the existing layer stack; no new class hierarchy. |
| IV. Headless-Testable Core | PASS — hand position is a pure function of `AngleTimer.getAngle()`; verified headlessly via draw-sequence assertions and `BufferedImage` pixel probes; full suite green before commit. |
| V. Cross-Platform, Zero-Config Launch | PASS — sprite keeps its classpath path inside the jar; jar/jpackage outputs unchanged; app still launches zero-arg. |

No violations → no Complexity Tracking entries.

## Project Structure

### Documentation (this feature)

```text
specs/003-swiss-single-hand/
├── plan.md              # This file
├── research.md          # Phase 0 output (R1–R6)
├── data-model.md        # Phase 1 output (DM1–DM4)
├── quickstart.md        # Phase 1 output (Q1–Q7)
├── checklists/
│   └── requirements.md  # spec quality checklist (done)
├── contracts/
│   └── swiss-single-hand.md  # Phase 1 output (CS1–CS7)
└── tasks.md             # Phase 2 output (/speckit.tasks — NOT created here)
```

### Source Code (repository root)

```text
src/main/java/de/itoast/pairingtimer/theme/SwissTheme.java
    # + drawHand(g, timer, square) overlay between sprite and ring (R2/R3)
src/main/resources/de/itoast/pairingtimer/theme/swiss/watch-dial.png
    # REGENERATED: identical watch, no hands, center cap retained (R1)
src/test/java/de/itoast/pairingtimer/theme/SwissThemeTest.java
    # extended: hand draw-sequence, idle-up probe, countdown-position probes (R6)
tools/sprite/GenerateSwissSpriteMaster.java
    # committed generator (moved from /tmp, hands removed) — dev-only, single-file `java` (R5)
tools/sprite/ProbeSwissSprite.java
    # pixel-probe harness incl. no-hand probes — dev-only (R5/R6)
```

Untouched (frozen): `PiePainter`, `ClassicTheme`, `TimerPanel`, `TimerPanelTest`,
`ThemeCatalog`, `ThemeSettings`, menu wiring, `build.gradle.kts`.

**Structure Decision**: Single-project layout as in 002; the only structural
addition is the dev-only `tools/sprite/` directory (R5).

## Complexity Tracking

> None — Constitution Check passed with no violations (see table above).