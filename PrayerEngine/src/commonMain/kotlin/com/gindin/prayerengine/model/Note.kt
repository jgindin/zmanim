/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine.model

import kotlinx.serialization.Serializable

/** A note on a prayer; a WHEN note names the conditional it explains in [attachedTo]. */
@Serializable
public data class Note(
  val id: String,
  val kind: NoteKind,
  val runs: List<Run>,
  val attachedTo: String? = null,
)
