/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.res.AssetManager
import com.gindin.prayerengine.BookJson
import com.gindin.prayerengine.model.Book
import com.gindin.prayerengine.model.Choice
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

  /** Every choice in the book, each once, in reading order, with where it is. */
  fun choices(): List<BookChoice> =
    prayerIds(book().sections)
      .flatMap { id ->
        prayer(id).let { p -> choicesInContext(p).map { BookChoice(p.title, it.choice, it) } }
      }
      .distinctBy { it.choice.id }
}

/**
 * A [choice] that the book offers, the title of the prayer it is in, and its [context]: the section
 * and the words around it.
 */
data class BookChoice(
  val prayerTitle: String,
  val choice: Choice,
  val context: ChoiceInContext = ChoiceInContext(choice),
)
