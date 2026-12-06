/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine.rules

import com.gindin.prayerengine.model.Rule

/** Decides whether a day rule holds for the date and service the evaluator was made for. */
public fun interface RuleEvaluator {
  /** Returns true when [rule] holds. */
  public fun holds(rule: Rule): Boolean
}
