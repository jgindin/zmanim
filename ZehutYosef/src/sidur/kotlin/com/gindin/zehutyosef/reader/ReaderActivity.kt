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
import com.gindin.prayerengine.model.Book
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Section
import com.gindin.zehutyosef.bookmarks.BOOKMARKS_FILE
import com.gindin.zehutyosef.bookmarks.BookmarkStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The siddur reader: shows the first prayer that the book's table of contents points at. */
class ReaderActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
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

  private fun firstPrayerId(sections: List<Section>): String? = sections.firstNotNullOfOrNull {
    it.prayerId ?: firstPrayerId(it.children)
  }
}
