/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import com.gindin.prayerengine.model.Section
import com.gindin.prayerengine.model.Service
import org.junit.Assert.assertEquals
import org.junit.Test

class UT_TodayPrayer {
  private val arvit = Section("a", "Arvit", prayerId = "arvit", service = Service.ARVIT)
  private val mincha = Section("m", "Mincha", prayerId = "mincha", service = Service.MINCHA)

  private val sections =
    listOf(
      Section(
        "weekday",
        "Weekday",
        children =
          listOf(
            // A place inside a prayer is not where its service starts.
            Section("m-part", "Part", prayerId = "mincha", anchorId = "h2"),
            arvit,
            mincha,
          ),
      ),
      Section(
        "later",
        "Later",
        children = listOf(Section("m2", "Other", "mincha2", service = Service.MINCHA)),
      ),
    )

  @Test
  fun eachConvertedServiceInTheOrderOfTheDay() {
    val today = todayPrayers(sections, now = null)
    assertEquals(listOf(Service.MINCHA, Service.ARVIT), today.map { it.service })
    // The first section of each service wins.
    assertEquals(listOf(mincha, arvit), today.map { it.section })
    assertEquals(listOf(false, false), today.map { it.isNow })
  }

  @Test
  fun theServiceNowIsMarked() {
    assertEquals(listOf(false, true), todayPrayers(sections, Service.ARVIT).map { it.isNow })
    // Shacharit is not converted, so nothing is marked for it.
    assertEquals(listOf(false, false), todayPrayers(sections, Service.SHACHRIT).map { it.isNow })
  }
}
