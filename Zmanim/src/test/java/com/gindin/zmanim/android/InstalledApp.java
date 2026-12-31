/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android;

import com.gindin.zmanim.android.prefs.ZmanimPrefs;

import android.content.Context;

/**
 * Saved state for tests of the main screen that are not about the first run. Robolectric starts each test from a
 *  fresh install, whose first run welcomes the user and holds the location work until the welcome is dismissed.
 */
public final class InstalledApp {

  private InstalledApp() {
  }


  /** Records this version as the one that last ran, as for someone who has used the app before. */
  public static void upToDate( Context context ) {

    context.getSharedPreferences( ZmanimPrefs.VERSION.name(), Context.MODE_PRIVATE )
      .edit()
      .putInt( "lastKnownCodeVersion", BuildConfig.VERSION_CODE )
      .commit();
  }

}  // End of InstalledApp class
