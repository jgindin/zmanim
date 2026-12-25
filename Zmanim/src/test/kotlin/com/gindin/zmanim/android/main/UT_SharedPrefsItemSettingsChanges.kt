/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.gindin.zmanim.android.prefs.PersonalPreferences
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import com.gindin.zmanlib.zman.Zmanim
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_SharedPrefsItemSettingsChanges {

  private val context: Context = ApplicationProvider.getApplicationContext()

  private val choices =
    context.getSharedPreferences(ZmanimPrefs.ZMANIM_SELECTION.name, Context.MODE_PRIVATE)

  private val personal =
    context.getSharedPreferences(ZmanimPrefs.PERSONAL.name, Context.MODE_PRIVATE)

  private val changes = SharedPrefsItemSettingsChanges(context).changes

  @Test
  fun aZmanChoiceIsAChange() = runTest {
    changes.test {
      choices.edit().putString(Zmanim.Type.Alot.displayName, "72 Minutes").commit()
      awaitItem()
    }
  }

  @Test
  fun showingSecondsIsAChange() = runTest {
    changes.test {
      personal.edit().putBoolean(PersonalPreferences.Prefs.SHOW_SECONDS.name, true).commit()
      awaitItem()
    }
  }

  @Test
  fun anotherPersonalSettingIsNotAChange() = runTest {
    changes.test {
      personal.edit().putBoolean(PersonalPreferences.Prefs.SHOW_NOTIFICATIONS.name, false).commit()
      expectNoEvents()
    }
  }

  @Test fun nothingIsSentBeforeAChange() = runTest { changes.test { expectNoEvents() } }
}
