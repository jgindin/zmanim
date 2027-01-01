/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import com.gindin.prayerengine.model.Section
import com.gindin.prayerengine.model.Service

/** A service in the drawer's Today section: the [section] that opens its prayer. */
data class TodayPrayer(val service: Service, val section: Section, val isNow: Boolean)

/** The services the Today section lists, in the order of the day. */
private val DAY_ORDER = listOf(Service.SHACHRIT, Service.MINCHA, Service.ARVIT)

/**
 * The day's prayers, in the order of the day: for each service, the first section in [sections]
 * (depth first) that opens a whole prayer said at it. A service with no such section is not
 * converted yet and is left out. The one for [now] is marked; none is when [now] is null.
 */
internal fun todayPrayers(sections: List<Section>, now: Service?): List<TodayPrayer> =
  DAY_ORDER.mapNotNull { service ->
    sectionFor(sections, service)?.let { TodayPrayer(service, it, isNow = service == now) }
  }

private fun sectionFor(sections: List<Section>, service: Service): Section? =
  sections.firstNotNullOfOrNull {
    if (it.service == service) it else sectionFor(it.children, service)
  }

/**
 * The sections in [sections] (depth first) that gather prayers said at any time of day, such as the
 * blessings on food: each holds only sections that open a whole prayer at no service.
 */
internal fun anyTimeGroups(sections: List<Section>): List<Section> = sections.flatMap {
  if (isAnyTimeGroup(it)) listOf(it) else anyTimeGroups(it.children)
}

private fun isAnyTimeGroup(section: Section): Boolean =
  section.children.isNotEmpty() &&
    section.children.all { it.prayerId != null && it.anchorId == null && it.service == null }
