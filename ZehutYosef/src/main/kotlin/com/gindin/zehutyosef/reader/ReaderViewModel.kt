/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gindin.prayerengine.model.Book
import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Section
import com.gindin.prayerengine.model.selectionHeadings
import com.gindin.prayerengine.resolve
import com.gindin.prayerengine.rules.ZmanLibRules
import com.gindin.zehutyosef.day.DayProvider
import com.gindin.zehutyosef.day.LiturgicalDay
import com.gindin.zmanim.android.location.acquirers.FusedLocationSource
import com.gindin.zmanlib.location.ZmanimLocation
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration as KDuration
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** What the user has chosen about how the reader works and looks. */
interface ReaderPreferences {
  val custom: StateFlow<Custom>
  val wordings: StateFlow<Map<String, String>>
  val style: StateFlow<ReaderStyle>

  /** Whether the day may be worked out from the device's location. */
  val useLocation: StateFlow<Boolean>
}

/**
 * What the reader shows: [prayer] resolved for [day] and the user's custom and wordings, from
 * [book]. [chosenDate] is the civil date the user picked, or null for today.
 */
data class ReaderState(
  val day: LiturgicalDay,
  val book: Book,
  val prayer: Prayer,
  val style: ReaderStyle,
  val chosenDate: LocalDate?,
  /** The shown prayer's choices as the book has them, by id, with every option. */
  val choices: Map<String, Choice> = emptyMap(),
  /** The shown day's Shacharit, Mincha and Arvit, as far as they are converted. */
  val today: List<TodayPrayer> = emptyList(),
  /**
   * The options of the prayer's selections that the reader has chosen, or null when they have not
   * chosen, which shows every option.
   */
  val chosen: Set<String>? = null,
  /** The heading each of the prayer's selections is asked under (see [selectionHeadings]). */
  val selectionHeadings: Map<String, String> = emptyMap(),
)

/**
 * Works out what the reader shows: the prayer for the time of day (see [DayProvider.serviceNow]),
 * or the book's first prayer when that one is not converted, or the one opened with [openPrayer];
 * resolved by the rules for the Hebrew day its own service belongs to (Arvit's is the evening's,
 * D17). The prayer first shown stays until another is opened, as the time of day moves on. The day
 * is today's unless [chooseDate] picked another. [state] is null until the book is read; today's
 * day is first worked out from the location kept (or the fallback hour) and then again once the
 * location lookup has finished. [location] is asked for the day only while [prefs] allow it;
 * otherwise the day changes at the fallback hour.
 */
class ReaderViewModel(
  private val repo: BookRepository,
  private val clock: Clock,
  location: suspend () -> ZmanimLocation?,
  private val prefs: ReaderPreferences,
  private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
  private data class Selection(
    val date: LocalDate? = null,
    val prayerId: String? = null,
    // Changes when the day is to be worked out again.
    val refreshes: Int = 0,
    // The options chosen for each prayer's selections, by prayer id.
    val chosen: Map<String, Set<String>> = emptyMap(),
  )

  private val places = KeptLocation(clock, location)
  // The kept location does the waiting, so the provider's own limit is out of the way.
  private var locationWasAllowed = prefs.useLocation.value
  private val days =
    DayProvider(
      clock,
      location = {
        val allowed = prefs.useLocation.value
        // Allowing the location again is a reason to look at once.
        if (allowed && !locationWasAllowed) places.askAgain()
        locationWasAllowed = allowed
        if (allowed) places.get() else null
      },
      timeout = KDuration.INFINITE,
    )
  private val selection = MutableStateFlow(Selection())
  // The day from the location already kept, without waiting for a lookup; it is what is shown
  //  while the lookup is under way.
  private val quickDays =
    DayProvider(
      clock,
      location = { if (prefs.useLocation.value) places.kept() else null },
      timeout = KDuration.INFINITE,
    )
  private var book: Book? = null
  // The prayer the reader opened on, once the location lookup has settled which it is.
  private var opened: String? = null
  private val failedFlow = MutableStateFlow(false)

  private data class Inputs(
    val selected: Selection,
    val custom: Custom,
    val wordings: Map<String, String>,
    val style: ReaderStyle,
  )

  @OptIn(ExperimentalCoroutinesApi::class)
  val state: StateFlow<ReaderState?> =
    combine(selection, prefs.custom, prefs.wordings, prefs.style, prefs.useLocation) {
        selected,
        custom,
        wordings,
        style,
        _ ->
        Inputs(selected, custom, wordings, style)
      }
      .transformLatest { inputs ->
        // Today's day is shown at once from what is known, then settled by the location lookup.
        if (inputs.selected.date == null) buildOrNull(inputs, lookUp = false)?.let { emit(it) }
        buildOrNull(inputs, lookUp = true)?.let { emit(it) }
      }
      .stateIn(viewModelScope, SharingStarted.Eagerly, null)

  /**
   * True when the last attempt to build [state] failed (the book or the prayer could not be read).
   * [state] then holds the last good result, if any.
   */
  val failed: StateFlow<Boolean> = failedFlow

  /**
   * Shows only the passages for [options] among the options of [prayerId]'s selections, for as long
   * as the reader is open.
   */
  fun choose(prayerId: String, options: Set<String>) = selection.update {
    it.copy(chosen = it.chosen + (prayerId to options))
  }

  /** Shows the prayers of the civil [date]'s Hebrew day, or of today when [date] is null. */
  fun chooseDate(date: LocalDate?) = selection.update { it.copy(date = date) }

  /**
   * Works out today's day again, for when the clock has moved on. The location last found is reused
   * (see [KeptLocation]). A chosen date stays as it is.
   */
  fun refresh() = selection.update {
    if (it.date == null) it.copy(refreshes = it.refreshes + 1) else it
  }

  /**
   * Works out today's day again each time it can change (at the service's boundary, the fallback
   * hour or midnight; see [LiturgicalDay.changesAt]), until the caller is cancelled. A chosen date
   * does not change, so nothing is done while one is shown.
   */
  suspend fun refreshAtEachChange() {
    state
      .map { it?.day?.changesAt }
      .distinctUntilChanged()
      .collectLatest { at ->
        if (at != null) {
          delay(
            Duration.between(clock.instant(), at).toMillis().coerceAtLeast(0) + CHANGE_MARGIN_MS
          )
          refresh()
        }
      }
  }

  /**
   * Works out today's day again with a new look at the location, for when the reader comes to the
   * foreground or the location has just been allowed.
   */
  fun refreshLocation() {
    places.askAgain()
    refresh()
  }

  /**
   * Shows the prayer [prayerId], for its own service's day. An id that the book has no section for
   * is ignored, so the current prayer stays.
   */
  fun openPrayer(prayerId: String) {
    viewModelScope.launch {
      val known = loadBook()?.let { prayerId in prayerIds(it.sections) } ?: false
      if (known) selection.update { it.copy(prayerId = prayerId) }
    }
  }

  // A read that fails (a missing or damaged asset) is reported through [failed]; cancellation is
  //  not a failure.
  @Suppress("TooGenericExceptionCaught", "SwallowedException")
  private suspend fun buildOrNull(inputs: Inputs, lookUp: Boolean): ReaderState? =
    try {
      build(inputs, lookUp).also { failedFlow.value = false }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      failedFlow.value = true
      null
    }

  @Suppress("TooGenericExceptionCaught", "SwallowedException")
  private suspend fun loadBook(): Book? =
    try {
      bookOnce()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      null
    }

  private suspend fun build(inputs: Inputs, lookUp: Boolean): ReaderState {
    val (selected, custom, wordings, style) = inputs
    val book = bookOnce()
    val provider = if (lookUp) days else quickDays
    val today =
      todayPrayers(book.sections, if (selected.date == null) provider.serviceNow() else null)
    val id =
      selected.prayerId ?: opened ?: openingPrayer(book, today).also { if (lookUp) opened = it }
    val raw = withContext(io) { repo.prayer(id) }
    val day = provider.dayFor(raw.service, selected.date)
    val chosen = selected.chosen[id]
    val prayer = raw.resolve(ZmanLibRules(day.date, raw.service, custom), custom, wordings, chosen)
    return ReaderState(
      day,
      book,
      prayer,
      style,
      selected.date,
      choicesOf(raw).associateBy { it.id },
      today,
      chosen,
      raw.selectionHeadings(),
    )
  }

  private fun openingPrayer(book: Book, today: List<TodayPrayer>): String =
    today.firstOrNull { it.isNow }?.section?.prayerId
      ?: checkNotNull(firstPrayerId(book.sections)) { "no prayer in book" }

  /**
   * Every choice in the book, with the title of the prayer it is first in; empty when the book
   * cannot be read.
   */
  @Suppress("TooGenericExceptionCaught", "SwallowedException")
  suspend fun bookChoices(): List<BookChoice> =
    try {
      withContext(io) { repo.choices() }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      emptyList()
    }

  private suspend fun bookOnce(): Book = book ?: withContext(io) { repo.book() }.also { book = it }

  private companion object {
    // A refresh waits this long past the change, so a clock a little behind the timer still finds
    //  the new day.
    const val CHANGE_MARGIN_MS = 1_000L
  }
}

/** The ids of all prayers that [sections] and their descendants point at. */
internal fun prayerIds(sections: List<Section>): Set<String> =
  sections.flatMap { listOfNotNull(it.prayerId) + prayerIds(it.children) }.toSet()

/** The id of the first prayer that [sections] and their descendants point at, in reading order. */
internal fun firstPrayerId(sections: List<Section>): String? = sections.firstNotNullOfOrNull {
  it.prayerId ?: firstPrayerId(it.children)
}

/**
 * The device's location for the reader's day, asked for only as often as needed: a location found
 * less than [MAX_AGE] ago is reused, and after a lookup that found none the next is not made for
 * [RETRY_AFTER], unless [askAgain] says to look at once. While no lookup is made, the location last
 * found is given (null if none ever was). A lookup takes at most [timeout].
 */
internal class KeptLocation(
  private val clock: Clock,
  private val lookup: suspend () -> ZmanimLocation?,
  private val timeout: KDuration = FusedLocationSource.DEFAULT_TIMEOUT,
) {
  private var kept: ZmanimLocation? = null
  private var keptAt: Instant? = null
  private var failedAt: Instant? = null
  private var mustAsk = false

  /** Makes the next [get] look again, whatever was found before. */
  fun askAgain() {
    mustAsk = true
  }

  /** The location last found, with no lookup. */
  fun kept(): ZmanimLocation? = kept

  suspend fun get(): ZmanimLocation? {
    val now = clock.instant()
    if (mustAsk || shouldLook(now)) {
      val found = lookUp()
      // Only a lookup that ran to its end answers the request to ask again.
      mustAsk = false
      if (found != null) {
        kept = found
        keptAt = now
        failedAt = null
      } else {
        failedAt = now
      }
    }
    return kept
  }

  private fun shouldLook(now: Instant): Boolean {
    val failed = failedAt
    if (failed != null && Duration.between(failed, now) < RETRY_AFTER) return false
    val at = keptAt
    return at == null || Duration.between(at, now) >= MAX_AGE
  }

  // A lookup that fails in any way found no location; the reader must still open.
  @Suppress("TooGenericExceptionCaught", "SwallowedException")
  private suspend fun lookUp(): ZmanimLocation? =
    try {
      withTimeoutOrNull(timeout) { lookup() }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      null
    }

  companion object {
    /** How long a location found is reused. */
    val MAX_AGE: Duration = Duration.ofMinutes(30)

    /** How long to leave a lookup that found nothing alone. */
    val RETRY_AFTER: Duration = Duration.ofMinutes(15)
  }
}
