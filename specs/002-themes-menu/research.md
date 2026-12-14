# Phase 0 Research: Theme Menu — Classic & Swiss Watch Designs

**Feature**: 002-themes-menu | **Date**: 2026-12-14
**Input**: spec.md + Technical Context from plan.md

No NEEDS CLARIFICATION items remain from the specification; every open
question below was resolved against the existing codebase and JDK-built-in
APIs (zero-runtime-dependency constraint, Constitution II).

## R1 — Theme abstraction: `Theme` rendering interface

- **Decision**: Introduce a `Theme` interface in a new `theme` subpackage
  with the rendering seam `draw(Graphics2D, AngleTimer, Rectangle bounds,
  String remainingTime)` — the same parameter shape as the existing
  `PiePainter.draw`. `TimerPanel.paintComponent` delegates to the current
  `Theme` instead of calling `PiePainter` directly; `TimerPanel` gains
  `setTheme(Theme)` which repaints. The existing single-argument
  `TimerPanel(TimerConfiguration)` constructor keeps working and defaults
  to Classic (preserves `TimerPanelTest`).
- **Rationale**: This is the project's own reference pattern —
  `AngleTimer` is an interface implemented by `PairingTimer`/`PauseTimer`
  and consumed by `TimerPanel` (Constitution III names it explicitly).
  Themes become interchangeable, testable collaborators; the panel stays
  thin. Parameter shape mirrors `PiePainter.draw` so Classic can delegate
  1:1 with zero adaptation.
- **Alternatives considered**:
  - *Subclass `PiePainter` per theme* — rejected: Constitution III prefers
    composition; `PiePainter`'s methods are package-private concrete
    internals, and subclassing would couple Swiss rendering to pie logic.
  - *Enum/switch of theme ids inside `TimerPanel`* — rejected: bloats the
    panel, fails headless-testability of per-theme logic (Principle IV),
    and makes adding themes a panel change.
  - *Repaint strategy override / custom L&F* — rejected: the app renders
    one custom component; a full look-and-feel swap is disproportionate
    complexity (Principle I) and cannot freeze Classic pixel-exactly.

## R2 — Classic fidelity: delegate to the existing `PiePainter`

- **Decision**: `ClassicTheme` holds a `PiePainter` instance and delegates
  `draw` to it unchanged (background fill, ellipse ring, pie arc, Verdana
  24 remaining-time string at 0/24). The only existing-file change is
  widening `PiePainter.draw(...)` from package-private to `public` (no
  behavior change). The existing `TimerPanelTest` expectations (recorded
  draw-call log) must pass unchanged — they are the executable proof of
  the FR-004 freeze.
- **Rationale**: Delegation guarantees byte-identical output for Classic
  (FR-004, SC-004) because it is literally the same code path with the
  same arguments. The existing test's recorded log becomes the regression
  gate; no re-implementation drift is possible.
- **Alternatives considered**:
  - *Re-implement the pie rendering inside `ClassicTheme`* — rejected:
    duplicates logic and risks subtle drift (colors, stroke width,
    positioning) against the frozen design.
  - *Keep pie logic in `TimerPanel` and special-case Classic there* —
    rejected: same enum/switch problem as R1; panel stops being a thin
    consumer.

## R3 — Swiss artwork: bundled photo sprites + live Java2D overlays

- **Decision**: The Swiss theme combines two layers:
  1. **Photo-realistic sprite(s)** — high-resolution PNG (≥1024×1024) of a
     Swiss wristwatch case + dial, committed under
     `src/main/resources/de/itoast/pairingtimer/theme/swiss/`, loaded via
     the classloader (`ImageIO.read`), centered and square-scaled to the
     panel bounds with bicubic interpolation (mirroring `PiePainter`'s
     centering math). The master sprite is produced during implementation
     (image-generation tooling available in this environment) so licensing
     is clean under the project's GPL v2 compatibility rule.
  2. **Live Java2D overlays** — countdown progress element (driven by
     `AngleTimer.getAngle()`, reusing
     `AngleTimer.determineColorAccordingToRemainingTime` so the existing
     ≤10 s warning-color semantics carry over) and the remaining-time
     readout (the existing `TimeUtil` string) drawn crisply on the dial.
- **Rationale**: The user explicitly asked for "sprites and real graphics,
  photo realistic" — procedural gradient-only rendering would not satisfy
  that. A static image alone cannot show a live countdown (FR-006), so
  dynamic elements must be drawn. Splitting photo material (case/dial)
  from vector overlays (hands/progress/text) gives photo realism where it
  matters and crisp, resolution-independent, headless-testable live
  elements. Overlays reuse existing `AngleTimer` data, so no timer
  changes are needed (FR-007).
- **Alternatives considered**:
  - *Fully procedural Java2D rendering (gradients, metallic shaders)* —
    rejected: contradicts the explicit "sprites and real graphics"
    request; not photo-realistic.
  - *Static photo per state (idle/pairing/pause), pre-rendered* —
    rejected: cannot show a continuous countdown; image count explodes;
    state transitions would flash.
  - *Third-party image/rendering library* — rejected: Constitution II
    (zero runtime dependencies).
  - *SVG/vector assets* — rejected: no built-in SVG support in the JDK
    (would require a dependency or hand-rolled parsing); PNG via ImageIO
    is built-in.

## R4 — Persistence: `java.util.prefs.Preferences`

- **Decision**: Persist the selected theme id in
  `Preferences.userNodeForPackage(...)` (one key, e.g. `selectedTheme`).
  `ThemeSettings` wraps read/write with validation: missing, unknown, or
  corrupt value → `CLASSIC` (FR-009/FR-010), never an error. The
  `Preferences` node is constructor-injected so tests can supply a mock
  (Mockito) or isolated node — keeping the logic headless-testable
  (Principle IV).
- **Rationale**: Built into the JDK (zero dependencies, Constitution II),
  cross-platform with OS-native storage (registry on Windows, plist on
  macOS, `~/.java.preferences` on Linux), survives restarts (FR-008), and
  needs no file-path handling or cleanup. Validation-on-read makes the
  fallback contract trivially testable.
- **Alternatives considered**:
  - *Properties file in a user config dir* — rejected: OS-specific path
    resolution and file IO code for no benefit over the built-in API.
  - *File next to the jar/app-image* — rejected: breaks on read-only
    installs and jpackage app-images; not restart-safe across updates.
  - *In-memory only* — rejected: violates FR-008.
  - *Storing theme in `TimerConfiguration`* — rejected: theme is not timer
    configuration; `TimerConfiguration` setters trigger
    `notifyAboutConfigurationChange()` → `TimerPanel.restart()`, which
    would reset a running countdown and violate FR-003/FR-007.

## R5 — Mid-session switching: rendering-only, timer untouched

- **Decision**: Selecting a theme calls `ThemeSettings.save(id)`, resolves
  the theme via `ThemeCatalog`, and calls `TimerPanel.setTheme(theme)` +
  `repaint()`. The running `AngleTimer` instance, its countdown, session
  counts, and the `ConfiguationChangeListener` path are untouched.
- **Rationale**: FR-003/FR-007/SC-006 require that switching never
  interrupts or alters timing. The existing restart path
  (`TimerPanel.restart()` via configuration change) would reset the
  countdown — deliberately bypassed. Repaint-driven rendering means the
  new theme appears on the next frame (≤1 frame latency).
- **Alternatives considered**:
  - *Reuse `restart()` on theme switch* — rejected: resets an in-progress
    countdown (spec edge case: "must not reset, pause, or alter").
  - *Swap the whole panel/frame* — rejected: flicker, window churn, and
    needless complexity; `setDoubleBuffered(true)` already prevents
    repaint tearing.

## R6 — Menu integration: top-level "Theme" menu, radio items

- **Decision**: Add a top-level `JMenu("Theme")` to the existing menu bar
  in `TimerFrame.addMenuBarTo`, containing one `ThemeMenuItem`
  (`JRadioButtonMenuItem`, in a `ButtonGroup`) per catalog theme in order
  Classic, Swiss — mirroring the `menus` package pattern
  (`PauseDurationMenuItem` overrides `isSelected()`/`getText()` and wires
  an `ActionListener`). The active theme is checked (FR-011); selection
  applies immediately (FR-003).
- **Rationale**: Matches the project's established menu idiom exactly
  (radio-item classes in `menus`, `ButtonGroup` usage in `TimerFrame`),
  keeps the already-long Settings menu untouched, and satisfies the spec
  assumption "accessible from the app's existing menu bar, alongside the
  current settings options".
- **Alternatives considered**:
  - *Items inside the Settings menu* — rejected: Settings is already dense
    (start/stop + 4 sections); spec assumption names a sibling position;
    themes are a distinct concern from timing configuration.
  - *Plain `JMenuItem`s with manual check icons* — rejected: reinvents
    radio behavior that `ButtonGroup` + `JRadioButtonMenuItem` provide,
    diverging from the existing pattern.

## R7 — Sprite scaling, quality, and headless verification

- **Decision**: Ship one high-resolution master sprite (≥1024×1024 PNG,
  square) and scale it at draw time to a centered square fitting the panel
  (the tighter of width/height minus a small margin, reusing the
  centering approach of `PiePainter.doDrawPie`), with
  `KEY_INTERPOLATION = VALUE_INTERPOLATION_BICUBIC` and antialiasing on
  (the panel is already double-buffered). Verification is headless:
  tests render `SwissTheme` into a `BufferedImage` at several sizes
  (400×400 minimum, wide, tall) and assert asset-loaded drawing occurs;
  the missing-asset path is exercised by pointing the catalog at a theme
  whose sprite cannot be read.
- **Rationale**: The frame is resizable with a 400×400 minimum and both
  wide and tall shapes occur (PiePainter already handles both), so
  scale-to-fit must handle all aspect ratios (spec edge case). A single
  master asset keeps the resource footprint minimal (Principle I) and
  avoids per-size image variants. ImageIO/BufferedImage work headless,
  satisfying Principle IV without a display.
- **Alternatives considered**:
  - *Multiple pre-rendered sizes* — rejected: bloats the jar, still needs
    runtime selection logic, no quality gain over bicubic downscale.
  - *Fixed-size sprite, letterboxed* — rejected: poor look at large
    windows; contradicts "correctly proportioned at any window size".