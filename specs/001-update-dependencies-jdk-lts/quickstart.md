# Quickstart: Validate the Dependency & JDK 25 LTS Upgrade

**Feature**: `specs/001-update-dependencies-jdk-lts`

Runnable validation scenarios that prove the feature works end-to-end.
Contract IDs (C1–C7) refer to
[`contracts/distribution-artifacts.md`](contracts/distribution-artifacts.md);
field-level targets refer to [`data-model.md`](data-model.md).

---

## Prerequisites

- **JDK 25** (latest LTS; dev machine currently has 21 — install first):
  ```bash
  # example via SDKMAN!; any JDK 25 distribution works
  sdk install java 25.<latest>-tem   # or: sudo apt install openjdk-25-jdk
  java -version                      # expect: openjdk version "25..."
  ```
- **Maven** (not currently installed):
  ```bash
  sudo apt install maven             # or sdk install maven
  mvn -version                       # runs on the JDK 25 above
  ```
- Network access to Maven Central (first build downloads the pinned
  plugin/dependency set).

## Q1 — Build configuration matches the target state

Compare `pom.xml` against the tables in `data-model.md` (entities
Dependency D1–D3, BuildPlugin P1–P5, CompilerSetting, PackagingSetting):

```bash
grep -nE "<(source|target|release|version|artifactId|scope|jvmVersion|minVersion)>" pom.xml
```

**Expected**:
- `maven.compiler.release=25`; no `<source>1.7</source>`/`<target>1.7</target>`.
- Dependencies: `junit-bom:6.1.3` (import), `junit-jupiter:6.1.3` (test),
  `mockito-core:5.25.0` (test); **no** `junit:junit`, **no** `mockito-all`,
  **no** compile/runtime-scope dependency (invariant I1).
- Plugins pinned: compiler 3.16.0, jar 3.5.1, surefire 3.6.1,
  launch4j 2.7.0, osxappbundle 1.0-alpha-2 (invariant I2).

## Q2 — Full build + test gate (C6, SC-002, SC-004)

```bash
mvn clean test        # migrated suite green on JDK 25
mvn clean package     # produces target/PairingTimer.jar (C3)
```

**Expected**:
- Compilation succeeds on JDK 25, including the migrated `TimerPanelTest`
  (its `extends Graphics2D` stubs are still complete — research R4).
- Surefire reports the **same or greater** test count as before the change
  (no silently dropped tests — invariant I4). Note the count from
  `mvn clean test` output and compare with the pre-change baseline.
- `target/PairingTimer.jar` exists; verify bytecode level:
  ```bash
  unzip -p target/PairingTimer.jar de/itoast/pairingtimer/App.class | head -c8 | od -An -t u1
  # class file major version 69 = Java 25
  ```
- No Mockito agent warning escalated to an error (watch item, research R2).

## Q3 — Zero-argument jar launch (C1)

```bash
java -jar target/PairingTimer.jar
```

**Expected**: pairing timer UI opens; defaults 60s pairing / 10s pause /
no session pause / unlimited sessions; countdown and pie rendering behave
exactly as the previous release. Quit normally.

## Q3b — Positional arguments spot-check (C2)

```bash
java -jar target/PairingTimer.jar 30 5 2 4
```

**Expected**: 30s pairing / 5s pause / pause after 2 sessions / 4 total
sessions — same semantics as before the upgrade.

## Q4 — Platform distribution paths (C4, C5, SC-003)

- **This machine (Linux)**: `mvn clean package` must succeed; neither
  OS-specific profile activates (mac/windows only).
- **macOS** (maintainer machine, release checklist): `mvn clean package`
  in the repo produces the `.app` bundle; double-click launches on a
  Java 25+ machine. If osxappbundle 1.0-alpha-2 fails, apply the
  degradation clause (contract C4) and file a follow-up issue.
- **Windows** (release checklist): `mvn clean package` produces
  `current/PairingTimer.exe`; on a machine without Java 25+ the exe shows
  a JRE-version error (proof the `minVersion=25` gate works); with
  Java 25+ it launches the UI.

## Q5 — Governance & docs (C7, FR-007, FR-008, SC-005..SC-007)

```bash
git diff HEAD -- .specify/memory/constitution.md README.md
```

**Expected**:
- Constitution at **v2.0.0**: Principle II retitled to Java 25 baseline,
  Technology Stack table updated (JUnit Jupiter 6.1.3, Mockito 5.25.0,
  pinned plugins), amendment rationale + migration note recorded, and the
  amendment committed **before or with** the pom change.
- README states minimum runtime **Java 25+**.
- `git diff HEAD -- src/main/java` is **empty** (invariant I3, FR-001).

## Q6 — Cleanup check

```bash
git status --short
```

**Expected**: only intended files changed — `pom.xml`,
`src/test/java/de/itoast/pairingtimer/TimerPanelTest.java`,
`.specify/memory/constitution.md`, `README.md` (plus this spec's own
artifacts). No stray files, no `target/` or IDE artifacts tracked.