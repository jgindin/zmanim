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

  /**
   * A night of Rosh Chodesh on which Arvit opens with Barekhi Nafshi: every night of it for the
   * Rhodesli custom, only the first night of a two-day Rosh Chodesh for the Turkish.
   */
  BAREKHI_NAFSHI,

  /** A day of the Omer: 16 Nissan through 5 Sivan. */
  OMER,

  /** Shabbat. */
  SHABBAT,

  /** A day of Yom Tov, including Rosh Hashana and the second days. */
  YOM_TOV,

  /** A day of Hol HaMoed, Hoshana Rabba included. */
  CHOL_HAMOED,

  /** A day of Pesach, its Yom Tov days and Hol HaMoed. */
  PESACH,

  /** A day of Shavuot. */
  SHAVUOT,

  /** A day of Sukkot through Hoshana Rabba, its Yom Tov days and Hol HaMoed. */
  SUKKOT,

  /** Shemini Atzeret or Simhat Torah, which the prayers name as one day. */
  SHEMINI_ATZERET,

  /** A day of Rosh Hashana. */
  ROSH_HASHANA,
}

/** Whether the rule's answer depends on the service as well as the day. */
public val Rule.dependsOnService: Boolean
  get() = this == Rule.TACHANUN || this == Rule.BAREKHENU_SUMMER || this == Rule.MORID_HATAL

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

/**
 * A test on the day, the custom, the speaker or the reader's answer; all the parts that are set
 * must hold.
 *
 * The day test holds when [rules] is empty or at least one listed rule holds. With [negated] it is
 * inverted: it holds when none of the listed rules holds. [negated] needs at least one rule, since
 * there is nothing to invert otherwise. [option] holds when the reader has chosen that option of
 * one of the prayer's [Selection]s.
 */
@Serializable
public data class Condition(
  val rules: List<Rule> = emptyList(),
  val negated: Boolean = false,
  val custom: Custom? = null,
  val role: SpeakerRole? = null,
  val option: String? = null,
) {
  init {
    require(rules.isNotEmpty() || !negated) { "A negated condition must name at least one rule" }
  }
}
