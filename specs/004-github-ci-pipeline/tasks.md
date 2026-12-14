# Tasks: GitHub CI Pipeline (Test & Build)

**Input**: Design documents from `specs/004-github-ci-pipeline/`

**Prerequisites**: plan.md ✅, spec.md ✅, research.md ✅, data-model.md ✅, contracts/ ✅, quickstart.md ✅

**Tests**: Not explicitly requested in the feature spec (no TDD mandate). Verification is performed through the pipeline itself and the quickstart.md validation guide (negative-path runs on scratch branches), not through new test code. No application tests are added or modified.

**Organization**: Tasks are grouped by user story (US1 P1, US2 P2, US3 P3 from spec.md) so each story is an independently testable increment. All implementation work touches exactly ONE new file — `.github/workflows/ci.yml` (plan.md Structure Decision; contracts/ci-workflow.md C1) — so tasks within a story are sequential (same file); parallelism is limited to validation tasks that do not edit that file.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependency on incomplete tasks)
- **[Story]**: User story label (US1/US2/US3); setup/foundational/polish phases have none
- Exact file paths in every task

## Path Conventions

Single project, repository root. The only new path is `.github/workflows/ci.yml`; `src/`, `build.gradle.kts`, `gradlew`, `gradlew.bat` are UNCHANGED (plan.md Project Structure; contracts/gradle-task-contract.md G6).

## Constitution Compliance (required by constitution "Development Workflow")

Principles touched by this feature (verified in plan.md Constitution Check, both rounds PASS):

- **I. Single Purpose, Small Footprint**: one declarative workflow file automates existing build/test/packaging commands; no new abstraction, no app feature, no dependency. Any drift discovered during implementation must be surfaced as a new task justified against Principle I — not silently added (contracts/ci-workflow.md C5.7).
- **II. Java 25 LTS Baseline, Zero Runtime Dependencies**: CI provisions Temurin 25 via `setup-java` (research.md R2); Actions are CI tooling, not compile/runtime scope — zero dependency additions.
- **IV. Headless-Testable Core**: the pipeline runs the FULL suite on headless runners; suite already proven headless-safe (research.md R11). Local gate `./gradlew test` green is a foundational task (T003).
- **V. Cross-Platform, Zero-Config Launch**: per-OS jobs verify all three distributions every run (jar on both jobs, `packageMacApp` on macOS job, `packageWindowsApp` on Windows job).

**Complexity justification (Principle I)**: the workflow file is the minimal mechanism for FR-001..FR-010; no reusable workflows, no composite actions, no matrix indirection (research.md R3). Complexity Tracking remains empty.

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Create the pipeline file and its identity — the minimal skeleton both stories build on.

- [X] T001 Create `.github/workflows/` directory and `.github/workflows/ci.yml` skeleton: workflow `name: CI`, triggers exactly `push: branches: [main]` and `pull_request:` — no other events, no filters beyond the main-branch scoping (contracts/ci-workflow.md C1–C2; research.md R1). No jobs defined yet. FR-001 (trigger scope), FR-010 (versioned in-repo).

**Checkpoint**: File exists in the repo with correct identity and triggers only.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Prove the build gate is green locally and the YAML skeleton is structurally valid BEFORE any job logic is wired.

⚠️ **CRITICAL**: No user story work can begin until this phase is complete.

- [X] T002 [P] Validate `.github/workflows/ci.yml` skeleton locally: parse the YAML (e.g. `python3 -c "import yaml, sys; yaml.safe_load(open('.github/workflows/ci.yml'))"`, per research.md R13 — no actionlint available) and confirm structure matches contracts/ci-workflow.md C1–C2 (path, name, trigger set only).
- [X] T003 [P] Establish the green baseline with the committed wrapper: run `./gradlew test` and confirm the full suite passes headless (Constitution IV pre-commit gate; contracts/gradle-task-contract.md G1). Do NOT proceed to story phases with a red baseline.

**Checkpoint**: Skeleton validated; local build gate green. Story implementation can now begin.

---

## Phase 3: User Story 1 - Automatic Verification on Every Change (Priority: P1) 🎯 MVP

**Goal**: Every push to `main` and every pull request targeting `main` automatically runs the full test suite and the application build, with pass/fail + logs visible on the push/PR (FR-001, FR-002, FR-003, FR-006), superseded runs cancelled in favor of the latest (FR-008), bounded runtime with timeout enforced (FR-009).

**Independent Test**: quickstart.md §1 (local sanity), §2 (happy path: green run + check entries on push/PR), §3 (deliberately failing test → run red, no artifact), §4 (compile error → run red), §6 (two rapid pushes → older run cancelled). Works with no other story implemented.

### Implementation for User Story 1

- [X] T004 [US1] Add workflow-level concurrency to `.github/workflows/ci.yml`: `concurrency: { group: ci-${{ github.ref }}, cancel-in-progress: true }` (contracts/ci-workflow.md C3; data-model.md Pipeline Run.concurrency_group, invariant I2; research.md R7; FR-008).
- [X] T005 [US1] Add job `macos` to `.github/workflows/ci.yml`: `runs-on: macos-latest`, `timeout-minutes: 15` (data-model.md Pipeline Run invariant I3 — run exceeds 15 min only by being killed and reported failed; research.md R8; FR-009), steps in order: `actions/checkout@v7` → `actions/setup-java@v6` with `distribution: temurin`, `java-version: '25'`, `cache: gradle` (research.md R2/R4/R6 — Temurin 25 matches toolchain, no auto-provisioning plugin) → `run: ./gradlew build` (research.md R5; contracts/gradle-task-contract.md G2; FR-002 + FR-003 in one gate).
- [X] T006 [US1] Add job `windows` to `.github/workflows/ci.yml` mirroring T005 exactly (same steps, same `timeout-minutes: 15`), with `runs-on: windows-latest` (research.md R3/R4). Jobs are independent — no `needs:` between them (contracts/ci-workflow.md C4, C5.8). Both jobs use the committed wrapper, never a system Gradle (contracts/gradle-task-contract.md G6). Deviation note: the Windows `run` steps carry `shell: bash` — on `windows-latest` the default shell is `pwsh`, which cannot execute the extensionless `./gradlew` POSIX script; `shell: bash` preserves the contract's exact `./gradlew` command (Git Bash ships in the windows-latest image). No Gradle task or build change (C5.7 satisfied).
- [ ] T007 [US1] Validate US1 end to end: re-parse `.github/workflows/ci.yml` and walk contracts/ci-workflow.md C3–C5 invariants (zero `secrets.` references, timeouts present, full suite before anything else); push the branch and confirm a run triggers, both jobs execute `./gradlew build` green, and status checks appear on the push/PR (FR-006; SC-001); verify a second quick push cancels the first (quickstart.md §2, §6; FR-008). **Deviation (user decision, 2026-12-14):** trigger targets `master` instead of contract C2's `main` — the repo default branch is `master` and no `main` branch exists; recorded in ci.yml comment per C5.7. Static C3–C5 walk passed (2 jobs, no `needs:`, 15-min timeouts, no `secrets.`, suite-first ordering).

**Checkpoint**: MVP complete — every change to main is automatically verified; feedback on push/PR; bounded and cancellation-safe.

---

## Phase 4: User Story 2 - Available Build Artifacts (Priority: P2)

**Goal**: On every successful run, the built application is downloadable from the run page; failed runs produce nothing (FR-004; SC-002).

**Independent Test**: quickstart.md §2 steps 4–5 (download both artifacts from a successful run, verify manifest `Main-Class: de.itoast.pairingtimer.App`) and §3–4 (failed runs expose no downloadable artifact). Integrates with US1's job structure but is independently verifiable.

### Implementation for User Story 2

- [ ] T008 [US2] Add artifact upload step to job `macos` in `.github/workflows/ci.yml`: `actions/upload-artifact@v7` with `if: success()`, `name: pairing-timer-jar-macos`, `path: build/libs/PairingTimer.jar` (contracts/ci-workflow.md C4; data-model.md Build Artifact.name and Build Artifact.content, invariants I1–I3 — artifact exists only if the job succeeded, name is unique within the run, content is the verified build with no rebuild between test and upload; research.md R4/R9; FR-004).
- [ ] T009 [US2] Add the mirror upload step to job `windows` in `.github/workflows/ci.yml`: same action/version/path, `name: pairing-timer-jar-windows` (same citations; uniqueness within the run is mandatory — the two jobs must not collide on one artifact name, upload-artifact v4+ contract; research.md R9).
- [ ] T010 [US2] Validate US2: push and download both artifacts from the successful run; spot-check the jar (`unzip -l`, manifest `Main-Class: de.itoast.pairingtimer.App`); confirm a failing run exposes no artifacts (quickstart.md §2 steps 4–5, §3–4; SC-002).

**Checkpoint**: Successful runs deliver a usable build per platform; failures deliver nothing.

---

## Phase 5: User Story 3 - Platform Packaging Regression Protection (Priority: P3)

**Goal**: Native packaging is verified on each platform's own environment every run; a packaging failure on either platform fails the overall run (FR-005; SC-004; Constitution V).

**Independent Test**: quickstart.md §5 — break one packaging path (or simulate the existence-check catching a missing output) and observe the affected platform's job fail while the other platform's job is unaffected. Requires US1's jobs to exist; packaging logic itself is self-contained per job.

### Implementation for User Story 3

- [ ] T011 [US3] Add macOS packaging verification step to job `macos` in `.github/workflows/ci.yml`, after the `build` step: `run: ./gradlew packageMacApp` followed by a shell existence check that fails the job if `current/PairingTimer/PairingTimer.app` is missing (contracts/gradle-task-contract.md G4 — task registered only on macOS hosts, depends on `jar`; data-model.md Platform Verification.package_task and Platform Verification.expected_output; research.md R10; FR-005).
- [ ] T012 [US3] Add Windows packaging verification step to job `windows` in `.github/workflows/ci.yml`, after the `build` step: `run: ./gradlew packageWindowsApp` followed by a shell existence check that fails the job if `current/PairingTimer/PairingTimer.exe` is missing (contracts/gradle-task-contract.md G5 — task registered only on Windows hosts; data-model.md Platform Verification.expected_output; FR-005). Cross-platform invocation is forbidden: each task exists only on its matching runner (research.md R3; spec edge case "Platform-specific build tasks").
- [ ] T013 [US3] Validate US3: run `./gradlew packageMacApp` on this macOS host and confirm `current/PairingTimer/PairingTimer.app` is produced (local proof of the G4 contract before merge); then verify failure semantics per quickstart.md §5 — affected job fails, other platform unaffected, overall run failure (SC-004; data-model.md Platform Verification.result invariant: no silent pass of a failed packaging step).

**Checkpoint**: All three distributions (jar ×2 jobs, macOS bundle, Windows app-image) verified every run; packaging regressions cannot reach main unnoticed.

---

## Phase 6: Polish & Cross-Cutting Concerns

- [ ] T014 Final review of `.github/workflows/ci.yml` against contracts/ci-workflow.md C5 invariants 1–8 and research.md R1–R13: zero secrets anywhere (FR-007, SC-005), no publishing/release steps, unique artifact names, full suite before any upload, headless-only (no display-dependent step), `timeout-minutes: 15` on every job, no new Gradle tasks or build-file changes, both jobs independent. Fix any drift found.
- [ ] T015 Execute the quickstart.md validation checklist end to end (sections 1–8) and record results against the pass-criteria list SC-001..SC-005; clean up scratch branches and negative-test commits (quickstart.md §9).

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: no dependencies — start immediately.
- **Foundational (Phase 2)**: depends on Phase 1; BLOCKS all user stories (green baseline + valid skeleton required first).
- **User Stories (Phases 3–5)**: all depend on Phase 2. In practice they are executed sequentially because every story edits the same file (`.github/workflows/ci.yml`): US1 → US2 → US3, each an independently testable increment on top of the previous.
- **Polish (Phase 6)**: depends on all user stories complete.

### User Story Dependencies

- **US1 (P1)**: after Foundational. No dependencies on other stories — it is the MVP.
- **US2 (P2)**: after US1 (its upload steps attach to US1's jobs); independently verifiable via artifact download from a successful run.
- **US3 (P3)**: after US1 (its packaging steps attach to US1's jobs); independently verifiable via per-platform failure isolation.

### Within Each User Story

- Contract-compliant structure first (jobs/steps), validation last (local parse + push-based checks).
- No cross-story file conflicts: one file, sequential edits.

### Parallel Opportunities

- T002 + T003 (Phase 2): validation vs. baseline test run — no file conflict.
- T008 + T009 / T011 + T012 would be parallel only if jobs lived in separate files; with the single-file design they are sequential by necessity.
- Across stories: no true parallelism (same file). If the team later splits jobs into separate workflow files, US2/US3 could proceed in parallel after US1.

---

## Parallel Example: Phase 2

```bash
# Both can start simultaneously after Phase 1:
Task: "Validate .github/workflows/ci.yml skeleton (T002)"
Task: "Run ./gradlew test baseline (T003)"
```

Sequential within stories (single file):

```bash
# US1: T004 concurrency → T005 macos job → T006 windows job → T007 validate
# US2: T008 macos upload → T009 windows upload → T010 validate
# US3: T011 macos packaging → T012 windows packaging → T013 validate
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1 Setup (T001)
2. Phase 2 Foundational (T002, T003) — CRITICAL gate
3. Phase 3 User Story 1 (T004–T007)
4. **STOP and VALIDATE**: trigger on a real push/PR; confirm green/red behavior per quickstart.md §2–§4, §6
5. This alone delivers the user's core request ("testet und baut") — deploy/demonstrate if ready

### Incremental Delivery

1. Setup + Foundational → foundation ready
2. + US1 → automatic verification on every change (MVP)
3. + US2 → downloadable build artifacts
4. + US3 → per-platform packaging regression protection
5. Each story adds value without breaking previous ones; each has its own checkpoint validation

### Single-Developer Path

Sequential T001 → T015; commit after each checkpoint. Keep scratch branches for negative-path validation only (quickstart.md §9).

---

## Notes

- [P] = different files/no dependency on incomplete tasks; single-file design limits [P] to Phase 2.
- [Story] labels map tasks to spec.md user stories for traceability.
- data-model.md is the canonical source for pipeline-run/artifact/verification constraints; tasks cite `Entity.field` instead of restating constraints.
- No new Gradle tasks or `build.gradle.kts` changes are permitted by this feature (contracts/ci-workflow.md C5.7); if implementation reveals a need, add a task justifying it against Principle I.
- Stop at any checkpoint to validate a story independently; avoid vague tasks and cross-story file conflicts.
