/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.focus

import android.app.NotificationManager
import android.content.Context
import android.service.notification.Condition
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Do Not Disturb through the system: an automatic rule from Android 10, the phone's own setting
 * before it. The rule's state is read through Android 15's getAutomaticZenRuleState, so those tests
 * run at API 35.
 */
@RunWith(RobolectricTestRunner::class)
class UT_SystemDoNotDisturb {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private val manager = context.getSystemService(NotificationManager::class.java)
  private val state = context.getSharedPreferences(FOCUS_STATE_FILE, Context.MODE_PRIVATE)
  private val dnd = SystemDoNotDisturb(context, state)

  @Before fun accessGranted() = shadowOf(manager).setNotificationPolicyAccessGranted(true)

  private fun onlyRule() = manager.automaticZenRules.entries.single()

  @Test
  @Config(sdk = [35])
  fun aRuleNamedForTheAppIsOnWhileOnAndOffAfter() {
    dnd.turnOn()
    val (id, rule) = onlyRule()
    assertEquals(context.getString(com.gindin.zehutyosef.R.string.focus_rule_name), rule.name)
    assertEquals(NotificationManager.INTERRUPTION_FILTER_PRIORITY, rule.interruptionFilter)
    assertEquals(Condition.STATE_TRUE, manager.getAutomaticZenRuleState(id))

    dnd.turnOff()
    assertEquals(Condition.STATE_FALSE, manager.getAutomaticZenRuleState(id))
  }

  @Test
  @Config(sdk = [35])
  fun theRuleIsMadeOnceAndAgainIfTheUserDeletesIt() {
    dnd.turnOn()
    dnd.turnOn()
    val first = onlyRule().key

    manager.removeAutomaticZenRule(first)
    dnd.turnOn()

    assertEquals(Condition.STATE_TRUE, manager.getAutomaticZenRuleState(onlyRule().key))
  }

  @Test
  @Config(sdk = [28])
  fun beforeAndroid10ThePhonesSettingIsPutBack() {
    manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)

    dnd.turnOn()
    assertEquals(
      NotificationManager.INTERRUPTION_FILTER_PRIORITY,
      manager.currentInterruptionFilter,
    )
    // A second turnOn, before any turnOff, must not take Priority for the setting to put back.
    dnd.turnOn()
    dnd.turnOff()

    assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, manager.currentInterruptionFilter)
  }

  @Test
  @Config(sdk = [28])
  fun beforeAndroid10ASettingTheUserChangedIsLeftAlone() {
    manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
    dnd.turnOn()

    manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
    dnd.turnOff()

    assertEquals(NotificationManager.INTERRUPTION_FILTER_NONE, manager.currentInterruptionFilter)
  }

  @Test
  @Config(sdk = [35])
  fun withTheAccessTakenAwayNothingIsDoneAndNothingThrows() {
    shadowOf(manager).setNotificationPolicyAccessGranted(false)

    dnd.turnOn()
    dnd.turnOff()

    // Reading the rules needs the access too.
    shadowOf(manager).setNotificationPolicyAccessGranted(true)
    assertEquals(0, manager.automaticZenRules.size)
  }
}
