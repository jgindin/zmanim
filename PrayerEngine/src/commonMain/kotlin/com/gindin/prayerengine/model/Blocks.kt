/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A top-level piece of a prayer. */
@Serializable
public sealed interface Block {
  public val id: String
}

/** A heading of the given level. */
@Serializable
@SerialName("Heading")
public data class Heading(override val id: String, val text: String, val level: Int) : Block

/** A paragraph made of segments. */
@Serializable
@SerialName("Paragraph")
public data class Paragraph(override val id: String, val segments: List<Segment>) : Block

/** An instruction or a statement of who says what, optionally conditional. */
@Serializable
@SerialName("Rubric")
public data class Rubric(
  override val id: String,
  val runs: List<Run>,
  val role: RubricRole,
  val condition: Condition? = null,
) : Block

/** Blocks that apply only when the condition holds. */
@Serializable
@SerialName("Conditional")
public data class Conditional(
  override val id: String,
  val condition: Condition,
  val blocks: List<Block>,
) : Block

/**
 * A passage the book prints in a frame, such as Modim D'Rabbanan, with its [title], if it has one,
 * inside the frame. The title is part of the passage, not a heading of the prayer.
 */
@Serializable
@SerialName("Framed")
public data class Framed(override val id: String, val title: String?, val blocks: List<Block>) :
  Block

/** The unit that bookmarks and translations attach to. */
@Serializable public data class Segment(val id: String, val runs: List<Run>)
