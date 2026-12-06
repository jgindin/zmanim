/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine.model

import kotlinx.serialization.Serializable

/** The service a prayer belongs to. */
@Serializable
public enum class Service {
  SHACHRIT,
  MINCHA,
  ARVIT,
}

/** A community custom whose wording differs from the printed text. */
@Serializable
public enum class Custom {
  RHODESLI,
  TURKISH,
}

/** A day rule that a condition can test. */
@Serializable
public enum class Rule {
  TACHANUN,
  PUBLIC_FAST,
  ROSH_CHODESH,
  HANUKKAH,
  PURIM,
  TEN_DAYS_OF_REPENTANCE,
  BAREKHENU_SUMMER,
  MORID_HATAL,
  EREV_SHABBAT,
}

/** Who is speaking, for conditions that depend on the role. */
@Serializable
public enum class SpeakerRole {
  HAZZAN_REPETITION,
  INDIVIDUAL,
}

/** The role a rubric plays. */
@Serializable
public enum class RubricRole {
  INSTRUCTION,
  WHO_SAYS,
}

/** The kind of a note. */
@Serializable
public enum class NoteKind {
  SOURCE,
  ACTION,
  WHEN,
  ALT_WORDING,
}

/** A test on the day, the custom or the speaker; all the fields that are set must hold. */
@Serializable
public data class Condition(
  val rule: Rule? = null,
  val negated: Boolean = false,
  val custom: Custom? = null,
  val role: SpeakerRole? = null,
)
