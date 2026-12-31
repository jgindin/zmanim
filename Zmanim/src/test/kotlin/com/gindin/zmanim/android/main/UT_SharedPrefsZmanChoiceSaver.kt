/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.main.MainScreenFixtures.september7
import com.gindin.zmanim.android.main.MainScreenFixtures.yonkers
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import com.gindin.zmanlib.zman.Zmanim
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_SharedPrefsZmanChoiceSaver {

  private val context: Context = ApplicationProvider.getApplicationContext()

  // The choice is kept under the kind's display name, which DayItemsBuilder and the alerts read.
  @Test
  fun theChoiceIsKeptForItsKind() {
    val alot = september7.getZmanim(yonkers).first { it.type == Zmanim.Type.Alot }
    val zman = alot.getByName("GR'A 96 Minutes Zmaniyot")!!

    SharedPrefsZmanChoiceSaver(context).save(zman)

    val choices =
      context.getSharedPreferences(ZmanimPrefs.ZMANIM_SELECTION.name, Context.MODE_PRIVATE)
    assertEquals("GR'A 96 Minutes Zmaniyot", choices.getString("Alot Hashachar", null))
  }
}
