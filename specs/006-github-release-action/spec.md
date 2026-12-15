# Feature Specification: GitHub Release Publishing for All Three Platform Binaries

**Feature Branch**: `006-github-release-action`

**Created**: 2026-12-15

**Status**: Draft

**Input**: User description: "erstelle eine github action, die releases in github erstellt für alle 3 binaries (mac, linux, windows)"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Publish a Versioned Release with All Three Binaries (Priority: P1)

As a maintainer of the pairing-timer app, I want to publish a GitHub Release by
marking a commit with a version tag, so that end users can download a ready-to-run
application for their operating system (macOS, Windows, or Linux) directly from
the repository's Releases page — without building anything themselves.

**Why this priority**: This is the core of the request. The existing pipeline
verifies and produces per-platform binaries on every push, but those artifacts
only live on transient pipeline runs. A formal, versioned release is what turns
those builds into something users can reliably obtain and reference.

**Independent Test**: Can be fully tested by pushing a version tag to the
repository and observing that a GitHub Release appears with exactly three
downloadable platform binaries attached. Delivers immediate, user-consumable
distribution.

**Acceptance Scenarios**:

1. **Given** a maintainer pushes a version tag pointing at a healthy commit, **When** the release pipeline runs, **Then** a GitHub Release is created for that tag and offers one downloadable file per platform (macOS, Windows, Linux) — three attachments in total.
2. **Given** a created release, **When** an end user downloads the file for their platform, extracts it, and starts the application, **Then** the app runs without requiring any additional software installation.
3. **Given** a release page for the new version, **When** a visitor opens it, **Then** the release is clearly identifiable by its version and carries enough descriptive notes to understand what the release contains without reading the commit history.
4. **Given** a release pipeline triggered manually for a chosen tag, **When** the run completes successfully, **Then** the same release is produced as for an automatic tag trigger.

---

### User Story 2 - Only Verified Builds Become Releases (Priority: P2)

As a maintainer, I want a release to be created only when the tagged commit
passes the full build and test suite on all three platforms, so that a broken
commit can never be published to users as an official version.

**Why this priority**: Releases are the public face of the project; shipping an
unverified build is worse than shipping nothing. This story turns the existing
three-platform verification into a release gate. It builds directly on the
verification the existing pipeline already performs.

**Independent Test**: Can be fully tested by tagging a commit that fails the
build or tests on any one platform and confirming that no release is created
and no partial release is published.

**Acceptance Scenarios**:

1. **Given** a version tag on a commit that fails tests or packaging on any one of the three platforms, **When** the release pipeline runs, **Then** no release is created and the run is reported as failed.
2. **Given** a version tag on a commit that passes on all three platforms, **When** the release pipeline runs, **Then** the release is created with all three binaries.
3. **Given** a failing release pipeline, **When** the maintainer inspects the run, **Then** the failure is attributable to the specific platform job that failed.

---

### User Story 3 - Repeatable, Conflict-Safe Release Process (Priority: P3)

As a maintainer, I want the release process to be repeatable and safe against
accidental re-runs, so that I never end up with duplicate or contradictory
releases for the same version.

**Why this priority**: Tags get re-pushed and pipelines get re-run; without
protection against duplicates, the Releases page becomes confusing and users
cannot tell which binary is authoritative. This story hardens the process after
the core flow (P1) and the verification gate (P2) exist.

**Independent Test**: Can be fully tested by running the release pipeline twice
for the same tag and observing that only one release exists for that version.

**Acceptance Scenarios**:

1. **Given** a release already exists for a version tag, **When** the pipeline is triggered again for the same tag, **Then** no duplicate release is created and the situation is reported clearly to the maintainer.
2. **Given** two different version tags pushed in quick succession, **When** both pipelines run, **Then** each tag results in exactly one release, without interfering with the other.
3. **Given** a release pipeline run, **When** it completes, **Then** its outcome (success or failure with logs) is visible directly in the repository's pipeline history.

---

### Edge Cases

- **Failure on one platform**: If packaging or tests fail on exactly one of the
  three platforms, no release may be created — partial releases (one or two
  binaries) are not acceptable.
- **Binaries are folders, not single files**: Each platform's distribution is a
  self-contained folder (bundled runtime included). A release attachment must be
  a single downloadable file per platform, so each folder must be packaged into
  one archive before attachment.
- **Tag already has a release**: Re-running for an existing tag must not create
  duplicates; the run must report the conflict clearly instead.
- **Tag on an unbuildable commit**: A tag pointing at a commit whose build does
  not succeed must fail the release run rather than publish anything.
- **Concurrent tag pushes**: Two tags released simultaneously must each produce
  their own release without one run overwriting or blocking the other's release.
- **Runtime duration**: Release runs involve the same three-platform build as
  the existing pipeline; they must be time-bounded and reported as failed if
  they hang, so a stuck run cannot leave a half-created release.
- **Permissions**: Creating a release must work with the repository's built-in
  release mechanism and its default access token; no external services or
  manually provisioned secrets may be required.
- **First release**: The project's current build carries a snapshot version;
  the first official release requires an actual version tag, and the pipeline
  must not assume a pre-existing release history.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The project MUST provide an automated release pipeline, versioned
  in the repository alongside the code, that publishes releases on the
  repository's hosting platform (GitHub).
- **FR-002**: The release pipeline MUST be triggered by pushing a version tag
  matching a version-tag convention, and MUST additionally be triggerable
  manually by a maintainer for a chosen tag.
- **FR-003**: Before creating a release, the pipeline MUST build the
  application, execute the full test suite, and package the native
  distributions for all three platforms (macOS, Windows, Linux) from the
  tagged commit.
- **FR-004**: If the build, tests, or packaging fail on any one platform, the
  pipeline MUST NOT create a release, and the run MUST be reported as failed
  with the failing platform identifiable.
- **FR-005**: On success, the pipeline MUST create exactly one release on the
  hosting platform for the tagged version and MUST attach exactly three
  downloadable files — one per platform.
- **FR-006**: Each platform's self-contained distribution MUST be packaged as
  a single downloadable archive per platform so end users can obtain and
  extract it without building anything.
- **FR-007**: Each release MUST be clearly identifiable by its version, derived
  from the version tag, and MUST carry release notes sufficient for a visitor
  to understand the release without reading the raw commit history.
- **FR-008**: The pipeline MUST operate using the hosting platform's built-in
  release mechanism and default token permissions only; no external services,
  manually provisioned secrets, or installer tooling may be required.
- **FR-009**: Release creation MUST be conflict-safe: re-running the pipeline
  for a version that already has a release MUST NOT create a duplicate, and
  MUST report the conflict to the maintainer.
- **FR-010**: The pipeline MUST enforce a bounded runtime per run; a run that
  exceeds the limit MUST be reported as failed and MUST NOT leave a partially
  created release.
- **FR-011**: The existing per-push verification pipeline MUST remain
  unchanged; this feature adds release publishing on top of it.
- **FR-012**: The attached binaries MUST be the same native, self-contained
  distributions the project already produces per platform (macOS app bundle,
  Windows app-image, Linux app-image), each carrying its own runtime so the
  end user needs no additional installation.

### Key Entities *(include if feature involves data)*

- **Version tag**: A named marker on a commit that initiates a release;
  attributes: tag name (carries the version), tagged commit, creation time.
- **Release**: One published version on the hosting platform; attributes:
  version (from tag), release notes, creation time, attached binaries; belongs
  to exactly one version tag.
- **Platform binary (attachment)**: One downloadable archive per platform
  attached to a release; attributes: platform (macOS/Windows/Linux), source
  distribution folder, archive; belongs to exactly one release.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of pushed version tags result in a published release with
  exactly three downloadable platform binaries, without any manual step beyond
  the tag push itself.
- **SC-002**: A release from tag push to all three binaries being downloadable
  completes within 30 minutes in the typical case.
- **SC-003**: 0% of releases are created from a commit that fails the build,
  tests, or packaging on any of the three platforms.
- **SC-004**: An end user can obtain a working application for their platform
  from the Releases page with a single download and no additional software
  installation (100% of platforms).
- **SC-005**: After any number of pipeline re-runs for the same version tag,
  exactly one release exists for that version (no duplicates).
- **SC-006**: The release process requires zero external services and zero
  manually provisioned secrets to operate.

## Assumptions

- "GitHub Action" is interpreted as an automated workflow within the project's
  existing GitHub Actions setup (consistent with the prior CI and multiplatform
  features), not a reusable composite action shared across repositories.
- Version tags follow a version-tag convention (e.g., `v1.0.0` style tags);
  the tag determines the release's version. The project currently carries a
  snapshot build version, so the first official release requires creating an
  actual version tag — the pipeline assumes no pre-existing release history.
- Releases are published immediately (not kept as drafts), so they are visible
  to users as soon as the pipeline succeeds.
- Release notes are generated automatically from the repository's own release
  tooling (e.g., changes since the previous tag); hand-written notes are not
  required for the release to be published.
- "Binaries" means the same portable, self-contained distributions the project
  already produces per platform (macOS app bundle, Windows app-image, Linux
  app-image with bundled runtime), archived as single files for attachment —
  not installers (no installer tooling is in scope, consistent with the
  project's established packaging decision).
- The existing per-push pipeline remains the everyday verification gate; this
  feature only adds release publishing and does not replace or modify it.
- The repository is hosted on GitHub, and the built-in release mechanism with
  default token permissions is sufficient for publishing (as the user's request
  names GitHub explicitly).