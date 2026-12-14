# Implementation Plan: GitHub CI Pipeline (Test & Build)

**Branch**: `004-github-ci-pipeline` | **Date**: 2026-12-14 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/004-github-ci-pipeline/spec.md`

## Summary

Add a GitHub Actions workflow that verifies and builds the PairingTimer
desktop app on every push to `main` and every pull request targeting `main`.
One workflow file, two jobs (one per OS, run in parallel): each job checks
out the repo, provisions Java 25 (Temurin via `setup-java`), runs the full
Gradle test suite and build (`./gradlew build`), then verifies the native
packaging of its own platform (`packageMacApp` on macOS,
`packageWindowsApp` on Windows). Successful jobs upload the plain jar as a
downloadable artifact; per-platform bundles are verified but not published
(release publishing is out of scope, per spec assumption). No secrets, no
external services, bounded runtime, superseded runs cancelled in favor of
the latest (FR-001..FR-010, SC-001..SC-005).

## Technical Context

**Language/Version**: Java 25 LTS (Gradle toolchain `languageVersion = 25`,
`options.release = 25`); build tool Gradle 9.9.4 via the committed wrapper
(`gradlew` / `gradlew.bat` — both are tracked, so identical commands work on
all runners).

**Primary Dependencies**: None new. Test scope only: JUnit Jupiter 6.1.3
(`junit-bom`), Mockito 5.25.0. The pipeline itself uses GitHub-hosted
Actions only: `actions/checkout` (v7), `actions/setup-java` (v6),
`actions/upload-artifact` (v7). Actions are CI tooling, not project
dependencies — Principle II's zero-runtime-dependency rule is untouched.

**Storage**: N/A. Build artifacts live only in GitHub Actions artifact
storage (ephemeral, per-run, downloadable from the run). Release binaries
continue to live in `current/` in the repo (unchanged behavior).

**Testing**: `./gradlew test` (JUnit Platform via `useJUnitPlatform()`),
run headless. The suite is already headless-capable (Constitution IV:
`TimerPanelTest` uses a fake `Graphics2D`; `SwissThemeTest` renders into
`BufferedImage`s), so no display is needed on the runners.

**Target Platform**: GitHub-hosted runners only — `macos-latest`
(macOS 26, arm64) and `windows-latest` (Windows Server 2025, x64). The
macOS job is required because `packageMacApp` is registered only on macOS
hosts and `packageWindowsApp` only on Windows hosts (build.gradle.kts
OS-conditional registration; spec edge case: "the pipeline MUST run each on
its matching environment").

**Project Type**: desktop-app (Java Swing) + declarative CI configuration
(GitHub Actions YAML workflow, versioned in-repo).

**Performance Goals**: test+build+packaging job under ~5 minutes; full
pipeline (two parallel jobs) under 15 minutes end to end (SC-003).

**Constraints**: zero secrets (FR-007, fork-PR-safe); bounded runtime per
run (FR-009 — job `timeout-minutes`); unique artifact names per run
(matrix jobs must not collide, upload-artifact v4+ requirement); no
publishing/release behavior (out of scope); headless only — no display
requirements may be silently skipped (spec edge case).

**Scale/Scope**: one new file `.github/workflows/ci.yml`; two jobs; zero
changes to application sources or the Gradle build (all required tasks —
`test`, `build`, `jar`, `packageMacApp`, `packageWindowsApp` — already
exist).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Status | Evidence |
|-----------|--------|----------|
| I. Single Purpose, Small Footprint | ✅ PASS | CI automates the existing build/test/packaging commands; adds no app feature, no abstraction, no dependency. One workflow file is the minimal mechanism for FR-001..FR-010. |
| II. Java 25 LTS Baseline, Zero Runtime Dependencies | ✅ PASS | Workflow provisions exactly the Java 25 baseline via Temurin (`setup-java`, `java-version: '25'`), matching the toolchain; zero project dependencies added (Actions are CI tooling, not compile/runtime scope). |
| III. Composition over Inheritance | ✅ PASS (N/A) | No application classes touched; a workflow file is declarative configuration, not code structure. |
| IV. Headless-Testable Core | ✅ PASS | The pipeline runs the FULL suite (`./gradlew test` / `build`) on headless runners — this is precisely the enforcement mechanism Principle IV asks for ("the full test suite MUST pass before any change is committed"). Suite is already headless-safe. |
| V. Cross-Platform, Zero-Config Launch | ✅ PASS | All three distributions are verified every run: plain jar (`build`/`jar` on both OSes), macOS app bundle (`packageMacApp` on the macOS job), Windows app-image (`packageWindowsApp` on the Windows job). Per-OS jobs are structurally required because the tasks are registered per host OS. |

**Gate result**: PASS on all principles — no violations, no Complexity
Tracking entries needed. Re-check after Phase 1: still PASS (see below).

## Project Structure

### Documentation (this feature)

```text
specs/004-github-ci-pipeline/
├── plan.md              # This file (/speckit.plan command output)
├── research.md          # Phase 0 output (/speckit.plan command)
├── data-model.md        # Phase 1 output (/speckit.plan command)
├── quickstart.md        # Phase 1 output (/speckit.plan command)
├── contracts/           # Phase 1 output (/speckit.plan command)
│   └── ci-workflow.md   # Workflow contract: triggers, jobs, steps, invariants
└── tasks.md             # Phase 2 output (/speckit.tasks command - NOT created by /speckit.plan)
```

### Source Code (repository root)

```text
.github/
└── workflows/
    └── ci.yml           # NEW: the entire pipeline (FR-010: versioned in-repo)

src/                     # UNCHANGED
├── main/java/de/itoast/pairingtimer/   # App, TimerPanel, AngleTimer, theme/
└── test/java/de/itoast/pairingtimer/  # TimerPanelTest, theme/SwissThemeTest

build.gradle.kts         # UNCHANGED (test/build/jar/packageMacApp/packageWindowsApp
                         # already exist; no new tasks needed)
gradlew, gradlew.bat     # UNCHANGED (committed wrapper, used by both jobs)
```

**Structure Decision**: Single project (Option 1 semantics, adapted to this
repo's Gradle layout). The feature touches exactly one new path —
`.github/workflows/ci.yml` — plus the feature documentation under
`specs/004-github-ci-pipeline/`. No source, build-script, or wrapper changes
are planned; if Phase 1 design reveals a gap (e.g., a task missing for CI),
it would be surfaced as a task, not silently added.

## Constitution Check (post-Phase 1 re-check)

Re-checked after research.md, data-model.md, contracts/, quickstart.md:

| Principle | Status | Delta |
|-----------|--------|-------|
| I | ✅ PASS | Design adds only one workflow file + docs; no app-scope growth. |
| II | ✅ PASS | Design pins Temurin 25 explicitly; confirms zero dependency additions. |
| III | ✅ PASS | No structural code change. |
| IV | ✅ PASS | Design runs the full suite headless on both OSes; headless-safety already proven by the test sources. |
| V | ✅ PASS | Design verifies all three distributions per run, per-OS jobs matching the OS-conditional task registration. |

**Result**: PASS, no violations. Complexity Tracking remains empty.
