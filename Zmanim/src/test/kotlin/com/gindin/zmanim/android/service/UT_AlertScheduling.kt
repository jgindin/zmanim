/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.location.CachedLocationUsage
import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanim.android.location.LocationHandovers
import com.gindin.zmanim.android.location.LocationRequester
import com.gindin.zmanim.android.location.acquirers.AcquiredLocationRouter
import com.gindin.zmanim.android.location.acquirers.LocationAcquirer
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.location.store.LocationStore
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import com.gindin.zmanlib.location.ZmanimLocation
import java.util.ArrayDeque
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [AlertScheduling] with the app's real store and requester, and stand-in acquirers that answer as
 * each test needs: it runs one request and schedules from its first usable answer.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24])
class UT_AlertScheduling {

  private val store = LocationStore()

  private val acquirers = ArrayDeque<LocationAcquirer>()

  private val requester =
    LocationRequester(
      ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences(ZmanimPrefs.LOCATION_MANAGEMENT.name, Context.MODE_PRIVATE),
      store,
    ) {
      acquirers.removeFirst()
    }

  private val scheduled = Collections.synchronizedList(mutableListOf<ZmanimLocation>())

  private val schedulingThreads = Collections.synchronizedList(mutableListOf<Thread>())

  private val alertScheduling =
    AlertScheduling(store, requester) { location ->
      scheduled += location
      schedulingThreads += Thread.currentThread()
    }

  private val albany = place("Albany, New York", 42.65)

  private val seattle = place("Seattle, Washington", 47.62)

  private val checks = Collections.synchronizedList(mutableListOf<Thread>())

  /** Runs [check] on a thread of its own, as the service's worker thread runs it. */
  private fun aCheck(check: () -> Unit): Thread = thread(block = check).also { checks += it }

  /**
   * A check still waiting when its test ends, which failed, is stopped, so it fails no other test.
   */
  @After
  fun stopTheChecksStillWaiting() {
    for (check in checks.filter { it.isAlive }) {
      check.interrupt()
      check.join(LONG_TIMEOUT.inWholeMilliseconds)
      assertFalse(check.isAlive)
    }
  }

  /** An acquirer that runs [onAcquire] when it is asked for the location. */
  private fun anAcquirer(onAcquire: () -> Unit = {}): LocationAcquirer {
    val acquirer = Mockito.mock(LocationAcquirer::class.java)
    Mockito.doAnswer {
        onAcquire()
        null
      }
      .`when`(acquirer)
      .acquire(Mockito.any())
    acquirers.addLast(acquirer)
    return acquirer
  }

  @Test
  fun aFoundLocationIsScheduledFromOnce() {
    anAcquirer { store.publishFirst(LocationAnswer.Found(albany)) }

    alertScheduling.requestAndSchedule(CachedLocationUsage.PREFER)

    assertEquals(listOf(albany), scheduled)
  }

  /** Location permission revoked or never granted is a failure with no location. */
  @Test
  fun aFailureSchedulesNothing() {
    anAcquirer { store.publishFirst(LocationAnswer.Failed(NO_PERMISSIONS, null)) }

    alertScheduling.requestAndSchedule(CachedLocationUsage.PREFER)

    assertEquals(emptyList<ZmanimLocation>(), scheduled)
  }

  /** As the app has before the user has answered the permission prompt. */
  @Test
  fun anInvalidLocationSchedulesNothing() {
    val invalid = ZmanimLocation.Builder().invalidLocation()
    anAcquirer { store.publishFirst(LocationAnswer.Found(invalid)) }

    alertScheduling.requestAndSchedule(CachedLocationUsage.PREFER)

    assertEquals(emptyList<ZmanimLocation>(), scheduled)
  }

  /** The wait keeps the test's time, so the whole timeout passes at once. */
  @Test
  fun withNoAnswerItSchedulesNothingAndReturnsAfterTheTimeout() {
    val time = TestCoroutineScheduler()
    val alertScheduling =
      AlertScheduling(store, requester, StandardTestDispatcher(time)) { scheduled += it }
    anAcquirer()

    val check = aCheck { alertScheduling.requestAndSchedule(CachedLocationUsage.PREFER) }
    // The wait starts on the check's thread; run it, timeout and all, once it has.
    val giveUpAt = System.nanoTime() + LONG_TIMEOUT.inWholeNanoseconds
    while (check.isAlive && System.nanoTime() < giveUpAt) {
      time.advanceUntilIdle()
      check.join(POLL_MILLIS)
    }

    assertFalse(check.isAlive)
    assertEquals(emptyList<ZmanimLocation>(), scheduled)
    // A minute: longer than the device's 30 seconds for a fresh fix, leaving time to name it.
    assertEquals(60_000L, time.currentTime)
  }

  @Test
  fun theRequestIsForTheCachedUsageAskedFor() {
    val acquirer = anAcquirer { store.publishFirst(LocationAnswer.Found(albany)) }

    alertScheduling.requestAndSchedule(CachedLocationUsage.NEVER)

    Mockito.verify(acquirer).acquire(CachedLocationUsage.NEVER)
  }

  /** Not through anything that hands the answer to another thread, such as the main one. */
  @Test
  fun theSchedulerRunsOnTheThreadThatAsked() {
    anAcquirer { thread { store.publishFirst(LocationAnswer.Found(albany)) } }

    alertScheduling.requestAndSchedule(CachedLocationUsage.PREFER, LONG_TIMEOUT)

    assertEquals(listOf(Thread.currentThread()), schedulingThreads)
  }

  /**
   * The main screen comes back while the periodic check waits for its fix. The screen's refresh is
   * work for the service, which runs one piece of work at a time, so it waits behind the check. The
   * place the screen kept is all that reaches the router during the wait: a named one goes no
   * further than the store, one still to be named is not sent to be named, and the check schedules
   * from its own answer.
   */
  @Test
  fun aResumedScreensKeptPlaceWhileWaitingLeavesTheCheckToItsOwnAnswer() {
    val router = AcquiredLocationRouter(ApplicationProvider.getApplicationContext(), store)
    val waiting = CountDownLatch(1)
    anAcquirer { waiting.countDown() }
    val check = aCheck {
      alertScheduling.requestAndSchedule(CachedLocationUsage.PREFER, LONG_TIMEOUT)
    }
    assertTrue(waiting.await(LONG_TIMEOUT.inWholeMilliseconds, TimeUnit.MILLISECONDS))
    val request = store.state.value.request
    LocationHandovers.drainIntents()

    router.known(albany)
    router.known(ZmanimLocation.Builder().atLatitude(42.65).atLongitude(-73.76).build())
    val lookupsDuringTheWait = LocationHandovers.drainPlaceLookups()
    store.publishFirst(LocationAnswer.Found(seattle), request)
    check.join(LONG_TIMEOUT.inWholeMilliseconds)

    assertFalse(check.isAlive)
    assertEquals(emptyList<LocationHandovers.PlaceLookup>(), lookupsDuringTheWait)
    assertEquals(listOf(seattle), scheduled)
  }

  /** The first request's lookup comes back after the refresh began; it answers neither. */
  @Test
  fun aLateAnswerToTheReplacedRequestIsNotScheduledFrom() {
    val waiting = CountDownLatch(1)
    anAcquirer { waiting.countDown() }
    val check = aCheck {
      alertScheduling.requestAndSchedule(CachedLocationUsage.PREFER, LONG_TIMEOUT)
    }
    assertTrue(waiting.await(LONG_TIMEOUT.inWholeMilliseconds, TimeUnit.MILLISECONDS))
    val replaced = store.state.value.request

    anAcquirer()
    requester.request(CachedLocationUsage.PREFER)
    store.publishFirst(LocationAnswer.Found(albany), replaced)
    store.publishFirst(LocationAnswer.Found(seattle), replaced + 1)
    check.join(LONG_TIMEOUT.inWholeMilliseconds)

    assertEquals(listOf(seattle), scheduled)
  }

  @Test
  fun cancellingStopsTheRequestItStarted() {
    val acquirer = anAcquirer { store.publishFirst(LocationAnswer.Found(albany)) }
    alertScheduling.requestAndSchedule(CachedLocationUsage.PREFER)

    alertScheduling.cancel()

    Mockito.verify(acquirer).cancel()
  }

  @Test
  fun cancellingLeavesANewerRequestRunning() {
    anAcquirer { store.publishFirst(LocationAnswer.Found(albany)) }
    alertScheduling.requestAndSchedule(CachedLocationUsage.PREFER)
    val newer = anAcquirer()
    requester.request(CachedLocationUsage.PREFER)

    alertScheduling.cancel()

    Mockito.verify(newer, Mockito.never()).cancel()
  }

  @Test
  fun theCurrentAnswerIsScheduledFromWithoutAskingAgain() {
    store.publishKnown(LocationAnswer.Found(albany))
    val request = store.state.value.request

    alertScheduling.scheduleFromCurrentAnswer()

    assertEquals(listOf(albany), scheduled)
    assertEquals(request, store.state.value.request)
  }

  @Test
  fun aCurrentFailureSchedulesNothing() {
    store.publishKnown(LocationAnswer.Failed(NO_PERMISSIONS, albany))

    alertScheduling.scheduleFromCurrentAnswer()

    assertEquals(emptyList<ZmanimLocation>(), scheduled)
  }

  private fun place(name: String, latitude: Double): ZmanimLocation =
    ZmanimLocation.Builder().locationName(name).atLatitude(latitude).atLongitude(-73.76).build()

  private companion object {
    val NO_PERMISSIONS = LocationError(LocationError.Code.NO_PERMISSIONS)
    val LONG_TIMEOUT = 10.seconds
    const val POLL_MILLIS = 10L
  }
}
