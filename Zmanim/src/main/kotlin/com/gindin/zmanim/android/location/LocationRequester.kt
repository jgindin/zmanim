/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location

import com.gindin.zmanim.android.di.AppScope
import com.gindin.zmanim.android.di.LocationManagementPrefs
import com.gindin.zmanim.android.location.acquirers.LocationAcquirer
import com.gindin.zmanim.android.location.store.LocationStore
import com.gindin.zmanim.android.prefs.LocationProviders
import me.tatarka.inject.annotations.Inject

/**
 * Starts a request for the location with the way of finding it that the user chose. One request
 * runs at a time: a new one stops the one before it, and the store counts it so that anyone waiting
 * gets the new request's answer.
 */
@AppScope
@Inject
class LocationRequester(
  private val prefs: LocationManagementPrefs,
  private val store: LocationStore,
  private val acquirers: LocationAcquirers,
) {

  // Requests come from the service's worker thread, for the alerts and for the main screen. The
  //  service cancels from the main thread when it is destroyed, so the acquirer is read from either
  //  thread.
  @Volatile private var current: LocationAcquirer? = null

  private var currentRequest = 0L

  /** Starts a request and returns its number in the [LocationStore]. */
  @Synchronized
  fun request(cached: CachedLocationUsage): Long {
    cancelCurrent()
    val request = store.beginRequest()
    val acquirer = acquirers.forType(chosenType())
    current = acquirer
    currentRequest = request
    acquirer.acquire(cached)
    return request
  }

  /**
   * Blocks until the current acquirer has handed over what it found, so that the work that asked
   * keeps the process alive while the device looks for a fix. Not on the main thread, which
   * delivers the fixes.
   */
  fun awaitAcquisition() {
    current?.awaitCompletion()
  }

  /**
   * Stops [request] if it is still the current one. Whoever started an earlier request leaves a
   * newer one, which someone else asked for, running.
   */
  @Synchronized
  fun cancel(request: Long) {
    if (request == currentRequest) {
      cancelCurrent()
    }
  }

  private fun cancelCurrent() {
    current?.cancel()
    current = null
  }

  // The device's location wins over a typed place, which wins over entered coordinates. With none
  //  chosen the device's location is used, and recorded as the choice.
  private fun chosenType(): AcquirerType =
    when {
      isOn(LocationProviders.DYNAMIC_POSITION) -> AcquirerType.FROM_DEVICE
      isOn(LocationProviders.STATIC_POSITION) -> AcquirerType.NAME_FROM_USER
      isOn(LocationProviders.LATITUDE_LONGITUDE_POSITION) -> AcquirerType.LAT_LONG_FROM_USER
      else -> {
        prefs.edit().putBoolean(LocationProviders.DYNAMIC_POSITION.name, true).apply()
        AcquirerType.FROM_DEVICE
      }
    }

  private fun isOn(provider: LocationProviders): Boolean = prefs.getBoolean(provider.name, false)
}
