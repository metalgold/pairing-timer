# Contract: GitHub Release Workflow — Automated Release Publishing

**Feature**: `006-github-release-action` | **Date**: 2026-12-15

The release workflow is a **separate file** (`.github/workflows/release.yml`)
that never modifies `ci.yml` (FR-011) and consumes the Gradle build as a black
box — same preamble as 005's ci-workflow contract. This contract lists the
observable behavior the workflow MUST guarantee, invariants that MUST hold, and
the exact interface it exposes to maintainers.

## C1. Trigger interface (FR-001, FR-002)

- **Automatic path**: `on: push:` with `tags: ['v*']` — a tag push triggers the
  workflow; the tag itself is the release ref.
- **Manual path**: `on: workflow_dispatch:` with a required string input
  `tag` (the tag to release).
- **No other trigger** fires this workflow (no push to branches, no PRs, no
  schedule).

### C1.1 Tag convention enforcement

The release job MUST validate the tag against `^v` (case-sensitive) **before**
any publishing step. A tag not matching `^v` fails the run with a clear error.
On the push path this check is unreachable by construction (the filter only
matches `v*`); it primarily guards the dispatch path.

## C2. Build-and-publish flow (FR-003, FR-004, FR-005)

The workflow MUST follow this job graph:

```text
build-macos   ─┐
build-windows ─┼──> release (only if ALL three succeeded)
build-linux   ─┘
```

- **Build jobs** (one per platform, `needs:` none, parallel): check out the
  exact triggering ref (tag), set up Java 25 (Temurin, same as `ci.yml`),
  run `./gradlew build --no-daemon --stacktrace` (full test suite), run the
  platform packaging task, verify the output exists, archive and upload the
  archive.
- **Release job**: `needs:` all three build jobs — it MUST NOT run if any
  build job failed or was skipped. It downloads the three archives, verifies
  that exactly three archives arrived, and publishes.

### C2.1 Per-platform packaging contract (inherited from 005, G4–G7)

| Platform | Task | Output path verified | Archive created |
|----------|------|----------------------|-----------------|
| macOS | `packageMacApp` | `current/PairingTimer/PairingTimer.app` | `PairingTimer-<version>-macos.zip` |
| Windows | `packageWindowsApp` | `current/PairingTimer/PairingTimer.exe` | `PairingTimer-<version>-windows.zip` |
| Linux | `packageLinuxApp` | `current/PairingTimer/bin/PairingTimer` | `PairingTimer-<version>-linux.tar.gz` |

A missing output after a successful task run MUST fail the build job with a
clear error (same guarantee as `ci.yml` C4.2).

### C2.2 `<version>` derivation

`<version>` = the tag name with exactly one leading `v` stripped (tag
`v1.0.0` → version `1.0.0`). Computed identically in all build jobs.

### C2.3 Archive integrity (FR-006)

- Each archive contains the complete platform folder (`current/PairingTimer/`)
  including the bundled runtime — the extracted result is the runnable
  distribution.
- macOS: `ditto -c -k --sequesterRsrc --keepParent` (preserves bundle
  metadata); Windows: `7z a`; Linux: `tar -czf` (preserves executable bit on
  `bin/PairingTimer`).

## C3. Release content (FR-007)

The release job publishes via the GitHub CLI:

```text
gh release create <tag> <three archives> --generate-notes --verify-tag
```

- **Exactly three assets** attached (FR-007): the job MUST verify that exactly
  three expected archive files were downloaded before invoking `gh`; anything
  else fails the run.
- **Title**: the tag name (gh default with `--generate-notes`).
- **Notes**: auto-generated via the Release Notes API.
- The tag MUST exist on the remote (`--verify-tag`); a missing tag fails the
  run — the workflow MUST NOT create tags itself.

## C4. Authentication and permissions (FR-008, SC-006)

- Workflow-level `permissions: contents: write` — the minimum scope for
  release creation.
- The `gh` step authenticates via `GH_TOKEN: ${{ github.token }}` (default
  workflow token, context expression).
- The workflow file MUST contain **zero `secrets.*` references** — no manual
  credential provisioning exists or may be introduced.
- No third-party actions: only `actions/checkout@v7`, `actions/setup-java@v6`,
  `actions/upload-artifact@v7`, `actions/download-artifact@v7` (versions
  aligned with `ci.yml`), plus the runner-provided `gh` CLI.

## C5. Duplicate and concurrency safety (FR-009, US3)

- **Duplicate release**: `gh release create` fails natively (HTTP 422
  `already_exists`) when a release for the tag exists. The workflow MUST NOT
  delete, edit, or `--clobber` an existing release — an explicit failure IS
  the required conflict report.
- **Concurrency**: `group: release-${{ github.ref }}` with
  `cancel-in-progress: true` — a new run for the same ref supersedes a queued
  one; two runs for *different* refs never collide.
- **Partial-release recovery** (accepted window, research.md R9): if a run is
  killed mid-publish, recovery is `gh release delete <tag>` then re-run, or
  `gh release upload` the missing assets. The workflow itself does not attempt
  automated recovery.

## C6. Timeouts and resources (FR-010)

- Each build job: `timeout-minutes: 15` (same as `ci.yml`).
- Release job: `timeout-minutes: 10`.
- Build jobs run in parallel (no `needs:` between them).

## C7. Input safety (constraint)

The tag (dispatch input or `github.ref_name`) is untrusted input: it MUST be
passed to scripts via `env:` mappings — never inline-interpolated into shell
code — and quoted wherever expanded.

## Invariants

1. `ci.yml` is never modified by this feature (FR-011); the release workflow
   reuses the packaging tasks and their output contracts (005 G4–G7) but owns
   its own build steps.
2. No release is ever published unless all three platform builds succeeded on
   the triggering commit (fail-closed; FR-004).
3. The workflow contains no `secrets.*` references and no third-party actions.
4. Exactly three assets per successful release; zero assets on failure.
5. The workflow never creates or moves tags (`--verify-tag`; tags are created
   by maintainers).
6. Zero runtime/test dependency changes; `build.gradle.kts` unchanged.