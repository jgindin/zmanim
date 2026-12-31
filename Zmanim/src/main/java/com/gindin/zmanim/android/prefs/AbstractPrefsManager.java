/*
 * Copyright (c) 2021. Jay R. Gindin
 */

package com.gindin.zmanim.android.prefs;

import com.gindin.zmanim.android.ZmanimActivity;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.StringRes;

/**
 *
 */
public abstract class AbstractPrefsManager {

  /** The activity, for reading its preferences. */
  protected final ZmanimActivity                            activity;

  protected final SharedPreferences                         prefs;



  protected AbstractPrefsManager(
    ZmanimPrefs         prefsType,
    ZmanimActivity      activity
    ) {
    this.activity = activity;
    prefs = activity.getSharedPreferences( prefsType.name(), Context.MODE_PRIVATE );
  }


  /**
   * Called at app startup to perform any upgrade tasks.
   *
   * @param thisCodeVersion The current code version
   * @param lastKnownCodeVersion The last code version which was installed
   *
   * @return Identifier of release notes to display or -1 if there are none.
   */
  public abstract @StringRes int onHandleUpgrade(
    int thisCodeVersion,
    int lastKnownCodeVersion
  );


  public boolean getBoolean(
    String  prefName,
    boolean defaultValue
  ) {

    return prefs.getBoolean( prefName, defaultValue );
  }


}  // End of AbstractPrefsManager class
