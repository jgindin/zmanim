/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A piece of inline content. */
@Serializable public sealed interface Run

/** Plain text, optionally bold. */
@Serializable
@SerialName("TextRun")
public data class TextRun(val text: String, val bold: Boolean = false) : Run

/** A reference to a note. */
@Serializable @SerialName("NoteRef") public data class NoteRef(val noteId: String) : Run

/** Wording that differs by custom. */
@Serializable
@SerialName("Variant")
public data class Variant(val byCustom: Map<Custom, List<Run>>) : Run

/** Text said by the congregation during the repetition. */
@Serializable @SerialName("Response") public data class Response(val runs: List<Run>) : Run

/**
 * A short instruction inside a paragraph, such as when to add a word. It is read, not said, and it
 * stays within its paragraph so the words around it read as one line.
 */
@Serializable @SerialName("Aside") public data class Aside(val runs: List<Run>) : Run

/** Text that links to another place; a null target is pending and shows no link. */
@Serializable
@SerialName("Link")
public data class Link(val runs: List<Run>, val targetId: String? = null) : Run

/** A choice between wordings; the first option is the printed one. */
@Serializable
@SerialName("Choice")
public data class Choice(val id: String, val options: List<ChoiceOption>) : Run

/** One wording of a choice. */
@Serializable public data class ChoiceOption(val id: String, val runs: List<Run>)

/** The wording a resolver picked for a choice, kept so the reader can mark where it was. */
@Serializable
@SerialName("Chosen")
public data class Chosen(val choiceId: String, val optionId: String, val runs: List<Run>) : Run

/**
 * Words said only when the condition holds: the inline counterpart of [Conditional], for wording
 * that changes inside a sentence, such as a blessing's ending on some days.
 */
@Serializable
@SerialName("ConditionalRun")
public data class ConditionalRun(val condition: Condition, val runs: List<Run>) : Run

/**
 * A list of items that each hold on a condition, such as the foods an after-blessing names: those
 * whose conditions hold, joined by [separator] into one phrase of the sentence. The first item
 * shown has its [SeriesItem.first] words, and each one after it its [SeriesItem.following] words,
 * such as the same words with "and".
 */
@Serializable
@SerialName("Series")
public data class Series(val items: List<SeriesItem>, val separator: String = ", ") : Run

/** One item of a [Series]: shown when [condition] holds, with [first] or [following] words. */
@Serializable
public data class SeriesItem(
  val condition: Condition,
  val first: List<Run>,
  val following: List<Run>,
)
