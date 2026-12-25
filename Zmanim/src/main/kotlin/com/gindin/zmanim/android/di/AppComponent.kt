/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.di

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import com.gindin.zmanim.android.ExactAlarmPermission
import com.gindin.zmanim.android.NotificationPermission
import com.gindin.zmanim.android.location.LocationAcquirers
import com.gindin.zmanim.android.location.acquirers.AcquiredLocationRouter
import com.gindin.zmanim.android.location.acquirers.AppLocationAcquirers
import com.gindin.zmanim.android.location.store.LocationStore
import com.gindin.zmanim.android.main.CalculationDispatcher
import com.gindin.zmanim.android.main.CurrentAnswerAlerts
import com.gindin.zmanim.android.main.ExactAlarmAccess
import com.gindin.zmanim.android.main.ExactAlarmQuestion
import com.gindin.zmanim.android.main.ItemSettingsChanges
import com.gindin.zmanim.android.main.LocationErrorMessages
import com.gindin.zmanim.android.main.LocationFallback
import com.gindin.zmanim.android.main.LocationRefresher
import com.gindin.zmanim.android.main.LocationSignalObserver
import com.gindin.zmanim.android.main.MainScreenViewModelFactory
import com.gindin.zmanim.android.main.NotificationQuestion
import com.gindin.zmanim.android.main.PermissionSequence
import com.gindin.zmanim.android.main.ResumeLocationRefresh
import com.gindin.zmanim.android.main.ServiceCurrentAnswerAlerts
import com.gindin.zmanim.android.main.ServiceLocationRefresher
import com.gindin.zmanim.android.main.SharedPrefsItemSettingsChanges
import com.gindin.zmanim.android.main.SharedPrefsZmanChoiceSaver
import com.gindin.zmanim.android.main.ZmanChoiceSaver
import com.gindin.zmanim.android.messageDisplay.ShowDelay
import com.gindin.zmanim.android.messageDisplay.TimerShowDelay
import com.gindin.zmanim.android.prefs.ElevationSettingApplier
import com.gindin.zmanim.android.prefs.ElevationSwitch
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import com.gindin.zmanim.android.service.AlertScheduling
import com.gindin.zmanlib.location.ZmanimLocation
import com.gindin.zmanlib.zman.ZmanimFactory
import java.time.Clock
import kotlinx.coroutines.Dispatchers
import me.tatarka.inject.annotations.Component
import me.tatarka.inject.annotations.Provides

/** The location-management preferences: which way of finding the location, and its settings. */
typealias LocationManagementPrefs = SharedPreferences

/**
 * The app-wide objects, one of each per process. [com.gindin.zmanim.android.ZmanimApplication]
 * builds it; activities, services and receivers, which Android creates, reach it through
 * [AppGraph].
 */
@AppScope
@Component
abstract class AppComponent(@get:Provides val application: Application) {

  /** The time, from one place, so that code reading it can be tested at a fixed time. */
  abstract val clock: Clock

  abstract val locationStore: LocationStore

  abstract val acquiredLocationRouter: AcquiredLocationRouter

  /** Makes the alarm path's [AlertScheduling] for the scheduler that sets the alarms. */
  abstract val alertScheduling: ((ZmanimLocation) -> Unit) -> AlertScheduling

  /** Makes the main screen's ViewModel for each screen that asks. */
  abstract val mainScreenViewModelFactory: MainScreenViewModelFactory

  /** Tells one main screen about each request for the location; a new one for each screen. */
  abstract val locationSignalObserver: LocationSignalObserver

  /** Says what the main screen shows for each location error. */
  abstract val locationErrorMessages: LocationErrorMessages

  /** Decides which permission question the main screen asks next. */
  abstract val permissionSequence: PermissionSequence

  /**
   * Whether exact alarms are allowed, for the main screen's
   * [com.gindin.zmanim.android.main.ExactAlarmGrantWatcher].
   */
  abstract val exactAlarmAccess: ExactAlarmAccess

  /** Switches the location settings away from the device's location when the app cannot use it. */
  abstract val locationFallback: LocationFallback

  /** Keeps the zmanim calculations in step with the user's elevation setting. */
  abstract val elevationSettingApplier: ElevationSettingApplier

  /** Brings the app up to date from the location a resumed main screen kept. */
  abstract val resumeLocationRefresh: ResumeLocationRefresh

  /** How the "determining location" dialog waits before it shows. */
  abstract val showDelay: ShowDelay

  @Provides protected fun context(): Context = application

  @Provides protected open fun systemClock(): Clock = Clock.systemDefaultZone()

  @Provides protected open fun calculationDispatcher(): CalculationDispatcher = Dispatchers.Default

  @Provides protected open fun showDelay(): ShowDelay = TimerShowDelay()

  @AppScope
  @Provides
  protected fun locationManagementPrefs(): LocationManagementPrefs =
    application.getSharedPreferences(ZmanimPrefs.LOCATION_MANAGEMENT.name, Context.MODE_PRIVATE)

  @Provides
  protected fun notificationQuestion(): NotificationQuestion = NotificationQuestion {
    NotificationPermission.shouldAsk(application)
  }

  @Provides
  protected fun exactAlarmQuestion(): ExactAlarmQuestion = ExactAlarmQuestion {
    ExactAlarmPermission.shouldAsk(application)
  }

  @Provides
  protected fun systemExactAlarmAccess(): ExactAlarmAccess = ExactAlarmAccess {
    !ExactAlarmPermission.isDenied(application)
  }

  @Provides
  protected fun elevationSwitch(): ElevationSwitch = ElevationSwitch {
    ZmanimFactory.useElevation(it)
  }

  @Provides
  protected fun currentAnswerAlerts(alerts: ServiceCurrentAnswerAlerts): CurrentAnswerAlerts =
    alerts

  @Provides
  protected fun locationAcquirers(acquirers: AppLocationAcquirers): LocationAcquirers = acquirers

  @Provides
  protected fun locationRefresher(refresher: ServiceLocationRefresher): LocationRefresher =
    refresher

  @Provides
  protected fun itemSettingsChanges(changes: SharedPrefsItemSettingsChanges): ItemSettingsChanges =
    changes

  @Provides
  protected fun zmanChoiceSaver(saver: SharedPrefsZmanChoiceSaver): ZmanChoiceSaver = saver
}

/** Builds the component; Java cannot call the generated `create` extension directly. */
fun createAppComponent(application: Application): AppComponent =
  AppComponent::class.create(application)
