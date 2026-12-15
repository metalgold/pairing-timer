# Data Model: GitHub Release Publishing

**Feature**: `006-github-release-action` | **Date**: 2026-12-15

No application data changes — this feature has no runtime entities. The model
below describes the *pipeline* entities: the data shapes the workflow creates,
consumes, and validates. Derived from the spec's Key Entities section.

## Entities

### Version Tag

The immutable trigger for a release.

| Attribute | Type | Constraints |
|-----------|------|-------------|
| name | string | Must match `^v` (case-sensitive); convention `v<semver>` e.g. `v1.0.0`; unique per repository |
| target | git commit | The tagged commit; binaries are always built from exactly this commit (FR-003) |
| version | string | Derived: tag name with one leading `v` stripped (`v1.0.0` → `1.0.0`); used in asset filenames |

Lifecycle: created and pushed by a maintainer (the workflow never creates tags,
C5 invariant 5). The workflow only reads it.

### Release

One published GitHub Release, created by the `release` job.

| Attribute | Type | Constraints |
|-----------|------|-------------|
| tag | Version Tag.name | Exactly one Release per tag; a second attempt fails `already_exists` (FR-009) |
| title | string | Defaults to the tag name (gh `--generate-notes`) |
| notes | string | Auto-generated via the Release Notes API (FR-007); no handwritten notes |
| assets | list of Platform Binary | Exactly 3 on success; a failed run attaches none (invariant 4) |
| published | boolean | Immediate (no draft phase — spec decision, research.md R9) |

### Platform Binary (archive)

One downloadable asset per platform. Produced inside the platform's own build
job; transferred via run artifacts.

| Attribute | Type | Constraints |
|-----------|------|-------------|
| platform | enum | `macos` \| `windows` \| `linux` — exactly one per asset, no collisions (FR-007) |
| filename | string | `PairingTimer-<version>-<platform>.<ext>`; ext: `zip` (macos/windows), `tar.gz` (linux) |
| content | archive | Complete `current/PairingTimer/` folder incl. bundled runtime; self-contained (FR-006) |
| source commit | git ref | The triggering tag's commit; provenance guaranteed by building from the tag (FR-003) |

### Build Job Result

Intermediate per-platform outcome consumed by the release job's gate.

| Attribute | Type | Constraints |
|-----------|------|-------------|
| platform | enum | As above |
| status | enum | `success` \| `failed` \| `skipped` |
| archive | Platform Binary | Present only on `success` |

Gate rule: the Release entity is created **only if** all three Build Job
Results are `success` (fail-closed; FR-004, contract C2).

## Relationships

```text
Version Tag 1 ── triggers ──> 1 workflow run
Workflow run 1 ── produces ──> 3 Build Job Results (parallel, per platform)
3 Build Job Results (all success) ── gate ──> 1 Release
Release 1 ── attaches ──> exactly 3 Platform Binary archives
Version Tag 1 ── names ──> 1 Release (uniqueness: one release per tag)
```

## Validation Rules

1. Tag must match `^v` before any publishing (C1.1); dispatch input is the
   untrusted source — validated in the release job.
2. Exactly three archives must be downloaded and present before `gh release
   create` (C3); a count mismatch fails the run.
3. Platform packaging output must exist after the Gradle task (C2.1,
   inherited from 005 C4.2).
4. Tag must exist on the remote at publish time (`--verify-tag`).
5. No `secrets.*` references and no third-party actions anywhere in the
   workflow (C4, invariant 3).