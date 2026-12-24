/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location.store

import com.gindin.eventBus.EventBus
import com.gindin.zmanim.android.location.LocationAcquiredEvent
import com.gindin.zmanim.android.location.RequestLocationUpdateEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Tells the event bus what happens in the [LocationStore], for the main screen and the alarm path,
 * which still listen to the bus: a [RequestLocationUpdateEvent] when a request begins, and a
 * [LocationAcquiredEvent] for each answer. Temporary: it goes when those read the store themselves.
 */
class LocationStoreBusBridge
@JvmOverloads
constructor(
  private val store: LocationStore,
  private val bus: EventBus,
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {

  fun start() {
    var previous = store.state.value
    scope.launch {
      store.state.collect { snapshot ->
        forward(previous, snapshot)
        previous = snapshot
      }
    }
  }

  // The flow keeps only the latest snapshot, so a request that began and was answered between two
  //  collections shows up as one change; both events are fired for it, in order.
  private fun forward(previous: LocationSnapshot, snapshot: LocationSnapshot) {
    if (snapshot.request > previous.request) {
      bus.fire(RequestLocationUpdateEvent())
    }

    val answer = snapshot.answer
    val isNewAnswer =
      !previous.answered || snapshot.request != previous.request || answer != previous.answer
    if (snapshot.answered && answer != null && isNewAnswer) {
      bus.fire(eventFor(answer))
    }
  }

  private fun eventFor(answer: LocationAnswer): LocationAcquiredEvent =
    when (answer) {
      is LocationAnswer.Found -> LocationAcquiredEvent(answer.location)
      is LocationAnswer.Failed -> LocationAcquiredEvent(answer.error, answer.lastKnown)
    }
}
