# Quickstart: Verify the GitHub Release Workflow

**Feature**: `006-github-release-action` | **Date**: 2026-12-15

How to exercise the new `.github/workflows/release.yml` end-to-end after
implementation. All steps run against the real GitHub repository — use a
throwaway tag and clean up afterwards.

## Prerequisites

- Push access to the repository (tags + watching Actions).
- `gh` CLI authenticated locally for verification (`gh auth status`).
- The feature branch merged (or the workflow file present on the branch you
  test from — note: the tag must point at a commit containing `release.yml`).

## Happy path: tag push publishes a release (US1, SC-001..SC-003)

```bash
# 1. Create and push a test tag
git tag v0.0.1-test
git push origin v0.0.1-test

# 2. Watch the run (three build jobs in parallel, then the release job)
gh run list --workflow=release.yml --limit 1
gh run watch            # or: gh run view <id> --log-failed on failure

# 3. Verify the release exists with exactly three assets
gh release view v0.0.1-test
gh release view v0.0.1-test --json assets --jq '.assets[].name'
# Expected:
#   PairingTimer-0.0.1-test-linux.tar.gz
#   PairingTimer-0.0.1-test-macos.zip
#   PairingTimer-0.0.1-test-windows.zip
```

### Spot-check one asset (optional but recommended at least once)

```bash
gh release download v0.0.1-test --pattern '*linux.tar.gz' --dir /tmp/rel-test
tar -tzf /tmp/rel-test/PairingTimer-0.0.1-test-linux.tar.gz | head
# Expected: a PairingTimer/ tree including bin/PairingTimer and runtime libs
```

## Failure path: a broken build publishes nothing (US2, SC-004)

```bash
# On a scratch branch, break something (e.g. a JUnit test), tag it, push
git checkout -b scratch/broken-build
# ... introduce a failing test, commit ...
git tag v0.0.2-broken && git push origin scratch/broken-build v0.0.2-broken

# Expected: build job(s) red, release job SKIPPED, no release for the tag:
gh release view v0.0.2-broken   # => "release not found"

# Cleanup
git push origin :v0.0.2-broken && git checkout master && git branch -D scratch/broken-build
```

## Conflict path: duplicate tag fails clearly (US3, SC-005)

```bash
# Re-run the workflow for the same tag via manual dispatch
gh workflow run release.yml --ref v0.0.1-test -f tag=v0.0.1-test
# Expected: builds pass, then `gh release create` fails with
# "already_exists" — the existing release is untouched.
```

## Manual dispatch with a valid tag (FR-002 manual path)

```bash
gh workflow run release.yml --ref v0.0.1-test -f tag=v0.0.1-test
```

## Invalid-tag dispatch (C1.1 guard)

```bash
gh workflow run release.yml -f tag=nope   # missing leading v
# Expected: release job fails fast with the validation error.
```

## Cleanup

```bash
gh release delete v0.0.1-test --cleanup-tag   # remove test release + tag
git push origin :v0.0.1-test
```

## Success criteria mapping (from spec.md)

| Scenario | Verified by |
|----------|-------------|
| SC-001: release with 3 attachments on tag push | Happy path |
| SC-002: < 30 min end-to-end | `gh run view` timing on happy path |
| SC-003: zero-config launch after extract/download | Asset spot-check + local run |
| SC-004: failed build → no release | Failure path |
| SC-005: duplicate tag → clear failure | Conflict path |
| SC-006: no manual secrets setup | Whole flow runs with default token only |