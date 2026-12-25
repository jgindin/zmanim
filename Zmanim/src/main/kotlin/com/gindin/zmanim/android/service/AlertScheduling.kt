/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.service

import com.gindin.zmanim.android.location.CachedLocationUsage
import com.gindin.zmanim.android.location.LocationRequester
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.location.store.LocationStore
import com.gindin.zmanlib.location.ZmanimLocation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking
import me.tatarka.inject.annotations.Assisted
import me.tatarka.inject.annotations.Inject

/**
 * How long the alarm path waits for a request's answer: longer than the device's 30 seconds for a
 * fresh fix, leaving time to name it.
 */
val ALARM_ANSWER_TIMEOUT: Duration = 60.seconds

/**
 * Where the alarm path's wait for an answer runs, timeout included. The app's is the blocked worker
 * thread itself; a test's can keep the time.
 */
typealias AnswerWaitContext = CoroutineContext

/**
 * Turns the app's answer to "where are we?" into a run of [scheduler]. Only a location that was
 * found and is valid is scheduled from: an error, or the invalid location the app has before the
 * user has answered the permission prompt, schedules nothing.
 */
@Inject
class AlertScheduling(
  private val store: LocationStore,
  private val requester: LocationRequester,
  private val waitContext: AnswerWaitContext = EmptyCoroutineContext,
  @Assisted private val scheduler: (ZmanimLocation) -> Unit,
) {

  // Set on the service's worker thread and read on the main thread when the service is destroyed.
  @Volatile private var ownRequest = 0L

  /**
   * Runs one request and schedules from its first answer, or from that of a request begun while it
   * waits, which replaces it. Blocks the calling worker thread until then, or until
   * [ALARM_ANSWER_TIMEOUT], so that the work keeps the process alive while the device looks for a
   * fix and the place is named; the scheduler runs on that thread.
   */
  fun requestAndSchedule(cached: CachedLocationUsage) {
    requestAndSchedule(cached, ALARM_ANSWER_TIMEOUT)
  }

  internal fun requestAndSchedule(cached: CachedLocationUsage, timeout: Duration) {
    val request = requester.request(cached)
    ownRequest = request
    requester.awaitAcquisition()
    scheduleFrom(runBlocking(waitContext) { store.awaitFirstAnswer(request, timeout) })
  }

  /** Schedules from the answer the app already has, without looking for the location again. */
  fun scheduleFromCurrentAnswer() {
    scheduleFrom(store.state.value.answer)
  }

  /**
   * Stops the request this started if it is still the current one. A newer request, which someone
   * else asked for, keeps running.
   */
  fun cancel() {
    requester.cancel(ownRequest)
  }

  private fun scheduleFrom(answer: LocationAnswer?) {
    if (answer is LocationAnswer.Found && !answer.location.isInvalid) {
      scheduler(answer.location)
    }
  }
}
