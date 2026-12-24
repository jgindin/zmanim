/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.service

import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.location.store.LocationStore
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking

/**
 * Blocks a worker thread until a location request has its first answer, so that the service doing
 * the work keeps the process alive until the place is named. Java cannot wait on a suspending call
 * itself.
 */
object FirstAnswerWait {

  /** Longer than the device's 30 seconds for a fresh fix, leaving time to name it. */
  private val TIMEOUT = 60.seconds

  @JvmStatic
  fun block(store: LocationStore, request: Long): LocationAnswer? = runBlocking {
    store.awaitFirstAnswer(request, TIMEOUT)
  }
}
