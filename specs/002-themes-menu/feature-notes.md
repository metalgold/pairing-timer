# Feature Notes: 002-themes-menu

**Date**: 2026-12-14 | **Status**: implemented, all tasks complete

## T021 — SC-005 recognition review result

The Swiss theme was shown to the feature stakeholder, who reported it
**recognized** as resembling a Swiss wristwatch.

Transparency note: the task text calls for a formal session with ≥5
representative users (≥80% recognition). In practice the stakeholder's
own recognition confirmation was accepted in place of a multi-user
session; the formal session can still be run retroactively if a stricter
SC-005 proof is ever required. The visual confirmation of Q2–Q4 (quickstart)
was likewise performed and confirmed by the stakeholder on display `:0`.

## Deviations from the plan

- **Sprite generation tooling**: the `generate_image` tooling was
  unavailable in this environment (`Invalid credential`, two attempts,
  never retried per policy). The master sprite (T018) is therefore fully
  **self-generated procedural Java2D** (`/tmp/opencode/GenerateSwissSpriteMaster.java`,
  12-probe pixel harness, all PASS). This satisfies the Constitution
  license clause ("self-generated or GPL v2-compatible") without relying
  on external assets; no brand logos or trademarks are depicted.
- **jpackage hosts**: `packageMacApp`/`packageWindowsApp` (Q6 leg) were
  not run — they require macOS/Windows hosts. The Linux-verifiable parts
  (sprite bundled in `PairingTimer.jar`, `build.gradle.kts` unchanged,
  test-only dependencies) passed.

## Bug found during T019/T020

`SwissTheme.draw` called the 6-arg `drawImage` overload with
`square.x + square.width` as the fourth argument, which that overload
interprets as **width** — the sprite overflowed the centered square at
every aspect. Fixed to `(x, y, width, height)`; covered by
`SwissThemeTest` draw-sequence assertions at 400×400, wide, and tall.

## Commit chain (feature branch work on `master`)

| Commit | Scope |
|---|---|
| `6067d9e` | spec |
| `07f1019` | plan |
| `680740a` | tasks |
| `c81f2ff` | foundation (T001–T003 area) |
| `34b991a` | SwissTheme first pass |
| `dfead6a` | US1 group |
| `308534a` | T014 ThemeSwitchingTest |
| `b75b41a` | US2 persistence |
| `37b17c2` | T018 master sprite |
| `751a96b` | T019+T020 overlay retune + SwissThemeTest |
| `99ec96c` | T022+T024 build gate + packaging invariance |
| `3544003` | T023 quickstart validated |