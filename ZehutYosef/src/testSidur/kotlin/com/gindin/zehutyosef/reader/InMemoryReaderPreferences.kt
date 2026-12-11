/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import com.gindin.prayerengine.model.Custom
import kotlinx.coroutines.flow.MutableStateFlow

/** [ReaderPreferences] that live as long as the object does. */
class InMemoryReaderPreferences(
  custom: Custom = Custom.RHODESLI,
  wordings: Map<String, String> = emptyMap(),
  style: ReaderStyle = ReaderStyle(),
  useLocation: Boolean = true,
) : ReaderPreferences {
  override val custom = MutableStateFlow(custom)
  override val wordings = MutableStateFlow(wordings)
  override val style = MutableStateFlow(style)
  override val useLocation = MutableStateFlow(useLocation)
}
