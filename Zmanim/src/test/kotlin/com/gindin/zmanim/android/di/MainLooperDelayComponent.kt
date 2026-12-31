/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.di

import android.app.Application
import android.os.Handler
import android.os.Looper
import com.gindin.zmanim.android.messageDisplay.ShowDelay
import me.tatarka.inject.annotations.Component
import me.tatarka.inject.annotations.Provides

/**
 * The app's graph with the "determining location" dialog's delay kept on the main looper, whose
 * time a Robolectric test moves on itself, in place of a timer thread's.
 */
@AppScope
@Component
abstract class MainLooperDelayComponent(application: Application) : AppComponent(application) {

  @Provides override fun showDelay(): ShowDelay = MainLooperShowDelay()
}

/** Runs each action on the main thread once the main looper's time has moved past the delay. */
class MainLooperShowDelay : ShowDelay {

  private val handler = Handler(Looper.getMainLooper())

  override fun schedule(delayMillis: Long, action: Runnable): Runnable {
    handler.postDelayed(action, delayMillis)
    return Runnable { handler.removeCallbacks(action) }
  }
}
