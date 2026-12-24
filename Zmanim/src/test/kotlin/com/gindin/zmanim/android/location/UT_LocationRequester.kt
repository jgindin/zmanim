/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.location.acquirers.LocationAcquirer
import com.gindin.zmanim.android.location.store.LocationStore
import com.gindin.zmanim.android.prefs.LocationProviders
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Which acquirer [LocationRequester] uses when more than one way of finding the location is turned
 * on, or none is (the device's location wins, then a typed place, then entered coordinates), and
 * how it starts, counts and stops requests.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24])
class UT_LocationRequester {

  private lateinit var prefs: SharedPreferences

  private val store = LocationStore()

  private val made = mutableMapOf<AcquirerType, LocationAcquirer>()

  private val chosen = mutableListOf<AcquirerType>()

  private val requester by lazy {
    LocationRequester(prefs, store) { type ->
      chosen += type
      made.getOrPut(type) { Mockito.mock(LocationAcquirer::class.java) }
    }
  }

  @Before
  fun setup() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    prefs = context.getSharedPreferences(ZmanimPrefs.LOCATION_MANAGEMENT.name, Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
  }

  private fun turnOn(vararg providers: LocationProviders) {
    val editor = prefs.edit()
    providers.forEach { editor.putBoolean(it.name, true) }
    editor.commit()
  }

  private fun chosenAcquirer(): AcquirerType {
    requester.request(CachedLocationUsage.NEVER)
    return chosen.single()
  }

  @Test
  fun theDevicesLocationWinsOverEverythingElse() {
    turnOn(
      LocationProviders.DYNAMIC_POSITION,
      LocationProviders.STATIC_POSITION,
      LocationProviders.LATITUDE_LONGITUDE_POSITION,
    )

    assertEquals(AcquirerType.FROM_DEVICE, chosenAcquirer())
  }

  @Test
  fun aTypedPlaceWinsOverEnteredCoordinates() {
    turnOn(LocationProviders.STATIC_POSITION, LocationProviders.LATITUDE_LONGITUDE_POSITION)

    assertEquals(AcquirerType.NAME_FROM_USER, chosenAcquirer())
  }

  @Test
  fun enteredCoordinatesAreUsedWhenTheyAreTheOnlyChoice() {
    turnOn(LocationProviders.LATITUDE_LONGITUDE_POSITION)

    assertEquals(AcquirerType.LAT_LONG_FROM_USER, chosenAcquirer())
  }

  @Test
  fun withNothingChosenTheDevicesLocationIsUsedAndRecorded() {
    assertEquals(AcquirerType.FROM_DEVICE, chosenAcquirer())
    assertTrue(prefs.getBoolean(LocationProviders.DYNAMIC_POSITION.name, false))
  }

  @Test
  fun theChosenAcquirerIsStartedWithTheCachedLocationChoice() {
    turnOn(LocationProviders.LATITUDE_LONGITUDE_POSITION)

    requester.request(CachedLocationUsage.PREFER)

    Mockito.verify(made.getValue(AcquirerType.LAT_LONG_FROM_USER))
      .acquire(CachedLocationUsage.PREFER)
  }

  @Test
  fun eachRequestIsCountedInTheStoreBeforeItsAcquirerStarts() {
    turnOn(LocationProviders.LATITUDE_LONGITUDE_POSITION)
    val acquirer = Mockito.mock(LocationAcquirer::class.java)
    made[AcquirerType.LAT_LONG_FROM_USER] = acquirer
    var requestWhenStarted = -1L
    Mockito.doAnswer {
        requestWhenStarted = store.state.value.request
        null
      }
      .`when`(acquirer)
      .acquire(CachedLocationUsage.NEVER)

    val first = requester.request(CachedLocationUsage.NEVER)
    assertEquals(first, requestWhenStarted)
    assertFalse(store.state.value.answered)

    val second = requester.request(CachedLocationUsage.NEVER)
    assertEquals(first + 1, second)
    assertEquals(second, store.state.value.request)
  }

  @Test
  fun aNewRequestStopsTheOneBeforeIt() {
    turnOn(LocationProviders.LATITUDE_LONGITUDE_POSITION)
    requester.request(CachedLocationUsage.NEVER)
    val acquirer = made.getValue(AcquirerType.LAT_LONG_FROM_USER)
    Mockito.verify(acquirer, Mockito.never()).cancel()

    requester.request(CachedLocationUsage.NEVER)

    val inOrder = Mockito.inOrder(acquirer)
    inOrder.verify(acquirer).acquire(CachedLocationUsage.NEVER)
    inOrder.verify(acquirer).cancel()
    inOrder.verify(acquirer).acquire(CachedLocationUsage.NEVER)
  }

  @Test
  fun cancellingTheCurrentRequestStopsIt() {
    turnOn(LocationProviders.LATITUDE_LONGITUDE_POSITION)
    val request = requester.request(CachedLocationUsage.NEVER)

    requester.cancel(request)

    Mockito.verify(made.getValue(AcquirerType.LAT_LONG_FROM_USER)).cancel()
  }

  /** Whoever started the earlier request (a service going away) must not stop a newer one. */
  @Test
  fun cancellingAnEarlierRequestLeavesTheCurrentOneRunning() {
    turnOn(LocationProviders.LATITUDE_LONGITUDE_POSITION)
    val earlier = requester.request(CachedLocationUsage.NEVER)
    requester.request(CachedLocationUsage.NEVER)
    val acquirer = made.getValue(AcquirerType.LAT_LONG_FROM_USER)
    Mockito.verify(acquirer, Mockito.times(1)).cancel()

    requester.cancel(earlier)

    Mockito.verify(acquirer, Mockito.times(1)).cancel()
  }
}
