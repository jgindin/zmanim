/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.focus

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.service.notification.Condition
import androidx.annotation.RequiresApi
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.reader.ReaderActivity

/** The phone's Do Not Disturb, as far as the reader's focus mode uses it. */
internal interface DoNotDisturb {
  /** Whether the user has given the app Do Not Disturb access. */
  val hasAccess: Boolean

  /** Turns Do Not Disturb on, priority only (the user's own exceptions still come through). */
  fun turnOn()

  /** Turns off what [turnOn] turned on. */
  fun turnOff()
}

/**
 * The preference file that holds what focus mode needs to undo its Do Not Disturb. It belongs to
 * this phone, so the backup rules leave it out.
 */
internal const val FOCUS_STATE_FILE = "focus_state"

private const val RULE_ID_KEY = "ruleId"
private const val PREVIOUS_FILTER_KEY = "previousFilter"
private val CONDITION_ID: Uri = Uri.parse("condition://com.gindin.zehutyosef/focus")

/**
 * Do Not Disturb through [NotificationManager]. From Android 10 it is an automatic rule named after
 * the app, which the user sees, and can turn off, in the phone's Do Not Disturb settings. Before
 * Android 10 the phone's own setting is changed, and the one found is kept in [state] and put back.
 * A call the system refuses (the access taken away meanwhile) does nothing.
 */
internal class SystemDoNotDisturb(
  private val context: Context,
  private val state: SharedPreferences,
) : DoNotDisturb {
  private val manager = context.getSystemService(NotificationManager::class.java)

  override val hasAccess: Boolean
    get() = manager.isNotificationPolicyAccessGranted

  override fun turnOn() = refusalIgnored {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      manager.setAutomaticZenRuleState(ruleId(), condition(Condition.STATE_TRUE))
    } else {
      // A filter already kept is the one found before an earlier turnOn that was never undone.
      if (!state.contains(PREVIOUS_FILTER_KEY)) {
        state.edit().putInt(PREVIOUS_FILTER_KEY, manager.currentInterruptionFilter).apply()
      }
      manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
    }
  }

  override fun turnOff() = refusalIgnored {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      keptRuleId()?.let { manager.setAutomaticZenRuleState(it, condition(Condition.STATE_FALSE)) }
    } else {
      val previous =
        state.getInt(PREVIOUS_FILTER_KEY, NotificationManager.INTERRUPTION_FILTER_UNKNOWN)
      // Leave alone a setting the user has changed since.
      val stillOurs =
        manager.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY
      if (previous != NotificationManager.INTERRUPTION_FILTER_UNKNOWN && stillOurs) {
        manager.setInterruptionFilter(previous)
      }
      state.edit().remove(PREVIOUS_FILTER_KEY).apply()
    }
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  private fun keptRuleId(): String? =
    state.getString(RULE_ID_KEY, null)?.takeIf { manager.getAutomaticZenRule(it) != null }

  // The rule is made once and kept; the user may delete it in the system settings, and then the
  //  next turnOn makes it again.
  @RequiresApi(Build.VERSION_CODES.Q)
  private fun ruleId(): String =
    keptRuleId()
      ?: manager
        .addAutomaticZenRule(
          AutomaticZenRule(
            context.getString(R.string.focus_rule_name, context.getString(R.string.app_name)),
            null,
            ComponentName(context, ReaderActivity::class.java),
            CONDITION_ID,
            null,
            NotificationManager.INTERRUPTION_FILTER_PRIORITY,
            true,
          )
        )
        .also { state.edit().putString(RULE_ID_KEY, it).apply() }

  private fun condition(which: Int) =
    Condition(
      CONDITION_ID,
      context.getString(R.string.focus_rule_summary, context.getString(R.string.app_name)),
      which,
    )

  @Suppress("SwallowedException")
  private inline fun refusalIgnored(block: () -> Unit) {
    try {
      block()
    } catch (e: SecurityException) {
      // No access any more; there is nothing the reader can do about it here.
    }
  }
}
