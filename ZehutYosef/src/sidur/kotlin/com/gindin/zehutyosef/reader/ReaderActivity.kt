/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.gindin.prayerengine.model.Book
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Section
import com.gindin.zehutyosef.bookmarks.BOOKMARKS_FILE
import com.gindin.zehutyosef.bookmarks.BookmarkStore
import com.gindin.zehutyosef.day.LOCATION_PERMISSION
import com.gindin.zehutyosef.day.shouldAskForLocation
import com.gindin.zmanim.android.location.acquirers.PlayServicesFusedClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The siddur reader: shows the first prayer that the book's table of contents points at. */
class ReaderActivity : ComponentActivity() {
  // The answer is not needed here: with a denial the day is worked out from the clock alone, and
  //  each use of the day asks for the location again.
  private val askForLocation =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    askForLocationOnce()
    val repository = BookRepository(assets)
    val bookmarks = BookmarkStore(getSharedPreferences(BOOKMARKS_FILE, MODE_PRIVATE))
    setContent {
      val loaded by
        produceState<Pair<Book, Prayer>?>(initialValue = null) {
          value =
            withContext(Dispatchers.IO) {
              val book = repository.book()
              firstPrayerId(book.sections)?.let { book to repository.prayer(it) }
            }
        }
      loaded?.let { (book, prayer) ->
        ReaderScreen(
          book = book,
          prayer = prayer,
          style = ReaderStyle(),
          bookmarks = bookmarks,
          // One prayer is shown until the day and the prayer to show are chosen elsewhere.
          onOpenPrayer = { _, _ -> },
        )
      }
    }
  }

  // The platform dialog is shown once; after a denial the app does not ask again.
  private fun askForLocationOnce() {
    val prefs = getSharedPreferences(LOCATION_PREFS, MODE_PRIVATE)
    val grant = PlayServicesFusedClient.grantOf(this)
    if (shouldAskForLocation(grant, prefs.getBoolean(ASKED_FOR_LOCATION, false))) {
      prefs.edit().putBoolean(ASKED_FOR_LOCATION, true).apply()
      askForLocation.launch(LOCATION_PERMISSION)
    }
  }

  private fun firstPrayerId(sections: List<Section>): String? = sections.firstNotNullOfOrNull {
    it.prayerId ?: firstPrayerId(it.children)
  }
}

private const val LOCATION_PREFS = "location_permission"
private const val ASKED_FOR_LOCATION = "asked"
