/*
 * Copyright (c) 2027. Jay R. Gindin
 */

package com.gindin.zehutyosef.settings

import android.content.SharedPreferences
import com.gindin.zehutyosef.reader.ReaderFont

// Set in the reader's settings once the old choices have been looked at, carried or not.
private const val CARRIED_KEY = "legacyCarried_v1"

// The old app's keys and defaults, as its settings screen (res/xml/preferences.xml) wrote them.
private const val OLD_FONT = "pref_font_choice"
private const val OLD_SIZE = "pref_font_size"
private const val OLD_KEEP_SCREEN_ON = "pref_keep_screen_on"
private const val OLD_FULL_SCREEN = "pref_full_screen_on"
private const val OLD_DEFAULT_FONT = "font_taamey_david"
private const val OLD_DEFAULT_SIZE = "14"
private const val OLD_DEFAULT_SIZE_SP = 14f

private val OLD_FONTS =
  mapOf(
    "font_shlomo" to ReaderFont.SHLOMO,
    "font_taamey_frank" to ReaderFont.TAAMEY_FRANK,
    "font_taamey_david" to ReaderFont.TAAMEY_DAVID,
    "font_taamey_ashkenaz" to ReaderFont.TAAMEY_ASHKENAZ,
  )

/**
 * Copies the Bar Mitzvah app's old choices, kept in [old] under the keys its Java settings screen
 * used, into the reader's settings in [reader], the first time the reader runs and never again.
 *
 * It copies when the app was [upgraded] over an earlier version, or when [old] holds any of the
 * choices; a fresh install keeps the reader's defaults. The old app stored a choice only once the
 * user changed it, so a choice it does not hold carries the old app's default, which is what the
 * user saw. A value that cannot be read is skipped, and the reader's default stays. [old] is left
 * as it is.
 */
fun carryLegacySettings(old: SharedPreferences, reader: SharedPreferences, upgraded: Boolean) {
  if (reader.getBoolean(CARRIED_KEY, false)) return
  val stored = listOf(OLD_FONT, OLD_SIZE, OLD_KEEP_SCREEN_ON, OLD_FULL_SCREEN).any(old::contains)
  if (upgraded || stored) {
    val settings = ReaderSettings(reader)
    old.string(OLD_FONT, OLD_DEFAULT_FONT)?.let(OLD_FONTS::get)?.let(settings::setFont)
    old.string(OLD_SIZE, OLD_DEFAULT_SIZE)?.toFloatOrNull()?.let {
      settings.setTextScale(it / OLD_DEFAULT_SIZE_SP)
    }
    old.boolean(OLD_KEEP_SCREEN_ON)?.let(settings::setKeepScreenOn)
    old.boolean(OLD_FULL_SCREEN)?.let(settings::setFocusMode)
  }
  reader.edit().putBoolean(CARRIED_KEY, true).apply()
}

// The stored string, the default when none is stored, or null when the value is not a string.
private fun SharedPreferences.string(key: String, default: String): String? =
  if (contains(key)) all[key] as? String else default

// The stored boolean, true (both old defaults) when none is stored, or null when it is not one.
private fun SharedPreferences.boolean(key: String): Boolean? =
  if (contains(key)) all[key] as? Boolean else true
