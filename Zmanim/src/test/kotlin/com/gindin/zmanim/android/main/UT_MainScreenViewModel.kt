/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.Event
import app.cash.turbine.test
import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.location.store.LocationStore
import com.gindin.zmanim.android.main.MainScreenFixtures.september7
import com.gindin.zmanim.android.main.MainScreenFixtures.september7Zmanim
import com.gindin.zmanim.android.main.MainScreenFixtures.september7ZmanimWithSecondsAndAChoice
import com.gindin.zmanim.android.main.MainScreenFixtures.september9
import com.gindin.zmanim.android.main.MainScreenFixtures.september9Zmanim
import com.gindin.zmanim.android.main.MainScreenFixtures.shown
import com.gindin.zmanim.android.main.MainScreenFixtures.yonkers
import com.gindin.zmanim.android.main.MainScreenFixtures.yonkersFixedAt
import com.gindin.zmanim.android.prefs.PersonalPreferences
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import com.gindin.zmanlib.location.ZmanimLocation
import com.gindin.zmanlib.zman.Zman
import com.gindin.zmanlib.zman.Zmanim
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_MainScreenViewModel {

  private val context: Context = ApplicationProvider.getApplicationContext()

  private val dispatcher = StandardTestDispatcher()

  private val clock =
    Clock.fixed(Instant.parse("2026-09-07T16:00:00Z"), ZoneId.of("America/New_York"))

  private val locationStore = LocationStore()

  private var refreshes = 0

  private val chosen = mutableListOf<Zman>()

  // Made in each test after the main dispatcher is the test's, since its scope runs on main.
  private val viewModel by lazy {
    MainScreenViewModel(
      locationStore,
      SharedPrefsItemSettingsChanges(context),
      SelectedDateStore { clock },
      DayHeaderBuilder(context),
      DayItemsBuilder(context, dispatcher),
      LocationRefresher { refreshes++ },
      ZmanChoiceSaver { chosen += it },
    )
  }

  @Before fun mainIsTheTestDispatcher() = Dispatchers.setMain(dispatcher)

  @After fun resetMainDispatcher() = Dispatchers.resetMain()

  @Test
  fun beforeAnyLocationThereIsTheDateAndNoPlaceOrItems() =
    runTest(dispatcher) {
      viewModel.state.test {
        advanceUntilIdle()
        val state = expectMostRecentItem()

        assertEquals("Mon, Sep 7, 2026", state.header.civilDate)
        assertNull(state.header.placeName)
        assertEquals(emptyList<DayItem>(), state.items)
        assertFalse(state.locating)
      }
    }

  @Test
  fun locatingWhileTheRequestIsUnanswered() =
    runTest(dispatcher) {
      viewModel.state.test {
        locationStore.beginRequest()
        advanceUntilIdle()
        assertTrue(expectMostRecentItem().locating)

        locationStore.publishFirst(LocationAnswer.Found(yonkers))
        advanceUntilIdle()
        assertFalse(expectMostRecentItem().locating)
      }
    }

  @Test
  fun aLocationAnswerBringsTheDaysItems() =
    runTest(dispatcher) {
      viewModel.state.test {
        locationStore.publishFirst(LocationAnswer.Found(yonkers))
        advanceUntilIdle()
        val state = expectMostRecentItem()

        assertEquals("Yonkers, NY", state.header.placeName)
        assertEquals(september7Zmanim, state.items.shown())
      }
    }

  @Test
  fun aFailureWithNoLastKnownPlaceHasNoItemsAndNoPlace() =
    runTest(dispatcher) {
      viewModel.state.test {
        locationStore.publishFirst(
          LocationAnswer.Failed(LocationError(LocationError.Code.NO_PERMISSIONS), null)
        )
        advanceUntilIdle()
        val state = expectMostRecentItem()

        assertEquals(emptyList<DayItem>(), state.items)
        assertNull(state.header.placeName)
      }
    }

  // A failure before any place has been shown leaves the screen without one, whatever place the
  //  failure carries.
  @Test
  fun aFirstFailureWithALastKnownPlaceStillShowsNoPlace() =
    runTest(dispatcher) {
      viewModel.state.test {
        locationStore.publishFirst(
          LocationAnswer.Failed(LocationError(LocationError.Code.NO_PERMISSIONS), yonkers)
        )
        advanceUntilIdle()
        val state = expectMostRecentItem()

        assertNull(state.header.placeName)
        assertEquals(emptyList<DayItem>(), state.items)
      }
    }

  @Test
  fun aFailureAfterAFoundPlaceKeepsThatPlaceAndItsDay() =
    runTest(dispatcher) {
      val unnamedFix = ZmanimLocation.Builder().atLatitude(47.62).atLongitude(-122.35).build()
      for (lastKnown in listOf(unnamedFix, null)) {
        locationStore.publishFirst(LocationAnswer.Found(yonkers))
        viewModel.state.test {
          advanceUntilIdle()
          locationStore.beginRequest()
          locationStore.publishFirst(
            LocationAnswer.Failed(LocationError(LocationError.Code.PLACE_NOT_FOUND), lastKnown)
          )
          advanceUntilIdle()
          val state = expectMostRecentItem()

          assertEquals("Yonkers, NY", state.header.placeName)
          assertEquals(september7Zmanim, state.items.shown())
        }
      }
    }

  // The place shown outlives a pause in collecting longer than the state's sharing timeout, as when
  //  the user leaves the screen and comes back.
  @Test
  fun theShownPlaceSurvivesALongPauseInCollecting() =
    runTest(dispatcher) {
      // Made before the place is found, so that the place is not where the ViewModel starts.
      viewModel.state
      locationStore.publishFirst(LocationAnswer.Found(yonkers))
      viewModel.state.test {
        advanceUntilIdle()
        assertEquals("Yonkers, NY", expectMostRecentItem().header.placeName)
      }

      advanceTimeBy(6.seconds)
      locationStore.beginRequest()
      locationStore.publishFirst(
        LocationAnswer.Failed(LocationError(LocationError.Code.NO_PERMISSIONS), null)
      )

      viewModel.state.test {
        advanceUntilIdle()
        val state = expectMostRecentItem()
        assertEquals("Yonkers, NY", state.header.placeName)
        assertEquals(september7Zmanim, state.items.shown())
      }
    }

  @Test
  fun theFirstStateShowsThePlaceTheStoreAlreadyHas() {
    locationStore.publishFirst(LocationAnswer.Found(yonkers))
    locationStore.beginRequest()

    val first = viewModel.state.value

    assertEquals("Yonkers, NY", first.header.placeName)
    assertTrue(first.locating)
  }

  @Test
  fun aDateChangeBringsTheNewDaysHeaderAndItems() =
    runTest(dispatcher) {
      locationStore.publishFirst(LocationAnswer.Found(yonkers))
      viewModel.state.test {
        viewModel.selectDate(september9)
        advanceUntilIdle()
        val selected = expectMostRecentItem()
        assertEquals("Wed, Sep 9, 2026", selected.header.civilDate)
        assertEquals(september9Zmanim, selected.items.shown())

        viewModel.previousDay()
        viewModel.previousDay()
        advanceUntilIdle()
        val back = expectMostRecentItem()
        assertEquals("Mon, Sep 7, 2026", back.header.civilDate)
        assertEquals(september7Zmanim, back.items.shown())
      }
    }

  @Test
  fun changingAZmanChoiceOrShowingSecondsRebuildsTheItems() =
    runTest(dispatcher) {
      locationStore.publishFirst(LocationAnswer.Found(yonkers))
      viewModel.state.test {
        advanceUntilIdle()
        assertEquals(september7Zmanim, expectMostRecentItem().items.shown())

        context
          .getSharedPreferences(ZmanimPrefs.ZMANIM_SELECTION.name, Context.MODE_PRIVATE)
          .edit()
          .putString(Zmanim.Type.Alot.displayName, "GR'A 96 Minutes Zmaniyot")
          .commit()
        advanceUntilIdle()
        assertEquals(
          "GR'A 96 Minutes Zmaniyot",
          expectMostRecentItem().items.shown().first().second,
        )

        context
          .getSharedPreferences(ZmanimPrefs.PERSONAL.name, Context.MODE_PRIVATE)
          .edit()
          .putBoolean(PersonalPreferences.Prefs.SHOW_SECONDS.name, true)
          .commit()
        advanceUntilIdle()
        assertEquals(
          september7ZmanimWithSecondsAndAChoice,
          expectMostRecentItem().items.shown(),
        )
      }
    }

  // Swiping twice quickly: every state shows one day in both its header and its items.
  @Test
  fun twoQuickNextDaysEndOnTheSameDayInHeaderAndItems() =
    runTest(dispatcher) {
      locationStore.publishFirst(LocationAnswer.Found(yonkers))
      val zmanimByDate =
        mapOf("Mon, Sep 7, 2026" to september7Zmanim, "Wed, Sep 9, 2026" to september9Zmanim)

      viewModel.state.test {
        advanceUntilIdle()
        viewModel.nextDay()
        viewModel.nextDay()
        advanceUntilIdle()

        val states =
          cancelAndConsumeRemainingEvents().filterIsInstance<Event.Item<MainScreenState>>().map {
            it.value
          }
        val last = states.last()
        assertEquals("Wed, Sep 9, 2026", last.header.civilDate)
        assertEquals(september9Zmanim, last.items.shown())
        for (state in states.filter { it.items.isNotEmpty() }) {
          assertEquals(zmanimByDate[state.header.civilDate], state.items.shown())
        }
      }
    }

  @Test
  fun refreshAsksForTheLocation() {
    viewModel.refresh()
    assertEquals(1, refreshes)
  }

  // The place in each answer counts, even when it equals the one shown: a newer fix at the same
  //  place has a newer time, which the place's details show.
  @Test
  fun aNewerAnswerAtAnEqualPlaceShowsItsDetails() =
    runTest(dispatcher) {
      val later = yonkersFixedAt(LATER_FIX_TIME)
      locationStore.publishFirst(LocationAnswer.Found(yonkers))
      viewModel.state.test {
        advanceUntilIdle()
        assertEquals(yonkers.toString(), expectMostRecentItem().header.placeDetails)

        locationStore.publishFirst(LocationAnswer.Found(later), locationStore.beginRequest())
        advanceUntilIdle()
        assertEquals(later.toString(), expectMostRecentItem().header.placeDetails)
      }
    }

  @Test
  fun theStateCarriesTheDayAndThePlaceItShows() =
    runTest(dispatcher) {
      viewModel.state.test {
        advanceUntilIdle()
        val before = expectMostRecentItem()
        assertEquals(september7, before.date)
        assertNull(before.location)

        locationStore.publishFirst(LocationAnswer.Found(yonkers))
        viewModel.selectDate(september9)
        advanceUntilIdle()
        val after = expectMostRecentItem()
        assertEquals(september9, after.date)
        assertEquals(yonkers, after.location)
      }
    }

  @Test
  fun choosingAZmanSavesTheChoice() {
    val zman = september7.getZmanim(yonkers).first().getByName("GR'A 96 Minutes Zmaniyot")!!

    viewModel.chooseZman(zman)

    assertEquals(listOf(zman), chosen)
  }

  private companion object {
    const val LATER_FIX_TIME = 60_000L
  }
}
