/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.location.CachedLocationUsage
import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanim.android.location.LocationRequester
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
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime
import org.junit.Assert.assertEquals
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

  @Test
  fun withNoAnswerItSchedulesNothingAndReturnsAfterTheTimeout() {
    anAcquirer()

    val waited = measureTime {
      alertScheduling.requestAndSchedule(CachedLocationUsage.PREFER, SHORT_TIMEOUT)
    }

    assertEquals(emptyList<ZmanimLocation>(), scheduled)
    assertTrue("waited $waited", waited in SHORT_TIMEOUT..<LONG_TIMEOUT)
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

  /** The user refreshes while the periodic check waits for its fix. */
  @Test
  fun aRefreshWhileWaitingIsScheduledFromOnceWithTheRefreshsLocation() {
    val waiting = CountDownLatch(1)
    anAcquirer { waiting.countDown() }
    val check = thread {
      alertScheduling.requestAndSchedule(CachedLocationUsage.PREFER, LONG_TIMEOUT)
    }
    assertTrue(waiting.await(LONG_TIMEOUT.inWholeMilliseconds, TimeUnit.MILLISECONDS))

    anAcquirer { store.publishFirst(LocationAnswer.Found(seattle)) }
    requester.request(CachedLocationUsage.PREFER)
    check.join(LONG_TIMEOUT.inWholeMilliseconds)

    assertEquals(false, check.isAlive)
    assertEquals(listOf(seattle), scheduled)
  }

  /** The first request's lookup comes back after the refresh began; it answers neither. */
  @Test
  fun aLateAnswerToTheReplacedRequestIsNotScheduledFrom() {
    val waiting = CountDownLatch(1)
    anAcquirer { waiting.countDown() }
    val check = thread {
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
    val SHORT_TIMEOUT = 200.milliseconds
    val LONG_TIMEOUT = 10.seconds
  }
}
