/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.settings

import android.content.Context
import android.content.SharedPreferences
import android.content.res.XmlResourceParser
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.bookmarks.BOOKMARKS_FILE
import com.gindin.zehutyosef.day.DaySource
import com.gindin.zehutyosef.reader.NoteStyle
import com.gindin.zehutyosef.reader.ReaderActivity
import com.gindin.zehutyosef.reader.ReaderFont
import com.gindin.zehutyosef.reader.ReaderStyle
import com.gindin.zehutyosef.reader.ReaderViewModel
import com.gindin.zehutyosef.reader.ThemeChoice
import com.gindin.zehutyosef.reader.chosenOptionId
import com.gindin.zehutyosef.reader.sampleBook
import com.gindin.zehutyosef.reader.setKeepScreenOn
import com.gindin.zmanlib.location.ZmanimLocation
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** The reader's persistent settings, and what the reader does with them. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_ReaderSettings {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private val prefs: SharedPreferences =
    context.getSharedPreferences(READER_SETTINGS_FILE, Context.MODE_PRIVATE)
  private val dispatcher = UnconfinedTestDispatcher()
  private val newYork = ZoneId.of("America/New_York")

  @Before fun mainIsTheTestDispatcher() = Dispatchers.setMain(dispatcher)

  @After fun resetMainDispatcher() = Dispatchers.resetMain()

  private fun viewModel(
    settings: ReaderSettings,
    hour: Int = 12,
    location: suspend () -> ZmanimLocation? = { null },
  ) =
    ReaderViewModel(
      sampleBook(),
      Clock.fixed(
        ZonedDateTime.of(LocalDate.of(2026, 12, 8), LocalTime.of(hour, 0), newYork).toInstant(),
        newYork,
      ),
      location,
      settings,
      io = dispatcher,
    )

  private fun Prayer.hasBlock(id: String) = blocks.any { it is Paragraph && it.id == id }

  @Test
  fun defaults() {
    val settings = ReaderSettings(prefs)

    assertEquals(Custom.RHODESLI, settings.custom.value)
    assertEquals(
      ReaderStyle(
        textScale = 1f,
        noteStyle = NoteStyle.MARKER,
        theme = ThemeChoice.SYSTEM,
        font = ReaderFont.TAAMEY_FRANK,
      ),
      settings.style.value,
    )
    assertTrue(settings.keepScreenOn.value)
    assertTrue(settings.useLocation.value)
    assertFalse(settings.focusMode.value)
    assertTrue(settings.wordings.value.isEmpty())
  }

  @Test
  fun persistsEachSetting() {
    ReaderSettings(prefs).apply {
      setCustom(Custom.TURKISH)
      setNoteStyle(NoteStyle.INLINE)
      setTheme(ThemeChoice.DARK)
      setFont(ReaderFont.SHLOMO)
      setTextScale(1.5f)
      setKeepScreenOn(false)
      setUseLocation(false)
      setFocusMode(true)
      setWording("ch1", "ch1-b")
      setWording("ch2", "ch2-c")
    }

    // A new object over the same file reads what the first wrote.
    val again = ReaderSettings(prefs)
    assertEquals(Custom.TURKISH, again.custom.value)
    assertEquals(
      ReaderStyle(1.5f, NoteStyle.INLINE, ThemeChoice.DARK, ReaderFont.SHLOMO),
      again.style.value,
    )
    assertFalse(again.keepScreenOn.value)
    assertFalse(again.useLocation.value)
    assertTrue(again.focusMode.value)
    assertEquals(mapOf("ch1" to "ch1-b", "ch2" to "ch2-c"), again.wordings.value)
    // Every key is versioned, and a wording has one key per choice.
    assertEquals(
      setOf(
        "custom_v1",
        "noteStyle_v1",
        "theme_v1",
        "font_v1",
        "textScale_v1",
        "keepScreenOn_v1",
        "useLocation_v1",
        "focusMode_v1",
        "wording_ch1_v1",
        "wording_ch2_v1",
      ),
      prefs.all.keys,
    )
  }

  @Test
  fun unreadableValuesFallBackToTheDefaults() {
    prefs
      .edit()
      .putString("custom_v1", "KURDISH")
      .putString("font_v1", "COMIC_SANS")
      .putString("theme_v1", "")
      .putString("noteStyle_v1", "NEVER")
      .putFloat("textScale_v1", Float.NaN)
      .apply()

    val settings = ReaderSettings(prefs)

    assertEquals(Custom.RHODESLI, settings.custom.value)
    assertEquals(ReaderStyle(), settings.style.value)
  }

  @Test
  fun valuesOfTheWrongTypeFallBackToTheDefaults() {
    prefs
      .edit()
      .putInt("custom_v1", 3)
      .putBoolean("font_v1", true)
      .putString("textScale_v1", "big")
      .putString("keepScreenOn_v1", "yes")
      .putFloat("useLocation_v1", 1f)
      .putString("focusMode_v1", "yes")
      .putInt("wording_ch1_v1", 7)
      .putString("wording_ch2_v1", "ch2-b")
      .apply()

    val settings = ReaderSettings(prefs)

    assertEquals(Custom.RHODESLI, settings.custom.value)
    assertEquals(ReaderStyle(), settings.style.value)
    assertTrue(settings.keepScreenOn.value)
    assertTrue(settings.useLocation.value)
    assertFalse(settings.focusMode.value)
    assertEquals(mapOf("ch2" to "ch2-b"), settings.wordings.value)
  }

  @Test
  fun textScaleClamped() {
    val settings = ReaderSettings(prefs)

    settings.setTextScale(0.1f)
    assertEquals(0.7f, settings.style.value.textScale)
    settings.setTextScale(5f)
    assertEquals(2.6f, settings.style.value.textScale)
    assertEquals(2.6f, ReaderSettings(prefs).style.value.textScale)

    // A value saved out of range, by another version, is held to it on reading.
    prefs.edit().putFloat("textScale_v1", 9f).apply()
    assertEquals(2.6f, ReaderSettings(prefs).style.value.textScale)
    prefs.edit().putFloat("textScale_v1", 0f).apply()
    assertEquals(0.7f, ReaderSettings(prefs).style.value.textScale)
  }

  // The Bar Mitzvah app's largest font size, 36 against its default of 14.
  @Test
  fun aScaleUpToTwoPointSixIsKept() {
    val settings = ReaderSettings(prefs)

    settings.setTextScale(36 / 14f)

    assertEquals(36 / 14f, settings.style.value.textScale)
    assertEquals(36 / 14f, ReaderSettings(prefs).style.value.textScale)
  }

  // The range grew; every scale saved within the one before it reads back as saved.
  @Test
  fun savedScalesAreReadAsSaved() {
    for (saved in listOf(0.7f, 1f, 1.35f, 2f)) {
      prefs.edit().putFloat("textScale_v1", saved).apply()

      assertEquals(saved, ReaderSettings(prefs).style.value.textScale)
    }
  }

  @Test
  fun switchingCustomReResolves() = runTest {
    val settings = ReaderSettings(prefs)
    val vm = viewModel(settings)
    assertTrue(vm.state.value!!.prayer.hasBlock("cp-rh"))
    assertFalse(vm.state.value!!.prayer.hasBlock("cp-tu"))

    settings.setCustom(Custom.TURKISH)

    assertFalse(vm.state.value!!.prayer.hasBlock("cp-rh"))
    assertTrue(vm.state.value!!.prayer.hasBlock("cp-tu"))
  }

  @Test
  fun locationOffUsesFallback() = runTest {
    var asked = 0
    val settings = ReaderSettings(prefs)
    settings.setUseLocation(false)

    val vm = viewModel(settings, hour = 20, location = { asked++.let { null } })

    assertEquals(DaySource.FALLBACK_HOUR, vm.state.value!!.day.source)
    assertEquals(0, asked)

    settings.setUseLocation(true)
    assertEquals(1, asked)
  }

  @Test
  fun aWordingPickedInTheSettingsResolvesTheNextTime() = runTest {
    val settings = ReaderSettings(prefs)
    val vm = viewModel(settings)
    assertEquals("ch1-a", chosenOptionId(vm.state.value!!.prayer, "ch1"))

    settings.setWording("ch1", "ch1-b")

    assertEquals("ch1-b", chosenOptionId(vm.state.value!!.prayer, "ch1"))
  }

  @Test
  fun theSharedInstanceFollowsThePreferencesObject() {
    val first = ReaderSettings.of(prefs)
    assertTrue(first === ReaderSettings.of(prefs))

    val other = context.getSharedPreferences("another", Context.MODE_PRIVATE)
    assertFalse(first === ReaderSettings.of(other))
  }

  @Test
  fun everyFontIsBundledAndTheTaameyFontsAreTheMeasure() {
    ReaderFont.entries.forEach { font ->
      val size = context.assets.open(font.assetPath).use { it.readBytes().size }
      assertTrue("${font.assetPath} is bundled", size > 0)
    }
    assertEquals(ReaderFont.TAAMEY_FRANK, ReaderStyle().font)
    assertEquals(
      listOf(1f, 1f, 1f),
      listOf(ReaderFont.TAAMEY_FRANK, ReaderFont.TAAMEY_DAVID, ReaderFont.TAAMEY_ASHKENAZ).map {
        it.sizeFactor
      },
    )
    assertTrue(ReaderFont.SHLOMO.sizeFactor < 1f)
  }

  @Test
  fun backupRulesNameTheSettingsFile() {
    val file = "$READER_SETTINGS_FILE.xml"
    val backup = includes(R.xml.backup_rules)
    val extraction = includes(R.xml.data_extraction_rules)

    assertEquals(
      mapOf("full-backup-content" to setOf("$BOOKMARKS_FILE.xml", file)),
      backup,
    )
    assertEquals(
      mapOf(
        "cloud-backup" to setOf("$BOOKMARKS_FILE.xml", file),
        "device-transfer" to setOf("$BOOKMARKS_FILE.xml", file),
      ),
      extraction,
    )
  }

  /** The shared-preference files that each section of the backup XML [id] includes. */
  private fun includes(id: Int): Map<String, Set<String>> {
    val found = linkedMapOf<String, MutableSet<String>>()
    val parser: XmlResourceParser = context.resources.getXml(id)
    var section: String? = null
    while (parser.eventType != XmlResourceParser.END_DOCUMENT) {
      if (parser.eventType == XmlResourceParser.START_TAG) {
        when (parser.name) {
          "include" ->
            if (parser.getAttributeValue(null, "domain") == "sharedpref") {
              found.getValue(checkNotNull(section)).add(parser.getAttributeValue(null, "path"))
            }
          "data-extraction-rules" -> Unit
          else -> {
            section = parser.name
            found.getOrPut(parser.name) { linkedSetOf() }
          }
        }
      }
      parser.next()
    }
    return found
  }

  @Test
  fun keepScreenOnSetsTheWindowFlag() {
    val window: Window =
      Robolectric.buildActivity(ComponentActivity::class.java).setup().get().window
    assertFalse(window.hasKeepScreenOn())

    window.setKeepScreenOn(true)
    assertTrue(window.hasKeepScreenOn())

    window.setKeepScreenOn(false)
    assertFalse(window.hasKeepScreenOn())
  }

  @Test
  fun theReaderWindowFollowsTheSetting() {
    // The view model reads the book on a background thread, which then resumes on Main; that
    //  can be any thread, which the test dispatcher refuses.
    Dispatchers.setMain(Dispatchers.Unconfined)
    val settings = ReaderSettings.of(prefs)
    val controller = Robolectric.buildActivity(ReaderActivity::class.java).setup()
    val activity = controller.get()
    val model = ViewModelProvider(activity)[ReaderViewModel::class.java]
    assertTrue("on by default", activity.window.hasKeepScreenOn())

    settings.setKeepScreenOn(false)
    ShadowLooper.idleMainLooper()
    assertFalse(activity.window.hasKeepScreenOn())

    // Closing the activity cancels the view model's work; it is waited for here so that it cannot
    //  finish during another test.
    controller.pause().stop().destroy()
    runBlocking { model.viewModelScope.coroutineContext.job.join() }
  }

  private fun Window.hasKeepScreenOn() =
    attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0
}
