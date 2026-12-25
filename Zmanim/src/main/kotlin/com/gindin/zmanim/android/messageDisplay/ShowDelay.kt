/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.messageDisplay

import java.util.Timer
import kotlin.concurrent.timerTask

/**
 * Runs an action once, after a delay. [DeterminingLocation] waits this way before it shows, so that
 * a quick answer does not flash it; the action itself hands its work to the main thread.
 */
fun interface ShowDelay {

  /** Runs [action] once after [delayMillis]; the returned [Runnable] stops it if it has not run. */
  fun schedule(delayMillis: Long, action: Runnable): Runnable
}

/** The [ShowDelay] that runs each action on a [Timer] thread of its own, which ends with it. */
class TimerShowDelay : ShowDelay {

  override fun schedule(delayMillis: Long, action: Runnable): Runnable {
    val timer = Timer()
    timer.schedule(
      timerTask {
        timer.cancel()
        action.run()
      },
      delayMillis,
    )
    return Runnable { timer.cancel() }
  }
}
