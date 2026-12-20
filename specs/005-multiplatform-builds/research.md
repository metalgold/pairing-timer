# Phase 0 Research: Multiplatform Binary Builds (macOS, Windows, Linux)

**Feature**: `005-multiplatform-builds` | **Date**: 2026-12-15
**Input**: plan.md Technical Context + spec.md (FR-001..FR-011, edge cases, resolved FR-005)

All technical unknowns from the plan are resolved here (no
`[NEEDS CLARIFICATION]` markers remain). Every decision is backed by either the
repository itself, current JDK/GitHub Actions documentation (re-verified via
web search on 2026-12-15), or the project's constitution/governance.

## R1. Linux native packaging mechanism (FR-005, FR-006)

**Decision**: Use JDK-built-in `jpackage --type app-image` on Linux, producing a
self-contained Linux application image under `current/PairingTimer/` — the same
mechanism, task class, and output root the macOS and Windows distributions use.

**Rationale**: The project's established per-OS distribution approach is jpackage
app-image with a bundled runtime (constitution Principle V, build.gradle.kts
`JpackageAppImage`). jpackage supports `app-image` on Linux with **no additional
tooling** — the Linux output layout is:

```text
current/PairingTimer/
├── bin/PairingTimer          # native launcher (executable)
└── lib/
    ├── app/                  # PairingTimer.jar + PairingTimer.cfg
    └── runtime/              # bundled private runtime
```

(Oracle jpackage Packaging Overview; confirmed no dpkg/rpm/extra packages are
needed for `app-image` — those are only required for `deb`/`rpm` installer
types, which are out of scope.) This satisfies FR-005 ("carries its own runtime
so the end user needs no additional installation") and matches the "three real
binaries" scope the user chose (Option A).

**Alternatives considered**:
- *deb/rpm installer via jpackage*: requires extra tooling on the runner and
  contradicts the project's no-installer-tooling constraint; app-image keeps
  parity with mac/Windows. Rejected.
- *AppImage/self-extracting bundle*: third-party tooling, violates zero-runtime-
  dependency / minimal-footprint spirit. Rejected.
- *Plain jar for Linux (Option B)*: rejected by the user's Option A choice and
  by FR-005.

## R2. New Gradle task: `packageLinuxApp` (FR-006)

**Decision**: Register a third OS-conditional task `packageLinuxApp` in
`build.gradle.kts`, guarded by `OperatingSystem.current().isLinux`, reusing the
existing `JpackageAppImage` task class and the `registerJpackageAppImage(...)`
helper unchanged. The existing class is already OS-generic (it resolves
`jpackage` vs `jpackage.exe`), so the only build change is the new registration
block — mirroring the existing `packageMacApp` / `packageWindowsApp` pattern.

**Rationale**: Minimal diff, consistent with the established pattern, no new
abstraction (Principle III: composition/registration over inheritance). The task
depends on `jar` via the existing helper, stages the jar, deletes any stale
`current/PairingTimer`, and runs jpackage — identical observable behavior to the
other two platforms.

**Alternatives considered**: A matrix-driven single task, or moving registration
into a convention plugin — both are larger refactors not justified by one added
platform (Principle I). Rejected.

## R3. Runner matrix and JDK/jpackage provisioning (FR-002)

**Decision**: Three parallel jobs — `macos` (`macos-latest`), `windows`
(`windows-latest`), `linux` (`ubuntu-latest`) — each using
`actions/setup-java@v6` with `distribution: temurin`, `java-version: '25'`,
`cache: gradle`, then `./gradlew build`.

**Rationale**: `setup-java` installs a full Temurin JDK 25, which includes
`jpackage` on every platform; the committed wrapper makes Gradle
self-sufficient. `ubuntu-latest` is the current standard Linux runner. This
keeps the existing two jobs untouched except for the added packaging/upload
steps.

**Missing-tool condition (spec edge case)**: if jpackage were absent, the
packaging step would fail (non-zero exit) and the job would fail — satisfying
"fail rather than silently skip" with no extra guard needed. The task's own
`jpackageBin` resolution already fails loudly if the binary is missing.

**Alternatives considered**: self-hosted runners (unnecessary, adds secrets/maintenance);
matrix strategy for all three (overkill for three fixed, differently-shaped
jobs with distinct packaging task names and shell needs). Rejected.

## R4. Artifact delivery: exactly three per-platform artifacts (FR-004, SC-004)

**Decision**: Each job, after a successful packaging step and output-existence
check, uploads its distribution with `actions/upload-artifact@v7`:

| Job | Artifact name | `path` |
|-----|---------------|--------|
| macos | `pairing-timer-macos` | `current/PairingTimer` |
| windows | `pairing-timer-windows` | `current/PairingTimer` |
| linux | `pairing-timer-linux` | `current/PairingTimer` |

Upload is gated `if: success()` per job, so a failed platform's job produces no
downloadable artifact and a failed run never counts as verified (US2 scenario 2,
SC-002); healthy sibling jobs still publish per C7 job independence.
`upload-artifact` zips the directory automatically;
no manual zip step is required. Names are unique within the run (required by
upload-artifact v4+ semantics), so the three outputs never collide (spec edge
case).

**Decision — no separate jar artifact**: SC-004 requires *exactly three*
downloadable binaries, one per platform. The plain jar is still produced by
`./gradlew build` (and is the input to each packaging task) but is **not**
uploaded as a fourth artifact. This keeps the run's artifact set to precisely
the three native distributions FR-005 defines.

**Rationale**: `upload-artifact@v7` is the current major (consistent with the
repo's `checkout@v7` / `setup-java@v6` and the 004 contract's stated v7);
run-artifact delivery matches the spec assumption (not formal releases).

**Alternatives considered**: uploading the jar as well (violates "exactly
three"); creating a GitHub Release (out of scope per spec assumption);
`retention-days` tuning (left at repository default; not a requirement).
Rejected/deferred accordingly.

## R5. Output-existence checks per platform (FR-004, SC-005)

**Decision**: After each packaging task, assert the platform's launcher exists,
using the job's native shell (`shell: bash` on Windows, as the current job
already does):

- macOS: `test -d current/PairingTimer/PairingTimer.app` (bundle is a directory)
- Windows: `test -f current/PairingTimer/PairingTimer.exe`
- Linux: `test -x current/PairingTimer/bin/PairingTimer` (launcher is executable;
  layout per R1)

A failing task OR a missing output fails the job (carries 004 contract C4/R10
semantics to all three platforms).

**Rationale**: Gives SC-005 (packaging regressions caught before merge) a
concrete, per-platform gate rather than trusting a zero exit code alone.

## R6. Triggers, concurrency, timeouts — unchanged (FR-001, FR-008, FR-009)

**Decision**: Keep `on.push.branches: [master]` + `pull_request` (repo default
branch is `master`, a documented deviation from the 004 contract's `main`),
`concurrency.group: ci-${{ github.ref }}` with `cancel-in-progress: true`, and
`timeout-minutes: 15` on every job.

**Rationale**: FR-001 explicitly carries the trigger forward; FR-008 carries
cancellation forward; FR-009/SC-003 are met because the three jobs run in
parallel, so adding the Linux job does not increase wall-clock time.

## R7. Constitution amendment is a required deliverable (FR-006, governance)

**Decision**: Amend `.specify/memory/constitution.md` to **v3.0.0 (MAJOR)** as
part of this feature, updating Principle V and the Technology Stack section to
enumerate the Linux app-image as a supported distribution, and recording the
amendment rationale.

**Rationale**: Governance states "MAJOR for ... changed platform guarantees."
Adding Linux to the supported distributions changes the platform guarantee, so
this is MAJOR, not MINOR. (The alternative reading — MINOR as "materially
expanded section" — is rejected because the platform-guarantee rule is the more
specific and controlling one.) FR-006 requires the change to be surfaced for
amendment before merge; delivering the amendment with the feature is the cleanest
path and keeps the repo self-consistent at every merge.

**Alternatives considered**: deferring the amendment (leaves the repo
governance-inconsistent once Linux packaging merges); MINOR bump (understates a
platform-guarantee change). Rejected.

## R8. Headless behavior on Linux (spec edge case, Constitution IV)

**Decision**: No build/test change. The existing suite is headless-safe
(verified in 004 contract G1: `TimerPanelTest` fake `Graphics2D`, theme tests
use `BufferedImage`). On a display-less Linux runner, any test that genuinely
requires a display would fail — which is the spec's desired behavior ("MUST fail
rather than be silently skipped").

**Rationale**: Avoids an unnecessary `-Djava.awt.headless` build change; the
gate already fails loudly if a display is required.

## R9. Divergence from the 004 implementation (context note)

**Decision**: Treat this feature as implementing the 004 contract's
packaging + upload behavior (which the current `ci.yml` omitted — it runs only
`./gradlew build`) **and** extending it to Linux with three artifacts.

**Rationale**: The 004 contract (C4) specified per-platform packaging and
artifact upload, but the merged workflow only builds. This feature is the
opportunity to close that gap for all three platforms at once, so no separate
"fix 004" work is needed.

## R10. Zero secrets (FR-007, SC-006)

**Decision**: No `secrets.*` references anywhere. Checkout and artifact upload
use the default `GITHUB_TOKEN` provided by Actions; fork PRs work with the
standard `pull_request` permissions.

**Rationale**: Matches the spec constraint and the existing workflow (which
already has no secrets).

---

No `[NEEDS CLARIFICATION]` remains. Phase 0 complete → Phase 1.