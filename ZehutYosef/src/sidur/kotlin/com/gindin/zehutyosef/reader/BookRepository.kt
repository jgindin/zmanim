/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.res.AssetManager
import com.gindin.prayerengine.BookJson
import com.gindin.prayerengine.model.Book
import com.gindin.prayerengine.model.Prayer

/**
 * Reads the siddur: `book/book.json` and one `book/<prayerId>.json` each. [read] gives the text at
 * a path; the app's own is its assets.
 */
class BookRepository(private val read: (path: String) -> String) {
  constructor(
    assets: AssetManager
  ) : this({ path -> assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() } })

  fun book(): Book = BookJson.decodeBook(read("book/book.json"))

  fun prayer(id: String): Prayer = BookJson.decodePrayer(read("book/$id.json"))
}
