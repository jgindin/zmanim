/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.bookmarks

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_BookmarkStore {
  private val prefs: SharedPreferences =
    ApplicationProvider.getApplicationContext<Context>()
      .getSharedPreferences(BOOKMARKS_FILE, Context.MODE_PRIVATE)

  private val first = Bookmark("seg-1", "prayer-a", "Invented heading", listOf("s-1", "s-2"))
  private val second = Bookmark("seg-2", "prayer-b", "Another \"quoted\" label", emptyList())

  @Test
  fun storeRoundTrips() {
    BookmarkStore(prefs).apply {
      add(first)
      add(second)
    }
    // A new store over the same file reads what the first one wrote.
    assertEquals(listOf(first, second), BookmarkStore(prefs).all())

    BookmarkStore(prefs).remove("seg-1")
    assertEquals(listOf(second), BookmarkStore(prefs).all())
  }

  @Test
  fun addingTheSameSegmentReplacesIt() {
    val store = BookmarkStore(prefs)
    store.add(first)
    store.add(first.copy(label = "Renamed"))
    assertEquals(listOf(first.copy(label = "Renamed")), store.all())
  }

  @Test
  fun storeIgnoresUnknownVersionKey() {
    prefs.edit().putString("bookmarks_v2", """[{"future":"shape"}]""").apply()
    val store = BookmarkStore(prefs)
    assertTrue(store.all().isEmpty())

    store.add(first)
    assertEquals(listOf(first), store.all())
    // The newer app's data is left where it was.
    assertEquals("""[{"future":"shape"}]""", prefs.getString("bookmarks_v2", null))
  }

  @Test
  fun storeSurvivesCorruptJson() {
    prefs.edit().putString("bookmarks_v1", "{not json").apply()
    assertTrue(BookmarkStore(prefs).all().isEmpty())
  }
}
