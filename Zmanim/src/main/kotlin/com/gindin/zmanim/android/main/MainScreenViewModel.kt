/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gindin.zmanim.android.location.store.LocationStore
import com.gindin.zmanlib.calendar.HebrewDate
import com.gindin.zmanlib.location.ZmanimLocation
import com.gindin.zmanlib.zman.Zman
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import me.tatarka.inject.annotations.Inject

/**
 * The main screen's state, combined from the selected day, the place shown and the settings the
 * items follow, and the user's actions on it. The builders do the work; this only puts their
 * results together.
 */
@Inject
class MainScreenViewModel(
  locationStore: LocationStore,
  itemSettingsChanges: ItemSettingsChanges,
  private val dateStore: SelectedDateStore,
  private val headerBuilder: DayHeaderBuilder,
  private val itemsBuilder: DayItemsBuilder,
  private val refresher: LocationRefresher,
  private val choiceSaver: ZmanChoiceSaver,
) : ViewModel() {

  /**
   * The place the screen shows, and whether a request for the location waits for its answer. The
   * request's number makes each request's place a new one, since a place equals another at the same
   * spot even when its fix is newer, and the header shows the fix's details.
   */
  private data class Place(val location: ZmanimLocation?, val locating: Boolean, val request: Long)

  private val firstPlace =
    locationStore.state.value.let {
      Place(shownLocationAfter(null, it.answer), it.waiting, it.request)
    }

  // Held for the ViewModel's life, not only while the screen collects, so that a failure that
  //  comes while the screen is away cannot erase the place it showed.
  private val places: StateFlow<Place> =
    locationStore.state
      .scan(firstPlace) { place, snapshot ->
        Place(
          shownLocationAfter(place.location, snapshot.answer),
          snapshot.waiting,
          snapshot.request,
        )
      }
      .stateIn(viewModelScope, SharingStarted.Eagerly, firstPlace)

  // Starts with one emission, standing for the settings as they are, so the first state need not
  //  wait for a change.
  private val settingsChanges = itemSettingsChanges.changes.onStart { emit(Unit) }

  // Each state is built from one day and one place, so its header and items always agree; a newer
  //  day, place or setting cancels the build of an older one.
  @OptIn(ExperimentalCoroutinesApi::class)
  val state: StateFlow<MainScreenState> =
    combine(dateStore.date, places, settingsChanges) { date, place, _ -> date to place }
      .mapLatest { (date, place) -> stateFor(date, place) }
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MILLIS),
        MainScreenState(
          headerBuilder.build(dateStore.date.value, firstPlace.location),
          items = emptyList(),
          locating = firstPlace.locating,
          date = dateStore.date.value,
          location = firstPlace.location,
        ),
      )

  fun nextDay() = dateStore.next()

  fun previousDay() = dateStore.previous()

  fun selectDate(date: HebrewDate) = dateStore.select(date)

  /** Moves a day the user did not choose to today, as the screen comes back. */
  fun followToday() = dateStore.followToday()

  fun refresh() = refresher.refresh()

  fun chooseZman(zman: Zman) = choiceSaver.save(zman)

  private suspend fun stateFor(date: HebrewDate, place: Place) =
    MainScreenState(
      header = headerBuilder.build(date, place.location),
      items = place.location?.let { itemsBuilder.build(date, it) }.orEmpty(),
      locating = place.locating,
      date = date,
      location = place.location,
    )

  private companion object {
    // Keeps the state through a configuration change, when the screen stops collecting briefly.
    const val STOP_SHARING_AFTER_MILLIS = 5_000L
  }
}
