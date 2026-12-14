# Phase 0 Research: GitHub CI Pipeline (Test & Build)

**Feature**: `004-github-ci-pipeline` | **Date**: 2026-12-14
**Input**: plan.md Technical Context + spec.md (FR-001..FR-010, edge cases)

All technical unknowns from the plan were resolved here (no
`[NEEDS CLARIFICATION]` markers remain in the spec or plan). Every decision
below is backed by either the repository itself or current GitHub Actions
documentation/releases (re-verified via web search on 2026-12-14).

## R1. Workflow triggers (FR-001)

**Decision**: one workflow file triggered by both `on.push.branches: [main]`
and `on.pull_request` (target filtered to `main` via
`if: github.event_name == 'push' || github.event.pull_request.base.ref == 'main'`
not needed — a single top-level `pull_request:` trigger with
`branches: [main]` covers PRs targeting main natively; no filter step
required).

**Rationale**: GitHub Actions `pull_request` events fire for PRs that
*target* the branch; scoping the trigger to `main` matches FR-001
("every pull request targeting main"). Using both events in one workflow
keeps configuration minimal (Principle I).

**Alternatives considered**:
- `on: [push, pull_request]` unscoped — rejected: would run on every branch
  push and every PR base, wasting minutes and violating the spec's scope.
- Separate workflows for push vs PR — rejected: duplicate maintenance, no
  benefit; status reports (FR-006) appear identically on commits and PRs.

## R2. Java provisioning (FR-002/FR-003, Constitution II)

**Decision**: `actions/setup-java@v6` with `distribution: temurin` and
`java-version: '25'`, on every job.

**Rationale**: Temurin 25 LTS is the same JDK line the project targets;
setup-java sets `JAVA_HOME`/`PATH` deterministically so Gradle's toolchain
(`languageVersion = 25`) resolves without auto-download. Verified via
GitHub docs: `setup-java@v6` is the current major and Temurin 25 is a
supported distribution.

**Alternatives considered**:
- Rely on the runner's preinstalled JDK — rejected: macOS/Windows images do
  not guarantee a Java 25 (or any Java) preinstalled; non-deterministic.
- Gradle toolchain auto-provisioning (foojay resolver) — rejected: requires
  adding the `org.gradle.toolchains.foojay-resolver-convention` plugin to
  settings (a build change, extra network dependency at CI time); the
  constitution forbids gratuitous build additions and setup-java is the
  documented path.

## R3. Runner labels (FR-005, spec edge case: platform tasks)

**Decision**: `macos-latest` (macOS 26, arm64) and `windows-latest`
(Windows Server 2025, x64), one job per OS, run in parallel.

**Rationale**: `packageMacApp` / `packageWindowsApp` are registered only on
their host OS (build.gradle.kts), so each must run on its own platform —
exactly what these labels provide. Both labels are free for public repos;
private-repo usage draws from plan minutes (acceptable per spec assumption).
jpackage (JDK 25 built-in) produces app-image bundles on both arm64 macOS
and x64 Windows without extra tooling (no WiX/pkgbuild needed).

**Alternatives considered**:
- A matrix job with `runs-on: ${{ matrix.os }}` — viable and equivalent;
  rejected in favor of two explicitly named jobs because the two jobs differ
  in the packaging step and explicit names make the UI/logs clearer
  (no behavioral difference).
- Intel macOS (`macos-15-intel`) — rejected: unnecessary; arm64 is the
  current default and app-image bundles are arch-specific anyway.

## R4. Action versions

**Decision**:
- `actions/checkout@v7` (v7.0.1, current major — verified 2026-12).
- `actions/setup-java@v6` (current major).
- `actions/upload-artifact@v7` (v7.0.2, current major).

**Rationale**: pinning the current major (not SHA) balances supply-chain
pinning with maintainability; GitHub auto-resolves patch/minor within the
major. upload-artifact: since v4 artifact names must be unique per run and
are immutable; v7 continues that contract and can upload single files
without zipping. v3 is disabled since Jan 2025 — must not be used.

**Alternatives considered**:
- SHA pinning (e.g. `@cf430e0…`) — rejected for now: adds maintenance
  burden for a low-risk internal toolchain; can be adopted later if the
  project opts into stricter supply-chain policy.
- upload-artifact@v4 — rejected: superseded by v7 (v6/v7 run on node24,
  faster, current).

## R5. Build & test command (FR-002/FR-003)

**Decision**: `./gradlew build` on every job (runs `test` + `jar` +
assemble), then the platform packaging task.

**Rationale**: `build` is the documented gate in the constitution's
Development Workflow ("`./gradlew clean build`"; `test` for the gate
alone). It covers FR-002 (full suite, fail on failure) and FR-003 (build,
fail on build failure) in one deterministic command. Using the committed
wrapper (`./gradlew` on both OSes — `gradlew.bat` is tracked) avoids
depending on a Gradle install on the runner.

**Alternatives considered**:
- Separate `test` then `jar` steps — rejected: same result, more steps, no
  benefit over the single documented `build` task.
- `clean build` — rejected for CI: clean discards incremental benefits and
  is slower; CI runners start from a fresh checkout anyway.

## R6. Gradle dependency caching (performance, SC-003)

**Decision**: `setup-java` with `cache: gradle` (default cache path
`~/.gradle/caches`).

**Rationale**: speeds up repeated runs; standard, zero-code caching hook of
setup-java. First run populates the cache; subsequent runs on the same ref
reuse it.

**Alternatives considered**:
- actions/cache manually — rejected: redundant; setup-java's built-in hook
  is simpler (Principle I).

## R7. Concurrency & cancellation (FR-008)

**Decision**: workflow-level
`concurrency: { group: ci-${{ github.ref }}, cancel-in-progress: true }`.

**Rationale**: the spec's edge case mandates cancelling in-progress runs
for the same reference in favor of the latest. Grouping by `github.ref`
covers branch pushes and PR branches; `cancel-in-progress: true`
terminates older queued/running runs.

**Alternatives considered**:
- Per-job concurrency — rejected: overkill; run-level cancellation matches
  the requirement exactly.

## R8. Bounded runtime (FR-009)

**Decision**: `timeout-minutes: 15` on each job.

**Rationale**: matches the spec's under-15-minutes target (SC-003); a hung
Gradle/jpackage invocation is killed and reported as failure rather than
left running. 15 min is generous for this small project (observed local
test+build: seconds to low minutes), so it only fires on real hangs.

## R9. Artifact publishing (FR-004, US2)

**Decision**: each successful job uploads the built jar
(`build/libs/PairingTimer.jar`) as a run artifact, named uniquely per job
(e.g. `pairing-timer-jar-macos`, `pairing-timer-jar-windows`).

**Rationale**: FR-004 requires a downloadable built application artifact;
the plain jar is the cross-platform application artifact. Unique names per
job are mandatory (upload-artifact v4+ contract; two jobs would otherwise
collide on `pairing-timer.jar`). Failed runs produce no artifacts because
`if: success()` on the upload step (default behavior: artifacts are only
uploaded from successful jobs).

**Alternatives considered**:
- Also uploading the native bundles (`.app` / app-image dirs) — rejected:
  they are verification targets per Principle V, not release deliverables
  (spec assumption: publishing out of scope; `current/` remains the release
  location). Uploading multi-GB runtime bundles would bloat artifact storage.
- Release/publish step — rejected: explicitly out of scope (FR/assumptions).

## R10. Packaging verification & result assertions (FR-005, SC-004)

**Decision**: after `build`, each job runs its platform task
(`packageMacApp` / `packageWindowsApp`) and asserts the expected output
exists (macOS: `current/PairingTimer/PairingTimer.app`; Windows:
`current/PairingTimer/PairingTimer.exe`) with a shell test command.

**Rationale**: the Gradle task already fails on jpackage errors; the
existence check guards against silent path drift (e.g. a renamed output)
and directly implements SC-004 ("packaging regressions detected"). A failing
assertion fails the job → fails the run (FR-005).

**Alternatives considered**:
- Trusting the Gradle task alone — rejected: weaker signal; the explicit
  check makes the contract testable and self-documenting.

## R11. Headless execution (spec edge case, Constitution IV)

**Decision**: no special configuration needed; runners are display-less and
the suite is already headless-safe.

**Rationale**: verified in-repo — `TimerPanelTest` implements `Graphics2D`
with a fake, `SwissThemeTest` renders into `BufferedImage`s and contains an
explicit "headless-safe" contract test; no test opens a real window. No
`-Djava.awt.headless` flag is required (Java defaults to headless when no
display is present; tests don't depend on it either way). If a future test
needs a display, it will fail on CI as the spec demands (fail rather than
silently skip).

**Alternatives considered**:
- Adding `-Djava.awt.headless=true` explicitly — rejected as redundant
  noise; the suite's design already satisfies the requirement.

## R12. Fork PRs & secrets (FR-007, SC-005)

**Decision**: the workflow uses only the default `GITHUB_TOKEN` implicitly
(no explicit secrets needed); nothing in the pipeline reads or writes
secrets.

**Rationale**: checkout, setup-java, gradle build/test, and artifact upload
to the run all work with the default token, including for fork PRs (which
get a read-only token — sufficient since the pipeline only builds and
uploads to its own run). Zero maintainer intervention (SC-005).

**Alternatives considered**:
- None needed; any design requiring secrets would violate FR-007.

## R13. Validation strategy (no local linter available)

**Decision**: structural validation of the YAML locally (parse + schema
sanity) and authoritative validation by GitHub Actions when the file is
pushed/PR'd; `actionlint` is not installed locally and installing it is
out of scope for this feature.

**Rationale**: GitHub's parser is the runtime that matters; the workflow is
small and standard, so first-push validation is fast feedback. The
quickstart covers this.

## Resolution summary

| Unknown from plan | Resolved in | Outcome |
|-------------------|-------------|---------|
| Trigger config | R1 | push:main + pull_request:main, one workflow |
| Java provisioning | R2 | setup-java@v6 temurin 25 |
| Runner labels | R3 | macos-latest / windows-latest, two jobs |
| Action versions | R4 | checkout@v7, setup-java@v6, upload-artifact@v7 |
| Build command | R5 | `./gradlew build` |
| Caching | R6 | setup-java cache: gradle |
| Cancellation | R7 | concurrency group by ref, cancel-in-progress |
| Time limit | R8 | timeout-minutes: 15 |
| Artifact strategy | R9 | unique jar artifact per job |
| Packaging assertion | R10 | task + existence check |
| Headless | R11 | already headless-safe, no config |
| Secrets/forks | R12 | default token only, zero secrets |

No `[NEEDS CLARIFICATION]` remains. Phase 0 complete → Phase 1.
