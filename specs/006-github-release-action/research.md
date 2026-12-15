# Research: GitHub Release Publishing for All Three Platform Binaries

**Feature**: `006-github-release-action` | **Date**: 2026-12-15
**Phase**: 0 — resolves all technical unknowns for [plan.md](plan.md)

No `[NEEDS CLARIFICATION]` items remained in the Technical Context; every
decision below closes an open design question or records a verified fact the
contracts rely on.

## R1. Trigger design (FR-002)

**Decision**: Two trigger paths in the new workflow:

1. `push:` with tag filter `['v*']` — the primary path; a maintainer pushes a
   version tag and the release builds/publishes automatically.
2. `workflow_dispatch:` with a required string input `tag` — manual trigger for
   a chosen (already existing) tag.

**Rationale**: The spec requires both an automatic and a manual trigger. Tag
push is the community-standard release trigger; `workflow_dispatch` gives
maintainers a re-run/repair path without re-pushing tags. The `v*` filter
enforces the version-tag convention at the trigger level for the automatic
path.

**Alternatives considered**:

- `on: release: types: [published]` — rejected: circular for this feature
  (the release does not exist until *this* workflow creates it; a release-event
  trigger would only make sense for a second, downstream workflow, e.g. Homebrew
  updates — out of scope).
- `on: create` (tag-created event) — rejected: fires for every tag creation
  regardless of naming convention and cannot carry a dispatch input; the `v*`
  push filter is stricter and clearer.
- Schedule/other events — not applicable to a release-on-demand feature.

## R2. Build inside the release workflow vs. reusing CI artifacts

**Decision**: The release workflow builds and packages all three platforms
itself, on the tagged commit, with three parallel jobs mirroring `ci.yml`
(same action versions, same Gradle invocations, same existence checks).

**Rationale**:

- Tag pushes do **not** trigger `ci.yml` (it fires on push to `master` and on
  pull requests only), so there are no CI artifacts to reuse for a tag.
- Provenance: the published binaries MUST come from the tagged commit
  (FR-003); a fresh checkout of the tag guarantees this.
- Artifact retention: CI run artifacts expire; release assets must not depend
  on another run's retention window.
- FR-011 forbids modifying `ci.yml`, so a reusable-workflow refactor (sharing
  jobs between CI and release) is out of scope. The small duplication of the
  checkout/setup-java/build/package steps is accepted; both files stay simple
  and independent.

**Alternatives considered**:

- Download artifacts from the latest `ci.yml` run on `master` — rejected per
  the three points above (wrong commit, retention, trigger mismatch).
- Refactor shared steps into a reusable workflow called by both `ci.yml` and
  `release.yml` — rejected: would modify `ci.yml` (FR-011) and add indirection
  for a small benefit at this project's scale.

## R3. Release-creation mechanism (FR-008)

**Decision**: The GitHub CLI (`gh release create`) run in a workflow step,
authenticated with the default workflow token via `GH_TOKEN: ${{
github.token }}`, with workflow-level `permissions: contents: write`. Flags:
`--generate-notes` (auto title + notes via the Release Notes API) and
`--verify-tag` (abort if the tag does not exist on the remote).

**Rationale (verified facts)**:

- `gh` is preinstalled on all GitHub-hosted runners (macOS, Windows, Linux) —
  no provisioning, no third-party code (FR-008: "built-in release mechanism
  only"; the project's existing workflows likewise use first-party actions only).
- `github.token` yields the same credential as `secrets.GITHUB_TOKEN` but
  avoids any `secrets.*` reference, matching the project's zero-secrets posture
  (005 contract C5.1). No manually provisioned secret is required (SC-006).
- `--verify-tag` is essential for the dispatch path: without it, `gh release
  create` **creates the tag itself** from the default branch when the tag is
  missing — a silent wrong-version publish. With it, a mistyped or nonexistent
  tag fails the run instead (spec edge case "tag on an unbuildable commit" and
  dispatch safety).
- `contents: write` is the minimum permission for release creation with the
  default token (missing it yields HTTP 403 "Resource not accessible by
  integration"). Artifact upload/download are not gated by the `permissions`
  block, so no further entries are needed.
- Events created with the default token do not start other workflow runs — no
  recursion risk, and no downstream workflow exists that listens for releases.

**Alternatives considered**:

- `softprops/action-gh-release` (popular third-party action) — rejected: FR-008
  restricts the feature to the platform's built-in mechanism; the project has
  an established first-party-actions-only posture. It would also add a
  third-party supply-chain dependency for zero functional gain.
- `actions/create-release` + `actions/upload-release-asset` — rejected:
  deprecated/archived first-party actions; superseded by the Releases API /
  `gh`.
- Raw REST calls via `curl` — rejected: more moving parts (pagination, upload
  URLs, headers) than `gh release create`, which handles creation + asset
  upload in one command.

## R4. Archiving strategy and asset naming (FR-006, FR-007)

**Decision**: Each platform job archives its own `current/PairingTimer/`
output with native tooling immediately after packaging, and uploads the single
archive as its run artifact:

| Platform | Tool | Command shape | Asset file |
|----------|------|---------------|------------|
| macOS | `ditto` (preinstalled) | `ditto -c -k --sequesterRsrc --keepParent current/PairingTimer <asset>` | `PairingTimer-<version>-macos.zip` |
| Windows | `7z` (preinstalled on hosted Windows runners) | `7z a <asset> current/PairingTimer` | `PairingTimer-<version>-windows.zip` |
| Linux | `tar` (preinstalled) | `tar -czf <asset> -C current PairingTimer` | `PairingTimer-<version>-linux.tar.gz` |

`<version>` = the tag name with a single leading `v` stripped (tag `v1.0.0` →
`1.0.0`). Archives are produced inside the platform's own job.

**Rationale**:

- Release assets must be single files; the distributions are folders with
  bundled runtimes (FR-006, spec edge case).
- Archiving on the native platform preserves what matters per format: `ditto`
  keeps macOS bundle metadata (resource forks via `--sequesterRsrc`, symlinks
  inside frameworks); `tar` preserves Unix executable permissions on the Linux
  launcher; `7z`/zip handles the Windows tree. Cross-OS archiving (e.g. zipping
  a `.app` on Linux) risks losing symlinks/metadata — avoided entirely.
- `zip` for macOS/Windows and `tar.gz` for Linux follow each platform's user
  convention (double-click extract / standard tooling).
- Naming carries version + platform, so assets are self-identifying on the
  release page and collision-free across platforms (FR-007).

**Alternatives considered**:

- Archive everything in the release job on Ubuntu — rejected: loses macOS
  bundle metadata and complicates the job.
- Attach the raw folders — impossible: release assets are files, not
  directories.
- Single-file installers (WiX, pkgbuild, AppImage tooling) — out of scope per
  the project's established "no installer tooling" decision (constitution
  v2.0.0/v3.0.0, 005 spec FR-005).

## R5. Duplicate safety and invalid-tag handling (FR-009, FR-002)

**Decision**:

- **Duplicates**: rely on `gh release create`'s native behavior — it fails with
  HTTP 422 `already_exists` when a release for the tag already exists (the API
  rejects a second release for the same tag). The run fails with a clear error;
  the workflow never deletes, edits, or `--clobber`s an existing release.
- **Invalid/missing tag (dispatch path)**: two guards — (a) the release job
  validates that the tag matches the `^v` convention before doing anything
  else; (b) `--verify-tag` aborts if the tag does not exist on the remote.
- Validation runs in the **release job** (after the build jobs), not in the
  build jobs: a malformed dispatch input then wastes at most one bounded
  build cycle (~15 min, no side effects — nothing is published), while keeping
  the workflow shape identical for both trigger paths and avoiding a fifth
  "prepare" job.

**Rationale**: The native `already_exists` failure satisfies US3/FR-009
(no duplicate, clear report to the maintainer) with zero extra machinery; a
pre-check (`gh release view`) would only re-derive the same error earlier.
Concurrent runs for *different* tags have different concurrency groups
(`release-<ref>`) and publish independently (spec edge case). Two runs for the
*same* tag: `cancel-in-progress` lets the newer run take over; if the older run
had already published, the newer one fails with `already_exists` — still no
duplicate.

**Alternatives considered**:

- Idempotent "skip if exists" step (`gh release view` → skip) — rejected: a
  successful re-run that silently skips is *more* confusing for a maintainer
  than an explicit failure; the spec asks for a clear conflict report.
- Validate the tag in every build job (fail-fast) — rejected as unnecessary
  complexity; the bounded waste of one build cycle on malformed input is
  acceptable and documented here.

## R6. Token and permissions (FR-008)

**Decision**: Workflow-level `permissions: contents: write`; the release step
receives `GH_TOKEN: ${{ github.token }}`. No `secrets.*` references anywhere
in the file.

**Rationale**: `github.token` is the default workflow credential (identical to
`secrets.GITHUB_TOKEN`) exposed through the context expression, so the file
contains no secret references at all — consistent with the 005 contract
invariant "zero secrets". `contents: write` is the minimum scope for creating
releases (verified: 403 without it; note that declaring a `permissions` block
revokes all unlisted permissions, so only the needed key is declared).

**Alternatives considered**: PAT/GitHub App token — rejected: requires manual
provisioning (violates FR-008/SC-006) and exceeds the need.

## R7. Release notes and title (FR-007)

**Decision**: `--generate-notes` (GitHub Release Notes API). Title defaults to
the tag name (gh auto-generates title + notes with this flag). No handwritten
notes, no `.github/release.yml` categorization config.

**Rationale**: Satisfies FR-007 ("notes sufficient to understand the release
without reading the raw commit history") with zero maintenance: generated
notes list merged PRs since the previous release, contributors, and a full
changelog link. The first release covers the whole history (spec assumption:
no pre-existing release history). Direct-to-`master` commits without PRs are
not listed by the API — an accepted, documented limitation of the generated
notes (the Full Changelog link still exposes them).

**Alternatives considered**: `--notes-from-tag` (annotation text) — rejected:
requires annotated tags with meaningful messages; adds maintainer burden per
release. Handwritten notes — out of scope per spec assumption.

## R8. Concurrency, timeouts, and run visibility (FR-010, US3)

**Decision**:

```yaml
concurrency:
  group: release-${{ github.ref }}
  cancel-in-progress: true
```

`timeout-minutes: 15` on each build job (identical to `ci.yml`),
`timeout-minutes: 10` on the release job (download + one API call). Results
are reported automatically in the repository's Actions history (as with CI).

**Rationale**: Mirrors the proven CI settings (005 contract C3/C4) so the two
pipelines behave consistently. A hung run is killed at its bound and reported
failed; the release job is the only publishing point, and it runs only after
all three builds succeeded.

**Alternatives considered**: `cancel-in-progress: false` — rejected: for the
same tag, queueing a stale run behind a fresh one adds delay with no benefit;
the `already_exists` guard (R5) already prevents duplicates either way.

## R9. Partial-release window (FR-010 edge case) — accepted best effort

**Decision**: Accept a small, documented window: if a run is killed *after*
`gh release create` has created the release but *before* all three assets are
uploaded, a partial release (0–2 attachments) can exist. The workflow does not
attempt to prevent this; recovery is documented: `gh release delete <tag>`
(then re-run the workflow, or `gh release upload` the missing assets).

**Rationale**: The airtight guarantees are the ones that matter most and cost
nothing: build/test/packaging failure → release job skipped → **no release at
all** (FR-004, US2). The residual window requires a timeout/cancellation
precisely inside the publishing command — rare, self-evident in the Actions
logs, and cleanly recoverable.

**Alternatives considered**: draft-first flow (`gh release create --draft` →
`gh release upload` → `gh release edit --draft=false`) — rejected: three extra
steps, and a stuck run would then leave an invisible draft that also blocks
re-runs (`already_exists`), making recovery *more* confusing for a solo
maintainer project. The draft would protect nothing users actually see (drafts
are not downloadable).

## R10. Facts verified for the contracts

1. `gh release create <tag> <files...> --generate-notes --verify-tag` is the
   documented non-interactive one-command form (create + asset upload +
   generated notes).
2. Without `--verify-tag`, a missing tag is silently **created** from the
   default branch — hence the mandatory flag (R3/R5).
3. `gh` reads `GH_TOKEN` (not `GITHUB_TOKEN`); `github.token` context
   expression returns the default token without `secrets.*` syntax.
4. Missing `contents: write` → HTTP 403; existing release → HTTP 422
   `already_exists` (native duplicate guard).
5. `gh`, `ditto`, `7z`, `tar` are all preinstalled on the respective hosted
   runners — no provisioning steps needed.
6. Default-token-created events never trigger other workflow runs (no
   recursion; no downstream release listener exists anyway).
7. `actions/checkout@v7` accepts `ref: <tag>` and checks the tag out shallow;
   `gh` resolves the repo from the run context (no checkout needed in the
   release job for API operations).

## Observations (out of scope, flagged for the maintainer)

- **O1**: `current/` (packaging output) shows as untracked in `git status` —
  it is *not* listed in `.gitignore`, although the constitution requires build
  output to stay out of version control ("build output … MUST stay out of
  version control"). Pre-existing since feature 005; not caused by this
  feature. Suggested follow-up: add `current/` to `.gitignore` in a separate
  change. This feature does not modify `.gitignore` (scope discipline, FR-011
  spirit).