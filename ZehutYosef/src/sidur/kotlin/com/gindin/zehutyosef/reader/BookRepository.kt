/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.res.AssetManager
import com.gindin.prayerengine.BookJson
import com.gindin.prayerengine.model.Book
import com.gindin.prayerengine.model.Prayer

/** Reads the siddur from the app's assets: `book/book.json` and one `book/<prayerId>.json` each. */
class BookRepository(private val assets: AssetManager) {
  fun book(): Book = BookJson.decodeBook(read("book/book.json"))

  fun prayer(id: String): Prayer = BookJson.decodePrayer(read("book/$id.json"))

  private fun read(path: String): String =
    assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
}
