# Phase 4a: Zmanim — Modern Architecture, Compose UI, Widget, Telemetry and Play Experience

**Date:** 2026-12-24
**Status:** Approved by the maintainer on 2026-12-24. Decisions D1 to D16 were made with the maintainer from
2026-12-23 to 2026-12-25 (Section 13). Where the text says "proposed", it is the author's call,
with the reason given; the maintainer can overturn any of them. Parts marked **TBD** are left open
on purpose, to be designed when their turn comes (D1).
**Scope:** `:Zmanim`, `:ZmanUtils` (the event bus and MVP types are deleted from it), a new
`:core-ui` module, and new entries in `gradle/libs.versions.toml`. `:ZehutYosef` and
`:PrayerEngine` do not change in this phase.
**Depends on:** Phase 2 (complete on `main`).

---

## 1. Intent

The Zmanim app works, has real users, and is built on a design from another era: a hand-written
event bus, an MVP layer, `AsyncTask`, a dark-only AppCompat theme, and XML screens. This phase moves
it to the architecture the rest of the roadmap builds on (dependency injection, state published as
flows, Compose), without changing what the app does for the people who use it, apart from a
modernized look they asked for.

Two reasons drive the order of the work:

- **One source of truth for the location.** A location reaches the screens today by hopping through
  background-job intents into `ZmanimService` and then a process-wide static event bus. The alarm
  path and the main screen read it through the same bus. Replacing the bus with one app-wide store
  that both read makes the path testable and removes the static that every test has to work around.
- **Each Compose screen should only be UI work.** If the state holders and the dependency graph are
  in place first, converting a screen to Compose changes how the state is drawn and nothing else.

After that, the phase adds what the app has never had: a home-screen widget, and, later in the
phase, telemetry with an opt-out, the Play in-app update and review flows, and an accessibility
pass.

## 2. Current state (verified against `main` on 2026-12-24)

| Piece | What exists | Consequence |
|---|---|---|
| Event bus | `com.gindin.eventBus.EventBus` in `:ZmanUtils` (Kotlin port from Phase 1). One static instance, `ZmanimService.ZMANIM_EVENT_BUS`, shared by the service and the activity, which works only because they share a process. It carries four events: `LocationAcquiredEvent` (cached, so a late subscriber gets the last one with "catch-up"), `RequestLocationUpdateEvent` (starts an acquisition; the activity also shows the "determining location" dialog on it), `HebrewDateChangedEvent`, and `EditLocationPrefsEvent`. | The cached-event-with-catch-up behavior is exactly a `StateFlow`'s. The bus holds back every other event while one is dispatched, which is why `ZmanimLocationManager.awaitAcquisition()` is called after the request, not in its handler. |
| Location path | The acquirers (`DynamicLocationAcquirer` through `DeviceLocationBridge`, `StaticLocationAcquirer`, `LatitudeLongitudeLocationAcquirer`), `ZmanimLocationAcquiredService` (a legacy Play-services broadcast) and `LocationToAddressConverter` (place naming, a `JobIntentService`) all report by enqueuing work on `ZmanimService` with the location in a `Bundle`. The service fires `LocationAcquiredEvent` on the bus. A fix has no name yet, so it goes to the converter first, and only the named place (or the converter's error) is fired. | Every hop is an intent plus a `Bundle` round trip inside one process. A store the acquirers write to directly removes the hops. |
| Alarm path | `ZmanimReceiver` and `ExactAlarmPermission` enqueue `SCHEDULE_ALARM`; the main screen's refresh enqueues `FIND_LOCATION`, which does the same work. The service builds its own `ZmanimLocationManager` in `onCreate` (and cancels its acquisition in `onDestroy`), fires a request, and blocks in `awaitAcquisition()`. Each service instance also installs a one-shot `LocationAcquiredHandler` in `onCreate`, which runs `ZmanNotificationScheduler` with the **first** location the bus carries while that instance lives, whatever work brought it (an alarm tick, the user's refresh, an acquirer's report, a named place), then unsubscribes. A new request cancels any acquisition still running. | In practice every acquisition ends with one rescheduling of the alerts, on its first answer. The alarm path needs "the next location answer, then done", and must keep the service alive until it has it. |
| Services | `ZmanimService` and `LocationToAddressConverter` are `JobIntentService`s, through a local `SafeJobIntentService` copy. `JobIntentService` is deprecated. | Moved to WorkManager before the widget (8.1, D16). |
| MVP | Three presenter/view/module triples on the main screen: date header (`DatePresenterImpl`), location header (`LocationPresenterImpl`), zman list (`ZmanimPresenterImpl`, which formats times on an `AsyncTask`; `AsyncTask` is also used by `PrefsBasedZmanCallback` on the alarm path, `CalculatingZmanRowHolder` and `LocationProviderPreferences`). Base types in `:ZmanUtils` (`Presenter`, `View`, `MvpModule`, `AbstractPresenter`) and `:Zmanim` (`AbstractMvpModule`, `AbstractView`). | Replaced by ViewModels publishing screen state. |
| Main screen | `ZmanimActivity`, 1,040 lines of Java: the three MVP parts, swipe for the next or previous day, the overflow menu (refresh, location settings, personal settings, feedback, privacy, about, help), the permission sequence (location, then notifications, then exact alarms), the "determining location" dialog, Play-services error resolution, and the approximate-location warning. | The largest single conversion. |
| Other screens | `LocationProviderPreferences` (a `PreferenceActivity`, with `LongitudeLatitudePreference`), `PersonalPreferences` (Xpece `XpPreferenceFragment`), the zman-choice dialog (`ZmanimSelector`), `FeedbackFragment` (a `DialogFragment`), the secular date picker (a platform `DatePickerDialog` in `DateViewImpl`), and the about, help and privacy HTML. No Hebrew date picker exists. | All move to Compose in 4a.4. |
| Theme | `AppTheme` extends `Theme.AppCompat`: dark only. | A light theme is new to every current user. |
| Widget | None. | 4a.6 is new. |
| DI | None. `ZmanimService` has a "TODO: Inject this". The sidur reader in `:ZehutYosef` builds its `ReaderViewModel` by hand with `viewModelFactory`. | 4a.1 introduces DI in `:Zmanim` only. |
| Domain | `:ZmanLib` already has `LocationState` (`Resolving`, `Resolved`, `Unavailable` with reasons), the molad (`HebrewDate.getMolad()`), candle lighting and second-night candle lighting (`CandleLighting`, `YomTovSheniCandleLighting`). It has no notion of Israel versus the diaspora: every day description is the diaspora one. | Section 12 (future items). |
| Tests | Six Robolectric test classes fire `LocationAcquiredEvent` into `ZMANIM_EVENT_BUS` directly (`NotificationTestBase`, `UT_NotificationPermission`, `UT_ExactAlarmPermission`, `UT_FeedbackFragment`, `UT_ApproximateLocationWarningOnMainScreen`, `ZmanimSnapshotTest`); two build their own `EventBus` (`UT_ZmanimLocationManager`, `UT_UpgradeLocationManagementPrefs`). Goldens: `zmanim.png`, `zmanim-approximate-location.png`, `preferences.png`. Nine on-device test classes in `Zmanim/src/androidTest` (plus the helpers `AppState` and `ViewWaits`). | The tests are the safety net for 4a.1 and must be moved to the new seam before the bus goes. |
| Toolchain | Kotlin 2.5.0, AGP 9.5.3 (built-in Kotlin), Compose BOM 2026.12.00 with material3 1.5, `lifecycle-viewmodel-compose`, `activity-compose`, coroutines. No KSP, kotlin-inject, Koin, Glance, Turbine, MockK or benchmark plugins in the catalog. | New catalog entries, each in its own small commit (Section 7). |

## 3. Goals

**4a.1 — Event bus out, DI in.**
- One app-wide location store and one selected-date store, published as `StateFlow`s.
- The acquirers, the place namer, the alarm path and the screens use the stores; the intent hops
  that only carried a location back to `ZmanimService` are gone.
- ViewModels replace the three presenters; the existing XML views draw their state.
- `ZmanimActivity`'s other jobs move into single-purpose classes (D12, Section 6.5.1).
- `kotlin-inject` provides the graph (Koin if the spike fails, D8).
- `EventBus`, the four event classes and the MVP base types are deleted from `:ZmanUtils` and
  `:Zmanim`.
- No visible change: the existing goldens pass unchanged throughout.

**4a.4 — Compose screens.**
- Every screen in Compose with Material 3, the same layout as today (D2), light and dark themes
  (D4).
- Zmanim that have passed are drawn lighter and the next one bolder, on today only (D3).
- Each screen's Java converts to Kotlin as part of its rewrite.
- Compose tests, new Roborazzi goldens, Turbine for flows, and Baseline Profiles with Macrobenchmark
  from the first Compose screen.

**4a.6 — Home-screen widget.**
- The next zman with a minute countdown and its time, plus candle lighting on any day with candles
  (D6, D7), with an option to show seconds, off by default (D13).
- The "what's next" calculation shared with the main screen through `:core-ui`.
- First, the background services move off the deprecated `JobIntentService` onto WorkManager
  (D16).

**4a.2, 4a.3, 4a.5 — TBD in detail** (Sections 10 and 11): telemetry with an opt-out and the privacy
and Data Safety updates before it ships; Play in-app updates and reviews; an accessibility audit
and a high-contrast option.

## 4. Non-goals and anti-goals

- **No behavior change in 4a.1.** If a screenshot golden changes during 4a.1, something is wrong.
- **No change to saved data.** The saved location files, `NotifiedZmanim`, every SharedPreferences
  key and value, the location JSON and the names in `r8-kept-names.txt` keep loading across the
  upgrade. New settings (the theme) add keys; none are renamed or removed.
- **Not a redesign.** Same layout, same content, same navigation (D2). New features (Section 12) are
  not built here.
- **No changes to `:ZehutYosef` or `:PrayerEngine`.** Sharing the theme with Zehut Yosef is a later
  step (Section 7.4).
- **No feature-module split.** `:core-ui` is the one new module for UI logic, as the roadmap's
  Section 2a says; a benchmark/baseline-profile test module is the only other one (Section 7.5).
- **No new online services in 4a.1, 4a.4 or 4a.6.** The system geocoder stays the only online
  lookup (Phase 2, D4). Telemetry is the first new one, and only after the disclosures (4a.2).
- **Anti-goal:** a wrong zman time. Any change that could move a displayed or alerted time must be
  caught by the golden table in `:ZmanLib`, the screenshots, or the notification pipeline tests.
- **Anti-goal:** an alert that stops firing. The alarm path keeps its "wait until the location is
  in hand" guarantee through every step.

## 5. Order of work (D1)

1. **AGP upgrade (D11)**, its own PR to the shared catalog: the newest stable AGP when the work
   starts (9.5.3 is on `main` today; 9.6 if it has a stable release by then, never a release
   candidate), with any Gradle wrapper bump it requires. It lands before the spike, so the spike and
   everything after it are built on it. `test`, `verifyRoborazziDebug` with no golden changes,
   `checkR8KeptNames`, `checkNewApi` and the on-device tests must pass on it, for both apps, since
   the catalog is shared; the other session is told before it merges.
2. **Spike** (throwaway, not merged): kotlin-inject in `:Zmanim` with the upgraded AGP, Kotlin
   2.5.0 (AGP's built-in Kotlin) and KSP2,
   reached from a Java activity and a Java service; and a Glance widget ticking each minute on a
   non-waking exact alarm. Its outcome picks kotlin-inject or Koin (D8) and confirms the widget
   timing (D7), and checks the widget's seconds display (D13). The spike changes no versions
   beyond the AGP upgrade.
3. **4a.1**, in small PRs (Section 6).
4. **4a.4**, screen by screen, main screen first (Section 7).
5. **4a.6**, the widget (Section 8), after moving the background services onto WorkManager
   (8.1, D16), since Glance brings WorkManager into the app anyway.
6. **4a.2**, **4a.3**, **4a.5** (Sections 10, 11), each designed in more detail when it starts.

### 5.1 Listed, not part of this phase

- The Play Console location declaration due 2027-01-27 (Phase 2, D7) is unaffected by this phase
  and is not waiting on it.

### 5.2 Single responsibility, everywhere (D12)

This rule binds every change in Phase 4a, in all three parts and in the TBD ones when they come:

- **Every class has one responsibility,** one reason to change. A class that decides *what* to
  show does not also decide *when* to ask for a permission, format a time, or navigate. A name that
  needs "and" or "Manager" to describe it is a sign the class does two things.
- **Cohesive:** what changes together lives together (one store owns one piece of state; one
  composable draws one region).
- **Decoupled:** collaborators are passed in through constructors, from the DI graph, behind
  narrow interfaces where a second implementation or a test double is needed. No class reaches
  for a static, a singleton or `Context` to find a collaborator. Dependencies point one way:
  `:ZmanLib` (domain) ← `:core-ui` (day progress) ← stores ← ViewModels ← UI (activities,
  composables, the widget). UI code holds no rules; the stores and ViewModels know nothing of
  Android views or Compose.
- **Small public surfaces:** a class exposes what its callers need and nothing else (`internal`
  and `private` by default in Kotlin; `explicitApi()` in `:core-ui`).
- **Checked, not hoped for.** Each PR's description lists the classes it adds and the one thing
  each does; review rejects a class that does two. detekt's `complexity` rules apply to the new
  Kotlin at their defaults with no suppressions; proposed, `TooManyFunctions` (off repo-wide today
  because of `:ZmanLib`'s ported Java API) is turned on for `:core-ui` and `:Zmanim`. **Builder's
  call** on how (a per-module detekt config, a small shared-file change of its own).
- **Tests follow the split:** each extracted class gets its own unit tests, so a class that is hard
  to test alone is a sign it is not split right.

### 5.3 PR size (D14)

Every PR is small enough for the maintainer to review in one sitting, and big enough to make sense
on its own:

- **One purpose, complete.** A PR carries one step with everything that makes it understandable:
  a new class together with the code that starts using it and its tests. No PR adds code that
  nothing calls yet "for the next PR", and no PR leaves the app half-switched between two ways of
  doing the same thing without saying why in its description.
- **Not too big.** A PR that does two things, or whose diff a reviewer cannot hold in their head,
  is split along its purposes. Mechanical changes (a rename-only conversion commit, a catalog
  entry) can be larger because they are read differently, and stay in commits of their own.
- **Not too small.** Steps that only make sense together go together; a PR is never a single
  helper, interface or test with its use left for later.
- The PR sequences in this document (6.8, 7.2) are proposals; the implementation plan sets the
  final grouping by these rules.

## 6. 4a.1: Event bus out, dependency injection in (Approach A, D9)

### 6.1 Dependency injection

- `kotlin-inject` (KSP, compile time, no reflection) in `:Zmanim`. One application-scoped component
  holds the app-wide objects: the two stores, the clock, the preference stores, the location
  manager and its acquirers, the place namer, and the zman formatter.
- The component is created once per process, when the `Application` is created. Java activities,
  services and receivers get their dependencies from it through a small Kotlin accessor (for
  example `AppGraph.from(context)`), not by constructor injection; Android creates those classes.
  Proposed: keep `ZmanimApplication` Java and have it build the component through that Kotlin
  accessor, so 4a.1 converts no Java file that it does not otherwise rewrite. **Builder's call**
  whether converting `ZmanimApplication` to Kotlin is simpler; if so, it is a rename-only commit
  followed by a content commit, as every conversion is.
- **A clock in the graph.** Today's code calls `Calendar.getInstance()`, which Robolectric cannot
  pin. The component provides a clock (a `java.time.Clock` or `kotlin.time.Clock`, builder's call),
  so the passed/next marking (4a.4) and the widget (4a.6) can be tested at fixed times. 4a.1 adds
  it; the places that need a pinned time use it as they are rewritten.
- **Robolectric gets a fresh graph per test**, because it creates the `Application` for each test.
  That removes the static-bus leakage between tests. Remaining process-wide statics (for example
  `LocationToAddressConverter.wipeCacheOnStart`, `ZmanimFactory.useElevation`) are left as they are
  unless a step touches them.
- **Fallback, D8.** The graph is built with Koin instead if the spike shows kotlin-inject cannot
  work with this toolchain. The shape above is the same; only the wiring differs. This is decided
  once, at the spike. Proposed criteria (author's call):
  - **Pass:** released versions of kotlin-inject and KSP2 generate the component with the Kotlin
    and AGP versions on `main`, with AGP's built-in Kotlin on, and `ktfmtCheck`, `detekt`,
    `checkNewApi`, `test` and `checkR8KeptNames` stay green. Pinning a KSP version in the catalog
    is acceptable, and so is the Kotlin accessor that Java calls (6.1 uses one either way).
  - **Fail, so Koin:** it needs KSP1, a patched or snapshot build of kotlin-inject or KSP, turning
    AGP's built-in Kotlin off, or a keep rule wider than the generated component itself.

### 6.2 The location store

An app-wide store publishes the current location state as a `StateFlow`. Proposed shape: a Kotlin
sealed type in `:Zmanim` with the location (or the last known one), the error as today's
`LocationError` (so the Java screens and the Play-services resolution keep working unchanged), the
approximate flag, and whether an acquisition is in progress. **Builder's call** whether it wraps
`:ZmanLib`'s `LocationState` or is its own type; it must carry everything `LocationAcquiredEvent`
and `RequestLocationUpdateEvent` carry today.

- **Writers.** The acquirers and `DeviceLocationBridge`'s sink write to the store instead of calling
  `ZmanimService.enqueueWork(...)`. The place namer (`LocationToAddressConverter`) writes the named
  place to the store. `ZmanimLocationAcquiredService` (the legacy broadcast receiver kept for
  upgrades) writes to it too.
- **The location manager is app-wide** (author's call), one instance in the graph instead of one
  per service instance. A new request cancels any acquisition still running, as today, and anyone
  waiting for an answer gets the new request's answer instead of being cancelled.
- **Requests still go through the service** (author's call). The main screen's refresh keeps
  enqueuing `FIND_LOCATION`, so the work that looks for a fix keeps the process alive, as today;
  the service calls the location manager instead of firing an event. The request sets the store's
  "in progress" state, which is what the main screen's "determining location" dialog reacts to.
- **Readers.** The main screen's ViewModels, the alarm path, and later the widget.
- **Named answers only.** A location without a name (every fix, a typed place, entered
  coordinates) is sent to the place namer first, as today, and the store publishes only what comes
  back: the named place, or the namer's error with the unnamed location. Readers therefore never
  see a raw fix. Each lookup carries the number of the request it answers, so a lookup for a
  replaced request does not answer the newer one. A request usually has one answer. A resumed
  screen's kept place that is still to be named is looked up again without a new request, and that
  lookup's answer replaces the current request's.
- **Saving.** Where a location is saved to disk today (`ZmanLocationUtil.save`) does not change.

### 6.3 The selected-date store

The day the main screen shows, as a `StateFlow<HebrewDate>`, replacing `HebrewDateChangedEvent`.
Swipes and the date picker set it. Proposed: it is owned by the main screen's ViewModel, not
app-wide, because nothing outside the main screen reads it. A new screen opens on today. A day the
user picked, by choosing it or swiping, stays through a rotation and when the screen comes back,
because the ViewModel outlives the activity. A day the user did not pick follows today: each time
the screen comes back, including after a rotation, it is read again from the clock in the current
time zone, so a screen left open past midnight or through a zone change shows the new today. The
widget always shows today.

### 6.4 The alarm path

`ZmanimService`'s `SCHEDULE_ALARM` and `FIND_LOCATION` work asks the location manager for a
location and then waits, on its worker thread, for the store's next answer (a location or an
error), with the same "cached is fine" versus "force" choice as today. Then it runs
`ZmanNotificationScheduler` as today.

**When alerts are rescheduled** (author's call, keeping today's behavior): every acquisition ends
with one rescheduling, on its **first** answer, whoever started it: the periodic check, the user's
refresh, a change of location settings, or a typed place. The first answer is the named place (or
the place namer's error), because every fix is named before the store publishes it (6.2). Nothing
later in the same request reschedules again. An error, or an invalid location
(`location.isInvalid`), schedules nothing, as today. A test pins each of these
cases before the bus goes (6.6).

The other `AsyncTask`s (`PrefsBasedZmanCallback` on the alarm path, `CalculatingZmanRowHolder`,
`LocationProviderPreferences`) stay in 4a.1; each goes with its screen's rewrite in 4a.4, and the
alarm path's with the move onto WorkManager (8.1).
The service still blocks until the answer is in, so the system does not stop the process while
the device looks for a fix. The `LOCATION_ACQUIRED`, `LOCATION_NOT_ACQUIRED` and `PLACE_ACQUIRED`
actions exist only to carry a location to the bus; they go away. `PLACE_ACQUIRED`'s work (start
naming a typed place) moves to the location manager. **Proposed:** keep the `Actions` enum's
remaining names (`FIND_LOCATION`, `SCHEDULE_ALARM`) as they are while the service exists (until
8.1 replaces it), since work the released app left queued may still carry them after an
upgrade, and keep `Actions.value()` tolerating unknown names.

### 6.5 ViewModels in place of presenters

The three presenters' work moves into single-purpose classes (D12), and a main-screen ViewModel
only combines them:

- **`DayHeaderBuilder`**: the selected date and the location to the header state (civil and
  Hebrew dates, the place's name, the in-Israel flag).
- **`DayItemsBuilder`**: the date, the location and the user's zman choices to the list of day
  items, calculating the times off the main thread (the `AsyncTask` becomes a coroutine).
- **`MainScreenViewModel`**: combines the selected-date store, the location store and the two
  builders into one `StateFlow` of screen state, and takes the user's actions (next/previous day,
  pick a date, refresh, edit zman choices). It holds no calculation of its own.

The existing XML views collect the state and draw it, which is the only glue 4a.4 replaces. The
zman choice becomes a ViewModel method (`chooseZman`, saved by `ZmanChoiceSaver`); opening the
location settings is `MainScreenNavigator`'s (6.5.1). The rest is glue and adapters, each with one
job: `MainScreenViewModelFactory` makes the ViewModel from the graph, `MainScreenBinding` hands its
state to the activity while it is started, `ShownLocation.kt` holds the rule that a failed answer
keeps the place already shown, and `ServiceLocationRefresher`, `ServiceCurrentAnswerAlerts`,
`SharedPrefsItemSettingsChanges` and `SharedPrefsZmanChoiceSaver` back the ViewModel's and the
screen's narrow interfaces with the service and the preferences.

The main screen's state is shaped for 4a.4 and the future items (Section 12): a header (dates,
place, in-Israel flag), and a list of **day items**, where a zman is one kind of item. Today only
zman items exist; the molad and the daily learning become other kinds later without changing the
structure.

### 6.5.1 Breaking up the main screen (D12, D14)

`ZmanimActivity` is 1,040 lines and does at least nine jobs: lifecycle wiring, rebuilding the
views, the location-error messages and their dialogs, the permission sequence (location, then
notifications, then exact alarms), the approximate-location warning, rescheduling alerts when exact
alarms become allowed, the menu and its destinations, the dialogs, and the day-swipe gesture.
4a.1 takes the non-view jobs out of it in a few reviewable PRs (D14), each behavior-preserving
with the goldens unchanged. Each extracted class lands in the same PR as the activity change that
starts using it and its tests, never as unused code; closely related jobs (for example the
location-error messages and the permission sequence they lead into) can share a PR. Proposed classes (new code, in Kotlin; the activity stays Java until its
4a.4 rewrite):

| Class | Its one job |
|---|---|
| `LocationErrorMessages` | Maps a `LocationError` (and the last known fix's time) to the message and the action to offer. No views. |
| `PermissionSequence` | Decides which permission question to ask after the location one (notifications, then exact alarms; once each), never while another question is on screen, using the existing `NotificationPermission` and `ExactAlarmPermission`. The location question comes from the request's `NO_PERMISSIONS` error. |
| `ExactAlarmGrantWatcher` | Notices on resume that exact alarms became allowed and asks the scheduler to reschedule. |
| `MainScreenNavigator` | Opens the places the screen leads to (personal settings, location settings, feedback, the system's exact-alarm page). About, Help and Privacy stay in the activity, as managed dialogs. |
| `DaySwipeDetector` | Turns a horizontal fling into "next day" or "previous day". |
| `LocationSignalObserver` | Tells the screen when each location request starts, once, and each new answer to it, for the "determining location" dialog and the error messages. |
| `LocationFallback` | Switches the location settings away from the device's location when the app cannot use it (the last fix as coordinates, else a default place). |
| `ElevationSettingApplier` | Applies the saved elevation setting to the zmanim calculations when the process starts, and again each time the setting changes. The app starts it, not the screen, so the alarm path uses the setting too; it lives in the settings package. |
| `FirstRunWelcome` | Greets the user on the first run after a fresh install, instead of the upgrade notes. The screen starts its location work, and with it the location and permission questions, only once the welcome is dismissed. |
| `ResumeLocationRefresh` | On resume, hands the location the screen kept to the store and asks for alerts to be scheduled from the store's answer. |

`ApproximateLocationWarning` already is such a class and stays. What is left in the activity is
lifecycle wiring and binding state to views, which is what the 4a.4 Compose screen replaces.
**Builder's call** on the exact names and on splitting further where a class turns out to do two
things; never on merging two of these back together.

In 4a.4 the same rule holds for the Compose screen (7.1): one composable per region (header, day
list, zman row, menu), each taking plain state and callbacks, and a screen composable that only
lays them out.

### 6.6 Tests move first

Before the bus is deleted:

- The six test classes that fire `LocationAcquiredEvent` into the static bus write to the location
  store instead, through the graph (or a test component that replaces the store). Each one is
  checked by mutation as AGENTS.md requires: break the code under test, see the test fail, restore.
- `UT_ZmanimLocationManager` and `UT_UpgradeLocationManagementPrefs` call the location manager
  directly instead of firing a request event.
- New tests cover the store (Turbine for the flow); the rescheduling rule (6.4: each trigger
  reschedules once, on the first answer, and nothing later in the same request does); the alarm path's wait
  for the next answer, including the "no fix" and timeout cases and a refresh that replaces the
  request being waited for; and the ViewModel's state for a date and a location.
- `ZmanimSnapshotTest`'s goldens do not change.

### 6.7 Deletion

Last, `EventBus`, `Event`, `EventHandler`, `EventCacheControl`, `UT_EventBus`, the four event
classes, the MVP base types in `:ZmanUtils` (`Presenter`, `View`, `MvpModule`, `AbstractPresenter`)
and in `:Zmanim` (`AbstractMvpModule`, `AbstractView`) are deleted. Nothing in `:ZehutYosef`
uses them (verified 2026-12-24; recheck at the time, since another session works there).
`:ZmanUtils` keeps `TelemetryTracker`.

### 6.8 PR sequence (proposed; the plan refines it)

1. Catalog: KSP and kotlin-inject (or Koin) entries. Shared file, its own commit and PR.
2. The graph and the clock, with nothing using them yet except a test.
3. The location store; the writers switch to it; the service's location-carrying actions go.
4. The alarm path reads the store.
5. Tests move off the static bus.
6. The selected-date store, the two builders and the ViewModel; the XML views draw state.
7. The main screen's other jobs move out (6.5.1), in a few PRs grouped by related jobs.
8. Delete the bus and the MVP types.

## 7. 4a.4: Compose screens

### 7.1 The look (D2, D3, D4)

Same layout as today: the date and place header at the top, the zmanim below, swipe for the next or
previous day, the same menu. Material 3 components and typography.

- **Passed and next (D3).** On today, zmanim whose time has passed are drawn lighter, and the next
  zman is drawn bolder in the accent color. Proposed: on any other day every row is drawn the same,
  and after the last zman of the day nothing is bold, because tomorrow's first zman is not on
  today's screen.
- **When the marking changes (D5).** No periodic timer. The ViewModel knows the next zman's time,
  waits until it, and re-marks; it also re-marks when the screen resumes, when the clock or time
  zone changes, and when the civil day turns over (so the screen moves to the new day after
  midnight, as today's app does on resume).
- **Themes (D4).** A light and a dark theme with colors like the Zehut Yosef reader's (white or dark
  grey surfaces, near-black or light-grey text, a blue accent: `ReaderTheme.kt`'s light and dark
  palettes). Proposed: a new setting, System (the default), Light, Dark. A user who never touches it
  sees the light theme on a phone set to light, which is the one change every current user will
  notice.
- Edge-to-edge through Compose's insets; `WindowInsetsLayoutTest` (on-device) is updated to check
  the Compose layout.

```
 Tue 23 Dec 2026 · 3 Tevet 5787            ‹ swipe ›
 Teaneck, NJ
 ─────────────────────────────────────────────────
 Alot HaShachar               5:51      (lighter)
 Netz HaChama                 7:18      (lighter)
 Sof Zman Shema               9:37      (lighter)
 Chatzot                     12:00      ← bold, accent
 Mincha Gedola               12:30
 Shkiat HaChama               4:34
```

### 7.1.1 Standard components only (D15)

Every screen is built from stock Jetpack Compose, Material 3 and Glance components, styled through
`MaterialTheme` (color scheme, typography, shapes). Nothing is drawn by hand, and no look-alike
component is written where a stock one exists. The look comes from the theme, not from custom
drawing.

| Need | Component |
|---|---|
| Screen frame, title and menu | `Scaffold`, `TopAppBar`, `IconButton`, `DropdownMenu` and `DropdownMenuItem` |
| The zmanim list and each row | `LazyColumn` of `ListItem` (headline for the name, trailing text for the time) |
| Passed and next marking (D3) | The same `ListItem`, with the theme's colors and type: `onSurfaceVariant` for passed rows; `primary` and a bolder `fontWeight` for the next one |
| Swiping between days | `HorizontalPager` (Compose foundation) |
| Picking a civil date | Material 3 `DatePickerDialog` with `DatePicker` |
| Dialogs (feedback, location help, permissions' explanations) | Material 3 `AlertDialog` |
| Messages and errors | `Snackbar` through the `Scaffold`'s `SnackbarHost` |
| Settings rows | `ListItem` with `Switch`, `RadioButton` or `Checkbox`; the theme choice as a `SingleChoiceSegmentedButtonRow` or radio rows |
| Text entry (latitude, longitude, place search) | `OutlinedTextField` |
| Progress while locating | `LinearProgressIndicator` or `CircularProgressIndicator` |
| About and open-source licences | AboutLibraries' own Compose Material 3 artifact, replacing its View version |
| Theme | `MaterialTheme` with `lightColorScheme` and `darkColorScheme` filled from the reader's palette (D4) |
| The widget's layout | Glance's `Column`, `Row`, `Text` and `GlanceTheme` |

Where no stock component exists, the design says so and keeps the custom part as small as
possible:

- **The widget's seconds display (D13):** Glance has no chronometer, so it uses Android's own
  `Chronometer` through Glance's `AndroidRemoteViews`, its supported way to embed a platform view.
- **A Hebrew date picker (TBD):** Material 3 has none. When it is designed it is composed from stock
  components (for example `DropdownMenu`s or lists for day, month and year inside an `AlertDialog`),
  not drawn.
- **The sun/moon arc (future, Section 12):** a drawing by nature, so it will be a `Canvas`. It is
  the one place hand drawing is expected, and it is not in this phase.

Any other case where a stock component seems not to fit is raised with the maintainer before
anything custom is written. Review checks each Compose PR against this table.

### 7.2 Screens and order

Main screen first, then the location settings, personal settings, zman choice, feedback, the
secular date picker (as a Material 3 date picker), and about/help/privacy. Each screen's backing
Java converts to Kotlin as part of its own rewrite, stored as a rename-only commit followed by the
content commit. The permission sequence (location, notifications, exact alarms; never stacked) and
the "never show a dialog on a finishing activity" rule carry over unchanged in behavior.

Settings screens keep every SharedPreferences key and value. Each settings row is a Material 3
`ListItem` with a stock `Switch`, `RadioButton` or `Checkbox` as its trailing content, reading and
writing the same keys (7.1.1). No preference widgets are invented. **Builder's call** whether to
use a maintained Compose preference library built on the same Material 3 components instead; it
must not change keys.

**TBD:** a Hebrew date picker (the roadmap lists one; none exists today).

### 7.3 Tests

- Compose UI tests under Robolectric, as the sidur reader does (`ZehutYosef/src/testSidur`).
- New Roborazzi goldens for each Compose screen, light and dark, with the clock pinned through the
  graph so a golden shows passed, next and upcoming rows. The old goldens are retired with the
  screens they cover; the PR that changes a golden says so.
- Turbine for flow assertions. MockK is added when a test first needs it, not up front.
- On-device tests keep passing against the debug and `releaseCheck` builds.

### 7.4 `:core-ui`

A new module for UI logic shared by the main screen, the widget and later the watch. Its first
content is **the day's progress**: given a location, a date and a time, which zmanim have passed,
which is next, how long until it, and where "now" falls in the day's halachic hours. That last part
is what the future sun/moon arc needs (Section 12). Proposed: a Kotlin Multiplatform module with an
Android target and a JVM target for tests, like `:ZmanAndroid`, with `explicitApi()`. **Builder's
call** on the exact plugin setup.

The theme (colors and typography) stays in `:Zmanim` for now, copied from the reader's palette, not
shared. Sharing it means changing `:ZehutYosef`, which another session owns at the moment; moving
the theme into `:core-ui` for both apps is a later step.

### 7.5 Startup performance

Baseline Profiles and Macrobenchmark from the first Compose screen, as the roadmap's Principle 5
asks. They need a `com.android.test` module (proposed name `:Zmanim-benchmark`). **TBD:** whether
CI runs the benchmark or only generates the profile, given emulator time; the profile itself is
committed.

## 8. 4a.6: Home-screen widget (D6, D7)

What it shows:

- **The next zman, with its time and a countdown to the minute**, for example
  "Mincha Gedola · 12:30 · in 1 h 12 min".
- **Candle lighting on any day with candles** (Shabbat, erev Yom Tov, and the second night of Yom
  Tov, whose time is after nightfall): proposed, shown from the start of the day until it has
  passed, then the widget goes back to the next zman alone. **Proposed:** Chanukah candles are not
  included (a different custom and time, with no zman in `:ZmanLib`); TBD for later.
- After the last zman of the day: the first zman of tomorrow, labeled as tomorrow (proposed).

How it stays current:

- **Jetpack Glance.** The "what's next" calculation comes from `:core-ui` (7.4).
- **Seconds, if the user wants them (D13).** A widget setting, **Show seconds**, off by default.
  It is set per widget, on a configuration screen shown when the widget is placed and reopened
  from the widget's "reconfigure" action (Android 12 and later). Below Android 12 the choice is
  made when the widget is placed and changed by placing it again; the maintainer accepts that.
  Other widget options, when they come, go on the same screen. With seconds on, the countdown is
  Android's own chronometer counting down to the zman (`RemoteViews` chronometer in count-down
  mode, available from API 24, placed inside the Glance layout), shown as "1:12:34". It ticks by
  itself, so it costs less than the minute redraws; it still needs the switch to the following
  zman at zero, on the same exact alarm as below. Without exact-alarm access the chronometer could
  run past zero into negative time until the inexact alarm arrives, so proposed: the setting falls
  back to the coarse display then, and says so under the switch. The spike confirms that a
  chronometer inside Glance works on API 24 and 36.
- **Minute ticks while the screen is on (D7), the default.** Android's built-in countdown view
  always shows seconds, so without them the widget redraws itself each minute instead, on a non-waking exact alarm: it fires
  only while the device is awake, so a sleeping phone pays nothing, and the first alarm after the
  screen comes on catches the widget up. Each tick schedules the next.
- **Without exact-alarm access** (the app already asks for it for alerts), inexact alarms can drift
  by up to ten minutes on Android 12 and later, so the widget shows the zman's time with a rougher
  "in about …", updated at the zman times and on a coarser interval. The time shown is always right
  even when the countdown is coarse.
- Also redrawn on time or time-zone change, on the day rolling over, when the location store
  changes, and when the zman choices change.
- **Location.** The widget reads the saved location; it never starts an acquisition itself. The
  app's periodic check keeps the location current, as it does for alerts.
- The spike (Section 5) confirms the minute tick and its cost before this is built.

**TBD:** sizes and layouts, a lock-screen variant, and whether tapping it opens the app on today.

### 8.1 Before the widget: the background services on WorkManager (D16)

`ZmanimService` and `LocationToAddressConverter` are `JobIntentService`s, through the local
`SafeJobIntentService` and `SafeJobServiceEngineImpl` copies that work around its crashes.
`JobIntentService` is deprecated. They move to WorkManager in their own task, after 4a.4 and before
the widget: Glance runs its updates on WorkManager, so the app takes the dependency then anyway,
and the widget's own work is then built on the same setup.

What moves:

- **`ZmanimService`'s three kinds of work:** `FIND_LOCATION` and `SCHEDULE_ALARM` (acquire a
  location, wait for the store's first answer, then schedule alerts, 6.4) and
  `SCHEDULE_FROM_CURRENT_LOCATION` (schedule alerts from the answer a resumed screen already has).
  Today `ZmanimReceiver`, `ExactAlarmPermission`, `ServiceLocationRefresher` and
  `ServiceCurrentAnswerAlerts` enqueue it; they enqueue the worker instead.
- **`LocationToAddressConverter`'s naming of a fix,** which `AcquiredLocationRouter` enqueues
  today. The fix travels in a `Bundle`, which WorkManager's `Data` cannot hold, so the worker gets
  plain values or the naming becomes a step of the acquisition's own work (TBD below).
- **The alarm path's `AsyncTask`** in `PrefsBasedZmanCallback`, in the same task.

How:

- **Workers built by the graph.** Each becomes a `CoroutineWorker` with its collaborators in its
  constructor, made by a `WorkerFactory` that the graph provides. The factory returns null for a
  class it does not know, so WorkManager still makes Glance's own worker. `ZmanimApplication`
  implements `Configuration.Provider` and hands WorkManager that factory, and the manifest removes
  WorkManager's `androidx.startup` initializer. The services' `AppGraph.from()` calls go away with
  them. WorkManager stores worker class names in its database, so they go in `r8-kept-names.txt`
  (Section 14).
- **One at a time, as now.** A `JobIntentService` runs its own queue one item at a time; WorkManager
  runs requests side by side unless told otherwise. The alert work stays serial, as unique work
  that appends (`APPEND_OR_REPLACE`), so a periodic check, a refresh and a resumed screen's
  scheduling never run `ZmanNotificationScheduler` and the notified-zmanim records at the same time.
  Naming must not sit in that same chain: the acquisition waits for the named place, and a naming
  worker queued behind it would hold the wait until its 60-second timeout.
- **Same behavior.** The alarm path still waits for the store's first answer before it schedules,
  with the same "cached is fine" versus "force" choice, and the rules for when alerts are
  rescheduled (6.4) do not change. `ZmanimService.onDestroy` cancels the service's own request;
  the worker does the same when WorkManager stops it, so the blocking wait has to become a
  suspending one that answers to cancellation.
- **Tests.** The scenarios and assertions of the notification pipeline and alarm-path tests stay;
  their harness moves from driving the service (`NotificationTestBase`, `ServiceWithRequester`,
  `UT_ZmanimService`, `UT_ServiceCancelsOnlyItsOwnRequest`, `UT_ScheduleFromCurrentLocation`) and
  the `AsyncTask` (`UT_NotificationDisplay`) to driving the workers, and each moved test is
  mutation-checked. Among them: `UT_LocationToAddressConverter`, `UT_ServiceLocationRefresher` and
  `UT_ServiceCurrentAnswerAlerts` move with the work they check, and `UT_AlertScheduling`, the
  wait's own test, keeps its scenarios with its calls moved to the suspending wait.
- **What stays for the released app.** `ZmanimReceiver` and its intent actions stay, so the
  alarms and broadcasts the released app set up still arrive. No pending intent targets
  `ZmanimService` itself; its `Actions` names travel only in work already queued, and on Android 8
  and later work queued under the old job ids (5170 and 606) is dropped when its service is gone.
  The next periodic check, boot or screen visit does the work again. The task confirms this on an
  emulator by upgrading over the released build with work pending.

**TBD, settled when the task is expanded:**

- How work runs promptly. The user's refresh and a typed place should not wait, and neither should
  the checks after boot or a clock or time-zone change. WorkManager may defer ordinary work.
  Expedited work is the obvious fit: on Android 12 and later it is a job with a quota, so it needs
  an out-of-quota policy, and below Android 12 WorkManager runs it as a foreground service with a
  notification. The alternative for screen-started work is a coroutine scoped to the app while the
  screen is visible, with WorkManager only for work started in the background.
- Whether naming a fix stays a worker of its own (outside the alert chain) or becomes a step inside
  the acquisition's work.

## 9. Approaches considered for 4a.1

| | Approach | Trade-off |
|---|---|---|
| **A (chosen, D9)** | Stores and DI first; ViewModels under the existing XML views; delete the bus last. | Small PRs with no visual change, so the existing goldens and Robolectric tests guard every step. Cost: the glue between ViewModels and XML views is replaced in 4a.4; it is small, because the views already exist. |
| B | Remove the bus as part of each screen's Compose rewrite. | Nothing thrown away, but one very large change in which the goldens change together with the behavior, so a wrong time could not be told apart from the redesign. |
| C (dropped) | Wrap the bus in a flow adapter and delete it last. | A with an extra temporary layer and no gain. |

## 10. 4a.2 Telemetry and 4a.3 Play in-app experience (TBD)

Sketches, to be designed when they start:

- **4a.2.** `TelemetryTracker` (already in `:ZmanUtils`) gets an implementation, provider TBD
  (Firebase Analytics with the JVM-only Crashlytics, or TelemetryDeck). An opt-out in settings.
  **Before it ships:** the privacy policy (`privacy.html`, published to `info.zmanim.today`) and
  Play's Data Safety section are updated. What to measure for Zmanim (the roadmap lists session
  length, the zman choices, notification lead times; liturgical engagement and tradition are
  Zehut Yosef's), the opt-out's default, and the provider are all TBD. It reaches the graph from
  4a.1, so no screen needs to know which provider is used.
- **4a.3.** In-app updates and in-app review, and releases through staged rollouts with pre-launch
  reports. **Open question:** the Play Integrity API protects a server; Zmanim has none, so its
  value here is doubtful. Proposed: decide at 4a.3 whether to drop it.

## 11. 4a.5 Accessibility (TBD)

TalkBack labels, font scaling and contrast are built into each Compose screen as it is written in
4a.4, so 4a.5 is an audit of all screens plus the widget, and a high-contrast theme option checked
against WCAG contrast. Details TBD.

## 12. Future items the design leaves room for (D10)

Not built in this phase; the design must not make them hard:

- **Daily learning:** Daf Yomi (KosherJava calculates Bavli and Yerushalmi), Mishna Yomi, perhaps
  Rambam. New kinds of day item (6.5).
- **The time of the molad.** `:ZmanLib` already calculates it; a new kind of day item.
- **Israel-aware day descriptions** (for example, the second day of Pesach is Chol HaMoed in
  Israel). This is a `:ZmanLib` change: its holiday calendar has no Israel/diaspora notion. The
  main screen's state carries an in-Israel flag from 4a.1 on (proposed: from the location, with the
  bundled place data's country as one way to decide), so the screens need no change when
  `:ZmanLib` learns it.
- **A sun/moon arc:** the sun (by day) or moon (by night) on an arc, at the apex at halachic noon or
  midnight. `:core-ui`'s day progress (7.4) gives the position.
- Chanukah candle lighting on the widget; a Hebrew date picker.

## 13. Decisions (answered by the maintainer, 2026-12-23 to 2026-12-25)

| | Decision | Effect on the design |
|---|---|---|
| D1 | The design covers all of Phase 4a, in the order 4a.1, 4a.4, 4a.6, then 4a.2, 4a.3, 4a.5. Parts can be left vague or TBD and designed later. | Sections 5, 10, 11. |
| D2 | Same layout as today, with a modernized Material 3 look. | Section 7.1. |
| D3 | Zmanim that have passed are drawn lighter, and the next zman is drawn bolder. | Section 7.1; on today only (proposed). |
| D4 | A light and a dark theme, similar to Zehut Yosef's colors. | Section 7.1; a System/Light/Dark setting (proposed). |
| D5 | No periodic timer: the screen waits for the next zman's known time. | Sections 7.1 and 8. |
| D6 | Widget: the next zman with a countdown, plus candle lighting on any day with candles, not only Friday. | Section 8. |
| D7 | The widget's countdown ticks without seconds. | Section 8: minute redraws on non-waking exact alarms, with a coarser fallback. |
| D8 | kotlin-inject, with Koin as the pre-agreed fallback (roadmap, Principle 2). | Section 6.1; decided once, at the spike. |
| D9 | Approach A for 4a.1. | Sections 6 and 9. |
| D10 | Leave room for daily learning, the molad, Israel-aware descriptions and a sun/moon arc; not built now. | Section 12. |
| D11 | Upgrade AGP as part of this phase. | Section 5: the first PR, before the spike. |
| D12 | The single responsibility principle is binding for all of this work; the code must be cohesive and decoupled. The main screen in particular is broken into many classes. | Sections 5.2 and 6.5.1, and 7.1 for the Compose screen. |
| D13 | The widget can show seconds, off by default; set per widget. Android versions below 12 need not get the reconfigure path. | Section 8: a per-widget configuration screen, the system chronometer when on. |
| D14 | Each PR is small enough for the maintainer to review, but not so small that code arrives without context. | Section 5.3; 6.5.1 and 6.8 group work by it. |
| D15 | Always use stock Compose (Material 3, Glance) components; never invent look-alikes. | Section 7.1.1: a component table, with the few exceptions listed and anything else raised first. |
| D16 | Move the background services off the deprecated `JobIntentService` in this phase, before the widget. | Section 8.1: `ZmanimService`'s and `LocationToAddressConverter`'s work moves to WorkManager, in workers built by the graph; the `SafeJobIntentService` copies and the alarm path's `AsyncTask` go. |

## 14. Constraints

- Saved-data compatibility (Section 4), `r8-kept-names.txt` and `checkR8KeptNames`; any new
  name reached by reflection or by name (generated DI code is not) goes in that file.
- minSdk 24: `checkNewApi` covers `:Zmanim` and the new Android modules; Glance and Compose support
  API 24.
- ktfmt, detekt (no baseline), Java style for Java files that remain.
- One purpose per commit and PR; conversions as rename-only plus content commits; rebase-and-merge.
- Changes to shared files (`gradle/libs.versions.toml`, `build-logic/`, `AGENTS.md`, CI) are small
  and in their own commits, because another session works in the same repository.
- One heavy Gradle build and one emulator at a time.
- Fixtures synthetic, never from a real device or person.

## 15. Success criteria

- **Throughout:** every new class does one thing, says so in its PR, and has its own tests (D12).
- **AGP:** the newest stable AGP on `main`, both apps' gates and on-device tests green (D11).
- **4a.1:** no `EventBus`, event class or MVP type remains; `ZmanimActivity` holds only lifecycle
  wiring and view binding; every existing test and golden passes
  unchanged; new store, alarm-path and ViewModel tests pass and were mutation-checked; the
  on-device tests pass on API 24 and 36 and against `releaseCheck`.
- **4a.4:** every screen in Compose and Kotlin, built from the stock components in 7.1.1 (D15); new goldens in light and dark; passed/next marking
  tested at pinned times; upgrade tests and on-device tests pass; a Baseline Profile is committed.
- **8.1:** no `JobIntentService`, `SafeJobIntentService` or `SafeJobServiceEngineImpl` remains;
  the pipeline and alarm-path scenarios pass on the workers; an upgrade over the released build
  with work pending is checked on an emulator.
- **4a.6:** the widget shows the right next zman and candle lighting at pinned times in tests, and
  the minute tick and the seconds display work on an emulator with and without exact-alarm access.
- **4a.2, 4a.3, 4a.5:** defined when designed.

## 16. Risks

| Risk | Mitigation |
|---|---|
| kotlin-inject does not work with KSP2, Kotlin 2.5 and AGP's built-in Kotlin, or with Java callers. | The spike decides first, against stated pass/fail criteria (6.1); Koin is the pre-agreed fallback (D8). |
| The alarm path loses its "keep alive until the location is in" guarantee, and alerts stop. | 6.4 keeps the blocking wait, and 8.1 makes it a suspending wait in the worker; the notification pipeline tests cover it; a new test covers the wait itself. |
| Work the released app left queued carries action names that no longer exist. | Keep `FIND_LOCATION` and `SCHEDULE_ALARM`, and `Actions.value()`'s tolerance of unknown names (6.4). |
| A job the released app left queued under the old `JobIntentService` ids is lost on upgrade. | The next periodic check, boot or screen visit redoes it; the 8.1 task checks an upgrade with a job pending (8.1). |
| The widget's minute tick costs more than expected, or Android throttles it. | Measured in the spike; the coarser fallback (Section 8) is the design without exact alarms anyway. |
| The light theme surprises long-time users of a dark-only app. | The System/Light/Dark setting; mention it in the release notes. |
| The AGP upgrade breaks something in Zehut Yosef, which another session owns. | Both apps' gates and on-device tests run on the upgrade PR; the other session is told before it merges. |
| Splitting the main screen changes behavior (a dialog shown twice, a permission asked out of order). | Small PRs grouped by related jobs, goldens and the permission tests unchanged, each new class unit-tested. |
| The other session changes shared files at the same time. | Small, separate commits for shared files; rebase before each PR. |
