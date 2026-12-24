/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch

/** Hands the main screen's state to its observer while the screen is started. */
object MainScreenBinding {

  // Java cannot call repeatOnLifecycle, a suspending function, so this does it for the activity.
  @JvmStatic
  fun observe(
    activity: ComponentActivity,
    viewModel: MainScreenViewModel,
    observer: MainScreenStateObserver,
  ) {
    activity.lifecycleScope.launch {
      activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.state.collect(observer::render)
      }
    }
  }
}
