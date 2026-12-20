# Quickstart: Validating Multiplatform Binary Builds

**Feature**: `005-multiplatform-builds` | **Date**: 2026-12-15

How to verify the pipeline end to end once implemented (Phase 2). This is a
validation guide, not implementation code. Each step maps to a requirement or
success criterion. References: contracts/ci-workflow.md (C1–C7),
contracts/gradle-task-contract.md (G1–G8), data-model.md.

## 0. Prerequisites

- Repo hosted on GitHub with Actions enabled; push access to the target branch
  (or a fork you can push to).
- The implementation produced: modified `.github/workflows/ci.yml` (three jobs),
  the new `packageLinuxApp` registration in `build.gradle.kts` (G7), and the
  constitution v3.0.0 amendment (G7 / ci-workflow C7).
- For the local Linux check (step 2): a Linux machine or container with the
  committed wrapper (no system Gradle needed).

## 1. Local sanity check (before pushing)

- Parse the workflow YAML (e.g.
  `python3 -c "import yaml; yaml.safe_load(open('.github/workflows/ci.yml'))"`)
  and eyeball against ci-workflow C1–C7:
  - triggers = push:master + pull_request only;
  - three jobs (`macos`, `windows`, `linux`), each `timeout-minutes: 15`;
  - setup-java temurin 25 with `cache: gradle`;
  - `./gradlew build` then a platform packaging task + existence check per job;
  - `upload-artifact@v7` with `if: success()`, unique names,
    `path: current/PairingTimer`;
  - no `secrets.` anywhere (C5.1).
- Confirm `./gradlew tasks --group distribution` lists `packageLinuxApp` on a
  Linux host (and that `packageMacApp`/`packageWindowsApp` appear only on their
  own hosts — G4/G5/G7).

## 2. Linux packaging works locally (G7, R1) — optional but recommended

On a Linux host (container is fine):

```bash
./gradlew clean build packageLinuxApp
test -x current/PairingTimer/bin/PairingTimer        # launcher exists + executable
ls current/PairingTimer/lib/runtime                  # bundled runtime present
```

Expected: build green, launcher present, a `lib/runtime/` directory with a
private JRE. This proves the new task before spending CI minutes.

## 3. Happy path — green three-platform run (FR-001..FR-005, SC-001, SC-003, SC-004)

1. Commit the change to a branch and open a PR targeting the default branch
   (or push to the default branch).
2. Observe the run: three jobs (`macos`, `windows`, `linux`) execute in
   parallel; each reports its own pass/fail (FR-011).
3. Wait for completion; the run finishes in well under 15 minutes (SC-003).
4. On the run page, download the three artifacts:
   `pairing-timer-macos`, `pairing-timer-windows`, `pairing-timer-linux`
   (SC-004 — exactly three, unique names).
5. Unzip each and verify the launcher for that platform (data-model Entity 4):
   - macOS: `PairingTimer.app` present;
   - Windows: `PairingTimer.exe` present;
   - Linux: `bin/PairingTimer` present and executable.
6. Launch each on a machine of that platform (US2 scenario 3): the app starts
   with zero arguments and functions as expected — **no JRE installation
   required** (bundled runtime, FR-005).

## 4. Negative path — one platform fails (FR-003, SC-002, SC-005)

1. Introduce a break confined to one platform's packaging path (e.g. temporarily
   point the Linux existence check at a wrong path, or break the Linux task).
2. Push and observe: **only** the affected job fails; the other two still report
   their own results; the overall run is `failure` (FR-003).
3. Confirm the failed job produced **no** artifact (SC-002: per-job
   `if: success()` gating, C2) — healthy sibling jobs still publish their own
   artifacts per C7 job independence; the run itself is `failure` and never
   counts as verified. (Observed in run 49486561455.)
4. Revert the break; the next run is green again.

## 5. Concurrency + timeout behavior (FR-008, FR-009)

1. Push two commits in quick succession to the same branch/PR.
2. Confirm the earlier in-progress run is `cancelled` in favor of the latest
   (concurrency group `ci-${{ github.ref }}`).
3. Confirm every job carries `timeout-minutes: 15`; a hung job is reported as
   failed, never left running indefinitely.

## 6. Fork / zero-secret check (FR-007, SC-006)

- From a fork (or by inspecting the workflow), confirm there are no `secrets.*`
  references and the run uses only the default `GITHUB_TOKEN`; a fork PR runs
  all three jobs and publishes its three artifacts without maintainer
  intervention.

## 7. Governance gate (FR-006, R7)

- Confirm the change set includes the `.specify/memory/constitution.md` v3.0.0
  amendment (Principle V + Technology Stack now list the Linux app-image;
  Amendment Record updated with rationale and version line). The Linux
  distribution must not reach the default branch without it (ci-workflow C7).

## Expected outcomes summary

| Check | Expected |
|-------|----------|
| Three jobs run on push/PR | ✅ macOS + Windows + Linux, parallel, each reported |
| Runtime | < 15 min (SC-003) |
| Artifacts on success | exactly 3, uniquely named, downloadable (SC-004) |
| Artifacts on failure | failed job: 0; run flagged failure (SC-002, per-job C2; siblings publish per C7) |
| Launcher per platform | `.app` / `.exe` / `bin/` executable, each self-contained (FR-005) |
| One platform broken | that job fails, run fails, others still report (FR-003, SC-005) |
| Secrets | none (FR-007) |
| Governance | constitution v3.0.0 amendment present (FR-006) |