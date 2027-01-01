/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.settings

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Service
import com.gindin.prayerengine.resolve
import com.gindin.prayerengine.rules.ZmanLibRules
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.reader.BookChoice
import com.gindin.zehutyosef.reader.NoteStyle
import com.gindin.zehutyosef.reader.PrayerScreen
import com.gindin.zehutyosef.reader.ReaderFont
import com.gindin.zehutyosef.reader.ReaderStyle
import com.gindin.zehutyosef.reader.ThemeChoice
import com.gindin.zehutyosef.reader.appendRuns
import com.gindin.zehutyosef.reader.choicesOf
import com.gindin.zehutyosef.reader.chosenOptionId
import com.gindin.zehutyosef.reader.sampleBook
import com.gindin.zmanlib.calendar.HebrewCalendar
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The settings screen, and the wording marker in the text, over the invented sample book. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsScreenTest {
  @get:Rule val compose = createComposeRule()

  private val context: Context
    get() = ApplicationProvider.getApplicationContext()

  private val settings by lazy {
    ReaderSettings(context.getSharedPreferences(READER_SETTINGS_FILE, Context.MODE_PRIVATE))
  }
  private val repo by lazy { sampleBook() }

  private fun resolved(settings: ReaderSettings) =
    repo
      .prayer("mincha")
      .resolve(
        ZmanLibRules(
          HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 8),
          Service.MINCHA,
          Custom.RHODESLI,
        ),
        settings.custom.value,
        settings.wordings.value,
      )

  private fun showSettings() {
    settings.setTheme(ThemeChoice.LIGHT)
    compose.setContent { SettingsScreen(settings, repo.choices()) {} }
  }

  @Test
  fun tappingAboutOpensIt() {
    var opened = 0
    settings.setTheme(ThemeChoice.LIGHT)
    compose.setContent { SettingsScreen(settings, emptyList(), onAbout = { opened++ }) {} }
    openTab(SettingsTab.SCREEN)
    val about = context.getString(R.string.action_about_title)
    compose.onNodeWithTag(SETTINGS_LIST_TAG).performScrollToNode(hasText(about))

    compose.onNodeWithText(about).performClick()

    assertEquals(1, opened)
  }

  private fun openTab(tab: SettingsTab) {
    compose.onNodeWithText(context.getString(tab.title)).performClick()
    compose.waitForIdle()
  }

  @Test
  fun wordingListsEveryChoice() {
    val choices = repo.choices()
    // The sample book has the choice "ch1", with two options.
    assertEquals(listOf("ch1"), choices.map { it.choice.id })
    showSettings()
    openTab(SettingsTab.PRAYER)
    compose.onNodeWithTag(SETTINGS_LIST_TAG).performScrollToNode(hasTestTag(wordingTag("ch1")))

    choices.forEach { entry ->
      entry.choice.options.forEach {
        compose.onNodeWithTag(wordingOptionTag(entry.choice.id, it.id)).assertIsDisplayed()
      }
    }
    // The printed wording is the one in use until another is picked.
    compose.onNodeWithTag(wordingOptionTag("ch1", "ch1-a")).assertIsSelected()
    assertEquals("ch1-a", chosenOptionId(resolved(settings), "ch1"))

    compose.onNodeWithTag(wordingOptionTag("ch1", "ch1-b")).performClick()

    compose.onNodeWithTag(wordingOptionTag("ch1", "ch1-b")).assertIsSelected()
    assertEquals(mapOf("ch1" to "ch1-b"), settings.wordings.value)
    assertEquals("ch1-b", chosenOptionId(resolved(settings), "ch1"))
  }

  @Test
  fun aWordingsSectionAndItsPrayersShareOneBoldLine() {
    val entry = repo.choices().single()
    showSettings()
    openTab(SettingsTab.PRAYER)
    compose.onNodeWithTag(SETTINGS_LIST_TAG).performScrollToNode(hasTestTag(wordingTag("ch1")))

    val section = compose.onNodeWithText(entry.context.section!!)
    val prayers =
      compose.onNodeWithText(context.getString(R.string.settings_wording_in, entry.prayerTitle))
    val sectionBounds = section.getBoundsInRoot()
    val prayersBounds = prayers.getBoundsInRoot()
    // On one line: each starts above where the other ends, the prayers at the left.
    assertTrue(sectionBounds.top < prayersBounds.bottom && prayersBounds.top < sectionBounds.bottom)
    assertTrue(prayersBounds.right <= sectionBounds.left)
    for (node in listOf(section, prayers)) {
      node.assert(
        SemanticsMatcher("is bold") { n ->
          val layouts = mutableListOf<TextLayoutResult>()
          n.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
          layouts.single().layoutInput.style.fontWeight == FontWeight.Bold
        }
      )
    }
  }

  @Test
  fun oneAnswerAppliesToEveryChoiceWithTheSameWordings() {
    val mincha = repo.choices().single()
    val sameInArvit =
      BookChoice(
        "Arvit",
        mincha.choice.copy(
          id = "ch2",
          options = mincha.choice.options.map { it.copy(id = it.id.replace("ch1", "ch2")) },
        ),
      )
    settings.setTheme(ThemeChoice.LIGHT)
    compose.setContent { SettingsScreen(settings, listOf(mincha, sameInArvit)) {} }
    openTab(SettingsTab.PRAYER)
    compose.onNodeWithTag(SETTINGS_LIST_TAG).performScrollToNode(hasTestTag(wordingTag("ch1")))

    compose.onNodeWithTag(wordingTag("ch2")).assertDoesNotExist()
    compose
      .onNodeWithText(
        context.getString(R.string.settings_wording_in, "${mincha.prayerTitle}, Arvit")
      )
      .assertExists()
    compose.onNodeWithTag(wordingOptionTag("ch1", "ch1-b")).performClick()

    assertEquals(mapOf("ch1" to "ch1-b", "ch2" to "ch2-b"), settings.wordings.value)
  }

  @Test
  fun eachWordingIsShownInItsSentenceUnderItsSection() {
    val entry = repo.choices().single()
    // The sample's choice ends its paragraph, after a passage that differs between the customs.
    val before = entry.context.before
    assertEquals(setOf(Custom.RHODESLI, Custom.TURKISH), before.keys)
    assertNotEquals(before[Custom.RHODESLI], before[Custom.TURKISH])
    assertTrue(entry.context.after.isEmpty())
    showSettings()
    openTab(SettingsTab.PRAYER)
    compose.onNodeWithTag(SETTINGS_LIST_TAG).performScrollToNode(hasTestTag(wordingTag("ch1")))
    compose.onNodeWithText(entry.context.section!!).assertIsDisplayed()

    for (custom in Custom.entries) {
      settings.setCustom(custom)
      compose.waitForIdle()
      entry.choice.options.forEach { option ->
        val wording = buildAnnotatedString { appendRuns(option.runs, Color.Gray) }.text
        compose
          .onNodeWithTag(wordingOptionTag("ch1", option.id))
          .assertTextEquals("${before[custom]}$wording")
      }
    }
  }

  @Test
  fun wordingFromMarker() {
    val raw = repo.prayer("mincha")
    val choices = choicesOf(raw).associateBy { it.id }
    compose.setContent {
      val style = settings.style.collectAsState().value
      val wordings = settings.wordings.collectAsState().value
      val prayer =
        raw.resolve(
          ZmanLibRules(
            HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 8),
            Service.MINCHA,
            Custom.RHODESLI,
          ),
          Custom.RHODESLI,
          wordings,
        )
      PrayerScreen(
        prayer,
        style.copy(theme = ThemeChoice.LIGHT),
        choices = choices,
        onPickWording = settings::setWording,
      )
    }
    val marker = context.getString(R.string.reader_wording_marker_description)
    val second = "טָלָלֶן לֶשֻעְם רַכָקָת"
    compose.onNodeWithText(second).assertDoesNotExist()

    compose.onNodeWithContentDescription(marker).performClick()
    compose.onNodeWithText(context.getString(R.string.reader_wording_title)).assertIsDisplayed()
    compose.onNodeWithText(second).performClick()
    compose.waitForIdle()

    // The same setting the screen edits: it is stored, the sheet is gone, and the text changed.
    assertEquals(mapOf("ch1" to "ch1-b"), settings.wordings.value)
    compose.onNodeWithText(context.getString(R.string.reader_wording_title)).assertDoesNotExist()
    compose.onNodeWithText(second, substring = true).assertExists()
  }

  @Test
  fun everyControlEditsItsSetting() {
    showSettings()

    compose.onNodeWithContentDescription("Dark").performClick()
    assertEquals(ThemeChoice.DARK, settings.style.value.theme)
    compose.onNodeWithContentDescription("Dark").assertIsSelected()

    compose.onNodeWithText("Shlomo").performClick()
    assertEquals(ReaderFont.SHLOMO, settings.style.value.font)
    compose.onNodeWithText("Shlomo").assertIsSelected()

    compose.onNodeWithTag(SETTINGS_LIST_TAG).performScrollToNode(hasText("How-to inline"))
    compose.onNodeWithText("How-to inline").performClick()
    assertEquals(NoteStyle.INLINE, settings.style.value.noteStyle)

    openTab(SettingsTab.PRAYER)
    compose.onNodeWithText("Turkish").performClick()
    assertEquals(Custom.TURKISH, settings.custom.value)
    compose.onNodeWithText("Turkish").assertIsSelected()

    compose.onNodeWithText(context.getString(R.string.settings_use_location)).performClick()
    assertEquals(false, settings.useLocation.value)

    openTab(SettingsTab.SCREEN)
    compose.onNodeWithText(context.getString(R.string.settings_keep_screen_on)).performClick()
    assertEquals(false, settings.keepScreenOn.value)
  }

  @Test
  fun eachTabShowsOnlyItsSettings() {
    showSettings()
    val font = context.getString(R.string.settings_font)
    val custom = context.getString(R.string.settings_custom)
    val keepOn = context.getString(R.string.settings_keep_screen_on)

    compose.onNodeWithText(font).assertIsDisplayed()
    compose.onNodeWithText(custom).assertDoesNotExist()
    compose.onNodeWithText(keepOn).assertDoesNotExist()

    openTab(SettingsTab.PRAYER)
    compose.onNodeWithText(custom).assertIsDisplayed()
    compose.onNodeWithText(font).assertDoesNotExist()

    openTab(SettingsTab.SCREEN)
    compose.onNodeWithText(keepOn).assertIsDisplayed()
    compose.onNodeWithText(custom).assertDoesNotExist()
  }

  @Test
  fun thePreviewShowsOnlyWithTheAppearanceSettings() {
    showSettings()
    compose.onNodeWithTag(PREVIEW_TAG).assertIsDisplayed()
    compose
      .onNodeWithTag(PREVIEW_TAG)
      .assertContentDescriptionEquals(context.getString(R.string.settings_preview))

    openTab(SettingsTab.PRAYER)
    compose.onNodeWithTag(PREVIEW_TAG).assertDoesNotExist()
    openTab(SettingsTab.SCREEN)
    compose.onNodeWithTag(PREVIEW_TAG).assertDoesNotExist()
  }

  @Test
  fun aFontCardReadsAsItsNameAlone() {
    showSettings()
    val card = compose.onNodeWithText("Shlomo").fetchSemanticsNode()

    // The Hebrew and English samples are for the eye; the card's text is the font's name.
    assertEquals(
      listOf("Shlomo"),
      card.config[SemanticsProperties.Text].map { it.text },
    )
  }

  @Test
  fun textSizeSliderIsHeldToItsRange() {
    showSettings()
    compose.onNodeWithTag(SETTINGS_LIST_TAG).performScrollToNode(hasTestTag(TEXT_SIZE_TAG))
    val slider = compose.onNodeWithTag(TEXT_SIZE_TAG)
    val range = slider.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].range

    assertEquals(MIN_TEXT_SCALE..MAX_TEXT_SCALE, range)
    assertEquals(
      1f,
      slider.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current,
    )
    compose.runOnUiThread {
      slider.fetchSemanticsNode().config[SemanticsActions.SetProgress].action!!(5f)
    }
    compose.waitForIdle()
    assertEquals(MAX_TEXT_SCALE, settings.style.value.textScale)
  }

  @Test
  fun textSizeSliderFollowsTheSetting() {
    showSettings()
    compose.onNodeWithTag(SETTINGS_LIST_TAG).performScrollToNode(hasTestTag(TEXT_SIZE_TAG))
    val slider = compose.onNodeWithTag(TEXT_SIZE_TAG)

    compose.runOnUiThread { settings.setTextScale(MAX_TEXT_SCALE) }
    compose.waitForIdle()

    assertEquals(
      MAX_TEXT_SCALE,
      slider.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current,
    )
  }

  @Test
  fun backButtonLeavesTheScreen() {
    var left = 0
    compose.setContent { SettingsScreen(settings, emptyList()) { left++ } }

    compose.onNodeWithContentDescription(context.getString(R.string.settings_back)).performClick()

    assertEquals(1, left)
  }

  @Test
  fun backButtonIsAStandardSizeIcon() {
    compose.setContent { SettingsScreen(settings, emptyList()) {} }

    compose
      .onNodeWithContentDescription(
        context.getString(R.string.settings_back),
        useUnmergedTree = true,
      )
      .assertWidthIsEqualTo(24.dp)
      .assertHeightIsEqualTo(24.dp)
  }

  @Test
  fun theChosenFontAndItsSizeFactorAreUsed() {
    val prayer = repo.prayer("mincha")
    var font by mutableStateOf(ReaderFont.TAAMEY_FRANK)
    compose.setContent { PrayerScreen(prayer, ReaderStyle(theme = ThemeChoice.LIGHT, font = font)) }
    ReaderFont.entries.forEach { choice ->
      font = choice
      compose.waitForIdle()
      val styles =
        compose
          .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult))
          .fetchSemanticsNodes()
          .map {
            val result = mutableListOf<TextLayoutResult>()
            it.config[SemanticsActions.GetTextLayoutResult].action!!(result)
            result.single().layoutInput.style
          }
          // The Hebrew text: body paragraphs (with a line height of their own) and headings (bold).
          .filter { it.lineHeight.isSpecified || it.fontWeight == FontWeight.Bold }
      assertTrue(styles.size > 1)
      val family = FontFamily(Font(choice.assetPath, context.assets))
      styles.forEach { assertEquals(family, it.fontFamily) }
      assertEquals(
        (17f * choice.sizeFactor).sp,
        styles.first { it.lineHeight.isSpecified }.fontSize,
      )
    }
  }

  private fun showLocationSetting(allowed: Boolean, onAsk: () -> Unit = {}) {
    settings.setTheme(ThemeChoice.LIGHT)
    compose.setContent {
      SettingsScreen(
        settings,
        repo.choices(),
        locationAllowed = allowed,
        onAskForLocation = onAsk,
      ) {}
    }
    openTab(SettingsTab.PRAYER)
  }

  @Test
  fun locationSummaryFollowsTheAccess() {
    settings.setUseLocation(true)
    showLocationSetting(allowed = true)
    compose
      .onNodeWithText(context.getString(R.string.settings_use_location_summary))
      .assertIsDisplayed()
  }

  @Test
  fun locationSummarySaysAccessIsOffWhenItIs() {
    settings.setUseLocation(true)
    showLocationSetting(allowed = false)
    compose
      .onNodeWithText(context.getString(R.string.settings_use_location_no_access))
      .assertIsDisplayed()
  }

  @Test
  fun turningLocationOnWithoutAccessAsksForIt() {
    var asked = 0
    settings.setUseLocation(true)
    showLocationSetting(allowed = false) { asked++ }

    compose.onNodeWithText(context.getString(R.string.settings_use_location)).performClick()

    assertEquals(1, asked)
    assertTrue("the setting stays on", settings.useLocation.value)
  }

  @Test
  fun turningLocationOnWithAccessAsksForNothing() {
    var asked = 0
    settings.setUseLocation(false)
    showLocationSetting(allowed = true) { asked++ }

    compose.onNodeWithText(context.getString(R.string.settings_use_location)).performClick()

    assertEquals(0, asked)
    assertTrue(settings.useLocation.value)
  }

  private fun showFocusSetting(allowed: Boolean, onAsk: () -> Unit = {}) {
    compose.setContent {
      SettingsScreen(
        settings,
        repo.choices(),
        doNotDisturbAllowed = allowed,
        onAskForDoNotDisturb = onAsk,
      ) {}
    }
    openTab(SettingsTab.SCREEN)
  }

  @Test
  fun focusModeWithAccessTurnsOnWithNoQuestion() {
    var asked = 0
    showFocusSetting(allowed = true) { asked++ }

    compose.onNodeWithText(context.getString(R.string.settings_focus_mode)).performClick()

    assertTrue(settings.focusMode.value)
    compose.onNodeWithText(context.getString(R.string.focus_access_title)).assertDoesNotExist()
    assertEquals(0, asked)
  }

  @Test
  fun focusModeWithoutAccessExplainsThenAsks() {
    var asked = 0
    showFocusSetting(allowed = false) { asked++ }
    compose
      .onNodeWithText(context.getString(R.string.settings_focus_mode_no_access))
      .assertIsDisplayed()

    compose.onNodeWithText(context.getString(R.string.settings_focus_mode)).performClick()
    compose.onNodeWithText(context.getString(R.string.focus_access_title)).assertIsDisplayed()
    assertEquals("nothing is opened before the user goes on", 0, asked)
    compose.onNodeWithText(context.getString(R.string.focus_access_continue)).performClick()

    assertTrue(settings.focusMode.value)
    assertEquals(1, asked)
  }

  @Test
  fun notNowAsksForNothing() {
    var asked = 0
    showFocusSetting(allowed = false) { asked++ }

    compose.onNodeWithText(context.getString(R.string.settings_focus_mode)).performClick()
    compose.onNodeWithText(context.getString(R.string.focus_access_not_now)).performClick()

    compose.onNodeWithText(context.getString(R.string.focus_access_title)).assertDoesNotExist()
    assertEquals(0, asked)
  }
}
