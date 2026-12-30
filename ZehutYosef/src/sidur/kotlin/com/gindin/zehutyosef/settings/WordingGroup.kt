/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.settings

import com.gindin.zehutyosef.reader.BookChoice

/**
 * Choices that offer the same wordings, such as one in each service's Amidah, so one answer applies
 * to all of them. [entries] are in the book's order; the first stands for the group.
 */
internal data class WordingGroup(val entries: List<BookChoice>) {
  val first: BookChoice
    get() = entries.first()

  /** The ids of every choice in the group, each set when the group's answer changes. */
  val choiceIds: List<String>
    get() = entries.map { it.choice.id }

  /** The prayers the group's choices are in, each once, in the book's order. */
  val prayerTitles: List<String>
    get() = entries.map { it.prayerTitle }.distinct()
}

/**
 * [choices] grouped by the wordings they offer: choices whose options have the same words, in the
 * same order, are one group. The groups keep the order of their first choice.
 */
internal fun groupWordings(choices: List<BookChoice>): List<WordingGroup> =
  choices.groupBy { entry -> entry.choice.options.map { it.runs } }.values.map(::WordingGroup)
