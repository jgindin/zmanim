/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location.acquirers

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanim.android.location.LocationHandovers
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.location.store.LocationSnapshot
import com.gindin.zmanim.android.location.store.LocationStore
import com.gindin.zmanlib.location.ZmanimLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Sending to the place namer is read through the started-service intents, recorded below API 26.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24])
class UT_AcquiredLocationRouter {

  private val store = LocationStore()

  private val router =
    AcquiredLocationRouter(ApplicationProvider.getApplicationContext<Application>(), store)

  private val fix =
    ZmanimLocation.Builder().fromProvider("fused").atLatitude(42.65).atLongitude(-73.76).build()

  @Before
  fun forgetEarlierWork() {
    LocationHandovers.drainIntents()
  }

  @Test
  fun aNamedLocationIsTheAnswer() {
    val named = ZmanimLocation.Builder().from(fix).locationName("Albany, New York").build()

    router.acquired(named)

    assertEquals(LocationAnswer.Found(named), store.state.value.answer)
    assertTrue(LocationHandovers.drainPlaceLookups().isEmpty())
  }

  @Test
  fun aLocationWithoutANameIsSentToThePlaceNamer() {
    router.acquired(fix)

    val lookup = LocationHandovers.drainPlaceLookups().single()
    assertEquals("RESOLVE_PLACE", lookup.action)
    assertEquals(42.65, lookup.location.latitude, 1e-9)
    assertFalse(store.state.value.answered)
  }

  @Test
  fun aLocationWithoutANameIsSentToBeNamedForTheCurrentRequest() {
    store.beginRequest()
    val current = store.beginRequest()

    router.acquired(fix)

    assertEquals(current, LocationHandovers.drainPlaceLookups().single().request)
  }

  @Test
  fun aNamedLocationAlreadyInHandIsTheAnswerToARequestOfItsOwn() {
    val named = ZmanimLocation.Builder().from(fix).locationName("Albany, New York").build()

    router.known(named)

    assertEquals(LocationSnapshot(LocationAnswer.Found(named), 1, true), store.state.value)
    assertTrue(LocationHandovers.drainPlaceLookups().isEmpty())
  }

  /**
   * A typed place that was not found is kept by the screen and sent again on each resume. No
   * request begins for it, so the screen does not show that it is looking for the location.
   */
  @Test
  fun aLocationAlreadyInHandStillToBeNamedIsSentToBeNamedWithoutANewRequest() {
    val typed =
      ZmanimLocation.Builder().locationName("Nowhereville").userName("Nowhereville").build()
    store.beginRequest()
    store.publishFirst(
      LocationAnswer.Failed(
        LocationError(LocationError.Code.PLACE_NOT_FOUND, "Nowhereville"),
        typed,
      )
    )
    val answered = store.state.value

    router.known(typed)

    val lookup = LocationHandovers.drainPlaceLookups().single()
    assertEquals("RESOLVE_PLACE", lookup.action)
    assertEquals(answered.request, lookup.request)
    assertEquals(answered, store.state.value)
  }

  /** The answer the waiting request asked for is on its way, and is newer. */
  @Test
  fun aLocationAlreadyInHandIsDroppedWhileARequestIsWaiting() {
    val named = ZmanimLocation.Builder().from(fix).locationName("Albany, New York").build()
    store.beginRequest()
    val waiting = store.state.value

    router.known(named)
    router.known(fix)

    assertEquals(waiting, store.state.value)
    assertTrue(LocationHandovers.drainPlaceLookups().isEmpty())
  }

  @Test
  fun anErrorIsTheAnswer() {
    val error = LocationError(LocationError.Code.NO_PERMISSIONS)

    router.notAcquired(error, fix)

    assertEquals(LocationAnswer.Failed(error, fix), store.state.value.answer)
  }

  /**
   * Quick resumes send one lookup for a kept place, not one each, while it waits for its answer.
   */
  @Test
  fun aLocationStillToBeNamedIsNotSentAgainWhileItsLookupHasNoAnswer() {
    val typed = typedPlaceNotFound()

    router.known(typed)
    router.known(typed)

    assertEquals(1, LocationHandovers.drainPlaceLookups().size)
  }

  @Test
  fun aLocationStillToBeNamedIsSentAgainOnceItsLookupHasAnswered() {
    val typed = typedPlaceNotFound()
    router.known(typed)
    store.publishFirst(LocationAnswer.Failed(notFound(), typed))

    router.known(typed)

    assertEquals(2, LocationHandovers.drainPlaceLookups().size)
  }

  /**
   * A kept place whose lookup names it as the place the store already holds leaves the store as it
   * was, so the lookup still counts as unanswered: the next resume sends no second lookup and
   * begins no request, so the screen does not show that it is looking for the location.
   */
  @Test
  fun aLocationNamedAsTheAnswerAlreadyHeldIsNotSentAgain() {
    val named = ZmanimLocation.Builder().from(fix).locationName("Albany, New York").build()
    store.publishFirst(LocationAnswer.Found(named), store.beginRequest())
    router.known(fix)
    val lookup = LocationHandovers.drainPlaceLookups().single()
    val sameAnswer = LocationAnswer.Found(ZmanimLocation.Builder().from(named).build())
    store.publishFirst(sameAnswer, lookup.request)
    val answered = store.state.value

    router.known(fix)

    assertTrue(LocationHandovers.drainPlaceLookups().isEmpty())
    assertEquals(answered, store.state.value)
  }

  /**
   * After the process was killed, the store has begun no request, and the place the screen kept is
   * named as the answer to request 0, which then is answered and not waiting.
   */
  @Test
  fun aLocationStillToBeNamedKeptFromAnEarlierProcessIsNamedForRequestZero() {
    val typed =
      ZmanimLocation.Builder().locationName("Nowhereville").userName("Nowhereville").build()

    router.known(typed)
    val lookup = LocationHandovers.drainPlaceLookups().single()
    val answer = LocationAnswer.Failed(notFound(), typed)
    store.publishFirst(answer, lookup.request)

    assertEquals(0L, lookup.request)
    assertEquals(LocationSnapshot(answer, request = 0, answered = true), store.state.value)
    assertFalse(store.state.value.waiting)
  }

  // A typed place the place namer did not find: the current request's answer, and what the screen
  //  keeps.
  private fun typedPlaceNotFound(): ZmanimLocation {
    val typed =
      ZmanimLocation.Builder().locationName("Nowhereville").userName("Nowhereville").build()
    store.beginRequest()
    store.publishFirst(LocationAnswer.Failed(notFound(), typed))
    return typed
  }

  private fun notFound() = LocationError(LocationError.Code.PLACE_NOT_FOUND, "Nowhereville")
}
