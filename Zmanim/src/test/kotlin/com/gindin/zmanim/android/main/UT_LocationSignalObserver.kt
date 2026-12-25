/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.os.Looper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.location.store.LocationStore
import com.gindin.zmanim.android.main.MainScreenFixtures.yonkers
import com.gindin.zmanlib.location.ZmanimLocation
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_LocationSignalObserver {

  private val store = LocationStore()

  private val owner =
    object : LifecycleOwner {
      override val lifecycle = LifecycleRegistry(this)
    }

  private val signals = mutableListOf<String>()

  private val recorder =
    object : LocationSignals {
      override fun requestStarted() {
        signals += "started"
      }

      override fun found(location: ZmanimLocation) {
        signals += "found ${location.getLocationName()}"
      }

      override fun failed(error: LocationError, lastKnown: ZmanimLocation?) {
        signals += "failed ${error.errorCode} ${lastKnown?.getLocationName()}"
      }
    }

  private fun observeWhileStarted(
    observer: LocationSignalObserver = LocationSignalObserver(store)
  ) {
    observer.observe(owner, recorder)
    moveTo(Lifecycle.State.STARTED)
  }

  private fun moveTo(state: Lifecycle.State) {
    owner.lifecycle.currentState = state
    idle()
  }

  private fun idle() = shadowOf(Looper.getMainLooper()).idle()

  @Test
  fun aRequestStartsAndIsAnsweredWithAPlace() {
    observeWhileStarted()

    val request = store.beginRequest()
    idle()
    store.publishFirst(LocationAnswer.Found(yonkers), request)
    idle()

    assertEquals(listOf("started", "found Yonkers, NY"), signals)
  }

  @Test
  fun aFailureCarriesItsErrorAndLastKnownPlace() {
    observeWhileStarted()

    store.publishFirst(
      LocationAnswer.Failed(LocationError(LocationError.Code.NO_PERMISSIONS), yonkers),
      store.beginRequest(),
    )
    idle()

    assertEquals(listOf("started", "failed NO_PERMISSIONS Yonkers, NY"), signals)
  }

  // Each request's answer is told once, even when it equals the one before.
  @Test
  fun eachRequestIsToldOnceEvenWithTheSameAnswer() {
    observeWhileStarted()

    repeat(2) {
      store.publishFirst(LocationAnswer.Found(yonkers), store.beginRequest())
      idle()
    }
    store.publishFirst(LocationAnswer.Found(yonkers))
    idle()

    assertEquals(listOf("started", "found Yonkers, NY", "started", "found Yonkers, NY"), signals)
  }

  // As when a resumed screen's kept place is named again: a new answer to the request already
  //  answered is told, with no second start.
  @Test
  fun aSecondDifferentAnswerToTheSameRequestIsTold() {
    observeWhileStarted()
    val albany = place("Albany, New York", 42.65)
    val seattle = place("Seattle, Washington", 47.61)

    val request = store.beginRequest()
    store.publishFirst(LocationAnswer.Found(albany), request)
    idle()
    store.publishFirst(LocationAnswer.Found(seattle), request)
    idle()

    assertEquals(
      listOf("started", "found Albany, New York", "found Seattle, Washington"),
      signals,
    )
  }

  // A typed place not found again: each lookup's error is its own, so the message comes back.
  @Test
  fun aSecondFailureToTheSameRequestIsTold() {
    observeWhileStarted()

    val request = store.beginRequest()
    repeat(2) {
      store.publishFirst(
        LocationAnswer.Failed(LocationError(LocationError.Code.PLACE_NOT_FOUND, "Atlantis"), null),
        request,
      )
      idle()
    }

    assertEquals(
      listOf("started", "failed PLACE_NOT_FOUND null", "failed PLACE_NOT_FOUND null"),
      signals,
    )
  }

  // As after a rotation: a new screen is not told again of an answer that came before it.
  @Test
  fun anAnswerFromBeforeTheObserverIsNotTold() {
    store.publishFirst(
      LocationAnswer.Failed(LocationError(LocationError.Code.NO_PERMISSIONS), null),
      store.beginRequest(),
    )

    observeWhileStarted()

    assertEquals(emptyList<String>(), signals)
  }

  @Test
  fun anAnswerWhileStoppedIsToldOnceOnTheNextStart() {
    observeWhileStarted()
    moveTo(Lifecycle.State.CREATED)

    store.publishFirst(LocationAnswer.Found(yonkers), store.beginRequest())
    idle()
    assertEquals(emptyList<String>(), signals)

    moveTo(Lifecycle.State.STARTED)
    moveTo(Lifecycle.State.CREATED)
    moveTo(Lifecycle.State.STARTED)

    assertEquals(listOf("started", "found Yonkers, NY"), signals)
  }

  private fun place(name: String, latitude: Double): ZmanimLocation =
    ZmanimLocation.Builder().locationName(name).atLatitude(latitude).atLongitude(-73.76).build()
}
