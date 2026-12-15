# 3ptimer
Productivity, Pairing, Pause Timer

# Why another app?
Currently I use [Minutes](https://www.google.de/url?sa=t&rct=j&q=&esrc=s&source=web&cd=1&cad=rja&uact=8&ved=0CC8QFjAA&url=https%3A%2F%2Fitunes.apple.com%2Fde%2Fapp%2Fminutes-app%2Fid547097299%3Fmt%3D8&ei=aJb5VI2wO4HFUqzSg-gP&usg=AFQjCNFUUNyOvGt40vwcSw-BfFT5PJCGvg&sig2=gx5SMZHuVkPxJWJ6C-cewg&bvm=bv.87611401,d.d24) for [pair programming](http://en.wikipedia.org/wiki/Pair_programming) and [Healthier](https://www.google.de/url?sa=t&rct=j&q=&esrc=s&source=web&cd=2&cad=rja&uact=8&ved=0CDsQFjAB&url=https%3A%2F%2Fitunes.apple.com%2Fde%2Fapp%2Fhealthier-break-reminder%2Fid534953542%3Fmt%3D12&ei=p5b5VM-YD8PuUujlgPAO&usg=AFQjCNFRACtHJcOmztAI8DheIjxsg34kLw&sig2=025VF9HgUHGYdV2Cqseo6g&bvm=bv.87611401,d.d24) for pauses.
However I saw the two timers diverge, so I wanted the functionality in one app.

Developer Warning: This is not the TTD approach right now. It's the [Worse Is Better](http://en.wikipedia.org/wiki/Worse_is_better).

# Requirements

Java 25 or newer (built and tested with JDK 25 LTS). The build uses the
committed Gradle wrapper, so no Gradle installation is needed — only a JDK.

# How to build:

```
./gradlew build
```

This runs the test suite and produces `build/libs/PairingTimer.jar`. Use
`./gradlew test` to run the test gate alone, or `./gradlew jar` to produce
the plain jar without running tests.

# How to start the app without params:

```
java -jar build/libs/PairingTimer.jar
```

# How to start the app with params:

```
java -jar build/libs/PairingTimer.jar 600 300 4 5
```

1st arg: Pairing session duration in seconds (10 Minutes)

2nd arg: Pause duration in seconds (5 Minutes)

3rd arg: How many pairing sessions before pause? (after 40 minutes)

4th arg: How many pairing sessions at all? (5)

# Platform packaging (jpackage)

Native app images are built with the JDK's built-in `jpackage` tool. All
tasks are only registered on their respective host OS and bundle a trimmed
JRE, so the packaged app runs on target machines without a separate JRE
installation:

- **macOS**: `./gradlew packageMacApp` → `current/PairingTimer/PairingTimer.app`
- **Windows**: `./gradlew packageWindowsApp` → `current/PairingTimer/PairingTimer.exe`
- **Linux**: `./gradlew packageLinuxApp` → `current/PairingTimer/bin/PairingTimer`
  (launcher; app jar under `lib/app/`, bundled runtime under `lib/runtime/`)

CI (`.github/workflows/ci.yml`) builds, tests, and packages all three
platforms on every push to `master` and pull request, and attaches the
resulting distributions to the run as the artifacts
`pairing-timer-macos`, `pairing-timer-windows`, and `pairing-timer-linux`.

Note: the Windows and Linux artifacts are **portable app-image folders**
(exe / `bin/` launcher + bundled runtime), not a single file and not an
installer — no WiX, dpkg/rpm, or other installer tooling is required on
the build machine. (This replaces the previous, broken launch4j
single-exe build.)

# Releases

GitHub Releases are published automatically by `.github/workflows/release.yml`:

- **Trigger**: push a version tag matching `v*` (e.g. `git tag v1.0.0 &&
  git push origin v1.0.0`), or start the workflow manually for an existing
  tag (Actions → Release → Run workflow).
- **Gate**: the tagged commit must pass the full build and test suite on all
  three platforms; if any platform fails, no release is created.
- **Result**: one release per tag with exactly three downloadable,
  self-contained archives — `PairingTimer-<version>-macos.zip`,
  `PairingTimer-<version>-windows.zip`, and
  `PairingTimer-<version>-linux.tar.gz` — plus auto-generated release notes.
  No additional software installation is needed to run them.
- **Duplicates**: re-running the workflow for a tag that already has a
  release fails with an `already_exists` error; the existing release is never
  modified or duplicated.
- Publishing uses only GitHub's built-in mechanism and the default workflow
  token — no manually provisioned secrets are required.
