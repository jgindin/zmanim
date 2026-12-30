/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine.model

import kotlinx.serialization.Serializable

/** The whole book: a format version and the tree of sections. */
@Serializable public data class Book(val formatVersion: Int, val sections: List<Section>)

/**
 * A table-of-contents entry, optionally pointing at a prayer and an anchor in it. A section that
 * opens a whole prayer may name the [service] the prayer is said at, so a reader can find a day's
 * services without reading every prayer.
 */
@Serializable
public data class Section(
  val id: String,
  val title: String,
  val prayerId: String? = null,
  val anchorId: String? = null,
  val children: List<Section> = emptyList(),
  val service: Service? = null,
) {
  init {
    require(service == null || (prayerId != null && anchorId == null)) {
      "Only a section that opens a whole prayer names a service: $id"
    }
  }
}

/**
 * One prayer: its blocks and the notes they refer to. [service] is the service it is said at, or
 * null for one said at any time of day, such as a blessing after food, whose conditions use no rule
 * that depends on the service ([Rule.dependsOnService]).
 */
@Serializable
public data class Prayer(
  val id: String,
  val title: String,
  val service: Service? = null,
  val blocks: List<Block>,
  val notes: List<Note>,
)
