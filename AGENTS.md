# AGENTS.md

Read this before changing anything. It is for AI coding agents (Claude Code, Gemini CLI, Codex and
similar) and for people. Everything here was checked against the repository when it was written; if
something below disagrees with the code, trust the code and fix this file in the same change.

## What this is

Two published Android apps in one repository (`github.com/jgindin/zmanim`, public, LGPL-2.1):

| App | applicationId | Notes |
|---|---|---|
| **Zmanim** (`:Zmanim`) | `com.gindin.zmanim.android` | Daily zmanim (halachic times), calendar, alerts. Uses the KosherJava `zmanim` library. |
| **Zehut Yosef** (`:ZehutYosef`) | `com.gindin.barmitzvah` (flavor `barMitzvah`) and `com.gindin.zehutyosef` (flavor `sidur`) | A siddur (prayer book) reader. |

Both are published on Google Play with **real users and real saved data**. Treat every change as one
that ships to them. `minSdk` is 24, `compileSdk` is 37.1, `targetSdk` is 36, and code compiles for
Java 21. Gradle itself runs on JetBrains Java 25 (`gradle/gradle-daemon-jvm.properties`).

## Modules

| Module | What | Language |
|---|---|---|
| `:ZmanUtils` | `TelemetryTracker` only. | Kotlin Multiplatform (`commonMain`, with JVM and Android targets via the AGP KMP library plugin), `explicitApi()` |
| `:ZmanAndroid` | Android code shared by the apps: the device's fused location source (`FusedLocationSource`, `PlayServicesFusedClient`). | Kotlin Multiplatform with an Android target only, via the AGP KMP library plugin, `explicitApi()` |
| `:PrayerEngine` | The prayer model (books, prayers, blocks, runs, notes, conditions), its JSON format, `BookJson`, and the day rules (`RuleEvaluator`, `ZmanLibRules`). | Kotlin Multiplatform (`commonMain`; `jvmCommonMain`, shared by `jvm()` and Android, depends on `:ZmanLib` for the day rules), `explicitApi()` |
| `:ZmanLib` | The domain: Hebrew calendar, holidays, zmanim, locations, notification scheduling. Wraps KosherJava. | Kotlin (JVM/Android), `explicitApi()` |
| `:Zmanim` | The Zmanim app UI and services. | Java and Kotlin, about half each: the screens, services and older code are Java; the dependency graph, the location store, the main screen's ViewModel and the classes around it are Kotlin (`src/main/kotlin`) |
| `:ZehutYosef` | The siddur app UI. The `barMitzvah` flavor is the Java screens (`src/main`). The `sidur` flavor adds a Compose reader of the siddur (`src/sidur/kotlin`: `reader/`, `day/`, `settings/`, `bookmarks/`) that reads the book's JSON from assets and resolves it with `:PrayerEngine`; the Java screens stay in it, but the reader is its launcher. | Java (`barMitzvah` and shared `src/main`); Kotlin with Compose (the `sidur` flavor's reader) |
| `build-logic/` | An included build with the convention plugins and custom Gradle tasks. | Kotlin |

`:ZmanLib` and `:ZmanAndroid` are called from the apps' Java code: **their Java-visible API (names,
signatures, `@JvmStatic`/`@JvmField`/`const`, nullability, `@Throws`, visibility) must not change
without fixing every Java caller.** Kotlin file and class names are visible to Java too. Nothing
calls `:ZmanUtils`'s `TelemetryTracker` yet (`:Zmanim` and `:ZmanLib` declare the dependency); the
same rule applies once something does.
Roadmap phases 4a/4b will convert the apps' Java screens to Kotlin and Compose screen by screen;
do not convert Java files opportunistically. The `sidur` reader is already Kotlin and Compose and
is not part of that conversion.

## Build, test and run

Always use the Gradle wrapper from the repository root (`./gradlew`). Versions live in
`gradle/libs.versions.toml`; do not hardcode them in build scripts.

```bash
./gradlew test assembleDebug verifyRoborazziDebug   # unit tests + screenshot verification + debug build
./gradlew :ZmanLib:test                              # just the domain tests
./gradlew :Zmanim:testDebugUnitTest                  # Zmanim's JVM tests (Robolectric)
./gradlew :Zmanim:installDebug                       # install on the connected device/emulator
./gradlew :ZehutYosef:installBarMitzvahDebug         # (or installSidurDebug)
```

Release variants are minified with R8 (see "Release builds"):
`:Zmanim:assembleRelease`, `:Zmanim:bundleRelease`, `:ZehutYosef:bundleBarMitzvahRelease`,
`:ZehutYosef:bundleSidurRelease`, `:Zmanim:installRelease`, `:ZehutYosef:installBarMitzvahRelease`.

`zehutyosef.textDir` (a Gradle property, for example in `~/.gradle/gradle.properties`) points at a
checkout of the private repository that holds the real siddur; its `generated/` directory supplies
the `sidur` flavor's `book/*.json` assets. Without it the flavor bundles the invented sample in
`ZehutYosef/sample-book/`, which is fine for debug builds; `checkSiddurTextSource` fails a `sidur`
`release` build that lacks it, so a sidur release needs it (`releaseCheck`, which is never shipped,
bundles whichever book the property selects, like debug). The unit and screenshot tests always read
the sample from `sample-book/` (`sampleBook()` in `testSidur`), never the app's assets: their
screenshots are committed here, and the real text must never be.

The build needs a `local.properties` with `sdk.dir=` (not committed). The Gradle daemon runs with a
4 GB heap (`gradle.properties`); stop it when you are done on a small machine: `./gradlew --stop`.

## Code quality gates (CI enforces all of these)

```bash
./gradlew ktfmtCheck detekt     # formatting + static analysis; run before every commit
./gradlew ktfmtFormat           # fix formatting
./gradlew checkR8KeptNames      # the R8 keep-rule guard (builds the minified release variants)
./gradlew checkNewApi           # Android lint's NewApi check: no calls to APIs above minSdk
```

- **Calls above minSdk: lint's `NewApi`.** Robolectric and the JVM tests run on the desktop JVM,
  which has every `java.*` API, so a call Android lacks at API 24 (for example `java.nio.file`, which
  Android adds in API 26) passes every unit test and crashes on old devices. `checkNewApi` runs
  lint's fatal-only "vital" checks, with `NewApi` made fatal, on the apps' release variants (release
  builds run them too), and lint limited to `NewApi` on the Android targets of `:ZmanUtils` and
  `:ZmanAndroid`. `:ZmanLib` is a plain JVM module and is **not** covered: lint does not apply
  `NewApi` there. Java 8+ APIs that core library desugaring backports (`java.time`) are fine. When
  lint cannot see a version check (for example one inside a helper that calls a lambda),
  restructure so the check is visible, or use a narrow `@RequiresApi`/`@SuppressLint("NewApi")`
  with a reason; there is no lint baseline.

- **Formatting: ktfmt**, Google style, **100 columns**, for all Kotlin and `.kts` (including
  `build-logic`). Long `//` comments are not re-wrapped by ktfmt: wrap them by hand. Java is not
  covered by ktfmt: match the neighboring Java (2-space indent, spaces inside parentheses,
  `Copyright (c) <year>. Jay R. Gindin` header on every file).
- **Static analysis: detekt** (`dev.detekt` 2.0.0-alpha series; it is pre-release because it is the
  one that supports the Kotlin 2.4 compiler). Config: `config/detekt/detekt.yml` (overrides only,
  each with a reason). **There is no baseline: fix findings, don't suppress them.** A narrow
  `@Suppress` with a reason comment is acceptable only where the rule conflicts with the
  Java-visible API or the Gradle/AGP API shape.
- Constructors, Java and Kotlin, list the parameters that are not kept in fields first, then the
  ones that are (in Kotlin, the `val`/`var` parameters), so a reader sees at a glance which
  arguments the class keeps.
- Comments explain *why the code is the way it is*, in the present tense. Do not write comments that
  refer to how the code used to be ("previously", "originally", "was moved from") or to plan/task
  numbers; they rot.
- `.git-blame-ignore-revs` lists the formatting-only commits so `git blame` skips them (run
  `git config blame.ignoreRevsFile .git-blame-ignore-revs` once locally; GitHub does it by itself).
  If you land another repository-wide formatting commit, add its id *as it appears on `main`*
  (merging rewrites ids) in a follow-up.

## Tests

| Layer | Where | How to run |
|---|---|---|
| Domain tests (JUnit 5), incl. a golden table of every zman's time | `ZmanLib/src/test` (`golden/`, `upgrade/`) | `:ZmanLib:test` |
| ZmanAndroid host tests (JUnit 4 via the vintage engine, Robolectric, Mockito) | `ZmanAndroid/src/androidHostTest` | `:ZmanAndroid:test` |
| PrayerEngine tests (kotlin-test) | `PrayerEngine/src/commonTest`, `PrayerEngine/src/jvmTest` (the day rules) | `:PrayerEngine:jvmTest` |
| Robolectric tests (JUnit 4 via the vintage engine), incl. notification pipeline, permission logic, saved-state upgrade tests | `Zmanim/src/test`, `ZehutYosef/src/test`, and for the `sidur` reader `ZehutYosef/src/testSidur` (Compose tests under Robolectric) | `test` |
| Roborazzi screenshots (goldens in `Zmanim/screenshots`, `ZehutYosef/screenshots`) | the `*SnapshotTest` classes | `verifyRoborazziDebug`; `recordRoborazziDebug` only when a visual change is intended, and say so in the PR |
| On-device (emulator) tests | `Zmanim/src/androidTest`, `ZehutYosef/src/androidTest` (both flavors), `ZehutYosef/src/androidTestSidur` (the reader) | `:Zmanim:connectedDebugAndroidTest`, `:ZehutYosef:connectedBarMitzvahDebugAndroidTest`, `...SidurDebugAndroidTest` |
| The same on-device tests against the **R8-minified** build | same sources, build type `releaseCheck` | `./gradlew -Pzmanim.testBuildType=releaseCheck :Zmanim:connectedReleaseCheckAndroidTest ...` (see `.github/workflows/ci.yml`) |

Conventions and hard-won rules:

- Test classes are named `UT_*` (JVM) and `*Test` (on-device/snapshot). Write the test first when
  fixing a bug, and **mutation-check** every test you add: break the code under test once, see the
  test fail, restore.
- **Fixtures must be synthetic and come from the released code**, never from a real device or a
  real person: the saved-state fixtures under `src/test/resources/upgrade/` and the zman golden
  table were produced by running the released Java implementation (the READMEs next to them say how)
  on invented inputs. Never commit real locations, keys or user data.
- Robolectric does not simulate real window insets or real window-manager behavior, and its
  `Calendar.getInstance()` clock cannot be pinned. The edge-to-edge/ActionBar layout is verified only
  by the on-device tests (`WindowInsetsLayoutTest`).
- Beware process-wide statics in tests (for example `LocationToAddressConverter.wipeCacheOnStart`): reset them in setup, or tests become order-dependent.
- The Android Gradle plugin writes a test that skips itself with a JUnit `Assume` as a `<failure>`
  holding an `AssumptionViolatedException` in the result XML. `.github/scripts/check-instrumented-results.py`
  treats those as skips; keep it that way.
- `OfflinePlaceNamingTest` proves that places are named from the bundled data with no network. It
  turns Wi-Fi and mobile data off itself and skips when the shell user cannot (the API 24 emulator);
  CI turns them off as root (`adb shell su 0 svc wifi disable`, and the same for `data`) and passes
  `-Pandroid.testInstrumentationRunnerArguments.requireOffline=true`, which makes a device that is
  still online fail it. Do the same to run it locally on such an emulator, and turn the network back
  on afterwards.
- On-device tests that wipe app state use the emulator-only guard in `AppState` and skip on physical
  devices (unless `-Pandroid.testInstrumentationRunnerArguments.allowPhysicalDevice=true`). Never
  run them against a phone with the real app installed.
- System permission dialogs: a UiAutomator tap can be dropped when the dialog's window is not
  taking input yet. Click, wait for the button to go away, click again. Poll with generous timeouts;
  CI emulators are slow.

## Release builds, versions and signing

- **Version counters**: `Zmanim/version.properties` and `ZehutYosef/version.properties` hold
  `AI_VERSION_CODE`; the build uses that **plus one** as `versionCode` and rewrites the file when an
  `assemble*`/`install*`/`bundle*` task for a variant runs (test/check tasks do not). Each Play upload
  must have a higher `versionCode` than the last released one (Zmanim: 409, ZehutYosef/BarMitzvah:
  77 at the time of writing; the counters in the repo are one *below* the next build). **Do not commit
  incidental bumps**: `jj restore Zmanim/version.properties ZehutYosef/version.properties` after a
  local release build, unless you are deliberately recording a release.
- **Signing**: release builds are signed with the Play *upload* key. Credentials are never in the
  repository: Gradle properties `gindin.signing.storeFile`, `gindin.signing.storePassword`,
  `gindin.signing.keyPassword` in `~/.gradle/gradle.properties` (aliases: `android-app` for Zmanim,
  `zehutyosef` for ZehutYosef). Without them the release build is simply unsigned, so debug builds,
  tests and CI work. See `build-logic/.../Signing.kt`. Play App Signing re-signs what users get.
- **R8** (minification + resource shrinking) is on for release builds. Keep rules are narrow and
  justified in `Zmanim/proguard-rules.pro` and `ZehutYosef/proguard-rules.pro`. The ones that matter
  most: `NotifiedZmanim` (Java-serialized to disk; class name, fields and `serialVersionUID` must not
  change) and `Zmanim$Type` (stored in that serialized set and used by name for preference keys).
  **`r8-kept-names.txt` in each app lists every name that must survive**, tied to its rule;
  `checkR8KeptNames` fails CI if R8 renames or drops one. If you add a keep rule or code that is
  reached by name (reflection, serialization, `valueOf` on stored strings), add the name to that file.
  `releaseCheck` is a debug-signed, minified build type used to run the on-device tests against R8
  output.
- Saved-data compatibility is a hard requirement: the saved location files, `NotifiedZmanim` files,
  SharedPreferences keys (they use `Enum.name()` / `Zmanim.Type.displayName`) and the location JSON
  format must keep loading across upgrades. The upgrade tests exist to enforce it.

## Version control and hosting

- Colocated **Jujutsu (`jj`) over Git**; the remote is `github.com/jgindin/zmanim`. Commit with
  `jj commit -m ...`, not `git commit`. Messages are a plain complete sentence on what changed and
  why. Use a heredoc or single quotes for messages containing backticks (double quotes make the
  shell eat them). Agents add the `Co-Authored-By:` trailer they were told to use.
- **Work on a bookmark, open a PR, and merge with "Rebase and merge" only.** Never squash and never
  create merge commits: the Java-to-Kotlin conversions are stored as a rename-only commit followed by
  a content commit so history follows the files, and squashing flattens that. `main` is protected:
  a PR is required (no approvals needed) and the `verify` check must pass on an up-to-date branch.
  The repository settings allow only "Rebase and merge", and merged branches are deleted automatically.
- **One purpose per commit and PR.** A conversion, rename or formatting commit contains only that;
  new code, new APIs and unrelated cleanups go in their own commit or PR (or are raised first and
  deferred). Before committing, check the diff against the commit message: anything the message does
  not account for comes out.
- Typical flow:
  ```bash
  jj new main                              # start from the current main
  # ... edit, test ...
  jj commit -m 'Plain sentence about what and why'
  jj bookmark create my-change -r @-
  jj git push --bookmark my-change
  gh pr create --head my-change --base main --fill   # --head is needed: jj leaves git HEAD detached
  # after the PR is merged on GitHub:
  jj git fetch                              # jj recognizes the rebase-merged commits by itself
  ```
  Moving a bookmark to a rewritten commit makes `jj git push` a force-update ("move sideways"); that
  is normal after `jj rebase` and is only done by the owner of the PR.
- When `main` has moved and your branch is "out-of-date": `jj git fetch`, `jj rebase -b my-change -d main`, push.
- Optional alias the maintainer uses (in `~/.config/jj/config.toml`, not in the repo):
  `jj landed <bookmark>` checks via `gh` that the bookmark's PR is merged, fetches, abandons the
  branch's leftover commits and deletes the bookmark.
- **Never commit credentials, keystores, certificates or API keys.** `.gitignore` covers
  `*.keystore`, `*.jks`, `*.p12`, `common/*upload_cert.der` and the like. If a secret is committed
  by mistake, stop and treat it as compromised; deleting it in a follow-up commit is not enough
  because the repository is public.
- `.hg.backup/` is a local-only archive of the pre-migration Mercurial repository (ignored by git);
  ignore it.
- Dependabot opens PRs weekly (Gradle and the workflow actions). Check CI before merging, and weigh
  each against upcoming work: libraries that the Compose rewrites replace (the View-based UI
  libraries: Material 1.0, ConstraintLayout, AppCompat, MikePenz MaterialDrawer/Iconics/AboutLibraries,
  Xpece preferences) are deliberately left alone. Bumps of Robolectric/Roborazzi can change
  screenshot rendering; they must pass `verifyRoborazziDebug` with no golden changes.

## CI (`.github/workflows/ci.yml`)

| Job | Runs | Required? |
|---|---|---|
| `verify` | `ktfmtCheck detekt`, then `checkNewApi`, then `test verifyRoborazziDebug assembleDebug`, then `checkR8KeptNames` | **Yes** (branch protection) |
| `emulator-smoke` (API 24 and 36) | `OfflinePlaceNamingTest` with the network off, then the other on-device tests, then `check-instrumented-results.py` | No (`continue-on-error`) |
| `emulator-minified` (API 36) | the same tests against the `releaseCheck` minified build | No (`continue-on-error`) |

`check-instrumented-results.py` fails when the app, or either ZehutYosef flavor, produced no results,
ran zero tests, or had failures (a failed APK install otherwise leaves a green job).

In `emulator-smoke`, `wrap-adb-install.sh` puts a wrapper in place of the SDK's `adb`: installs push the APK
(`--no-streaming`) and are retried after two minutes. A streamed install on the API 24 emulator sometimes never
finishes, and the Android test engine waits for it with no time limit, because it reads neither the install time
limit nor the install options that AGP passes it (AGP 9.5 and 9.6 write them under per-device names). The step
fails at 22 minutes; by then `dump-emulator-state.sh` has recorded the emulator's screen, processes and stacks
(at 15 minutes), and they are uploaded with the emulator's full log and the install log.

`.github/workflows/privacy-policy.yml` publishes `Zmanim/src/main/assets/com/gindin/zmanim/android/privacy.html`
to GitHub Pages (custom domain `info.zmanim.today`, set in the repository's Pages settings) whenever that file
changes on `main`. Google Play links to `https://info.zmanim.today/privacy.html`, so editing the bundled
policy updates the public one too.

## Behavior worth knowing before you touch it

- **Edge-to-edge**: at `targetSdk` 36 content draws under the status bar. `EdgeToEdgeUtil`
  (`Zmanim/src/main/java/com/gindin/util/`) pads the main and preferences screens below the classic
  ActionBar; ZehutYosef's About screen applies system-bar insets for AboutLibraries' activity only.
- **Alerts**: `ZmanimReceiver` re-arms a ~30-minute inexact repeating check; each tick (and boot,
  time change, location update) runs `ZmanNotificationScheduler`, which sets one alarm per upcoming
  zman. Whether to *show* (notifications enabled, Shabbat/Yom Tov rules) is decided when the alarm
  fires, not when it is scheduled. Exact vs inexact depends on `canScheduleExactAlarms()`.
- **Permissions** (Android 13+/12+): on a fresh install the welcome (`FirstRunWelcome`) comes
  first, and the location work waits until it is dismissed, also across a rotation or process
  death. Then the app asks, once each, for location, then notifications
  (`NotificationPermission`), then exact alarms (`ExactAlarmPermission`), never stacked, with a
  recovery row in Preferences. Android does not prompt for notifications on its own. Main-screen
  Robolectric tests that are not about the first run start with `InstalledApp.upToDate`, so that
  no welcome holds the location work.
- **Dialogs on activities**: never `show()` a dialog on an activity that is finishing or destroyed
  (`BadTokenException`; see `DeterminingLocation` and the permission helpers).

- **Location** (Phase 2). The rules live in `:ZmanLib` (`com.gindin.zmanlib.location`), as plain
  Kotlin with coroutines; `:Zmanim` adapts Android and Play services to them. `LocationRequester`
  starts a request with the acquirer the user chose, and the answer goes to the app-wide
  `LocationStore` (a `StateFlow`, in the kotlin-inject graph that `ZmanimApplication` builds; Java
  reaches it through `AppGraph.from(context)`). The main screen reads it: `MainScreenViewModel`
  (made through `MainScreenViewModelFactory`) for the place and the day's zmanim, and
  `LocationSignalObserver` for each request's start and answer (the "determining location" dialog
  and the error messages).
  - **The device's location:** `FusedLocationSource` (a `LocationSource` whose answers are a
    `Flow<LocationState>`) takes a fix under 30 minutes old or asks for a fresh high-accuracy one
    for up to 30 seconds. It lives in `:ZmanAndroid`, in the package
    `com.gindin.zmanim.android.location.acquirers`, with `PlayServicesFusedClient`, and takes
    everything app-specific through its constructor; `ZmanimLocationSource` in `:Zmanim` wires it
    to the app's preferences, saved location, place data and the bundled geoid grid. `DeviceLocationBridge` reports the first answer,
    as a fix or as the `LocationError` code the screens show. A fix has no name yet, so
    `AcquiredLocationRouter` sends it to be named, and the named place is the request's answer. An approximate-only grant is
    accepted, and the main screen warns about it once (`ApproximateLocationWarning`).
  - **Naming a place, and finding a typed one:** `ResolverChain` asks, in order, the cache
    (`FileGeocodeCache`, file `GeocodeCache`; it reads the older `CachedLocations` file once, on
    upgrade), the system geocoder (`SystemGeocoder`, the only part that goes online), then the
    bundled place data (`PlaceIndexResolver`). A fix within 25 km of a town in the data is named
    after it. When nothing names a fix, `PlaceNamer` calls it "Near <town>" after the nearest town
    within 20 miles (about 32 km), and otherwise leaves it named by its coordinates. Only places a
    source found are cached. `PlaceResolution` builds the chain; `LocationToAddressConverter` runs it.
  - **Elevation** is height above sea level (`SeaLevelElevationPolicy`): the fix's own value
    (API 34+), else its GPS altitude less the geoid height from the bundled grid
    (`BundledGeoidGrid`), else the bundled data's value for a town within 25 km, else 0 (unknown).
  - **Bundled data,** generated and committed, never downloaded at build time:
    `assets/places/places.tsv` (GeoNames `cities15000`, CC BY 4.0, attributed on the About screen
    and in `NOTICE`; regenerate with `./gradlew :Zmanim:generatePlaceIndex`, see
    `Zmanim/places/README.md`, including `place-overrides.tsv`, which keeps Israeli places in
    Israel) and `assets/geoid/geoid.bin` (EGM2008; `./gradlew :Zmanim:generateGeoidGrid`, see
    `Zmanim/geoid/README.md`).

## Working on a constrained machine

Builds are heavy. A Gradle daemon at 4 GB and an emulator at its default 4-6 GB each add up; the
kernel OOM killer has killed emulators and sessions here. Run **one emulator at a time**, headless,
with a small footprint (`emulator -avd <name> -port <even port> -memory 2560 -cores 2 -no-window
-no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot`), stop it when the tests that need
it are done, run one heavy Gradle build at a time, and `./gradlew --stop` afterwards. Never run
instrumented tests against a physical phone that has the real app installed.

## Planning documents

- `docs/modernization/modernization-roadmap.md`: the multi-phase direction (Phase 1 foundation,
  2 location, 3 liturgical engine, 4a/4b Compose, 5 Wear OS, 6 iOS).
- `docs/modernization/phase1/phase-1-design.md` and `phase-1-implementation.md`: the design and the
  task-by-task plan for Phase 1, with a status note at the top of each task describing what was done
  and where it differs from the original steps. Each phase gets its own design and plan; keep the
  status notes current when you finish work.
- `docs/modernization/phase2/phase-2-design.md` and `phase-2-implementation.md`: the same for
  Phase 2 (location), with the maintainer's decisions D1 to D7 in the design's section 8.
- `docs/modernization/phase3/phase-3-design.md` and `phase-3-implementation.md`: the same for
  Phase 3 (the siddur: `:PrayerEngine`, the converter, the `sidur` reader), with decisions D1 to
  D28 in the design's section 9. `reader-chrome-design.md` and `reader-chrome-implementation.md`
  next to them cover the reader's top bar, drawer and bookmarks.
- `docs/modernization/phase4a/phase-4a-design.md` and `phase-4a-implementation.md`: the same for
  Phase 4a (dependency injection, the location store and ViewModels, then Compose screens and a
  widget), with decisions D1 to D16 in the design's section 13.

## Quick answers

- Run only `:ZmanLib`'s tests: `./gradlew :ZmanLib:test`
- Check style before committing: `./gradlew ktfmtCheck detekt` (fix with `./gradlew ktfmtFormat`)
- Where version control lives and with what: `github.com/jgindin/zmanim` through colocated `jj`
  over Git; merge PRs with "Rebase and merge".
