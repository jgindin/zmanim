/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import me.tatarka.inject.annotations.Inject

/**
 * Makes the [MainScreenViewModel] from the app's graph, for `ViewModelProvider`, so the screen's
 * owner keeps it across a rotation and clears it when the screen goes away.
 */
@Inject
class MainScreenViewModelFactory(private val newViewModel: () -> MainScreenViewModel) :
  ViewModelProvider.Factory {

  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    require(modelClass.isAssignableFrom(MainScreenViewModel::class.java)) {
      "Makes only the main screen's ViewModel, not ${modelClass.name}"
    }
    return modelClass.cast(newViewModel())
  }
}
