/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location.store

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
data class LocationSnapshot(val answer: LocationAnswer?, val request: Long, val answered: Boolean)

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

  /** The current request's answer: a named location, a typed place found, or an error. */
  fun publishFirst(answer: LocationAnswer) {
    snapshot.update { it.copy(answer = answer, answered = true) }
  }

  /**
   * Publishes an answer already in hand, such as the one a screen kept, as a request of its own
   * answered at once. Does nothing while a request waits for its first answer, which is newer.
   * Returns whether it published.
   */
  fun publishKnown(answer: LocationAnswer): Boolean {
    var published = false
    snapshot.update {
      published = !it.isWaiting()
      if (published) it.copy(answer = answer, request = it.request + 1, answered = true) else it
    }
    return published
  }

  /**
   * Begins a request for a location already in hand that is still to be named. Does nothing while a
   * request waits for its first answer, which is newer. Returns the request's number, or null.
   */
  fun beginRequestUnlessWaiting(): Long? {
    var begun: Long? = null
    snapshot.update {
      begun = if (it.isWaiting()) null else it.request + 1
      if (begun != null) it.copy(request = it.request + 1, answered = false) else it
    }
    return begun
  }

  private fun LocationSnapshot.isWaiting(): Boolean = request > 0 && !answered

  /**
   * Waits for the first answer to [request], or to any request begun after it, since a newer
   * request replaces the one being waited for. Returns null when none comes within [timeout].
   */
  suspend fun awaitFirstAnswer(request: Long, timeout: Duration): LocationAnswer? =
    withTimeoutOrNull(timeout) { snapshot.first { it.request >= request && it.answered }.answer }
}
