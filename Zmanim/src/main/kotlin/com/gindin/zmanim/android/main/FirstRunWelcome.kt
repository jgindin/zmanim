/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.app.Activity
import androidx.appcompat.app.AlertDialog
import com.gindin.zmanim.android.R

/**
 * Greets the user on the first run after a fresh install, in the kind of dialog the upgrade notes
 * use. It comes before every other question: the main screen starts no location work while it is
 * up, so the location question, which the permission questions follow, waits for [onDismissed].
 */
class FirstRunWelcome(private val activity: Activity, private val onDismissed: Runnable) {

  private var dialog: AlertDialog? = null

  val isShowing: Boolean
    get() = dialog?.isShowing == true

  fun show() {
    dialog =
      AlertDialog.Builder(activity)
        .setTitle(R.string.welcome_title)
        .setMessage(R.string.welcome_message)
        .setPositiveButton(android.R.string.ok, null)
        // Back or a tap outside dismisses it too, and the screen goes on the same way.
        .setOnDismissListener { onDismissed.run() }
        .create()
        .also { it.show() }
  }

  /**
   * Takes the welcome down with a screen that is going away, without starting what waits for it.
   */
  fun dismissWithScreen() {
    dialog?.setOnDismissListener(null)
    dialog?.dismiss()
  }
}
