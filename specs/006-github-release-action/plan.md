# Implementation Plan: GitHub Release Publishing for All Three Platform Binaries

**Branch**: `006-github-release-action` | **Date**: 2026-12-15 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/006-github-release-action/spec.md`

## Summary

Add an automated release pipeline that publishes a GitHub Release — with exactly
three downloadable, self-contained platform binaries (macOS app bundle, Windows
app-image, Linux app-image) — whenever a version tag (`v*`) is pushed or a
maintainer manually triggers the workflow for a chosen tag.

Technical approach (from research.md): a new, self-contained workflow
`.github/workflows/release.yml` with three parallel build jobs that mirror the
existing `ci.yml` jobs (checkout → setup Java 25 → `./gradlew build` → platform
packaging task + existence check), extended by a per-platform archiving step
(`ditto`/`7z`/`tar`, native tooling, run in the platform's own job so bundle
metadata and permissions survive) that uploads exactly one archive artifact per
platform. A fourth `release` job (`needs:` all three) validates the tag, checks
that exactly three archives arrived, and publishes via the GitHub CLI
(`gh release create <tag> <archives> --generate-notes --verify-tag`) using the
default workflow token (`GH_TOKEN: ${{ github.token }}`, `permissions:
contents: write`). Any build failure skips the release job entirely
(fail-closed); an already-existing release makes `gh release create` fail
natively (`already_exists`), which satisfies the no-duplicates requirement
without extra machinery. The existing `ci.yml` and `build.gradle.kts` are NOT
modified (FR-011); the release workflow reuses the packaging tasks and their
output contracts from feature 005 (gradle-task-contract G1–G8).

## Technical Context

**Language/Version**: Java 25 LTS (Gradle toolchain `languageVersion = 25`,
`options.release = 25`); Gradle 9.9.4 via committed wrapper; GitHub Actions
workflow YAML; Bash (POSIX) step scripts; GitHub CLI (`gh` 2.x, preinstalled on
hosted runners).

**Primary Dependencies**: GitHub Actions first-party actions only
(`actions/checkout@v7`, `actions/setup-java@v6`, `actions/upload-artifact@v7`,
`actions/download-artifact@v7` — versions aligned with the existing `ci.yml`);
`gh` CLI (runner-provided, first-party); default workflow token via the
`github.token` context. No new project runtime or test dependencies (Constitution
Principle II); no third-party actions (FR-008, research.md R3).

**Storage**: N/A — no persistent application storage. Release assets live in
GitHub Releases storage; intermediate archives live in the run's artifact
storage (default retention).

**Testing**: JUnit Jupiter 6.1.3 + Mockito 5.25.0 via `./gradlew build` on all
three platform runners — the full suite is the release gate (FR-003/FR-004).
Workflow correctness is verified end-to-end per `quickstart.md` (no unit tests
for YAML; the change is build/CI configuration).

**Target Platform**: CI — `macos-latest`, `windows-latest`, `ubuntu-latest`
hosted runners. End-user distributions — the same three native self-contained
app images the project already produces (macOS app bundle, Windows app-image,
Linux app-image), each archived as a single file for release attachment.

**Project Type**: Single-module Java Swing desktop app (`de.neuland:pairing-timer`)
plus its CI/release pipeline configuration.

**Performance Goals**: Tag push → all three binaries downloadable within 30
minutes (SC-002); build jobs bounded at 15 minutes each (as in `ci.yml`),
release job bounded at 10 minutes (FR-010); the three build jobs run in
parallel.

**Constraints**: Zero manually provisioned secrets — only the default workflow
token (`github.token` context, no `secrets.*` references) (FR-008); no
installer tooling (jpackage `app-image` only, no WiX/pkgbuild/dpkg/rpm);
`ci.yml` and `build.gradle.kts` unchanged (FR-011); zero runtime dependencies
(Principle II); tag names are user input and MUST be passed via `env:` (never
inline-interpolated into scripts) and quoted.

**Scale/Scope**: One new workflow file, four jobs (three build + one release),
three archives and three release attachments per successful run; no application
source changes.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Status | Notes |
|-----------|--------|-------|
| I. Single Purpose, Small Footprint | ✅ Pass | No application-feature changes; the change is confined to one new workflow file. No new abstractions, dependencies, or UI. |
| II. Java 25 LTS, Zero Runtime Dependencies | ✅ Pass | No new runtime/test dependencies. The release tooling (`gh` CLI) is runner-provided infrastructure, not a project dependency. jpackage-bundled runtimes remain packaging outputs. |
| III. Composition over Inheritance | ✅ Pass | No application code. The workflow reuses the existing `packageMacApp`/`packageWindowsApp`/`packageLinuxApp` tasks and the 005 contract guarantees (G4–G7) as-is. |
| IV. Headless-Testable Core | ✅ Pass | No core-logic changes. The release gate runs the full headless suite (`./gradlew build`) on all three runners before anything is published; a display-requiring test fails the run rather than skipping (desired, per 004 contract G1). |
| V. Cross-Platform, Zero-Config Launch | ✅ Pass | No change to the supported-distribution guarantee (still plain jar + the three native app images, constitution v3.0.0). Releases are a new *distribution channel* for the existing four distributions; the packaged apps keep their zero-config, bundled-runtime launch behavior. No amendment required. |

**Gate result**: PASS — no violations, no amendment required (unlike feature
005, this feature does not expand the platform guarantee).

**Post-design re-check (after Phase 1)**: PASS — unchanged. The design
(research.md R1–R10, data-model.md, contracts/release-workflow.md) adds one
workflow file only: no Gradle change (tasks reused per 005 contracts), no new
dependencies (first-party actions + runner-provided `gh` + default token), no
core logic or UI touched, and the platform guarantee is untouched (Principle V
✅ unconditionally).

## Project Structure

### Documentation (this feature)

```text
specs/006-github-release-action/
├── plan.md              # This file (/speckit.plan command output)
├── research.md          # Phase 0 output (/speckit.plan command)
├── data-model.md        # Phase 1 output (/speckit.plan command)
├── quickstart.md        # Phase 1 output (/speckit.plan command)
├── contracts/           # Phase 1 output (/speckit.plan command)
│   └── release-workflow.md
└── tasks.md             # Phase 2 output (/speckit.tasks command - NOT created by /speckit.plan)
```

### Source Code (repository root)

```text
.github/
└── workflows/
    ├── ci.yml           # UNCHANGED — per-push/PR verification gate (FR-011)
    └── release.yml      # NEW — release workflow: 3 build jobs + 1 release job

build.gradle.kts         # UNCHANGED — reuses packageMacApp/packageWindowsApp/packageLinuxApp (005 contracts G4–G7)
src/                     # UNCHANGED — application sources
current/                 # packaging output per OS (unchanged behavior; see research.md observation O1)
.specify/
└── memory/
    └── constitution.md  # UNCHANGED — no amendment required (platform guarantee untouched)
```

**Structure Decision**: Single-project layout retained. This feature introduces
no new source directories and no build changes; the only code artifact is the
new `.github/workflows/release.yml`. The release workflow consumes the Gradle
build as a black box exactly as `ci.yml` does (005 gradle-task-contract
preamble), and archives each platform's `current/PairingTimer/` output in the
platform's own job.

## Complexity Tracking

> **Fill ONLY if Constitution Check has violations that must be justified**

No violations — table intentionally empty. (The only judgement call, the
best-effort handling of the partial-release window in research.md R9, is a
deliberate simplicity choice, not a constitution violation.)