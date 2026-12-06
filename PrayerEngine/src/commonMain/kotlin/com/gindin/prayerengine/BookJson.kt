/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine

import com.gindin.prayerengine.model.Book
import com.gindin.prayerengine.model.Prayer
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** Thrown when a book or prayer file is not in a format this version reads. */
public class BookFormatException(message: String, cause: Throwable? = null) :
  Exception(message, cause)

/**
 * Reads and writes the book and prayer JSON; sealed types carry a `type` discriminator. Decoding is
 * strict (unknown keys are rejected), so any new field needs a [FORMAT_VERSION] bump.
 */
public object BookJson {
  /** The format version this code reads and writes. */
  public const val FORMAT_VERSION: Int = 1

  private val json = Json {
    classDiscriminator = "type"
    ignoreUnknownKeys = false
  }

  @Serializable private class PrayerFile(val formatVersion: Int, val prayer: Prayer)

  /** Encodes [book] as JSON; its `formatVersion` must be [FORMAT_VERSION]. */
  public fun encodeBook(book: Book): String {
    require(book.formatVersion == FORMAT_VERSION) {
      "Book.formatVersion is ${book.formatVersion}; expected $FORMAT_VERSION"
    }
    return json.encodeToString(Book.serializer(), book)
  }

  /** Decodes a book, throwing [BookFormatException] for any malformed or unsupported input. */
  public fun decodeBook(text: String): Book = decode(Book.serializer(), text)

  /** Encodes [prayer] as JSON inside a versioned wrapper. */
  public fun encodePrayer(prayer: Prayer): String =
    json.encodeToString(PrayerFile.serializer(), PrayerFile(FORMAT_VERSION, prayer))

  /** Decodes a prayer, throwing [BookFormatException] for any malformed or unsupported input. */
  public fun decodePrayer(text: String): Prayer = decode(PrayerFile.serializer(), text).prayer

  private fun <T> decode(serializer: KSerializer<T>, text: String): T {
    val obj = parseRoot(text)
    val primitive = obj["formatVersion"] as? JsonPrimitive
    val version = if (primitive?.isString == false) primitive.intOrNull else null
    if (version != FORMAT_VERSION) {
      throw BookFormatException(
        "Unsupported or missing formatVersion $version; expected $FORMAT_VERSION"
      )
    }
    try {
      return json.decodeFromJsonElement(serializer, obj)
    } catch (e: IllegalArgumentException) {
      throw BookFormatException("Does not match the book format: ${e.message}", e)
    }
  }

  private fun parseRoot(text: String): JsonObject {
    val root =
      try {
        json.parseToJsonElement(text)
      } catch (e: IllegalArgumentException) {
        throw BookFormatException("Not valid JSON: ${e.message}", e)
      }
    return root as? JsonObject ?: throw BookFormatException("The root is not a JSON object")
  }
}
