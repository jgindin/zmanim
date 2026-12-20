/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import com.gindin.zehutyosef.settings.READER_SETTINGS_FILE
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * A note opens every time it is tapped, in focus mode with animations off. Focus mode hides the
 * reader's bars and a sheet's window shows them again as it opens, which Robolectric cannot show;
 * with animations off the sheet's slide ends at once, and a change in its height at that moment
 * left it settled hidden, so the next taps did nothing. The taps are real input through
 * UiAutomator: the Compose test rule drives frames from its own clock, under which the slide does
 * not end the same way. An open note also keeps the reader's bars hidden: a sheet's window showing
 * them would resize the reader behind it and move its text. Focus mode, the animation scale and
 * Android's record of having shown its "Viewing full screen" message are set before the reader
 * starts and put back afterwards. Location is granted first, so the one-time dialog does not cover
 * the reader.
 */
@RunWith(AndroidJUnit4::class)
class NoteSheetTest {
  private val prefs =
    ApplicationProvider.getApplicationContext<Context>()
      .getSharedPreferences(READER_SETTINGS_FILE, Context.MODE_PRIVATE)

  private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

  private val focusModeWithoutAnimations =
    object : ExternalResource() {
      private var focusMode: Boolean? = null
      private var scale = ""
      private var confirmations = ""

      override fun before() {
        focusMode =
          if (prefs.contains(FOCUS_MODE_KEY)) prefs.getBoolean(FOCUS_MODE_KEY, false) else null
        scale = shell("settings get global $ANIMATOR_SCALE").trim()
        confirmations = shell("settings get secure $IMMERSIVE_CONFIRMATIONS").trim()
        prefs.edit().putBoolean(FOCUS_MODE_KEY, true).commit()
        shell("settings put global $ANIMATOR_SCALE 0")
        shell("settings put secure $IMMERSIVE_CONFIRMATIONS confirmed")
      }

      override fun after() {
        val edit = prefs.edit()
        focusMode.let {
          if (it == null) edit.remove(FOCUS_MODE_KEY) else edit.putBoolean(FOCUS_MODE_KEY, it)
        }
        edit.commit()
        restore("global", ANIMATOR_SCALE, scale)
        restore("secure", IMMERSIVE_CONFIRMATIONS, confirmations)
      }
    }

  @get:Rule
  val rules: RuleChain =
    RuleChain.outerRule(
        GrantPermissionRule.grant(android.Manifest.permission.ACCESS_COARSE_LOCATION)
      )
      .around(focusModeWithoutAnimations)

  @Test
  fun aNoteOpensEveryTime() {
    ActivityScenario.launch(ReaderActivity::class.java).use {
      val first = scrollToANote()
      assertNotNull("no note marker in the first screens of the book", first)
      val kind = first!!.contentDescription.removePrefix(NOTE_PREFIX)

      repeat(OPENINGS) { opening ->
        val marker = stillMarker()
        assertNotNull("the note marker went away before opening ${opening + 1}", marker)
        marker!!.click()
        assertTrue("the note did not open at opening ${opening + 1}", waitFor(kind, shown = true))
        // A tap above the sheet, on its scrim, closes it.
        device.click(device.displayWidth / 2, device.displayHeight / SCRIM_TAP_FRACTION)
        assertTrue("the note did not close after opening ${opening + 1}", waitFor(kind, false))
      }
    }
  }

  @Test
  fun anOpenNoteKeepsTheReadersBarsHidden() {
    assumeTrue(
      "before Android 11 the reader keeps the bars' room while they are hidden",
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
    )
    ActivityScenario.launch(ReaderActivity::class.java).use { scenario ->
      val first = scrollToANote()
      assertNotNull("no note marker in the first screens of the book", first)
      val kind = first!!.contentDescription.removePrefix(NOTE_PREFIX)
      val marker = stillMarker()
      assertNotNull("the note marker went away before it was tapped", marker)
      marker!!.click()
      assertTrue("the note did not open", waitFor(kind, shown = true))
      // The bars come back, when they do, as the sheet's window takes focus; give them the time.
      Thread.sleep(SETTLE_MS)

      var statusBarShown = true
      scenario.onActivity {
        statusBarShown =
          ViewCompat.getRootWindowInsets(it.window.decorView)
            ?.isVisible(WindowInsetsCompat.Type.statusBars()) != false
      }
      assertFalse("opening the note showed the reader's status bar", statusBarShown)
    }
  }

  private fun scrollToANote(): UiObject2? {
    repeat(SCROLLS) {
      device.wait(
        androidx.test.uiautomator.Until.hasObject(By.descStartsWith(NOTE_PREFIX)),
        STEP_MS,
      )
      device.findObject(By.descStartsWith(NOTE_PREFIX))?.let {
        return it
      }
      val w = device.displayWidth
      val h = device.displayHeight
      device.swipe(w / 2, h * SWIPE_FROM / PERCENT, w / 2, h * SWIPE_TO / PERCENT, SWIPE_STEPS)
    }
    return null
  }

  // The first note marker once it has stopped moving: a swipe's fling goes on after the swipe.
  private fun stillMarker(): UiObject2? {
    var last = boundsOf { device.findObject(By.descStartsWith(NOTE_PREFIX)) }
    repeat(SCROLLS) {
      Thread.sleep(STEP_MS)
      val marker = device.findObject(By.descStartsWith(NOTE_PREFIX))
      val bounds = boundsOf { marker }
      if (bounds != null && bounds == last) return marker
      last = bounds
    }
    return null
  }

  // A sheet that settles hidden keeps its content, below the screen, so what counts is whether its
  // title is on screen.
  private fun waitFor(title: String, shown: Boolean): Boolean {
    val deadline = System.currentTimeMillis() + SHEET_TIMEOUT_MS
    while (System.currentTimeMillis() < deadline) {
      val bounds = boundsOf { device.findObject(By.text(title)) }
      val onScreen = bounds != null && !bounds.isEmpty && bounds.top < device.displayHeight
      if (onScreen == shown) return true
      Thread.sleep(STEP_MS)
    }
    return false
  }

  // Where [find]'s object is on screen, or null when there is none or it went away as it was read.
  private fun boundsOf(find: () -> UiObject2?): Rect? =
    try {
      find()?.visibleBounds
    } catch (_: StaleObjectException) {
      null
    }

  // Puts the setting [name] back to [value], deleting it when it had none.
  private fun restore(namespace: String, name: String, value: String) {
    if (value.isEmpty() || value == "null") shell("settings delete $namespace $name")
    else shell("settings put $namespace $name $value")
  }

  private fun shell(command: String): String =
    ParcelFileDescriptor.AutoCloseInputStream(
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
      )
      .bufferedReader()
      .use { it.readText() }

  private companion object {
    // The key ReaderSettings keeps focus mode under; the test sets it before the reader starts.
    const val FOCUS_MODE_KEY = "focusMode_v1"
    const val ANIMATOR_SCALE = "animator_duration_scale"
    // Android shows a "Viewing full screen" message the first time an app hides the bars, over the
    // reader and its taps; this setting records it as seen.
    const val IMMERSIVE_CONFIRMATIONS = "immersive_mode_confirmations"
    // reader_note_marker_description is "Note: %1$s", the note's kind.
    const val NOTE_PREFIX = "Note: "
    const val OPENINGS = 5
    const val SCROLLS = 10
    // A swipe up from three quarters of the way down the screen to a third of the way.
    const val PERCENT = 100
    const val SWIPE_FROM = 75
    const val SWIPE_TO = 33
    const val SWIPE_STEPS = 20
    const val SCRIM_TAP_FRACTION = 8
    const val STEP_MS = 300L
    const val SHEET_TIMEOUT_MS = 3_000L
    const val SETTLE_MS = 1_000L
  }
}
