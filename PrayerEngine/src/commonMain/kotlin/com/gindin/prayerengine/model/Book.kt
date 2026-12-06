/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine.model

import kotlinx.serialization.Serializable

/** The whole book: a format version and the tree of sections. */
@Serializable public data class Book(val formatVersion: Int, val sections: List<Section>)

/** A table-of-contents entry, optionally pointing at a prayer and an anchor in it. */
@Serializable
public data class Section(
  val id: String,
  val title: String,
  val prayerId: String? = null,
  val anchorId: String? = null,
  val children: List<Section> = emptyList(),
)

/** One prayer: its blocks and the notes they refer to. */
@Serializable
public data class Prayer(
  val id: String,
  val title: String,
  val service: Service,
  val blocks: List<Block>,
  val notes: List<Note>,
)
