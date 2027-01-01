/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.bookmarks

import android.content.SharedPreferences
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The preference file that holds the bookmarks; the backup rules name it too. */
const val BOOKMARKS_FILE = "bookmarks"

private const val KEY = "bookmarks_v2"

/**
 * A saved place: the heading, the prayer it is in, a label to show, and the ids of the sections
 * that lead to it from the book's top, outermost first. The [headingId] identifies the bookmark.
 */
data class Bookmark(
  val headingId: String,
  val prayerId: String,
  val label: String,
  val sectionPath: List<String>,
)

/**
 * The reader's bookmarks, kept in [prefs] as one JSON list under `bookmarks_v2`. A key with another
 * version suffix belongs to another version of the app and is neither read nor changed.
 */
class BookmarkStore(private val prefs: SharedPreferences) {
  fun all(): List<Bookmark> {
    val text = prefs.getString(KEY, null) ?: return emptyList()
    return try {
      Json.parseToJsonElement(text).jsonArray.map { it.jsonObject.toBookmark() }
    } catch (_: Exception) {
      // Unreadable data is the same as no bookmarks; the next add rewrites it.
      emptyList()
    }
  }

  /** Saves [bookmark], replacing the one for the same heading. */
  fun add(bookmark: Bookmark) {
    save(all().filterNot { it.headingId == bookmark.headingId } + bookmark)
  }

  /** Removes the bookmark of the heading [headingId]. */
  fun remove(headingId: String) {
    save(all().filterNot { it.headingId == headingId })
  }

  private fun save(bookmarks: List<Bookmark>) {
    prefs.edit().putString(KEY, JsonArray(bookmarks.map { it.toJson() }).toString()).apply()
  }
}

private fun Bookmark.toJson() =
  JsonObject(
    mapOf(
      "headingId" to JsonPrimitive(headingId),
      "prayerId" to JsonPrimitive(prayerId),
      "label" to JsonPrimitive(label),
      "sectionPath" to JsonArray(sectionPath.map { JsonPrimitive(it) }),
    )
  )

private fun JsonObject.toBookmark() =
  Bookmark(
    headingId = getValue("headingId").jsonPrimitive.content,
    prayerId = getValue("prayerId").jsonPrimitive.content,
    label = getValue("label").jsonPrimitive.content,
    sectionPath = getValue("sectionPath").jsonArray.map { it.jsonPrimitive.content },
  )
