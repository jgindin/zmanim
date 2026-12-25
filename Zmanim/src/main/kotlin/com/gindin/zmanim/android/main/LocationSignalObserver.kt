/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.location.store.LocationSnapshot
import com.gindin.zmanim.android.location.store.LocationStore
import kotlinx.coroutines.launch
import me.tatarka.inject.annotations.Inject

/**
 * Turns the [LocationStore]'s snapshots into [LocationSignals] for one screen: each request's start
 * once, and each new answer to it, counted from the snapshot the store holds when this is made. A
 * request can have a second answer, as when a resumed screen's kept place is named again. A screen
 * made again, as after a rotation, is not told again of an answer it did not ask for, and an answer
 * that comes while the screen is stopped is told when it starts again.
 */
@Inject
class LocationSignalObserver(private val store: LocationStore) {

  private var seen = store.state.value

  /** Tells [signals] what happens in the store while [owner] is started. */
  fun observe(owner: LifecycleOwner, signals: LocationSignals) {
    owner.lifecycleScope.launch {
      owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
        store.state.collect { snapshot -> tell(snapshot, signals) }
      }
    }
  }

  // The flow keeps only the latest snapshot, so a request that began and was answered between two
  //  collections shows up as one change; both signals are given for it, in order.
  private fun tell(snapshot: LocationSnapshot, signals: LocationSignals) {
    val previous = seen
    seen = snapshot

    if (snapshot.request > previous.request) {
      signals.requestStarted()
    }

    val answer = snapshot.answer
    val isNewAnswer =
      !previous.answered || snapshot.request != previous.request || answer != previous.answer
    if (snapshot.answered && answer != null && isNewAnswer) {
      when (answer) {
        is LocationAnswer.Found -> signals.found(answer.location)
        is LocationAnswer.Failed -> signals.failed(answer.error, answer.lastKnown)
      }
    }
  }
}
