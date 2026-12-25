/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location.store

import app.cash.turbine.test
import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanlib.location.ZmanimLocation
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UT_LocationStore {

  private val store = LocationStore()

  private val albany = place("Albany, New York", 42.65)

  private val seattle = place("Seattle, Washington", 47.62)

  @Test
  fun startsWithNoRequestAndNoAnswer() {
    assertEquals(LocationSnapshot(answer = null, request = 0, answered = false), store.state.value)
  }

  @Test
  fun beginningARequestCountsItAndMarksItUnanswered() = runTest {
    store.state.test {
      awaitItem()

      store.publishFirst(LocationAnswer.Found(albany))
      assertTrue(awaitItem().answered)

      val request = store.beginRequest()
      val begun = awaitItem()
      assertEquals(1L, request)
      assertEquals(request, begun.request)
      assertFalse(begun.answered)

      assertEquals(2L, store.beginRequest())
      assertEquals(2L, awaitItem().request)
    }
  }

  @Test
  fun theFirstAnswerIsKeptAndMarksTheRequestAnswered() = runTest {
    val request = store.beginRequest()
    val failed = LocationAnswer.Failed(LocationError(LocationError.Code.NO_PERMISSIONS), albany)

    store.state.test {
      awaitItem()
      store.publishFirst(failed)

      assertEquals(
        LocationSnapshot(answer = failed, request = request, answered = true),
        awaitItem(),
      )
    }
  }

  @Test
  fun awaitingARequestReturnsItsFirstAnswer() = runTest {
    val request = store.beginRequest()
    val answer = async { store.awaitFirstAnswer(request, TIMEOUT) }
    runCurrent()

    store.publishFirst(LocationAnswer.Found(albany))

    assertEquals(LocationAnswer.Found(albany), answer.await())
  }

  @Test
  fun anEarlierRequestsAnswerDoesNotAnswerALaterOne() = runTest {
    store.beginRequest()
    store.publishFirst(LocationAnswer.Found(albany))
    val request = store.beginRequest()
    val answer = async { store.awaitFirstAnswer(request, TIMEOUT) }
    runCurrent()

    store.publishFirst(LocationAnswer.Found(seattle))

    assertEquals(LocationAnswer.Found(seattle), answer.await())
  }

  @Test
  fun aNewRequestWhileWaitingIsAnsweredInstead() = runTest {
    val first = store.beginRequest()
    val answer = async { store.awaitFirstAnswer(first, TIMEOUT) }
    runCurrent()

    store.beginRequest()
    runCurrent()
    store.publishFirst(LocationAnswer.Found(seattle))

    assertEquals(LocationAnswer.Found(seattle), answer.await())
  }

  @Test
  fun withNoAnswerTheWaitEndsEmptyAfterTheTimeout() = runTest {
    val request = store.beginRequest()

    assertNull(store.awaitFirstAnswer(request, TIMEOUT))
    assertEquals(TIMEOUT.inWholeMilliseconds, testScheduler.currentTime)
  }

  @Test
  fun anAnswerForTheCurrentRequestIsItsFirstAnswer() {
    store.beginRequest()
    val request = store.beginRequest()

    store.publishFirst(LocationAnswer.Found(albany), request)

    assertEquals(
      LocationSnapshot(answer = LocationAnswer.Found(albany), request = 2, answered = true),
      store.state.value,
    )
  }

  /** A place lookup sent for a request that a newer one has replaced is too late to answer it. */
  @Test
  fun anAnswerForAnEarlierRequestIsDropped() = runTest {
    val first = store.beginRequest()
    val second = store.beginRequest()
    val waiting = store.state.value
    val answer = async { store.awaitFirstAnswer(second, TIMEOUT) }
    runCurrent()

    store.publishFirst(LocationAnswer.Found(albany), first)
    runCurrent()

    assertEquals(waiting, store.state.value)
    assertNull(answer.await())
  }

  @Test
  fun aKnownAnswerIsARequestOfItsOwnAnsweredAtOnce() {
    store.beginRequest()
    store.publishFirst(LocationAnswer.Found(albany))

    assertTrue(store.publishKnown(LocationAnswer.Found(seattle)))

    assertEquals(
      LocationSnapshot(answer = LocationAnswer.Found(seattle), request = 2, answered = true),
      store.state.value,
    )
  }

  @Test
  fun aKnownAnswerIsPublishedBeforeAnyRequestHasBegun() {
    assertTrue(store.publishKnown(LocationAnswer.Found(albany)))

    assertEquals(
      LocationSnapshot(answer = LocationAnswer.Found(albany), request = 1, answered = true),
      store.state.value,
    )
  }

  @Test
  fun aKnownAnswerLeavesARequestThatIsWaitingAlone() = runTest {
    val request = store.beginRequest()
    val waiting = store.state.value
    val answer = async { store.awaitFirstAnswer(request, TIMEOUT) }
    runCurrent()

    assertFalse(store.publishKnown(LocationAnswer.Found(albany)))
    assertEquals(waiting, store.state.value)

    store.publishFirst(LocationAnswer.Found(seattle))
    assertEquals(LocationAnswer.Found(seattle), answer.await())
  }

  /** The on-device tests forget the store between tests, so no test sees another's location. */
  @Test
  fun forgettingDropsTheAnswerAndLeavesNoRequestWaiting() {
    store.beginRequest()
    store.publishFirst(LocationAnswer.Found(albany))
    store.beginRequest()

    store.forget()

    assertNull(store.state.value.answer)
    assertFalse(store.state.value.waiting)
  }

  /**
   * Work an earlier test left running still holds its request numbers. After the store is
   * forgotten, its late answer must not answer the next test's request, and its wait must end.
   */
  @Test
  fun forgettingEndsEveryEarlierRequestForGood() = runTest {
    val earlier = store.beginRequest()
    val earlierWait = async { store.awaitFirstAnswer(earlier, TIMEOUT) }
    runCurrent()

    store.forget()

    assertNull(earlierWait.await())
    assertEquals(0L, testScheduler.currentTime)

    val next = store.beginRequest()
    assertTrue(next > earlier)
    store.publishFirst(LocationAnswer.Found(albany), earlier)
    assertTrue(store.state.value.waiting)
    assertNull(store.state.value.answer)
  }

  private fun place(name: String, latitude: Double): ZmanimLocation =
    ZmanimLocation.Builder().locationName(name).atLatitude(latitude).atLongitude(-73.76).build()

  private companion object {
    val TIMEOUT = 60.seconds
  }
}
