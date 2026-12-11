/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.focus

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** When focus mode turns Do Not Disturb on and off. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_FocusController {
  private class FakeDoNotDisturb(override var hasAccess: Boolean = true) : DoNotDisturb {
    val calls = mutableListOf<String>()

    override fun turnOn() {
      calls += "on"
    }

    override fun turnOff() {
      calls += "off"
    }
  }

  private val state =
    ApplicationProvider.getApplicationContext<Context>()
      .getSharedPreferences(FOCUS_STATE_FILE, Context.MODE_PRIVATE)

  @Test
  fun onWhileShownOffWhenHidden() {
    val dnd = FakeDoNotDisturb()
    val focus = FocusController(dnd, state)

    focus.shown(true)
    focus.hidden()

    assertEquals(listOf("on", "off"), dnd.calls)
  }

  @Test
  fun focusModeOffLeavesDoNotDisturbAlone() {
    val dnd = FakeDoNotDisturb()
    val focus = FocusController(dnd, state)

    focus.shown(false)
    focus.hidden()

    assertEquals(emptyList<String>(), dnd.calls)
  }

  @Test
  fun withoutAccessNothingIsTurnedOn() {
    val dnd = FakeDoNotDisturb(hasAccess = false)
    val focus = FocusController(dnd, state)

    focus.shown(true)
    focus.hidden()

    assertEquals(emptyList<String>(), dnd.calls)
  }

  @Test
  fun turningFocusModeOffWhileShownTurnsDoNotDisturbOff() {
    val dnd = FakeDoNotDisturb()
    val focus = FocusController(dnd, state)

    focus.shown(true)
    focus.shown(false)

    assertEquals(listOf("on", "off"), dnd.calls)
  }

  @Test
  fun oneLeftOnByAStoppedProcessIsTurnedOff() {
    FocusController(FakeDoNotDisturb(), state).shown(true)
    // The process is stopped here, so hidden() never runs; a new one starts over the same file.
    val dnd = FakeDoNotDisturb()

    FocusController(dnd, state).shown(false)

    assertEquals(listOf("off"), dnd.calls)
  }
}
