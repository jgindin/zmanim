/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.Context
import android.content.SharedPreferences
import com.gindin.zmanim.android.prefs.PersonalPreferences
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import me.tatarka.inject.annotations.Inject

/**
 * The [ItemSettingsChanges] of the preferences [DayItemsBuilder] reads: any zman choice, and the
 * personal setting to show seconds.
 */
@Inject
class SharedPrefsItemSettingsChanges(context: Context) : ItemSettingsChanges {

  private val choices =
    context.getSharedPreferences(ZmanimPrefs.ZMANIM_SELECTION.name, Context.MODE_PRIVATE)

  private val personalPrefs =
    context.getSharedPreferences(ZmanimPrefs.PERSONAL.name, Context.MODE_PRIVATE)

  override val changes: Flow<Unit> = callbackFlow {
    val onChoice = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(Unit) }
    val onPersonal = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
      if (key == PersonalPreferences.Prefs.SHOW_SECONDS.name) trySend(Unit)
    }
    choices.registerOnSharedPreferenceChangeListener(onChoice)
    personalPrefs.registerOnSharedPreferenceChangeListener(onPersonal)
    awaitClose {
      choices.unregisterOnSharedPreferenceChangeListener(onChoice)
      personalPrefs.unregisterOnSharedPreferenceChangeListener(onPersonal)
    }
  }
}
