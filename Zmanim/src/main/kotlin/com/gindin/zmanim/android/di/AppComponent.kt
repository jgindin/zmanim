/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.di

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import com.gindin.zmanim.android.location.LocationAcquirers
import com.gindin.zmanim.android.location.acquirers.AcquiredLocationRouter
import com.gindin.zmanim.android.location.acquirers.AppLocationAcquirers
import com.gindin.zmanim.android.location.store.LocationStore
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import com.gindin.zmanim.android.service.AlertScheduling
import com.gindin.zmanlib.location.ZmanimLocation
import java.time.Clock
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

  @Provides protected fun systemClock(): Clock = Clock.systemDefaultZone()

  @AppScope
  @Provides
  protected fun locationManagementPrefs(): LocationManagementPrefs =
    application.getSharedPreferences(ZmanimPrefs.LOCATION_MANAGEMENT.name, Context.MODE_PRIVATE)

  @Provides
  protected fun locationAcquirers(acquirers: AppLocationAcquirers): LocationAcquirers = acquirers
}

/** Builds the component; Java cannot call the generated `create` extension directly. */
fun createAppComponent(application: Application): AppComponent =
  AppComponent::class.create(application)
