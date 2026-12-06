/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Section
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The siddur reader: shows the first prayer that the book's table of contents points at. */
class ReaderActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val repository = BookRepository(assets)
    setContent {
      val prayer by
        produceState<Prayer?>(initialValue = null) {
          value =
            withContext(Dispatchers.IO) {
              firstPrayerId(repository.book().sections)?.let { repository.prayer(it) }
            }
        }
      prayer?.let { PrayerScreen(it, ReaderStyle()) }
    }
  }

  private fun firstPrayerId(sections: List<Section>): String? = sections.firstNotNullOfOrNull {
    it.prayerId ?: firstPrayerId(it.children)
  }
}
