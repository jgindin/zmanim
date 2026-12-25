/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.di.AppGraph
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.main.MainScreenFixtures.yonkers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_MainScreenViewModelFactory {

  private val graph = AppGraph.from(ApplicationProvider.getApplicationContext())

  private class Owner : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
  }

  private fun viewModelOf(owner: ViewModelStoreOwner): MainScreenViewModel =
    ViewModelProvider(owner, graph.mainScreenViewModelFactory)[MainScreenViewModel::class.java]

  // The ViewModel reads the app's location store, and each screen has its own ViewModel, which its
  //  owner keeps and clears.
  @Test
  fun eachOwnerGetsItsOwnViewModelOnTheAppsStore() {
    val owner = Owner()
    graph.locationStore.publishFirst(LocationAnswer.Found(yonkers))

    val viewModel = viewModelOf(owner)

    assertEquals("Yonkers, NY", viewModel.state.value.header.placeName)
    assertSame(viewModel, viewModelOf(owner))
    assertNotSame(viewModel, viewModelOf(Owner()))
  }

  // Each screen has its own selected day, so a new screen opens on today, whatever day another
  //  screen picked.
  @Test
  fun aNewScreenStartsOnTodayAfterAnotherPickedADay() {
    val today = SelectedDateStore { graph.clock }.date.value
    viewModelOf(Owner()).selectDate(today.tomorrow())

    assertEquals(today, viewModelOf(Owner()).state.value.date)
  }

  @Test(expected = IllegalArgumentException::class)
  fun itMakesNoOtherViewModel() {
    graph.mainScreenViewModelFactory.create(OtherViewModel::class.java)
  }

  private class OtherViewModel : ViewModel()
}
