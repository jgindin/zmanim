/*
 * Copyright (c) 2027. Jay R. Gindin
 */

package com.gindin.zehutyosef.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.gindin.zehutyosef.reader.ReaderActivity
import com.gindin.zehutyosef.reader.ReaderFont
import com.gindin.zehutyosef.reader.ReaderViewModel
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The one-time carry-over of the Bar Mitzvah app's old choices into the reader's settings. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_LegacySettings {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private val old: SharedPreferences =
    context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)
  private val reader: SharedPreferences =
    context.getSharedPreferences(READER_SETTINGS_FILE, Context.MODE_PRIVATE)

  private fun carried() = ReaderSettings(reader)

  // The preferences file the released app (version 77) wrote, as the upgrade finds it on disk.
  private fun installReleasedAppsPreferences(): SharedPreferences {
    val fixture =
      javaClass.getResource(
        "/upgrade/barmitzvah-v77/shared_prefs/com.gindin.barmitzvah_preferences.xml"
      )
    assertNotNull(fixture)
    val name = "${context.packageName}_preferences_v77"
    val dir = File(context.applicationInfo.dataDir, "shared_prefs").apply { mkdirs() }
    File(fixture!!.toURI()).copyTo(File(dir, "$name.xml"), overwrite = true)
    return context.getSharedPreferences(name, Context.MODE_PRIVATE)
  }

  @Test
  fun theReleasedAppsChoicesCarry() {
    carryLegacySettings(installReleasedAppsPreferences(), reader, upgraded = true)

    val settings = carried()
    assertEquals(ReaderFont.SHLOMO, settings.style.value.font)
    assertEquals(20 / 14f, settings.style.value.textScale)
    assertFalse(settings.keepScreenOn.value)
    assertFalse(settings.focusMode.value)
  }

  @Test
  fun eachStoredChoiceCarries() {
    old
      .edit()
      .putString("pref_font_choice", "font_taamey_ashkenaz")
      .putString("pref_font_size", "36")
      .putBoolean("pref_keep_screen_on", true)
      .putBoolean("pref_full_screen_on", true)
      .commit()

    carryLegacySettings(old, reader, upgraded = true)

    val settings = carried()
    assertEquals(ReaderFont.TAAMEY_ASHKENAZ, settings.style.value.font)
    assertEquals(36 / 14f, settings.style.value.textScale)
    assertTrue(settings.keepScreenOn.value)
    assertTrue(settings.focusMode.value)
  }

  @Test
  fun aFreshInstallKeepsTheReaderDefaults() {
    carryLegacySettings(old, reader, upgraded = false)

    val settings = carried()
    assertEquals(ReaderFont.TAAMEY_FRANK, settings.style.value.font)
    assertEquals(1f, settings.style.value.textScale)
    assertTrue(settings.keepScreenOn.value)
    assertFalse(settings.focusMode.value)
  }

  // The old app stored a choice only once the user changed it; what they saw was its default.
  @Test
  fun anUpgradeWithNoStoredChoicesGetsTheOldDefaults() {
    carryLegacySettings(old, reader, upgraded = true)

    val settings = carried()
    assertEquals(ReaderFont.TAAMEY_DAVID, settings.style.value.font)
    assertEquals(1f, settings.style.value.textScale)
    assertTrue(settings.keepScreenOn.value)
    assertTrue(settings.focusMode.value)
  }

  // An update installed over the old app counts as one even if the install times say otherwise.
  @Test
  fun aStoredChoiceMarksAnUpgrade() {
    old.edit().putString("pref_font_size", "18").commit()

    carryLegacySettings(old, reader, upgraded = false)

    val settings = carried()
    assertEquals(18 / 14f, settings.style.value.textScale)
    assertEquals(ReaderFont.TAAMEY_DAVID, settings.style.value.font)
  }

  @Test
  fun aCorruptValueIsSkipped() {
    old
      .edit()
      .putString("pref_font_choice", "font_unknown")
      .putString("pref_font_size", "big")
      .putBoolean("pref_keep_screen_on", false)
      .commit()

    carryLegacySettings(old, reader, upgraded = true)

    val settings = carried()
    assertEquals(ReaderFont.TAAMEY_FRANK, settings.style.value.font)
    assertEquals(1f, settings.style.value.textScale)
    assertFalse(settings.keepScreenOn.value)
  }

  @Test
  fun aValueOfTheWrongTypeIsSkipped() {
    old
      .edit()
      .putBoolean("pref_font_size", true)
      .putString("pref_font_choice", "font_shlomo")
      .putString("pref_keep_screen_on", "no")
      .commit()

    carryLegacySettings(old, reader, upgraded = true)

    val settings = carried()
    assertEquals(1f, settings.style.value.textScale)
    assertTrue(settings.keepScreenOn.value)
    assertEquals(ReaderFont.SHLOMO, settings.style.value.font)
  }

  @Test
  fun itRunsOnce() {
    old.edit().putString("pref_font_choice", "font_shlomo").commit()
    carryLegacySettings(old, reader, upgraded = true)
    ReaderSettings(reader).setFont(ReaderFont.TAAMEY_ASHKENAZ)

    carryLegacySettings(old, reader, upgraded = true)

    assertEquals(ReaderFont.TAAMEY_ASHKENAZ, carried().style.value.font)
  }

  // The sidur app never had the old screens' settings; its reader leaves such keys alone.
  @Test
  fun theSidurAppDoesNotCarry() {
    Dispatchers.setMain(Dispatchers.Unconfined)
    old.edit().putString("pref_font_choice", "font_shlomo").commit()

    val controller = Robolectric.buildActivity(ReaderActivity::class.java).setup()
    val model = ViewModelProvider(controller.get())[ReaderViewModel::class.java]

    assertEquals(ReaderFont.TAAMEY_FRANK, carried().style.value.font)
    controller.pause().stop().destroy()
    runBlocking { model.viewModelScope.coroutineContext.job.join() }
    Dispatchers.resetMain()
  }

  @Test
  fun theOldChoicesStay() {
    old.edit().putString("pref_font_choice", "font_shlomo").commit()

    carryLegacySettings(old, reader, upgraded = true)

    assertEquals("font_shlomo", old.getString("pref_font_choice", null))
  }
}
