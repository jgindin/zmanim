/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.main.MainScreenFixtures.september7
import com.gindin.zmanim.android.main.MainScreenFixtures.september7Zmanim
import com.gindin.zmanim.android.main.MainScreenFixtures.september7ZmanimWithSecondsAndAChoice
import com.gindin.zmanim.android.main.MainScreenFixtures.shown
import com.gindin.zmanim.android.main.MainScreenFixtures.yonkers
import com.gindin.zmanim.android.prefs.PersonalPreferences
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import com.gindin.zmanlib.zman.Zmanim
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The items are the zmanim, in order, with the times the main screen's list showed for the same
 * day, place and choices.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_DayItemsBuilder {

  private val context: Context = ApplicationProvider.getApplicationContext()

  private fun TestScope.builder() = DayItemsBuilder(context, StandardTestDispatcher(testScheduler))

  @Test
  fun theDaysZmanimWithTheDefaultChoices() = runTest {
    assertEquals(september7Zmanim, builder().build(september7, yonkers).shown())
  }

  @Test
  fun theUsersChoicesAndSecondsAreFollowed() = runTest {
    context
      .getSharedPreferences(ZmanimPrefs.PERSONAL.name, Context.MODE_PRIVATE)
      .edit()
      .putBoolean(PersonalPreferences.Prefs.SHOW_SECONDS.name, true)
      .commit()
    context
      .getSharedPreferences(ZmanimPrefs.ZMANIM_SELECTION.name, Context.MODE_PRIVATE)
      .edit()
      .putString(Zmanim.Type.Alot.displayName, "GR'A 96 Minutes Zmaniyot")
      .commit()

    assertEquals(
      september7ZmanimWithSecondsAndAChoice,
      builder().build(september7, yonkers).shown(),
    )
  }

  @Test
  fun calculatesOnTheGivenDispatcher() = runTest {
    val items = async(start = CoroutineStart.UNDISPATCHED) { builder().build(september7, yonkers) }
    assertFalse(items.isCompleted)

    runCurrent()
    assertTrue(items.isCompleted)
  }
}
