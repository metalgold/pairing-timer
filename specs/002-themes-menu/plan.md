# Implementation Plan: Theme Menu — Classic & Swiss Watch Designs

**Branch**: `002-themes-menu` | **Date**: 2026-12-14 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/002-themes-menu/spec.md`

## Summary

Add a **Theme** menu to the Swing timer frame that switches the timer's
visual presentation between two themes: **Classic** — a byte-exact freeze of
the current `PiePainter` rendering (FR-004) — and **Swiss** — a
photo-realistic Swiss wristwatch presentation built from bundled
high-resolution raster sprites (watch case/dial) with live Java2D overlay
elements (countdown progress, remaining-time readout) so the countdown
stays legible in every state (FR-005/FR-006). The selected theme persists
across restarts via the JDK-built-in `java.util.prefs` API (FR-008);
missing/corrupt state falls back to Classic without errors (FR-009/FR-010).

Technical approach: a `Theme` rendering interface composed into
`TimerPanel`, mirroring the established `AngleTimer` pattern
(Constitution III), with a new `theme` subpackage holding the interface,
catalog, settings, and the two implementations. Theme switching is
rendering-only — the running `AngleTimer` instance is never touched — so
timing behavior is provably unaffected (FR-007, SC-006).

## Technical Context

**Language/Version**: Java 25 LTS (Gradle toolchain `languageVersion = 25`,
compiler `options.release = 25`)

**Primary Dependencies**: none at runtime (Constitution II). JDK-only APIs:
Swing/AWT 2D (`java.awt`, `java.awt.geom`), `javax.imageio.ImageIO`,
`java.util.prefs.Preferences`. Test scope only: JUnit Jupiter 6.1.3,
Mockito 5.25.0.

**Storage**: `java.util.prefs.Preferences` (JDK-built-in; OS-native backend:
Windows registry, macOS plist, `~/.java` on Linux) — one key holding the
selected theme id. No files managed by the app itself.

**Testing**: `./gradlew test` — JUnit Jupiter 6.1.3 + Mockito 5.25.0 using
the established headless patterns from `TimerPanelTest`: fake `Graphics2D`
recording draw calls, mocked `AngleTimer`, `BufferedImage` for sprite
rendering (ImageIO is headless-safe).

**Target Platform**: desktop Linux/macOS/Windows on Java 25+ runtime;
plain jar + jpackage app-images (macOS/Windows) — packaging inputs
unchanged, assets ride inside the jar (Constitution V).

**Project Type**: desktop Swing application; single Gradle module; flat
root package `de.itoast.pairingtimer` plus `menus` subpackage (existing
convention) and a new `theme` subpackage.

**Performance Goals**: theme switch visible on the next repaint (≤1 frame;
the existing 1 Hz tick is unaffected); Swiss sprite decode + first render
< 2 s at startup; full menu navigation + switch < 10 s (SC-001).

**Constraints**: zero runtime dependencies; Classic rendering frozen exactly
(FR-004); window minimum 400×400 and resizable — Swiss sprites must scale
cleanly at any supported size; all new logic headless-testable
(Constitution IV); sprite assets must be GPL v2-compatible or self-generated
(license clause, Constitution stack section).

**Scale/Scope**: 2 themes, 1 persisted setting, 1 new top-level menu,
~6 new classes + PNG sprite(s); no database, no new Gradle module, no
public API surface beyond the UI.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Assessment | Status |
|---|---|---|
| I. Single Purpose, Small Footprint | Themes are a presentation concern of the same pairing/pause timer — the user explicitly requested the choice of how the timer looks. No new capability, no scope creep; the `Theme` abstraction is the minimum needed to make Classic and Swiss interchangeable. | ✅ PASS |
| II. Java 25 LTS, Zero Runtime Dependencies | Everything used is JDK-built-in: Swing/AWT 2D, `javax.imageio`, `java.util.prefs`. PNG sprites are bundled resources, not dependencies. No new library, no Java bump. | ✅ PASS |
| III. Composition over Inheritance | `Theme` interface with `ClassicTheme`/`SwissTheme` implementations composed into `TimerPanel` — the same pattern as `AngleTimer`/`PairingTimer`/`PauseTimer`/`TimerPanel`. `ClassicTheme` *delegates to* the existing `PiePainter` rather than subclassing it. No inheritance introduced. | ✅ PASS |
| IV. Headless-Testable Core | Theme id parsing, settings load/save/fallback, and catalog resolution live in plain non-Swing classes with injectable seams (constructor-injected `Preferences`, catalog lookup). Rendering is exercisable headless: fake `Graphics2D` (existing `TimerPanelTest` pattern) + `BufferedImage` sprite rendering. Tests ship with the feature. | ✅ PASS |
| V. Cross-Platform, Zero-Config Launch | Zero-arg launch unchanged: default theme is Classic. Positional CLI arguments untouched. Sprites inside `src/main/resources` ship in `PairingTimer.jar`, so the `jar` task and both jpackage tasks (which stage the jar) need no changes. | ✅ PASS |

**Gate result**: PASS — no violations, no Complexity Tracking entries needed.

**Post-Phase-1 re-check**: the design artifacts (data-model.md D1–D6,
contracts C1–C6) introduce no inheritance, no runtime dependency, no
storage outside `java.util.prefs`, and no launch-behavior change. All five
principles still PASS.

## Project Structure

### Documentation (this feature)

```text
specs/002-themes-menu/
├── plan.md              # This file (/speckit.plan command output)
├── research.md          # Phase 0 output (/speckit.plan command)
├── data-model.md        # Phase 1 output (/speckit.plan command)
├── quickstart.md        # Phase 1 output (/speckit.plan command)
├── contracts/           # Phase 1 output (/speckit.plan command)
│   └── theme-behavior.md
└── tasks.md             # Phase 2 output (/speckit.tasks command - NOT created by /speckit.plan)
```

### Source Code (repository root)

```text
src/
├── main/
│   ├── java/de/itoast/pairingtimer/
│   │   ├── App.java                          # wiring: resolve theme from settings, hand to panel/frame
│   │   ├── TimerFrame.java                   # + addThemeMenuTo(menuBar) — new top-level "Theme" menu
│   │   ├── TimerPanel.java                   # holds current Theme; paintComponent delegates; setTheme() repaints
│   │   ├── PiePainter.java                   # unchanged rendering; draw() visibility widened to public for ClassicTheme
│   │   ├── AngleTimer.java                   # unchanged (reference pattern)
│   │   ├── PairingTimer.java                 # unchanged
│   │   ├── PauseTimer.java                   # unchanged
│   │   ├── TimerConfiguration.java           # unchanged (theme is NOT timer config; no restart on theme switch)
│   │   ├── TimeUtil.java                     # unchanged
│   │   ├── ConfiguationChangeListener.java   # unchanged
│   │   ├── menus/                            # existing duration/session menu items — unchanged
│   │   │   └── ThemeMenuItem.java            # NEW: JRadioButtonMenuItem per theme (menus-package pattern)
│   │   └── theme/                            # NEW subpackage
│   │       ├── Theme.java                    # rendering interface: draw(Graphics2D, AngleTimer, Rectangle, String)
│   │       ├── ThemeId.java                  # enum CLASSIC/SWISS with string ids + tolerant fromString
│   │       ├── ThemeCatalog.java             # ordered registry: list(), resolve(ThemeId), Swiss availability check
│   │       ├── ThemeSettings.java            # java.util.prefs load/save + validation → Classic fallback
│   │       ├── ClassicTheme.java             # delegates to PiePainter (frozen rendering)
│   │       └── SwissTheme.java               # sprite layers + Java2D overlays; asset probe → availability
│   └── resources/de/itoast/pairingtimer/theme/swiss/
│       └── watch-dial.png                    # NEW: photo-realistic master sprite (≥1024×1024), committed
└── test/java/de/itoast/pairingtimer/
    ├── TimerPanelTest.java                   # extended: existing expectations must still pass unchanged (FR-004 freeze)
    └── theme/
        ├── ThemeIdTest.java                  # id parsing, unknown → CLASSIC
        ├── ThemeSettingsTest.java            # save/load round-trip, missing/corrupt → CLASSIC (mocked Preferences)
        ├── ThemeCatalogTest.java             # menu order, resolution, unavailable-Swiss resolution
        ├── ClassicThemeTest.java             # headless render equivalence vs PiePainter output
        └── SwissThemeTest.java               # asset load from classpath, headless render, missing-asset fallback
```

**Structure Decision**: single-module layout preserved (no new Gradle
module — Constitution I). Theme code lives in a new `theme` subpackage,
mirroring the existing `menus` subpackage convention; the menu entry point
follows the established `JRadioButtonMenuItem` pattern from
`menus/PauseDurationMenuItem.java`. No existing class changes behavior;
the only edits to existing files are additive (menu wiring, panel
delegation, `PiePainter.draw` visibility).

## Complexity Tracking

> No Constitution Check violations — section intentionally empty.