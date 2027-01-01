/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.focus

import android.content.SharedPreferences

private const val ACTIVE_KEY = "active"

/**
 * Turns [dnd] on while the reader is shown with focus mode on, and off again when it is not.
 * Whether it is on is kept in [state], so a Do Not Disturb left on when Android stopped the app
 * mid-prayer is turned off the next time the reader is shown without focus mode.
 */
internal class FocusController(
  private val dnd: DoNotDisturb,
  private val state: SharedPreferences,
) {
  /** The reader is shown, with focus mode [on] or off. Without access, only the bars hide. */
  fun shown(on: Boolean) {
    if (on && dnd.hasAccess) {
      dnd.turnOn()
      state.edit().putBoolean(ACTIVE_KEY, true).apply()
    } else {
      hidden()
    }
  }

  /** The reader is no longer shown. */
  fun hidden() {
    if (state.getBoolean(ACTIVE_KEY, false)) {
      dnd.turnOff()
      state.edit().putBoolean(ACTIVE_KEY, false).apply()
    }
  }
}
