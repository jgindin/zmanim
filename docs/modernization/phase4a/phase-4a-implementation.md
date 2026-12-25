# Phase 4a: Zmanim Modern Architecture Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. One task is one PR, merged with "Rebase and merge" (`AGENTS.md`) only after the maintainer approves it and CI is green. Each task's last verification step is a hard gate: if it fails, stop and fix it before the next task. Each task gets a **Status** note at its top when it is done, saying what was done and where it differs from these steps.

**Goal:** Replace the Zmanim app's event bus and MVP layer with dependency injection, app-wide stores and ViewModels (4a.1); then rebuild every screen in Compose with Material 3 (4a.4) and move the background services onto WorkManager before adding a home-screen widget (4a.6). Telemetry, Play in-app flows and accessibility (4a.2, 4a.3, 4a.5) are planned when their designs are filled in.

**Architecture:**
- An app-scoped kotlin-inject component (Koin if the spike fails) built in `ZmanimApplication`, reached from Java through `AppGraph.from(context)`.
- `LocationStore` (one `StateFlow` of the location answer) and `SelectedDateStore` replace the bus. The acquirers and the place namer write to `LocationStore`; the alarm path and the main screen read it.
- Single-purpose builders feed a thin `MainScreenViewModel`; `ZmanimActivity`'s other jobs move into small classes. The XML views draw the state until 4a.4 replaces them with Compose.

**Tech stack:** Kotlin 2.5.0, AGP (upgraded in Task 1), KSP2 and kotlin-inject, coroutines and `StateFlow`, `java.time` (desugared), Robolectric, Roborazzi, Turbine; later Compose Material 3, Glance, Macrobenchmark.

**Spec:** `docs/modernization/phase4a/phase-4a-design.md` (approved 2026-12-24). Read it alongside this plan; decision numbers D1 to D16 and section numbers refer to it.

## Global Constraints

- **Saved data is untouchable:** the saved location files, `NotifiedZmanim`, every SharedPreferences key and value, the location JSON, and every name in `Zmanim/r8-kept-names.txt` keep loading. New settings add keys; none are renamed or removed.
- **No visible change in 4a.1:** `./gradlew verifyRoborazziDebug` passes with no golden changes in every 4a.1 task.
- **Single responsibility (D12):** every new class has one job; each PR description lists the classes it adds and the one job of each. Collaborators come through constructors or the graph, never statics or singletons.
- **PR size (D14):** reviewable in one sitting; a new class lands with its first caller and its tests, never alone. Shared-file changes (`gradle/libs.versions.toml`, `build-logic/`, `config/detekt/`, `AGENTS.md`, CI) go in commits of their own inside the PR that needs them.
- **Stock components only (D15):** Compose screens use the components in the design's 7.1.1 table; anything else is raised with the maintainer first.
- **Do not touch `:ZehutYosef/` or `:PrayerEngine`.** Another session owns them; recheck before deleting anything shared.
- **Work the released app left:** while `ZmanimService` exists (until Task 18), `ZmanimService.Actions` keeps `FIND_LOCATION` and `SCHEDULE_ALARM`, and `Actions.value()` keeps returning `NONE` for unknown names. `ZmanimReceiver` and its intent actions stay throughout.
- **Gates before every commit:** `./gradlew ktfmtCheck detekt`; before every PR: `./gradlew checkNewApi test verifyRoborazziDebug assembleDebug checkR8KeptNames`.
- **Mutation-check every new test** (break the code once, see it fail, restore with a fresh mtime so Gradle recompiles).
- **Memory:** one heavy Gradle build at a time, `--max-workers=2`, `./gradlew --stop` afterwards. Run Gradle from this workspace (`/home/jgindin/src/gindin/zmanim/zmanim-4a`); `gradle-lean.sh` changes into the default workspace and must not be used here. One emulator at a time (emulator-5554), never a physical phone.
- **Comments** say how the code works now; no "previously", no task numbers. Java files keep the 2-space, spaces-inside-parentheses style and the copyright header.
- **jj:** commit with `jj commit`, one bookmark per task, `gh pr create --head <bookmark> --base main`. Never rewrite commits in the default workspace or run `update-stale` over its unsnapshotted edits.

## Review Focus

1. **A refresh during the alarm path's wait.** The user taps refresh while the periodic check waits for its request's first answer (the named place, since every fix is named before it is an answer): the waiter must get the new request's answer, schedule once, and not hang. Test in Task 4.
2. **Location permission revoked or never granted.** The store's answer is an error with no location; the alarm path schedules nothing and returns; the screen shows today's permission message. Tests in Tasks 4 and 7.
3. **A typed place (static acquirer) that the place namer cannot find.** The place namer gives the request its first answer, so here that answer is the converter's error, not a silent wait until the timeout. Test in Task 3.
4. **Process death and a cold start from an old pending intent** (`SCHEDULE_ALARM` with `FORCE_SCHEDULE`, or an unknown action name such as `LOCATION_ACQUIRED` from the released app): the new graph is built, the intent is handled or ignored, no crash. Test in Task 4.
5. **Swiping days quickly across midnight or a time-zone change:** the header and list always show the same date. Test in Task 6.

---

## Milestone A: Documents and toolchain

### Task 0: Commit the design and this plan

- [ ] **Step 1:** The design is committed (`Add the Phase 4a design…`). Commit this plan: `Add the Phase 4a implementation plan.`
- [ ] **Step 2:** Bookmark `phase-4a-docs`, push, open one PR with both commits. Merge after the maintainer approves.

### Task 1: Upgrade AGP (D11)

**Files:** Modify `gradle/libs.versions.toml` (`agp`), `gradle/wrapper/gradle-wrapper.properties` only if the new AGP requires a newer Gradle. Nothing else unless the upgrade forces it; any forced change is listed in the PR.

- [ ] **Step 1:** Look up the newest **stable** AGP (developer.android.com/build/releases/gradle-plugin). If it is still 9.5.x and newer than 9.5.3, take it; take 9.6.x only if it has a stable release. Never an RC.
- [ ] **Step 2:** Bump `agp`; bump the wrapper if the release notes require it (`./gradlew wrapper --gradle-version <v>` then rerun it once so the scripts update).
- [ ] **Step 3:** Run `./gradlew --max-workers=2 ktfmtCheck detekt checkNewApi test verifyRoborazziDebug assembleDebug checkR8KeptNames`. Expected: all pass, no golden changes, for both apps.
- [ ] **Step 4:** With emulator-5554 running, run `./gradlew :Zmanim:connectedDebugAndroidTest :ZehutYosef:connectedBarMitzvahDebugAndroidTest :ZehutYosef:connectedSidurDebugAndroidTest`. Expected: no failures.
- [ ] **Step 5:** Commit `Upgrade the Android Gradle plugin to <v>.`; bookmark `agp-<v>`; PR. Tell the maintainer to let the Zehut Yosef session know before it merges.

### Task 2: Spike — kotlin-inject and the widget tick (throwaway, not merged)

**Files:** a scratch bookmark `spike-4a` off `main`; never pushed as a PR.

- [ ] **Step 1:** Add KSP (matching Kotlin 2.5.0) and kotlin-inject (runtime + compiler) to the catalog; apply KSP to `:Zmanim` with `ksp(libs.kotlin.inject.compiler)`.
- [ ] **Step 2:** A `@Component abstract class SpikeComponent(@get:Provides val context: Context)` with one `@Provides` value; an `object SpikeGraph { @JvmStatic fun from(context: Context): SpikeComponent }` reading it from `ZmanimApplication`; read it from `ZmanimActivity.onCreate` and `ZmanimService.onCreate` (both Java).
- [ ] **Step 3:** Run `./gradlew --max-workers=2 ktfmtCheck detekt checkNewApi test checkR8KeptNames`. Record pass or fail against the design's 6.1 criteria (needs KSP1, a snapshot, built-in Kotlin off, or a keep rule wider than the component → Koin).
- [ ] **Step 4:** A Glance widget with a `Text` redrawn by a non-waking `AlarmManager.RTC` exact alarm each minute, and one with `AndroidRemoteViews` holding a `Chronometer` in count-down mode. Install on emulator-5554 (API 36; then the API 24 AVD if one exists, else note it). Watch: the minute redraw happens only while the screen is on; the chronometer renders and counts down.
- [ ] **Step 5:** Write the outcome into this task's Status note: DI library chosen (kotlin-inject or Koin), exact versions, KSP options needed, and the widget findings. Abandon the bookmark. If Koin is chosen, edit Tasks 3 to 9's DI lines (`@Component`/`@Provides` → Koin `module {}` and `get()`) before starting Task 3.

---

## Milestone B: 4a.1 — Event bus out, dependency injection in

Package for new 4a.1 code: `com.gindin.zmanim.android.di`, `…location.store`, `…main` (under `Zmanim/src/main/kotlin`). Tests under `Zmanim/src/test/kotlin` with the same packages.

The design's 6.6 says "tests move first". Under D14 each test instead moves in the task that changes what it drives, so no task leaves a test exercising dead wiring: Task 3 moves none, Task 4 moves `NotificationTestBase` and its subclasses, Task 6 moves the screen tests.

### Task 3: The graph, the clock and the location store, written by the acquirers

**Status (2026-12-24):** done (#162). kotlin-inject 0.9.0 with KSP 2.3.16, applied through a new build-logic plugin, `zmanim.ksp-conventions`. Where it differs from the steps:
- Every fix, typed place and entered coordinate goes to the place namer before it is an answer, as the released app does, so a request's first answer is the named place or the namer's `PLACE_NOT_FOUND`. There is no `publishNamed`. Nothing sends `RESOLVE_LOCATION` work any more, so that action is gone, and the namer ignores work under an action it does not know.
- The routing lives in a new `AcquiredLocationRouter`, shared by the acquirers and `ZmanimLocationAcquiredService`; `AppLocationAcquirers` behind the `LocationAcquirers` interface makes the acquirers, and `AcquirerType` names them.
- The screen's kept location on resume never answers another request, and is dropped while a request waits. A named one is published by `LocationStore.publishKnown` as a request of its own. One still to be named, such as a typed place that was not found, is sent to be named again without beginning a request, so the "determining location" dialog does not show on each resume, as in the released app; the lookup's answer replaces the current one, and quick resumes send it only once while that lookup has no answer. After the process was killed, that lookup answers request 0. `LocationSnapshot.waiting` defines "a request is unanswered" in one place. The resume then reschedules alerts through a new service action, `SCHEDULE_FROM_CURRENT_LOCATION`, from the store's current answer. `LocationRequester.cancel(request)` stops only that request, so a service going away leaves a newer request running.
- `RequestLocationUpdateEvent` stayed as a notice the temporary bridge fired, for the "determining location" dialog, and went with the bridge in Task 6. The alarm path already waited for the store's first answer here.
- The detekt commit is left out: with `TooManyFunctions` on, the existing `FileGeocodeCache` fails it. Splitting it, `ignorePrivate`, or an exclusion is the maintainer's choice.

**Files:**
- Catalog commit (shared file, own commit): `gradle/libs.versions.toml` adds `ksp`, `kotlin-inject-runtime`, `kotlin-inject-compiler`, `turbine`.
- detekt commit (shared, own commit): turn `complexity>TooManyFunctions` on for `:Zmanim` only, through a module-level config file `Zmanim/detekt.yml` layered on the shared one (D12). If the detekt plugin in `build-logic` cannot layer per module, raise it instead of changing `build-logic`.
- Create `di/AppComponent.kt`, `di/AppGraph.kt`, `di/AppScope.kt`, `location/store/LocationStore.kt`, `location/store/LocationAnswer.kt`, `location/LocationRequester.kt` (Kotlin replacement of `ZmanimLocationManager`).
- Modify `ZmanimApplication.java` (stays Java; it builds the component and holds it).
- Modify: `LocationAcquirer.java`, `DeviceLocationBridge.kt`, `ZmanimLocationAcquiredService.java`, `LocationToAddressConverter.java`, `ZmanimService.java`.
- Delete: `ZmanimLocationManager.java`, `RequestLocationUpdateEvent.java`.
- Test: `location/store/UT_LocationStore.kt`, `location/UT_LocationRequester.kt`; rewrite `UT_ZmanimLocationManager.java` → `UT_LocationRequester.kt` coverage and `UT_UpgradeLocationManagementPrefs.java` to call `LocationRequester` directly.

**Interfaces (produces):**
- `@AppScope @Component abstract class AppComponent(@get:Provides val application: Application)` exposing `abstract val clock: java.time.Clock`, `abstract val locationStore: LocationStore`, `abstract val locationRequester: LocationRequester`.
- `object AppGraph { @JvmStatic fun from(context: Context): AppComponent }` — reads `(context.applicationContext as ZmanimApplication).component`.
- `sealed interface LocationAnswer { data class Found(val location: ZmanimLocation) ; data class Failed(val error: LocationError, val lastKnown: ZmanimLocation?) }`
- `data class LocationSnapshot(val answer: LocationAnswer?, val request: Long, val answered: Boolean)` — `request` counts requests; `answered` is false between a request and its first answer.
- `class LocationStore` (`@AppScope @Inject`): `val state: StateFlow<LocationSnapshot>`; `fun beginRequest(): Long`; `fun publishFirst(answer: LocationAnswer)` (the request's first answer: a fix, a typed place resolved, or an error); `fun publishNamed(location: ZmanimLocation)` (a later name for the current fix; updates `answer`, does not count as first); `suspend fun awaitFirstAnswer(request: Long, timeout: Duration): LocationAnswer?` — returns the first answer of `request` **or of any later request**, or null on timeout.
- `class LocationRequester` (`@AppScope @Inject`, takes `Application`, the location-management `SharedPreferences`, `LocationStore`): `fun request(cached: CachedLocationUsage): Long` — cancels the running acquirer, calls `store.beginRequest()`, picks the acquirer from prefs exactly as `ZmanimLocationManager.determineLocation` does (including writing `DYNAMIC_POSITION=true` when none is set), starts it, returns the request number. `fun cancel()`.
- `enum class CachedLocationUsage { PREFER, NEVER }` moves out of `RequestLocationUpdateEvent` into `location/CachedLocationUsage.kt` with the same constant names.

**Who publishes what.** This replaces the service's `LOCATION_ACQUIRED`, `LOCATION_NOT_ACQUIRED` and `PLACE_ACQUIRED` actions. Their constants are removed from `ZmanimService.Actions`; `value()` already maps unknown names to `NONE`, so a pending intent from the released app that carries one is ignored.
- `LocationAcquirer.fireLocationAcquired(loc)` → `store.publishFirst(Found(loc))`, then `LocationToAddressConverter.enqueueWork(ctx, loc, RESOLVE_LOCATION)`.
- `fireLocationNotAcquired(err, last)` → `store.publishFirst(Failed(err, last))`.
- `firePlaceAcquired(place)` → `LocationToAddressConverter.enqueueWork(ctx, place, RESOLVE_PLACE)` (no store write yet).
- `LocationToAddressConverter`: a `RESOLVE_PLACE` result → `publishFirst(Found(resolved))`; its failure → `publishFirst(Failed(err, place))`; a `RESOLVE_LOCATION` result → `publishNamed(resolved)`; its failure → nothing (the fix already stands).
- `ZmanimLocationAcquiredService` → the same `publishFirst` calls.
- **Until Task 6**, the screens still read the bus: `ZmanimApplication` collects `locationStore.state` on the main thread and fires `LocationAcquiredEvent` into `ZMANIM_EVENT_BUS` for each new answer. This bridge is temporary, says so in a comment, and is deleted in Task 6; the PR description explains why it exists.

- [ ] **Step 1:** Catalog and detekt commits (above). Apply `com.google.devtools.ksp` and `ksp(libs.kotlin.inject.compiler)` in `Zmanim/build.gradle.kts`.
- [ ] **Step 2:** Write `UT_LocationStore` (Turbine): `beginRequest` sets `answered=false`; `publishFirst` sets `answered=true` and the answer; `publishNamed` replaces the answer's location without changing `answered` or `request`; `awaitFirstAnswer(r)` returns the answer published after `beginRequest()==r`; a second `beginRequest()` while awaiting `r` makes the await return the second request's first answer; `awaitFirstAnswer` returns null after `timeout` with no answer; `publishNamed` alone does not satisfy an await.
- [ ] **Step 3:** Run `./gradlew :Zmanim:testDebugUnitTest --tests '*UT_LocationStore'`. Expected: FAIL (unresolved `LocationStore`).
- [ ] **Step 4:** Implement `LocationAnswer`, `LocationSnapshot`, `LocationStore` with a `MutableStateFlow`; `awaitFirstAnswer` = `withTimeoutOrNull(timeout) { state.first { it.request >= request && it.answered }.answer }`.
- [ ] **Step 5:** Port `UT_ZmanimLocationManager`'s cases to `UT_LocationRequester` (acquirer chosen per pref; default writes `DYNAMIC_POSITION`; a second request cancels the first), and add: `request()` returns increasing numbers and calls `store.beginRequest()`. Point `UT_UpgradeLocationManagementPrefs` at `LocationRequester`. Run; expected FAIL.
- [ ] **Step 6:** Implement `AppScope`, `AppComponent`, `AppGraph`, `CachedLocationUsage`, `LocationRequester`; build the component in `ZmanimApplication.onCreate` (`component = AppComponent::class.create(this)` via a small Kotlin factory function `createAppComponent(Application)` that Java calls). Switch the writers as listed. Delete `ZmanimLocationManager`, `RequestLocationUpdateEvent`. `ZmanimService.findCurrentLocation` calls `AppGraph.from(this).getLocationRequester().request(...)` and keeps its existing wait for now (Task 4 replaces it). Add the temporary bridge.
- [ ] **Step 7:** Add a `UT_LocationToAddressConverter` case for Review Focus 3: a typed place that resolves to nothing → `LocationStore` gets `Failed` as the first answer.
- [ ] **Step 8:** Run the PR gates. Expected: all pass, no golden changes. Mutation-check each new test.
- [ ] **Step 9:** Commits: catalog; detekt; `Add the app's dependency graph and a location store that the acquirers and the place namer write to.` Bookmark `4a1-location-store`; PR listing each new class and its job.

### Task 4: The alarm path reads the store

**Status (2026-12-24):** done (#163). `ALARM_ANSWER_TIMEOUT` is 60 seconds. Where it differs from the steps:
- A first commit tags each place lookup with the number of the request it answers, so a lookup for a replaced request no longer answers the newer one (`publishFirst(answer, request)`; work from the released app, which has no number, answers the current request).
- `AlertScheduling` is made through an assisted factory, one per service instance. It keeps `awaitAcquisition()` before the wait, as the released app does, so the 60 seconds do not include the device's 30-second fix window. It also handles `SCHEDULE_FROM_CURRENT_LOCATION` (`scheduleFromCurrentAnswer`) and has `cancel()`, which stops the request it started.
- `AppComponent.locationRequester` is gone; nothing outside the graph needed it.
- The notification tests give the service a requester whose acquirer answers with the test's location, through `ZmanimService`'s test constructor, which takes the alarm path's `AlertScheduling` factory (the tests call it through `ServiceWithRequester`). No test pins the graph's clock.

**Files:** Modify `ZmanimService.java`. Create `service/AlertScheduling.kt`. Modify `NotificationTestBase.java` and its subclasses as needed. Test: `service/UT_AlertScheduling.kt`, new cases in `UT_ZmanimService` (create if absent).

**Interfaces:**
- Consumes: `LocationStore`, `LocationRequester`, `AppComponent.clock` (Task 3).
- Produces: `class AlertScheduling(@Inject store: LocationStore, requester: LocationRequester, scheduler: (ZmanimLocation) -> Unit)` — one job: run one request and hand its first usable answer to the scheduler. `fun requestAndSchedule(cached: CachedLocationUsage)` (blocking; called on the service's worker thread): `val r = requester.request(cached)`, then `runBlocking { store.awaitFirstAnswer(r, ALARM_ANSWER_TIMEOUT) }`; schedules only on `Found` with `!location.isInvalid`. `const val ALARM_ANSWER_TIMEOUT` = 60 seconds (longer than the fused source's 30-second fix window, so a slow fix still schedules; author's call, recorded in the Status note).

- [ ] **Step 1:** Write `UT_AlertScheduling` with a fake requester and a real `LocationStore`: `Found` → scheduler called once with the location; `Failed` → not called; `Found` with an invalid location → not called; timeout → not called and returns; a second `request()` (refresh) while waiting → called once, with the second request's location (Review Focus 1); `publishNamed` after the first answer → no second call.
- [ ] **Step 2:** Run it. Expected: FAIL (unresolved `AlertScheduling`).
- [ ] **Step 3:** Implement `AlertScheduling`. In `ZmanimService`, `FIND_LOCATION` and `SCHEDULE_ALARM` call `alertScheduling.requestAndSchedule(force ? NEVER : PREFER)`; the scheduler lambda builds `now` from `clock` in the location's time zone and calls `zmanNotificationScheduler.run(location, now)`. Delete the one-shot `LocationAcquiredHandler`, `handleLocation`, and the service's `eventBus` field.
- [ ] **Step 4:** `NotificationTestBase`: replace `ZMANIM_EVENT_BUS.fire(new LocationAcquiredEvent(location))` with `AppGraph.from(app).getLocationStore().publishFirst(new LocationAnswer.Found(location))` after the service has begun its request (use a fake `LocationRequester` bound in a test component, or start the service and publish; builder's call, as long as every existing notification test passes unchanged in its assertions).
- [ ] **Step 5:** Add the Review Focus 4 test: a `ZmanimService` intent with action `"LOCATION_ACQUIRED"` (a released-app name) and one with `SCHEDULE_ALARM` + `FORCE_SCHEDULE` on a freshly built application → no crash; the first is a no-op, the second calls `requestAndSchedule(NEVER)`.
- [ ] **Step 6:** Run the PR gates; mutation-check. Commit `Have the alarm path wait for the location store's answer instead of a one-shot event handler.` Bookmark `4a1-alarm-path`; PR.

### Task 5: The selected date and the main screen's state

**Status (2026-12-24):** done, with Task 6 (#164). Where it differs from the steps:
- A `Failed` answer keeps the place already shown, as the presenters did; a small reducer (`ShownLocation.kt`) holds that rule, and the ViewModel keeps the shown place for its whole life. `DayHeaderBuilder.build` takes the place to show, not the answer.
- The items are rebuilt when the zman choices or `SHOW_SECONDS` change, through `ItemSettingsChanges` (`SharedPrefsItemSettingsChanges` watches the preferences).
- `refresh()` goes through a `LocationRefresher` interface.
- `SelectedDateStore` takes `() -> Clock` and has no `today()`. It remembers whether the user chose the day (`select`, `next`, `previous`); until then, `followToday()`, which the screen calls on each resume, reads the clock again, so a day the user did not pick follows today past midnight and through a zone change.
- `inIsrael` is always false: `ZmanimLocation` has nothing that reliably marks a place in Israel, so the `IL` test could not be written.
- The lifecycle ViewModel library is declared in its own catalog commit.

**Files:** Create `main/SelectedDateStore.kt`, `main/DayHeaderBuilder.kt`, `main/DayHeader.kt`, `main/DayItemsBuilder.kt`, `main/DayItem.kt`, `main/MainScreenState.kt`, `main/MainScreenViewModel.kt`. Tests: `UT_SelectedDateStore.kt`, `UT_DayHeaderBuilder.kt`, `UT_DayItemsBuilder.kt`, `UT_MainScreenViewModel.kt`. No screen uses them yet **except** through Task 6, so Tasks 5 and 6 are **one PR** (D14: no code without its caller); they are separate tasks only so each has its own test cycle and review gate.

**Interfaces (produces):**
- `class SelectedDateStore(@Inject clock: () -> Clock)`: `val date: StateFlow<HebrewDate>` (starts at today per `clock`); `fun select(date: HebrewDate)`; `fun next()`; `fun previous()`; `fun followToday()` (to today by the clock unless the user chose a day).
- `data class DayHeader(val civilDate: String, val hebrewDate: String, val dayDescription: String?, val placeName: String?, val placeDetails: String?, val inIsrael: Boolean)` — what `DateView` and `LocationView` display today (`displayDate`, `displayDescriptionOfTheDay`, `displayLocation`, `showLocationDetails`).
- `class DayHeaderBuilder(@Inject context: Context)`: `fun build(date: HebrewDate, answer: LocationAnswer?): DayHeader` — same strings as `DatePresenterImpl`/`LocationPresenterImpl` produce. `inIsrael` comes from the place's country code being `IL` when known, else false (proposed; `:ZmanLib` ignores it for now, D10).
- `sealed interface DayItem { data class ZmanItem(val zman: Zman, val time: String?) }` — `time` null while calculating.
- `class DayItemsBuilder(@Inject context: Context, dispatcher: CoroutineDispatcher)`: `suspend fun build(date: HebrewDate, location: ZmanimLocation): List<DayItem>` — the zmanim and formatted times `ZmanimPresenterImpl` and its `ZmanimCalculator` `AsyncTask` produce, in the same order and format, calculated on `dispatcher`.
- `data class MainScreenState(val header: DayHeader, val items: List<DayItem>, val locating: Boolean)`. The XML screen does not read `locating` until 4a.4.
- `class MainScreenViewModel(dateStore, locationStore, headerBuilder, itemsBuilder) : ViewModel()`: `val state: StateFlow<MainScreenState>` = `combine(dateStore.date, locationStore.state)` → header and items; actions `nextDay()`, `previousDay()`, `selectDate(HebrewDate)`, `refresh()` (asks the service, `FIND_LOCATION` with force), `editZmanChoices()` is not here (Task 8's navigator).

- [ ] **Step 1:** Tests: `SelectedDateStore` — starts at the pinned clock's Hebrew date; `next`/`previous` move by one day; `today` returns. `DayHeaderBuilder` — for a fixed synthetic location and 2026-09-07, the strings equal what the old views showed (copy them from `ZmanimSnapshotTest`'s golden state, typed out); `inIsrael` true for an `IL` place, false otherwise and when unknown. `DayItemsBuilder` — for the same inputs, the list of zman types and formatted times equals the presenter's output (compute the expected list by calling the old presenter's formatting code once in the test, before Task 6 deletes it, and paste the values as literals). `MainScreenViewModel` (Turbine) — date change → header and items for the new date; location answer → new items; `Failed` with no last known → items empty and header place null; Review Focus 5: `nextDay()` twice quickly → the final state's header date and items' date agree.
- [ ] **Step 2:** Run; expected FAIL. **Step 3:** Implement. **Step 4:** Run; expected PASS. Mutation-check.

### Task 6: The main screen draws the ViewModel's state (same PR as Task 5)

**Status (2026-12-24):** done (#164). Where it differs from the steps:
- `MainScreenViewModelFactory` makes the ViewModel from the graph. The "determining location" dialog and the error messages come from a new `LocationSignalObserver`, which tells the screen each request's start once and each new answer to it, under `STARTED`, with no replay after a rotation.
- `ServiceLocationRefresher` is the production refresh, and the zman choice is saved by `ZmanChoiceSaver` through `MainScreenViewModel.chooseZman`. `MainScreenState` also carries the raw date and place, which the date picker and the zman options need.
- The dates in the header are drawn only once a place is shown, as before. A new screen opens on today. A day the user picked stays through a rotation and when the screen comes back, because its ViewModel outlives the activity; a day the user did not pick moves to the new today on each resume, a rotation included. The released app went back to today on every rotation.
- The MVP view interfaces (`DateView`, `LocationView`, `ZmanimView`) and `RequestLocationUpdateEvent` were deleted too. `ZMANIM_EVENT_BUS` was left with no users, for Task 9.
- With the interfaces gone, the view classes were renamed without the `Impl` suffix: `DateViewImpl`, `LocationViewImpl` and `ZmanimViewImpl` are now `DateView`, `LocationView` and `ZmanimView`, renamed in a commit of their own so that history follows the files.
- The lifecycle runtime library is declared in its own catalog commit.

**Files:** Modify `ZmanimActivity.java`, `DateViewImpl.java`, `LocationViewImpl.java`, `ZmanimViewImpl.java`. Delete the presenters (`DatePresenter*`, `LocationPresenter*`, `ZmanimPresenter*`), the display modules (`*DisplayModule.java`), `AbstractMvpModule`, `AbstractView`, `HebrewDateChangedEvent`, `EditLocationPrefsEvent`, `LocationAcquiredEvent`, and Task 3's temporary bridge. Modify the screen tests: `ZmanimSnapshotTest`, `UT_ApproximateLocationWarningOnMainScreen`, `UT_FeedbackFragment`, `UT_NotificationPermission`, `UT_ExactAlarmPermission`.

**Interfaces:** Consumes Task 5. Produces `fun interface MainScreenStateObserver { fun render(state: MainScreenState) }` implemented by the activity, plus a Kotlin helper `MainScreenBinding.observe(activity: ComponentActivity, viewModel: MainScreenViewModel, observer: MainScreenStateObserver)` that collects `state` with `repeatOnLifecycle(STARTED)` (Java cannot call `repeatOnLifecycle` directly).

- [ ] **Step 1:** In the five screen tests, replace bus fires with `SelectedDateStore.select(fixedDate)` and `LocationStore.publishFirst(Found(fixedLocation))` through `AppGraph.from(app)`. Run them against the old code path: they must still pass (the bridge forwards the store).
- [ ] **Step 2:** The activity obtains `MainScreenViewModel` (a `viewModelFactory` reading the graph), observes it, and `render` passes `state.header` and `state.items` to the existing `*ViewImpl` classes, whose display methods now take plain values. Swipe calls `viewModel.nextDay()`/`previousDay()`; the edit-location actions call the existing intent directly (Task 8 moves them to the navigator).
- [ ] **Step 3:** Delete the presenters, modules, MVP types in `:Zmanim`, the three event classes and the bridge.
- [ ] **Step 4:** Run the PR gates. Expected: all pass, **no golden changes**. Run `:Zmanim:connectedDebugAndroidTest` on emulator-5554.
- [ ] **Step 5:** Commits: `Add the selected-date store and the main screen's ViewModel with its header and day-item builders.` then `Draw the main screen from its ViewModel and remove the presenters.` Bookmark `4a1-main-viewmodel`; PR.

### Task 7: Location errors and the permission sequence out of the activity

**Status (2026-12-24):** done (#165). The shapes follow the code rather than the sketch:
- `ErrorAction` is `DISMISS, NONE, REQUEST_LOCATION_PERMISSION, REQUEST_BACKGROUND_PERMISSION, RESOLVE_LOCATION_SETTINGS, RESOLVE_WITH_PLAY_SERVICES`, the cases the activity's `switch` had; `text` is set only for `DISMISS`. `LocationErrorMessages` reads the clock on every message, so a time-zone change shows the fix in the new zone.
- `PermissionSequence` takes two narrow interfaces, `NotificationQuestion` and `ExactAlarmQuestion`, over the static `NotificationPermission` and `ExactAlarmPermission`. `PermissionStep` is `NOTIFICATIONS, EXACT_ALARMS, NONE`: the location question comes from the request's `NO_PERMISSIONS` error, so the sequence only waits while it is open.
- `handleNoLocationPermissions` stayed in the activity here; Task 8b moved it.

**Files:** Create `main/LocationErrorMessages.kt`, `main/LocationErrorMessage.kt`, `main/PermissionSequence.kt`. Modify `ZmanimActivity.java` (`handleLocationError`, `handleNoLocationPermissions`, `requestNotificationPermissionIfNeeded`, `requestExactAlarmPermissionIfNeeded`, `onRequestPermissionsResult`). Tests: `UT_LocationErrorMessages.kt`, `UT_PermissionSequence.kt`; existing `UT_NotificationPermission`, `UT_ExactAlarmPermission` unchanged in assertions.

**Interfaces (produces):**
- `data class LocationErrorMessage(val text: String, val action: ErrorAction)`, `enum class ErrorAction { NONE, EDIT_LOCATION_PREFS, OPEN_APP_SETTINGS, REQUEST_PERMISSION, RESOLVE_WITH_PLAY_SERVICES }` (the set the activity's `switch` uses today; builder confirms against the code).
- `class LocationErrorMessages(@Inject context: Context)`: `fun messageFor(error: LocationError, lastKnown: ZmanimLocation?): LocationErrorMessage` — identical strings to `handleLocationError` today.
- `class PermissionSequence(notification: NotificationPermission, exactAlarm: ExactAlarmPermission)`: `fun next(state: PermissionState): PermissionStep`, `enum class PermissionStep { LOCATION, NOTIFICATIONS, EXACT_ALARMS, NONE }`, `data class PermissionState(locationGranted, locationAskedBefore, notificationsAsked, exactAlarmsAsked, sdkInt)` — once each, never stacked.

- [ ] **Step 1:** Tests: one `messageFor` case per `LocationError.Code`, with and without a last known fix (the "cannot update since <time>" string uses a pinned time); Review Focus 2 (`NO_PERMISSION` → the permission message and `REQUEST_PERMISSION`). `PermissionSequence`: location first; notifications only on API 33+ after location is answered; exact alarms only on API 31+ after notifications; never two steps at once; `NONE` when all asked.
- [ ] **Step 2:** Run; FAIL. **Step 3:** Implement and make the activity delegate (it keeps showing the dialogs and snackbars). **Step 4:** PR gates, no golden changes; mutation-check.
- [ ] **Step 5:** Commit `Move the location-error messages and the permission sequence out of the main activity.` Bookmark `4a1-errors-permissions`; PR.

### Task 8: Navigation, the exact-alarm watcher and the swipe out of the activity

**Status (2026-12-24):** done (#166). Where it differs from the steps:
- `MainScreenNavigator` takes a `FragmentActivity` (the feedback form needs one) and opens personal settings, location settings, feedback and the system's exact-alarm page. There is no `openZmanChoices`: choosing a zman happens in the list's own dialog. About, Help and Privacy stay in the activity, because they are managed dialogs paired with its `onCreateDialog`.
- `ExactAlarmGrantWatcher` reads exact-alarm access through a narrow `ExactAlarmAccess` interface.
- `DaySwipeDetector` treats a null first event (allowed from API 33) as no swipe.
- A second commit removes what the move left without callers: `AbstractPrefsManager.editPrefs()`, `getPrefActivity()` and `ZmanimSelectionPreferences`.
- Three jobs that were still in the activity moved in Task 8b.

**Files:** Create `main/MainScreenNavigator.kt`, `main/ExactAlarmGrantWatcher.kt`, `main/DaySwipeDetector.kt`. Modify `ZmanimActivity.java` (`onOptionsItemSelected`, `onActivityResult` routing, `rescheduleAlertsIfExactAlarmsBecameAllowed`, `ZmanimGestureListener`, `onTouchEvent`). Tests: one `UT_` per class.

**Interfaces (produces):**
- `class MainScreenNavigator(activity: Activity)`: `fun openPersonalSettings()`, `fun openLocationSettings()`, `fun openFeedback(lastKnown: ZmanimLocation?)`, `fun openMessage(dialogId: Int)`, `fun openZmanChoices()` — each starts exactly what the activity starts today (same intents and request codes from `Activities`).
- `class ExactAlarmGrantWatcher(exactAlarm: ExactAlarmPermission, reschedule: () -> Unit)`: `fun onResume()` — calls `reschedule` once when exact alarms went from denied to allowed since the last call.
- `class DaySwipeDetector(onNext: () -> Unit, onPrevious: () -> Unit) : GestureDetector.SimpleOnGestureListener()` — same thresholds as `ZmanimGestureListener`.

- [ ] **Step 1:** Tests: navigator — each method starts the intent with today's component and request code (Robolectric `shadowOf(activity).nextStartedActivityForResult`); watcher — denied→allowed calls once, allowed→allowed doesn't, denied→denied doesn't; detector — a left fling past the threshold → `onNext`, right → `onPrevious`, short or vertical → neither.
- [ ] **Step 2:** FAIL. **Step 3:** Implement and delegate. **Step 4:** PR gates; mutation-check. `ZmanimActivity` now holds only lifecycle wiring, rendering into views, and dialog display.
- [ ] **Step 5:** Commit `Move navigation, the exact-alarm watcher and the day swipe out of the main activity.` Bookmark `4a1-navigation`; PR.

### Task 8b: The location fallback, the elevation setting and the resume refresh out of the activity

**Status (2026-12-24):** done (#167). Added after Task 8 found three jobs still in `ZmanimActivity` that are neither lifecycle wiring, drawing nor dialogs (D12, 6.5.1). Each keeps its behavior, keys and order of calls:
- `LocationFallback`: when the app cannot use the device's location, saves the last valid fix as typed coordinates, or else "Jerusalem, Israel" as a typed place (the activity's `handleNoLocationPermissions` delegates to it).
- `ElevationSettingApplier`: on resume, reads `USE_ELEVATION` and applies it to the calculations, through a narrow `ElevationSwitch` over `ZmanimFactory.useElevation`.
- `ResumeLocationRefresh`: the unforced resume refresh, which hands the activity's kept location to the router and then asks, through `CurrentAnswerAlerts` (`ServiceCurrentAnswerAlerts`), for the alerts to be scheduled from the store's answer.

The activity keeps choosing between the forced and the unforced refresh. Two bugs found while doing it are fixed in a follow-up PR on top of the 4a.1 stack:
- `ElevationSettingApplier` now applies `USE_ELEVATION` when the process starts and on every change, so the alarm path uses it too. The main screen's resume no longer applies it, and the class moved to the settings package.
- On a fresh install, `AppUpgrader` skips the steps that migrate older saved data (`PreviousVersion`). The 338 step therefore no longer removes the key the settings screen writes.

The same PR also makes two related changes:
- `ZmanimFactory`'s elevation state is now safe across threads, since the setting can now change while the alarm path computes zmanim.
- A fresh install gets a short welcome instead of the upgrade notes (`FirstRunWelcome`). It stays up across a rotation or process death, and the location question, and the permission questions after it, wait until it is dismissed.

### Task 9: Delete the event bus and the MVP types

**Status (2026-12-24):** done (#168). The usage check found no use of the bus or the MVP types in `:ZehutYosef`, here or on `main`. The `jvmCommon` source set of `:ZmanUtils`, which held only the bus, is gone with it, and so is the `proguard-rules.pro` comment about the bus. `:ZmanUtils` now holds only `TelemetryTracker` and has no tests.

**Files:** Delete from `:ZmanUtils`: `eventBus/EventBus.kt`, `Event.kt`, `EventHandler.kt`, `EventCacheControl.kt`, `jvmTest/.../UT_EventBus.kt`, `mvp/Presenter.kt`, `View.kt`, `MvpModule.kt`, `AbstractPresenter.kt`. Modify `ZmanimService.java` (remove `ZMANIM_EVENT_BUS`). Modify `AGENTS.md` (module table: `:ZmanUtils` is `TelemetryTracker` only; the Location bullet's "through `ZmanimService` and the event bus" becomes "through `LocationStore`") — shared file, own commit. Modify the roadmap's 4a.1 status line.

- [ ] **Step 1:** `grep -rn "com.gindin.eventBus\|com.gindin.mvp\|ZMANIM_EVENT_BUS" --include=*.java --include=*.kt .` over `Zmanim`, `ZmanUtils`, **and** `ZehutYosef` (it changes under another session). Expected: only the files being deleted. If `ZehutYosef` uses any, stop and raise it.
- [ ] **Step 2:** Delete; run the PR gates and `:Zmanim:connectedDebugAndroidTest` on emulator-5554, and `-Pzmanim.testBuildType=releaseCheck :Zmanim:connectedReleaseCheckAndroidTest`. Expected: pass, no golden changes.
- [ ] **Step 3:** Commits: `Delete the event bus and the MVP base types, which nothing uses any more.`; `Update AGENTS.md for the location store.`; roadmap status. Bookmark `4a1-delete-bus`; PR.

---

## Milestone C: 4a.4 — Compose screens (outline; each task is expanded into steps when Milestone B is done)

These tasks are fixed in order and scope now; their steps, signatures and tests are written when they start, because they build on Milestone B's real types. Each screen's Java converts to Kotlin as a rename-only commit plus a content commit, inside that screen's task.

| Task | Delivers | Key tests |
|---|---|---|
| 10 | `:core-ui` (KMP, android + jvm, `explicitApi()`), `DayProgress` (passed, next, time until next, position in the halachic hours) from a location, date and instant. Its first caller in the same PR: `DayItemsBuilder` marks `passed`/`next` on `ZmanItem` (no visual change yet). Settings-module and catalog commits of their own. | Pinned instants: before the first zman, between two, after the last (nothing next), on a non-today date (nothing marked). |
| 11 | Theme: `ZmanimTheme` (`MaterialTheme` with light/dark schemes from the reader's palette, D4) and the System/Light/Dark setting (a new pref key). First caller: Task 12's screen, so **Tasks 11 and 12 are one PR**. | Setting persists; default System. |
| 12 | The main screen in Compose (7.1, 7.1.1): one composable per region; `HorizontalPager` for days; marking per D3; re-marking at the next zman's time, on resume, clock/zone change and day rollover (D5); edge-to-edge. `ZmanimActivity` converts to Kotlin. New goldens light and dark at pinned times; old `zmanim*.png` retired (said in the PR). `WindowInsetsLayoutTest` updated. | Compose tests; goldens; on-device. |
| 13 | `:Zmanim-benchmark` (`com.android.test`), Baseline Profile generated and committed; CI decision (TBD in the design) recorded. | Profile generation runs on emulator-5554. |
| 14 | Location settings in Compose (same keys), with the latitude/longitude entry as `OutlinedTextField`s. | Keys unchanged (upgrade tests); goldens. |
| 15 | Personal settings in Compose (same keys); Xpece removed from `:Zmanim`. | Keys unchanged; `preferences.png` retired, new goldens. |
| 16 | Zman choices, feedback, and the civil date picker (`DatePickerDialog`). | Compose tests; goldens. |
| 17 | About, help and privacy (AboutLibraries Compose M3); MaterialDrawer/Iconics/AppCompat removed if nothing else uses them. | Goldens; R8 kept names. |

## Milestone D: 4a.6 — The background services on WorkManager, then the home-screen widget (outline; expanded when Milestone C's Task 10 is done)

| Task | Delivers | Key tests |
|---|---|---|
| 18 | The background services on WorkManager (design 8.1, D16): the work of `ZmanimService` (`FIND_LOCATION`, `SCHEDULE_ALARM`, `SCHEDULE_FROM_CURRENT_LOCATION`) and `LocationToAddressConverter` moves to `CoroutineWorker`s made by a graph-provided `WorkerFactory` that returns null for unknown classes (`ZmanimApplication` implements `Configuration.Provider`; the `androidx.startup` initializer is removed in the manifest); `ZmanimReceiver`, `ExactAlarmPermission`, `ServiceLocationRefresher`, `ServiceCurrentAnswerAlerts` and `AcquiredLocationRouter` enqueue them; the alert work stays serial as unique appending work, with naming outside that chain; the blocking wait becomes a suspending one that answers to cancellation; worker class names in `r8-kept-names.txt`; the `SafeJobIntentService` copies, the services' `AppGraph.from()` calls and `PrefsBasedZmanCallback`'s `AsyncTask` are removed. How work runs promptly and where naming lives are settled when this task is expanded. Catalog commit of its own. | The pipeline and alarm-path scenarios and assertions kept, their harness moved to the workers and mutation-checked; `UT_AlertScheduling` keeps its scenarios, its calls moved to the suspending wait; tests that the alert work never runs concurrently and that stopping a worker cancels its request; emulator: alerts scheduled after boot and after the periodic check, and an upgrade over the released build with work pending. |
| 19 | Glance widget: next zman, its time, minute countdown on a non-waking exact alarm while the screen is on; coarse fallback without exact alarms; redraw on time/zone change, day rollover, location store change and zman-choice change. Reads the saved location; never acquires. | Pinned-time tests of what it shows; emulator check with and without exact-alarm access. |
| 20 | Candle lighting on any day with candles (Shabbat, erev Yom Tov, second night of Yom Tov) until it passes; after the last zman, tomorrow's first, labeled. | Pinned dates for each case, including a second night. |
| 21 | Per-widget configuration screen (stock components) with **Show seconds** (default off); reconfigure on Android 12+; `Chronometer` through `AndroidRemoteViews` when on; coarse fallback without exact alarms. | Config persists per widget id; emulator check. |

## Milestone E: 4a.2, 4a.3, 4a.5 (TBD)

Planned when their design sections are filled in (D1).
