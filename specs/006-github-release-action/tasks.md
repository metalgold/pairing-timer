---

description: "Task list for feature 006-github-release-action"
---

# Tasks: GitHub Release Publishing for All Three Platform Binaries

**Input**: Design documents from `specs/006-github-release-action/`

**Prerequisites**: plan.md (✅), spec.md (✅), research.md (✅), data-model.md (✅), contracts/ (✅), quickstart.md (✅)

**Tests**: No new automated tests are requested — the change is CI/workflow
configuration. Validation is verification of the implemented workflow per
`quickstart.md` (happy path, failure path, conflict path) plus static YAML/
contract checks. The full JUnit suite remains the release gate via
`./gradlew build` in the build jobs (contract G1 inherited from 005).

**Organization**: The feature is a single new workflow file
(`.github/workflows/release.yml`); `ci.yml` and `build.gradle.kts` are
untouchable (FR-011, invariant 1). All three user stories are realized in that
one file: US1 (P1 — tag → release with 3 binaries) lands via T002–T005; US2
(P2 — only verified builds publish) is guaranteed by the job graph of T003/T004
and verified via T006–T007; US3 (P3 — repeatable, conflict-safe) lands via the
trigger/concurrency metadata of T002 and the publish command of T004, verified
via T008–T009.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: Which user story this task belongs to (US1, US2, US3)
- Exact file paths included in every task

## Path Conventions

Single Gradle project at repository root:
- New workflow: `.github/workflows/release.yml` (the ONLY code artifact)
- Untouchable: `.github/workflows/ci.yml`, `build.gradle.kts` (FR-011)
- Docs: `README.md`
- Design refs: `specs/006-github-release-action/` (contracts C1–C7, research R1–R10, data-model entities)

---

## Phase 1: Setup (Project Initialization)

**Purpose**: Verify the environment this feature builds on. No new
initialization is needed — the project, Gradle wrapper, packaging tasks, and CI
workflow already exist; this feature adds one new workflow file next to them.

- [X] T001 Verify preconditions: existing `.github/workflows/ci.yml` (action versions checkout@v7 / setup-java@v6 / upload-artifact@v7 to mirror, `timeout-minutes: 15` pattern), and the OS-conditional `packageMacApp`/`packageWindowsApp`/`packageLinuxApp` registrations in `build.gradle.kts` with their output contracts (005 gradle-task-contract G4–G7; contracts/release-workflow.md C2.1) — all present, nothing to create

**Checkpoint**: Environment confirmed; proceed to Foundational.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: The workflow skeleton every story extends. All story tasks edit
the same file, so the metadata layer lands first and story tasks layer onto it
sequentially (no [P] within the file).

**⚠️ CRITICAL**: No story work may complete before this phase is done.

- [X] T002 Create `.github/workflows/release.yml` with the workflow-level metadata per contracts/release-workflow.md: triggers C1 (`on: push` with `tags: ['v*']` + `on: workflow_dispatch` with a required string input `tag`, research.md R1), `permissions: contents: write` and zero `secrets.*` references (C4, invariant 3), `concurrency: group: release-${{ github.ref }}` with `cancel-in-progress: true` (C5, research.md R8), and the four-job skeleton (`build-macos`/`build-windows`/`build-linux` in parallel with no `needs:`, plus `release` with `needs:` all three — C2 job graph)

**Checkpoint**: File parses as YAML and carries the exact trigger/permission/concurrency/job-graph shape; story phases unblocked.

---

## Phase 3: User Story 1 — Publish a Versioned Release with All Three Binaries (Priority: P1) 🎯 MVP

**Goal**: Pushing a `v*` tag (or dispatching for a chosen tag) builds and tests
all three platforms from the tagged commit, archives each platform folder as a
single file, and publishes one GitHub Release with exactly three attachments
and generated notes.

**Independent test criteria**: Push a throwaway tag → the run shows three
parallel build jobs then a release job; the Releases page shows the tag as
title with exactly three downloadable assets
(`PairingTimer-<version>-macos.zip`, `-windows.zip`, `-linux.tar.gz`) and
generated notes; one asset extracted and launched runs zero-config
(FR-001–FR-008, FR-012, SC-001–SC-004; quickstart.md happy path + asset
spot-check).

### Implementation for User Story 1

- [X] T003 [US1] Implement the three parallel build jobs in `.github/workflows/release.yml` per contracts/release-workflow.md C2/C2.1/C2.2/C2.3 and research.md R2/R4: checkout of the exact triggering ref (`actions/checkout@v7` with the tag ref), `actions/setup-java@v6` (temurin 25, `cache: gradle`, same as `ci.yml`), `./gradlew build --no-daemon --stacktrace` (full suite as gate, FR-003), platform packaging task + existence check (`test -d current/PairingTimer/PairingTimer.app` / `test -f current/PairingTimer/PairingTimer.exe` / `test -x current/PairingTimer/bin/PairingTimer`, `shell: bash` on Windows), `<version>` derivation (tag with one leading `v` stripped — data-model.md Version Tag.version), native archiving of `current/PairingTimer/` into the single asset per data-model.md Platform Binary.filename (`ditto -c -k --sequesterRsrc --keepParent` → `PairingTimer-<version>-macos.zip`; `7z a` → `-windows.zip`; `tar -czf` → `-linux.tar.gz`; C2.3 integrity rules), artifact upload via `actions/upload-artifact@v7`, `timeout-minutes: 15` per job (C6), tag passed via `env:` only (C7)
- [X] T004 [US1] Implement the `release` job in `.github/workflows/release.yml` per contracts/release-workflow.md C3/C4: `needs:` all three build jobs (runs only if all succeeded — C2), download the three archives via `actions/download-artifact@v7`, verify exactly three expected files arrived before publishing (C3, data-model.md Release.assets: exactly 3 on success), then publish with `gh release create "$TAG" <archives> --generate-notes --verify-tag` using `GH_TOKEN: ${{ github.token }}` (C4 — default token via context expression, no `secrets.*`; `--verify-tag` mandatory per research.md R3/R5), `timeout-minutes: 10` (C6), tag via `env:` quoted (C7)
- [X] T005 [US1] Static validation of `.github/workflows/release.yml` per quickstart.md: parse as YAML (and `actionlint` if available), then check every contracts/release-workflow.md invariant — zero `secrets.*` (grep), no third-party actions, exactly the four first-party actions at ci.yml-aligned versions, `--verify-tag` present, no tag-creating commands, `ci.yml` and `build.gradle.kts` untouched in the diff (FR-011)

**Checkpoint**: Workflow implements the full publish flow; US1 independently verifiable on GitHub via a throwaway tag (clean up per quickstart.md § Cleanup).

**E2E finding (fixed in 376a604)**: the first happy-path run (49493663980) passed all build jobs and the "exactly 3 archives" check but failed at publish: `gh release create --verify-tag` requires a git checkout in the release job ("failed to run git: fatal: not a git repository"). Fix: `actions/checkout@v7` at the release tag added to the `release` job. Retry run 49494033452 (dispatch, tag `v0.0.1-test`) succeeded end-to-end: release with exactly three assets `PairingTimer-0.0.1-test-{macos.zip,windows.zip,linux.tar.gz}` + generated notes; Linux asset spot-check confirms self-contained app-image (bin/PairingTimer + lib/runtime).

---

## Phase 4: User Story 2 — Only Verified Builds Become Releases (Priority: P2)

**Goal**: A tag on a commit that fails build/tests/packaging on ANY platform
produces no release at all; the failing platform job is identifiable in the run.

**Independent test criteria**: Tag a deliberately broken commit → build job(s)
red, `release` job SKIPPED, `gh release view <tag>` reports not found, failure
attributable to the specific platform job (FR-004, SC-003; quickstart.md
failure path).

### Implementation for User Story 2

- [X] T006 [US2] Enforce and review the fail-closed gate in `.github/workflows/release.yml` per contracts/release-workflow.md C2/invariant 2: confirm the `release` job carries `needs:` on all three build jobs with no `if: always()`/`if: success() || ...` escape, no `continue-on-error` on any build step, and that a failing Gradle task or missing packaging output fails its job loudly (FR-004)
- [X] T007 [US2] Negative-path E2E verification per quickstart.md failure path: on a scratch branch introduce a failing test, tag it, push; confirm build job(s) fail, release job is skipped, and no release exists for the tag; delete the test tag and branch afterwards. **DONE** — run 49493764972 (tag `v0.0.1-test-fail`, scratch branch `scratch/release-fail-verify`): all three build jobs failed at "Build and test" (intentional failing test), release job SKIPPED (0s), `gh release view v0.0.1-test-fail` → not found. Cleanup done: test tag and scratch branch deleted

**Checkpoint**: US2 verified — nothing unverified can ever reach the Releases page.

---

## Phase 5: User Story 3 — Repeatable, Conflict-Safe Release Process (Priority: P3)

**Goal**: Re-running for a tag that already has a release fails clearly
without duplicating or touching it; different tags never interfere; every run's
outcome is visible in Actions history.

**Independent test criteria**: Dispatch the workflow twice for the same tag →
second run fails with `already_exists` and the existing release is untouched;
two different tags pushed in succession each yield exactly one release
(FR-009, SC-005; quickstart.md conflict path).

### Implementation for User Story 3

- [X] T008 [US3] Enforce and review duplicate/concurrency safety in `.github/workflows/release.yml` per contracts/release-workflow.md C1.1/C5: confirm the release job validates the tag against the `^v` constraint of data-model.md Version Tag.name before any publishing step (C1.1 — guards the dispatch path; tag via `env:` per C7), the publish command has no `--clobber`/delete/edit of existing releases (native `already_exists` failure IS the conflict report, research.md R5), and the `concurrency` block from T002 scopes per-ref (`release-${{ github.ref }}`) so different tags publish independently
- [X] T009 [US3] Conflict-path E2E verification per quickstart.md: (a) re-dispatch for an already-released tag → run fails with `already_exists`, release unchanged; (b) dispatch with an invalid tag (`nope`, no leading `v`) → fast validation failure, nothing published; (c) two different valid tags → each gets exactly one release; clean up all test releases/tags afterwards. **DONE** — (a) run 49494423958: failed with "a release with the same tag name already exists: v0.0.1-test", existing release untouched; (b) run 49493790225: all build jobs failed at checkout (tag `nope` nonexistent), release job skipped, `gh release view nope` → not found; (c) tags `v0.0.1-test` (run 49494033452) and `v0.0.2-test` (run 49494431911) each produced exactly one release with three assets. Cleanup done: both test releases + all test tags + scratch branch deleted

**Checkpoint**: All three stories independently functional and verified.

---

## Phase 6: Polish & Cross-Cutting Concerns

- [X] T010 [P] Update `README.md`: document the release process — push a `v*` tag (or manual dispatch) to publish a GitHub Release with the three platform archives `PairingTimer-<version>-{macos,windows,linux}`, and the duplicate-tag behavior
- [X] T011 [P] Final contract review against the complete diff: re-walk contracts/release-workflow.md C1–C7 and all six invariants (especially invariant 1: `git diff` shows no change to `.github/workflows/ci.yml` or `build.gradle.kts`; invariant 3: zero `secrets.*`), and confirm quickstart.md cleanup left no test tags/releases on the repository. **Status: contract review DONE** (C1–C7 + all six invariants verified; `ci.yml`/`build.gradle.kts` diff = 0 files); cleanup clause satisfied — all E2E test tags/releases and the scratch branch were deleted after T007/T009 verification (verified: `gh release list` empty, no local/remote test tags, no scratch branch)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately.
- **Foundational (Phase 2)**: Depends on Setup; BLOCKS all story phases
  (everything edits the same file created in T002).
- **US1 (Phase 3)**: T003 → T004 (sequential, same file); T005 after both.
- **US2 (Phase 4)**: T006 reviews T003/T004 output; T007 needs a pushed run
  (T003–T005 complete).
- **US3 (Phase 5)**: T008 reviews T002/T004 output; T009 needs the happy-path
  release from Phase 3 plus a pushed branch.
- **Polish (Phase 6)**: After all stories; T010 ∥ T011.

### User Story Dependencies

- **US1 (P1)**: After Foundational — no dependencies on other stories.
- **US2 (P2)**: Implementation is inherent in US1's job graph (T003/T004);
  its phase adds enforcement review + negative-path verification only.
- **US3 (P3)**: Same — inherent in T002/T004; its phase adds enforcement
  review + conflict-path verification. No story depends on another story's
  code; all verification tasks require the workflow to be pushed.

### Parallel Opportunities

- **T010 ∥ T011**: README edit vs. final-diff review (different files).
- T005–T009 are read-only/verification tasks but touch the remote repository
  sequentially (tags/releases); run them in the quickstart.md order.
- No [P] tasks exist inside Phases 2–5 because all implementation targets the
  single file `.github/workflows/release.yml`.

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1 (T001) and Phase 2 (T002).
2. Complete Phase 3 (T003–T005).
3. **STOP and VALIDATE**: push a throwaway tag, verify the release with three
   assets per quickstart.md happy path, then clean up.
4. The MVP is a complete, user-consumable release channel.

### Incremental Delivery

1. Setup + Foundational → workflow skeleton ready.
2. Add US1 → happy-path verified → usable release process (MVP).
3. Add US2 → negative-path verified → publishing is provably fail-closed.
4. Add US3 → conflict-path verified → process is provably repeatable.
5. Polish → documentation + final contract review.

### Task count

11 tasks (1 setup, 1 foundational, 3 US1, 2 US2, 2 US3, 2 polish).

---

## Notes

- [P] tasks = different files, no dependencies on incomplete tasks.
- [Story] labels map the task to the spec.md user story it serves or verifies.
- Each task lists its exact target file(s); design-doc references (C1–C7,
  R1–R10, data-model entities) are the authoritative constraints — do not
  restate or narrow them in workflow comments.
- Hard line: `.github/workflows/ci.yml` and `build.gradle.kts` are never
  modified (FR-011); the small duplication of build steps between the two
  workflows is intentional (research.md R2).
- `--verify-tag` is mandatory on every `gh release create` (research.md R3/R5):
  without it, `gh` silently creates a missing tag from the default branch.
- Tag values are untrusted input: always via `env:`, never inline-interpolated
  (contract C7).
- Commit after each task or logical group; stop at any checkpoint to validate
  the story independently.