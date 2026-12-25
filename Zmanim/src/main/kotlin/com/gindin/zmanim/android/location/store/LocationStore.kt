/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location.store

import androidx.annotation.VisibleForTesting
import com.gindin.zmanim.android.di.AppScope
import kotlin.time.Duration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.withTimeoutOrNull
import me.tatarka.inject.annotations.Inject

/**
 * The location as the app knows it.
 *
 * @property answer the latest answer, kept while a new request runs; null before the first one.
 * @property request how many requests have begun.
 * @property answered whether the latest request has had its first answer.
 */
data class LocationSnapshot(val answer: LocationAnswer?, val request: Long, val answered: Boolean) {

  /** Whether a request has begun and waits for its first answer. */
  val waiting: Boolean
    get() = request > 0 && !answered
}

/**
 * Holds the app's one answer to "where are we?". Whoever asks for the location begins a request;
 * whoever finds it publishes the answer; anyone can watch [state] or wait for an answer.
 */
@AppScope
@Inject
class LocationStore {

  private val snapshot = MutableStateFlow(LocationSnapshot(null, request = 0, answered = false))

  val state: StateFlow<LocationSnapshot> = snapshot.asStateFlow()

  /** Marks a new request as running and returns its number. */
  fun beginRequest(): Long =
    snapshot.updateAndGet { it.copy(request = it.request + 1, answered = false) }.request

  /**
   * An answer to [request]: a named location, a typed place found, or an error. A later answer to
   * the current request replaces the one it has, as when a resumed screen's kept place is named
   * again. An answer to a request that a newer one has replaced is dropped. With no [request], the
   * answer is the current request's.
   */
  @JvmOverloads
  fun publishFirst(answer: LocationAnswer, request: Long? = null) {
    snapshot.update {
      if (request == null || request == it.request) it.copy(answer = answer, answered = true)
      else it
    }
  }

  /**
   * Publishes an answer already in hand, such as the one a screen kept, as a request of its own
   * answered at once. Does nothing while a request waits for its first answer, which is newer.
   * Returns whether it published.
   */
  fun publishKnown(answer: LocationAnswer): Boolean {
    var published = false
    snapshot.update {
      published = !it.waiting
      if (published) it.copy(answer = answer, request = it.request + 1, answered = true) else it
    }
    return published
  }

  /**
   * Waits for the first answer to [request], or to any request begun after it, since a newer
   * request replaces the one being waited for. Returns null when none comes within [timeout].
   */
  suspend fun awaitFirstAnswer(request: Long, timeout: Duration): LocationAnswer? =
    withTimeoutOrNull(timeout) { snapshot.first { it.request >= request && it.answered }.answer }

  /**
   * Forgets the answer and ends every request begun so far, with none waiting, as in a newly
   * started process. The store lives as long as the process, so the on-device tests, which wipe the
   * app's data between tests in one process, call this to keep one test's location out of the next.
   * The request count goes on rather than starting again: work an earlier test left running still
   * holds its request numbers, and a number used again would let its late answer, or its cancel,
   * reach the next test's request. Anyone waiting for an earlier request's answer is given none.
   */
  @VisibleForTesting
  fun forget() {
    snapshot.update { LocationSnapshot(answer = null, request = it.request + 1, answered = true) }
  }
}
