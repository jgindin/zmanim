/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.Context
import android.os.Build
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.gindin.zehutyosef.settings.READER_SETTINGS_FILE
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Focus mode on a real window, which Robolectric cannot show: with it on, the reader's status and
 * navigation bars are hidden. Location is granted first, so the one-time dialog does not cover the
 * reader. Do Not Disturb is left alone, since the test has no access to it.
 */
@RunWith(AndroidJUnit4::class)
class FocusModeTest {
  @get:Rule
  val location: GrantPermissionRule =
    GrantPermissionRule.grant(android.Manifest.permission.ACCESS_COARSE_LOCATION)

  private val prefs =
    ApplicationProvider.getApplicationContext<Context>()
      .getSharedPreferences(READER_SETTINGS_FILE, Context.MODE_PRIVATE)

  @After fun focusModeOff() = prefs.edit().remove(FOCUS_MODE_KEY).commit().let {}

  @Test
  fun focusModeHidesTheSystemBars() {
    prefs.edit().putBoolean(FOCUS_MODE_KEY, true).commit()

    ActivityScenario.launch(ReaderActivity::class.java).use { scenario ->
      assertTrue("the bars are still shown", waitForBarsHidden(scenario))
    }
  }

  private fun waitForBarsHidden(scenario: ActivityScenario<ReaderActivity>): Boolean {
    val deadline = System.currentTimeMillis() + TIMEOUT_MS
    while (System.currentTimeMillis() < deadline) {
      var hidden = false
      scenario.onActivity { hidden = barsHidden(it.window.decorView) }
      if (hidden) return true
      InstrumentationRegistry.getInstrumentation().waitForIdleSync()
      Thread.sleep(POLL_MS)
    }
    return false
  }

  /**
   * Whether [decor]'s window hides its status and navigation bars. Before Android 11 the insets say
   * a bar is visible whenever it keeps its room, and the reader keeps that room while the bars are
   * hidden, so there the window's hide flags are what tell.
   */
  @Suppress("DEPRECATION") // The hide flags are the only signal before Android 11.
  private fun barsHidden(decor: View): Boolean =
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
      val flags = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
      decor.systemUiVisibility and flags == flags
    } else {
      val insets = ViewCompat.getRootWindowInsets(decor)
      insets != null &&
        !insets.isVisible(WindowInsetsCompat.Type.statusBars()) &&
        !insets.isVisible(WindowInsetsCompat.Type.navigationBars())
    }

  private companion object {
    // The key ReaderSettings keeps focus mode under; the test sets it before the reader starts.
    const val FOCUS_MODE_KEY = "focusMode_v1"
    const val TIMEOUT_MS = 10_000L
    const val POLL_MS = 200L
  }
}
