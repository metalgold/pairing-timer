# Implementation Plan: Multiplatform Binary Builds (macOS, Windows, Linux)

**Branch**: `005-multiplatform-builds` | **Date**: 2026-12-15 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/005-multiplatform-builds/spec.md`

## Summary

Extend the existing GitHub CI pipeline (feature 004) so that every push to the
default branch and every pull request is built, tested, packaged, and verified
on **macOS, Windows, and Linux**, and each successful run publishes exactly
three downloadable, self-contained per-platform binaries (macOS app bundle,
Windows app-image, and a **new Linux package**).

Technical approach (from research.md): keep the single-workflow, three-parallel
jobs design; add the missing `linux` job on `ubuntu-latest`; add a `packageLinuxApp`
Gradle task that reuses the existing OS-generic `JpackageAppImage` task class
(jpackage `--type app-image`, registered only on Linux hosts); invoke each
platform's packaging task after `./gradlew build` with an output-existence
check; upload `current/PairingTimer/` per job via `actions/upload-artifact@v7`
under three unique artifact names. Because adding Linux as a supported
distribution changes the project's platform guarantee, a **MAJOR constitution
amendment (v3.0.0)** is a required part of this change (FR-006, governance).

Note: the currently implemented `ci.yml` diverges from the 004 contract — it
runs only `./gradlew build` with no packaging step and no artifact upload. This
feature implements the full per-platform packaging + upload behavior for all
three jobs, closing that gap.

## Technical Context

**Language/Version**: Java 25 LTS (Gradle toolchain `languageVersion = 25`,
`options.release = 25`); Gradle 9.9.4 via committed wrapper; workflow YAML
(GitHub Actions).

**Primary Dependencies**: GitHub Actions hosted runners and first-party actions
(`actions/checkout@v7`, `actions/setup-java@v6`, `actions/upload-artifact@v7`);
JDK 25 built-in `jpackage` (packaging output only — not a project dependency,
per constitution Principle II). No new runtime or test dependencies.

**Storage**: N/A (no persistent storage; artifacts live in GitHub Actions run
artifact storage for the repository's default retention).

**Testing**: JUnit Jupiter 6.1.3 + Mockito 5.25.0 via `./gradlew build`/`test`
(JUnit Platform), headless; suite verified headless-safe (004 contract G1).
Pipeline correctness is verified end-to-end on the hosted runners (no new unit
tests; the change is build/CI configuration).

**Target Platform**: CI — `macos-latest`, `windows-latest`, `ubuntu-latest`
hosted runners. End-user distributions — macOS app bundle, Windows portable
app-image, Linux app-image package (each with bundled runtime).

**Project Type**: Single-module Java Swing desktop app (`de.neuland:pairing-timer`)
plus its CI pipeline configuration.

**Performance Goals**: End-to-end verification under 15 minutes (SC-003);
platform jobs run in parallel so the third platform does not materially increase
wall-clock time; per-job `timeout-minutes: 15` (FR-009).

**Constraints**: Zero secrets (FR-007, fork PRs must work); zero runtime
dependencies (Principle II); no installer tooling (jpackage `app-image` type
only — no WiX, no pkgbuild/dpkg/rpm); artifacts delivered as run artifacts, not
formal releases (spec assumption); default branch is `main` (repo migrated
master → main, 2026-12; trigger conforms to the 004/005 contract C2).

**Scale/Scope**: ~30 source files, one Gradle module, three CI jobs, three
uploaded artifacts per successful run.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Status | Notes |
|-----------|--------|-------|
| I. Single Purpose, Small Footprint | ✅ Pass | No application-feature changes; change is confined to CI configuration, one new packaging task, and governance. No new abstractions or UI. |
| II. Java 25 LTS, Zero Runtime Dependencies | ✅ Pass | No new runtime dependencies. jpackage-bundled runtimes are packaging outputs, explicitly allowed by the v2.0.0 rationale. Java 25 baseline unchanged. |
| III. Composition over Inheritance | ✅ Pass | The new Linux task reuses the existing `JpackageAppImage` class by composition/registration — no inheritance introduced. |
| IV. Headless-Testable Core | ✅ Pass | No core-logic changes. The full suite must pass headless on the new Linux runner; the suite is verified headless-safe (004 contract G1). A display-requiring test failing (rather than silently skipping) on Linux is the desired behavior (spec edge case). |
| V. Cross-Platform, Zero-Config Launch | ⚠️ Conditional pass | This feature **adds Linux as a supported distribution**, which changes the platform guarantee enumerated in Principle V. Per Governance this is a **MAJOR amendment** and MUST be made before merge (FR-006). The amendment is therefore a required deliverable of this feature, not an afterthought. Zero-config launch is unaffected. |

**Gate result**: PASS, conditional on the v3.0.0 constitution amendment being
delivered as part of this change (tracked in Complexity Tracking and in
research.md R7). No unjustified violations.

**Post-design re-check (after Phase 1)**: PASS — unchanged. The design
(research.md R1–R10, data-model.md, contracts/) introduces no new principle
tension: the only build change is the `packageLinuxApp` registration reusing the
existing task class (Principle III ✅), the Linux distribution's runtime is a
jpackage packaging output (Principle II ✅), no core logic or UI is touched
(Principle I/IV ✅), and the platform-guarantee expansion remains governed by
the v3.0.0 amendment deliverable (Principle V — conditional, now explicitly
contracted in ci-workflow C7 and gradle-task-contract G7).

## Project Structure

### Documentation (this feature)

```text
specs/005-multiplatform-builds/
├── plan.md              # This file (/speckit.plan command output)
├── research.md          # Phase 0 output (/speckit.plan command)
├── data-model.md        # Phase 1 output (/speckit.plan command)
├── quickstart.md        # Phase 1 output (/speckit.plan command)
├── contracts/           # Phase 1 output (/speckit.plan command)
│   ├── ci-workflow.md
│   └── gradle-task-contract.md
└── tasks.md             # Phase 2 output (/speckit.tasks command - NOT created by /speckit.plan)
```

### Source Code (repository root)

```text
.github/
└── workflows/
    └── ci.yml                 # MODIFIED: add linux job, packaging steps, artifact upload (3 jobs)

build.gradle.kts               # MODIFIED: register packageLinuxApp on Linux hosts (reuses JpackageAppImage)

.specify/
└── memory/
    └── constitution.md        # MODIFIED: v3.0.0 MAJOR amendment — Linux added to platform guarantee (FR-006)

current/                       # packaging output per OS (git-ignored per .gitignore); not a source change
src/                           # application sources — UNCHANGED
test/                          # legacy dir — UNCHANGED
```

**Structure Decision**: Single-project layout (Option 1) retained. This feature
introduces no new source directories; changes are confined to the CI workflow
file, one Gradle task registration in `build.gradle.kts`, the constitution
amendment, and this feature's documentation. The per-platform packaging output
continues to land in `current/PairingTimer/` exactly as the existing macOS and
Windows tasks do.

## Complexity Tracking

> **Fill ONLY if Constitution Check has violations that must be justified**

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|-------------------------------------|
| Platform guarantee expansion (Principle V): Linux added as a supported native distribution | The user's request explicitly names Linux binaries, and the resolved FR-005 requires a native self-contained distribution per platform. | Rejected "portable jar on all three" (Option B) because it does not deliver three distinct native binaries and leaves Linux without parity; it would also under-deliver the stated requirement. The expansion is handled through the proper governance path (MAJOR amendment), not by silently breaking Principle V. |