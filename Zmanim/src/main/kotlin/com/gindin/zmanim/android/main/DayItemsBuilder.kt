/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.Context
import com.gindin.zmanim.android.prefs.PersonalPreferences
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import com.gindin.zmanlib.calendar.HebrewDate
import com.gindin.zmanlib.location.ZmanimLocation
import com.gindin.zmanlib.zman.ZmanFormatter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import me.tatarka.inject.annotations.Inject

/** The dispatcher the day's zmanim are calculated on, off the main thread. */
typealias CalculationDispatcher = CoroutineDispatcher

/**
 * Lists a day's zmanim at a place, each the one the user chose for its kind, with its time
 * formatted as the user's settings say. The calculation runs on [dispatcher], off the main thread.
 */
@Inject
class DayItemsBuilder(context: Context, private val dispatcher: CalculationDispatcher) {

  private val choices =
    context.getSharedPreferences(ZmanimPrefs.ZMANIM_SELECTION.name, Context.MODE_PRIVATE)

  private val personalPrefs =
    context.getSharedPreferences(ZmanimPrefs.PERSONAL.name, Context.MODE_PRIVATE)

  private val formatter = ZmanFormatter {
    personalPrefs.getBoolean(PersonalPreferences.Prefs.SHOW_SECONDS.name, false)
  }

  suspend fun build(date: HebrewDate, location: ZmanimLocation): List<DayItem> =
    withContext(dispatcher) {
      date.getZmanim(location).mapNotNull { zmanim ->
        zmanim.getByName(choices.getString(zmanim.type.displayName, null))?.let { zman ->
          DayItem.ZmanItem(zman, formatter.formatZmanTime(zman))
        }
      }
    }
}
