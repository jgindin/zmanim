/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.settings

import android.content.SharedPreferences
import com.gindin.prayerengine.model.Custom
import com.gindin.zehutyosef.reader.NoteStyle
import com.gindin.zehutyosef.reader.ReaderFont
import com.gindin.zehutyosef.reader.ReaderPreferences
import com.gindin.zehutyosef.reader.ReaderStyle
import com.gindin.zehutyosef.reader.ThemeChoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** The preference file that holds the reader's settings; the backup rules name it too. */
const val READER_SETTINGS_FILE = "reader_settings"

/** The smallest and largest text scale. */
const val MIN_TEXT_SCALE = 0.7f
const val MAX_TEXT_SCALE = 2.0f

private const val CUSTOM_KEY = "custom_v1"
private const val NOTE_STYLE_KEY = "noteStyle_v1"
private const val THEME_KEY = "theme_v1"
private const val FONT_KEY = "font_v1"
private const val TEXT_SCALE_KEY = "textScale_v1"
private const val KEEP_SCREEN_ON_KEY = "keepScreenOn_v1"
private const val USE_LOCATION_KEY = "useLocation_v1"
private const val FOCUS_MODE_KEY = "focusMode_v1"
private const val WORDING_PREFIX = "wording_"
private const val WORDING_SUFFIX = "_v1"

/**
 * The reader's settings, kept in [prefs] (the file [READER_SETTINGS_FILE]) under keys that end in
 * `_v1`. A setting that is missing or unreadable has its default. Each setter saves at once and
 * tells the flows, so the reader changes as the user edits. [style] is the flow of the settings
 * that change how the text looks.
 *
 * Wordings are one key per choice, `wording_<choiceId>_v1`; a choice with none shows its printed
 * (first) wording.
 */
class ReaderSettings(private val prefs: SharedPreferences) : ReaderPreferences {
  private val customFlow = MutableStateFlow(enum(CUSTOM_KEY, Custom.RHODESLI))
  private val wordingsFlow = MutableStateFlow(readWordings())
  private val styleFlow =
    MutableStateFlow(
      ReaderStyle(
        textScale = readTextScale(),
        noteStyle = enum(NOTE_STYLE_KEY, NoteStyle.MARKER),
        theme = enum(THEME_KEY, ThemeChoice.SYSTEM),
        font = enum(FONT_KEY, ReaderFont.TAAMEY_FRANK),
      )
    )
  private val keepScreenOnFlow = MutableStateFlow(stored(KEEP_SCREEN_ON_KEY) ?: true)
  private val useLocationFlow = MutableStateFlow(stored(USE_LOCATION_KEY) ?: true)
  private val focusModeFlow = MutableStateFlow(stored(FOCUS_MODE_KEY) ?: false)

  override val custom: StateFlow<Custom> = customFlow
  override val wordings: StateFlow<Map<String, String>> = wordingsFlow
  override val style: StateFlow<ReaderStyle> = styleFlow
  override val useLocation: StateFlow<Boolean> = useLocationFlow

  /** Whether the screen stays on while the reader is shown. */
  val keepScreenOn: StateFlow<Boolean> = keepScreenOnFlow

  /**
   * Whether the reader hides the system bars and turns on Do Not Disturb while it is shown; off
   * until the user turns it on.
   */
  val focusMode: StateFlow<Boolean> = focusModeFlow

  fun setCustom(custom: Custom) {
    prefs.edit().putString(CUSTOM_KEY, custom.name).apply()
    customFlow.value = custom
  }

  fun setNoteStyle(noteStyle: NoteStyle) {
    prefs.edit().putString(NOTE_STYLE_KEY, noteStyle.name).apply()
    styleFlow.update { it.copy(noteStyle = noteStyle) }
  }

  fun setTheme(theme: ThemeChoice) {
    prefs.edit().putString(THEME_KEY, theme.name).apply()
    styleFlow.update { it.copy(theme = theme) }
  }

  fun setFont(font: ReaderFont) {
    prefs.edit().putString(FONT_KEY, font.name).apply()
    styleFlow.update { it.copy(font = font) }
  }

  /** Sets the text scale, held to [MIN_TEXT_SCALE]..[MAX_TEXT_SCALE]. */
  fun setTextScale(scale: Float) {
    val kept = clampScale(scale)
    prefs.edit().putFloat(TEXT_SCALE_KEY, kept).apply()
    styleFlow.update { it.copy(textScale = kept) }
  }

  fun setKeepScreenOn(keep: Boolean) {
    prefs.edit().putBoolean(KEEP_SCREEN_ON_KEY, keep).apply()
    keepScreenOnFlow.value = keep
  }

  fun setFocusMode(on: Boolean) {
    prefs.edit().putBoolean(FOCUS_MODE_KEY, on).apply()
    focusModeFlow.value = on
  }

  fun setUseLocation(use: Boolean) {
    prefs.edit().putBoolean(USE_LOCATION_KEY, use).apply()
    useLocationFlow.value = use
  }

  /** Makes the choice [choiceId] show its option [optionId]. */
  fun setWording(choiceId: String, optionId: String) {
    prefs.edit().putString(wordingKey(choiceId), optionId).apply()
    wordingsFlow.update { it + (choiceId to optionId) }
  }

  private inline fun <reified E : Enum<E>> enum(key: String, default: E): E {
    val name = stored<String>(key)
    return enumValues<E>().firstOrNull { it.name == name } ?: default
  }

  // A value of another type than the setting's (from a file another version wrote) is as good as
  //  none, where the typed getters would throw.
  private inline fun <reified T> stored(key: String): T? = prefs.all[key] as? T

  private fun readTextScale(): Float = clampScale(stored(TEXT_SCALE_KEY) ?: 1f)

  private fun readWordings(): Map<String, String> =
    prefs.all.entries
      .filter { it.key.startsWith(WORDING_PREFIX) && it.key.endsWith(WORDING_SUFFIX) }
      .mapNotNull { (key, value) ->
        (value as? String)?.let {
          key.removePrefix(WORDING_PREFIX).removeSuffix(WORDING_SUFFIX) to it
        }
      }
      .toMap()

  private fun wordingKey(choiceId: String) = "$WORDING_PREFIX${choiceId}$WORDING_SUFFIX"

  private fun clampScale(scale: Float): Float =
    if (scale.isNaN()) 1f else scale.coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE)

  companion object {
    private var shared: ReaderSettings? = null

    /**
     * The settings over [prefs], one instance for as long as [prefs] is the same object, so the
     * activity and the view model it keeps across a rotation see each other's changes.
     */
    @Synchronized
    fun of(prefs: SharedPreferences): ReaderSettings =
      shared?.takeIf { it.prefs === prefs } ?: ReaderSettings(prefs).also { shared = it }
  }
}
