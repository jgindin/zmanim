/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.Context
import com.gindin.util.LogUtils
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import com.gindin.zmanlib.zman.Zman
import me.tatarka.inject.annotations.Inject

/**
 * The [ZmanChoiceSaver] that keeps each choice in the zman-choice preferences, under its kind's
 * display name, where [DayItemsBuilder] and the alerts read it.
 */
@Inject
class SharedPrefsZmanChoiceSaver(context: Context) : ZmanChoiceSaver {

  private val choices =
    context.getSharedPreferences(ZmanimPrefs.ZMANIM_SELECTION.name, Context.MODE_PRIVATE)

  override fun save(zman: Zman) {
    choices.edit().putString(zman.type.displayName, zman.name).apply()
    LogUtils.logEvent("Zman Change", listOf(zman.type.displayName to zman.name))
  }
}
