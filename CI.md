# Continuous integration

[.github/workflows/verify.yml](.github/workflows/verify.yml) defines **Verify Android** on
GitHub Actions. It builds and checks the project. Device tests, production signing and
Google Play uploads remain manual.

## Triggers and modes

| Mode | Trigger | Checks and builds |
| --- | --- | --- |
| `quick` | Pull requests to `develop` or `master`; also manual | All three JVM suites and phone/watch debug lint |
| `full` | Manual | Quick checks plus debug APKs, isolated `uitest` APKs and their instrumentation APKs |
| `release` | Manual | All three JVM suites, release lint, release bundles and optimized `releasecheck` APKs |

A push or tag alone does not start this workflow. The job has a 60-minute limit. A newer run
for the same pull request or branch cancels an older run in that group.

To start a manual run:

1. Open **Actions → Verify Android → Run workflow** on GitHub.
2. Select the intended branch and `quick`, `full` or `release`.
3. Check the run's commit and selected mode before using its result.

## What each mode runs

Every mode includes:

```text
:core:test
:phone:testDebugUnitTest
:watch:testDebugUnitTest
```

`quick` adds `:phone:lintDebug` and `:watch:lintDebug`.

`full` adds these APK tasks to the quick checks:

```text
:phone:assembleDebug
:watch:assembleDebug
:phone:assembleUitest
:phone:assembleUitestAndroidTest
:watch:assembleUitest
:watch:assembleUitestAndroidTest
```

`release` adds these tasks to the JVM suites:

```text
:phone:lintRelease
:watch:lintRelease
:phone:bundleRelease
:watch:bundleRelease
:phone:assembleReleasecheck
:watch:assembleReleasecheck
```

The full mode compiles instrumentation APKs but does not run them. Use the device procedures
in [Testing](TESTING.md) after downloading or building the matching apps.

## Build environment

- GitHub-hosted `ubuntu-24.04`.
- Temurin JDK 21 for startup; checked-in criteria select a JetBrains JDK 21 Gradle daemon.
- Gradle wrapper 9.9.3 and Java/Kotlin bytecode target 17.
- SDK packages `platform-tools`, `platforms;android-37.2` and `build-tools;37.0.0`.
- One Gradle worker, no parallel task execution, a 4 GiB Gradle heap and a 1.5 GiB Kotlin heap.
- Wrapper validation and cached Gradle dependencies, build-cache entries and JDK downloads.

Actions are pinned to commit SHAs. Pull requests read the cache. Manual runs on `master` or
`develop` can update it; other branch runs read it. Build Scans and dependency-graph submission
are disabled. The workflow token has read-only repository permissions.

## Read the results

The job summary lists JVM test totals, failures, errors and skips for each module, plus lint
errors and warnings. A missing report is shown as missing. Use the overall job result and
Gradle log to decide whether the run passed; `--continue` still reports failed tasks.

| Artifact | When uploaded | Retention |
| --- | --- | ---: |
| `reports-quick`, `reports-full` or `reports-release` | After success or failure, when reports exist | 14 days |
| `android-artifacts-full` | Successful manual full run | 3 days |
| `android-artifacts-release` | Successful manual release run | 3 days |

Full artifacts include debug/test APKs. Release artifacts include AABs, optimized test APKs
and R8 mapping files. Save approved release artifacts and matching mappings separately before
the CI copies expire.

Runner-built test APKs use that runner's debug certificate. Use phone and watch apps from the
same run. `releasecheck` uses the isolated `.uitest` ID. Plain release bundles have no
production signing configuration; CI needs no production signing key or Play credentials.

## Recorded status

On 3 December 2026, the maintainer confirmed that the Android 7/documentation PR was
merged with quick, full and release CI green. Local `develop` was verified at
`83d4a2947e15733300b48a5e1c12852c7ff34b9c`. The exact run commit IDs and URLs were not
independently fetched; this records passing PR checks, not a new run on the merge commit.

The maintainer subsequently verified master commit `2861ab6`; remote tag `v5.1.0` points
to that commit. The exact final CI modes/run URLs were not independently collected. On
9 December 2026, the maintainer confirmed v5.1.0 availability on Google Play.

[Testing](TESTING.md#recorded-results) keeps the earlier artifact results and their limits.
For future releases, run release CI for the approved release source before publication.

Bitbucket's YAML remains a backup. [Migration to GitHub](MIGRATION_TO_GITHUB.md) is historical;
its initial setup steps do not need repeating for daily work.

Use quick checks for ordinary pull requests, full for APK/test setup changes, and release
for optimized verification. If CI is unavailable, record local results and say that CI was
not run. See [Development](DEVELOPMENT.md) for local commands and
[Git workflow](GIT_WORKFLOW.md) for the manual release process.
