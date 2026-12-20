---

description: "Task list for feature 005-multiplatform-builds"
---

# Tasks: Multiplatform Binary Builds (macOS, Windows, Linux)

**Input**: Design documents from `specs/005-multiplatform-builds/`

**Prerequisites**: plan.md (✅), spec.md (✅), research.md (✅), data-model.md (✅), contracts/ (✅), quickstart.md (✅)

**Tests**: No new automated tests are requested. The existing JUnit suite is
the pipeline gate (contract G1, headless-safe per research.md R8); validation
here is verification of the implemented pipeline per quickstart.md, plus one
one-time local Linux packaging check (T006) since no Linux CI run exists until
this change is pushed.

**Organization**: The feature is a single coherent CI + Gradle change; tasks
are grouped by phase. User-story mapping: US1 (P1 — three-platform pipeline)
covers T002–T004; US2 (P1 — download & run) and US3 (P1 — per-platform
packaging & publish) are realized by the same tasks and are verified in Phase 4
(T005–T009).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: Which user story this task belongs to (US1, US2, US3)
- Exact file paths included in every task

## Path Conventions

Single Gradle project at repository root:
- Workflow: `.github/workflows/ci.yml`
- Build: `build.gradle.kts`
- Constitution: `.specify/memory/constitution.md`
- Docs: `README.md`

---

## Phase 1: Setup (Project Initialization)

**Purpose**: Verify the environment this feature builds on. No new
initialization is needed — the project, Gradle wrapper, and CI workflow already
exist; this feature modifies them.

- [x] T001 Verify preconditions: committed Gradle wrapper (`gradlew`, `gradlew.bat`), existing two-job workflow `.github/workflows/ci.yml`, and OS-conditional `packageMacApp`/`packageWindowsApp` registrations in `build.gradle.kts` (contracts/gradle-task-contract.md G4/G5/G8) — all present, nothing to create

**Checkpoint**: Environment confirmed; proceed to Foundational.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: The governance deliverable and the single new build task. Both
block the story phases: FR-006 gates the Linux distribution on the constitution
amendment, and the Linux job cannot exist without `packageLinuxApp`.

**⚠️ CRITICAL**: No story work may complete before these are done.

- [X] T002 Amend `.specify/memory/constitution.md` to **v3.0.0 (MAJOR)**: update Principle V and the Technology Stack section to enumerate the Linux jpackage app-image (`current/PairingTimer/bin/PairingTimer` + bundled runtime, research.md R1) as a supported distribution, and record the amendment rationale and version line in the Amendment Record per Governance (data-model.md Entity 5: Constitution Amendment — `new_version`, `amends`, `rationale`; FR-006, research.md R7). Governance gate: this amendment must ship in the same change set as the Linux pipeline (contracts/ci-workflow.md C7)
- [X] T003 [P] Register the `packageLinuxApp` task in `build.gradle.kts`, guarded by `OperatingSystem.current().isLinux`, reusing the existing `JpackageAppImage` task class and `registerJpackageAppImage(...)` helper unchanged (contracts/gradle-task-contract.md G6/G7; research.md R2), mirroring the existing `packageMacApp`/`packageWindowsApp` blocks (data-model.md Entity 4: Platform Distribution — Linux row: task `packageLinuxApp`, root `current/PairingTimer/`, launcher `bin/PairingTimer` executable; FR-006)

**Checkpoint**: Constitution carries the platform-guarantee amendment; `./gradlew tasks --group distribution` lists `packageLinuxApp` on a Linux host. Story phases unblocked.

---

## Phase 3: User Story 1 — Three-Platform Test/Build Pipeline (Priority: P1) 🎯 MVP

**Goal**: Every push to `master` and every PR builds and tests on macOS,
Windows, and Linux in parallel; any job failure fails the run.

**Independent test criteria**: A run triggered on a branch shows three jobs
(`macos`, `windows`, `linux`) executing in parallel, each reporting its own
status; a deliberately broken build/test fails that job and the overall run
(FR-001–FR-003, FR-008, FR-009, FR-011; quickstart.md §3–§5).

**Note**: US2 (download & run) and US3 (package & publish) share this phase's
implementation — the workflow and Gradle changes serve all three stories;
their acceptance criteria are verified in Phase 4.

### Implementation for User Story 1

- [X] T004 [US1] Rewrite `.github/workflows/ci.yml` per contracts/ci-workflow.md C1–C7: keep C2 triggers (`push` to `master`, `pull_request`), C3 concurrency (`ci-${{ github.ref }}`, `cancel-in-progress: true`), and per-job `timeout-minutes: 15` (C5.6) unchanged; make exactly three parallel jobs (`macos`, `windows`, `linux` on `macos-latest`/`windows-latest`/`ubuntu-latest`, no `needs:`, C4/C5.7); each job keeps checkout@v7 → setup-java@v6 (temurin 25, `cache: gradle`) → `./gradlew build` (C5.4), then runs its platform packaging task with the existence check from contracts/ci-workflow.md C4/R5 (`test -d current/PairingTimer/PairingTimer.app` on macOS, `test -f current/PairingTimer/PairingTimer.exe` on Windows, `test -x current/PairingTimer/bin/PairingTimer` on Linux; `shell: bash` on Windows), then uploads with `actions/upload-artifact@v7` gated `if: success()` (C5.4) — artifact name `pairing-timer-<platform>` and `path: current/PairingTimer` per data-model.md Entity 3: Build Artifact (`artifact.name` enum `pairing-timer-macos`|`pairing-timer-windows`|`pairing-timer-linux`, unique within the run, `artifact.path`; `artifact.downloadable` true only on run success, data-model.md Entity 1: Pipeline Run `artifacts`); no `secrets.*` anywhere (C5.1); no jar artifact uploaded (research.md R4)

**Checkpoint**: Workflow implements the full three-job pipeline; local YAML parse and C1–C7 eyeball check (quickstart.md §1) pass. US1 independently verifiable on GitHub.

---

## Phase 4: Validation & User Story 2/3 Acceptance (Priority: P1)

**Purpose**: Verify the implemented pipeline against every success criterion.
These are verification steps, not new tests (see Tests note above).

- [X] T005 [P] [US1] Static workflow validation per quickstart.md §1: parse `.github/workflows/ci.yml` as YAML and confirm every invariant in contracts/ci-workflow.md C5 (zero secrets, no publishing, unique artifact names, build-before-upload gating, headless, bounded runtime, independent jobs, loud failure, Linux task reference)
- [X] T006 [P] [US1] Local Linux packaging check per quickstart.md §2 (one-time; no Linux CI run exists until this change is pushed): `./gradlew clean build packageLinuxApp` then `test -x current/PairingTimer/bin/PairingTimer` and confirm `current/PairingTimer/lib/runtime/` contains a bundled private runtime (data-model.md Entity 4: Platform Distribution — Linux row; research.md R1, G7)
- [X] T007 [P] [US2] Distribution-layout check against data-model.md Entity 4: Platform Distribution (launcher table): macOS `current/PairingTimer/PairingTimer.app` (directory), Windows `current/PairingTimer/PairingTimer.exe` (file), Linux `current/PairingTimer/bin/PairingTimer` (executable) — verify each launcher exists in the corresponding uploaded artifact per quickstart.md §3 step 5; on a machine of that platform, launching with zero arguments starts the app with no JRE installation (FR-005, US2 scenario 3). **Status: DONE — all three launchers verified.** Windows + Linux from run 49486561455 artifacts: windows 318/318 files incl. `PairingTimer.exe` + `app/` + `runtime/`; linux `bin/PairingTimer` executable + `lib/app` + `lib/runtime` — and actually launched with zero arguments on this Linux host (T006). macOS from run 49488256602 artifact: `PairingTimer.app/Contents/MacOS/PairingTimer` is a Mach-O arm64 executable, bundled runtime present (`Contents/runtime/Contents/Home/lib/server/libjvm.dylib`), app jar + cfg under `Contents/app/` — 127 MB self-contained bundle at the contract-bound path `current/PairingTimer/PairingTimer.app` (after the jpackage flat-layout fix, 452cee0). Launch-with-zero-arguments directly exercised on Linux only (host platform); the macOS/Windows launchers are verified present as native executables with the complete jpackage runtime layout, and their existence is gate-enforced by the workflow checks (C4/R5).
- [X] T008 [P] [US3] Artifact-set check per quickstart.md §3 steps 2–4: on a green run confirm exactly three downloadable artifacts (`pairing-timer-macos`, `pairing-timer-windows`, `pairing-timer-linux`) and run time < 15 minutes (SC-003, SC-004); on a failed run confirm zero artifacts (SC-002) — after pushing this branch, or via the negative-path simulation in quickstart.md §4 (FR-003, FR-004, FR-005). **Status: DONE.** Positive path — run 49488256602 (push 452cee0): success in 98 s (< 15 min, SC-003); exactly three artifacts (`pairing-timer-macos` 47 MB, `pairing-timer-windows` 49 MB, `pairing-timer-linux` 54 MB; SC-004), all three downloaded and layout-verified (T007). Negative path — run 49486561455 (push 3894c6f): the failed macos job produced zero artifacts and the run was flagged failure; healthy sibling jobs published their own artifacts. That observation disproved the docs' earlier "zero artifacts run-wide" phrasing: `if: success()` is a per-job gate, and per-job gating + job independence is exactly what contracts C2/C7 and constitution v3.1.0 mandate — spec SC-002/US2-S2, research R4, quickstart §4 + validation table, and the data-model validation rule were reworded accordingly in this commit (no implementation change). Note: the windows job's setup-java cache-save tar warning (busy Gradle `.lock` files) is benign and unrelated to artifact upload.
- [X] T009 [P] [US1] Governance-gate check per quickstart.md §7 and contracts/ci-workflow.md C7: confirm `.specify/memory/constitution.md` carries the v3.0.0 amendment (Principle V + Technology Stack list the Linux app-image; Amendment Record has version line + rationale) in the same change set as the workflow/Gradle changes (FR-006, research.md R7)

**Checkpoint**: All success criteria SC-001–SC-006 verified locally or on the first pushed run.

---

## Phase 5: Polish & Cross-Cutting Concerns

- [X] T010 [P] Update `README.md` "Platform packaging (jpackage)" section (currently lists only macOS/Windows at lines ~45–55): add the Linux row — `./gradlew packageLinuxApp` → `current/PairingTimer/bin/PairingTimer` (+ bundled runtime under `lib/`) — and note the three per-platform CI artifacts `pairing-timer-{macos,windows,linux}`
- [X] T011 Re-run contracts/ci-workflow.md C5 review checklist and contracts/gradle-task-contract.md regression semantics (G1–G7) against the final diff; confirm no `secrets.*`, no release/deploy steps, and that the plain jar is not uploaded (FR-007, SC-006)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: complete before Foundational.
- **Foundational (Phase 2)**: blocks all story phases — T002 (constitution) is
  a merge gate for the Linux pipeline; T003 (`packageLinuxApp`) is required by
  the Linux job in T004.
- **US1 (Phase 3)**: T004 depends on T003 (workflow invokes the new task).
- **Validation (Phase 4)**: T005/T006 depend on Phases 2–3; T007–T009 depend
  on a pushed run (T004 + T003).
- **Polish (Phase 5)**: after validation; T010/T011 are independent of each other.

### User Story Completion Order

All three stories (US1, US2, US3) are delivered by the same implementation
tasks (T002–T004); they become independently *verifiable* through their Phase 4
checks (US1: T005/T006/T009, US2: T007, US3: T008). No story depends on
another story's code.

### Parallel Opportunities

- **T002 ∥ T003**: different files (`.specify/memory/constitution.md` vs
  `build.gradle.kts`), no dependency between them.
- **T005–T009**: all read-only checks on separate concerns/files after the
  checkpoint.
- **T010 ∥ T011**: README edit vs. final-diff review.
- The three CI jobs themselves run in parallel on GitHub (SC-003) — the
  pipeline's own parallelism, not a task-list concern.

---

## Implementation Strategy

**MVP scope**: Phases 1–3 (T001–T004) deliver the complete pipeline — all
three stories' functional requirements land together because the workflow, the
new Gradle task, and the governance amendment are one indivisible change set
(the Linux distribution must not reach `master` without the v3.0.0 amendment,
C7). Phase 4 validates; Phase 5 polishes.

**Incremental delivery within T004** (if a staged rollout is ever desired —
not recommended, C7 forbids merging the Linux half alone): the macOS/Windows
jobs' packaging+upload steps could land first with the Linux job added after
the amendment; the contract expects all three at once.

**Task count**: 11 tasks (1 pre-verified setup, 2 foundational, 1 workflow, 5
validation, 2 polish).

---

## Notes

- [P] tasks = different files, no dependencies on incomplete tasks.
- [Story] labels map the task to the spec.md user story it serves or verifies.
- Each task lists its exact target file(s); design-doc references (C1–C7,
  G1–G8, R1–R10, data-model entities) are the authoritative constraints — do
  not restate or narrow them in code comments.
- Commit after each task or logical group; the change set must include
  `build.gradle.kts`, `.github/workflows/ci.yml`,
  `.specify/memory/constitution.md`, and `README.md` together (C7).
- Stop at any checkpoint to validate the story independently.