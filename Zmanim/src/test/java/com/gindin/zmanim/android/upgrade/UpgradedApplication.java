/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.upgrade;

import com.gindin.zmanim.android.ZmanimApplication;
import com.gindin.zmanim.android.prefs.ZmanimPrefs;

import android.content.Context;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * The app, started in a process whose data directory already holds the saved state the released app left, as after
 *  an upgrade from the Play Store. The app reads some preferences as it starts and keeps them in memory, so the
 *  files must be in place before then.
 */
public class UpgradedApplication
  extends ZmanimApplication {

  private final Map<ZmanimPrefs, Map<String, ?>>            preferencesBeforeStart = new EnumMap<>( ZmanimPrefs.class );


  @Override
  public void onCreate() {

    try {
      UpgradeFixtures.install( this );
    }
    catch ( IOException e ) {
      throw new UncheckedIOException( e );
    }

    for ( ZmanimPrefs prefs : ZmanimPrefs.values() ) {
      preferencesBeforeStart.put( prefs, new HashMap<>( getSharedPreferences( prefs.name(), Context.MODE_PRIVATE ).getAll() ) );
    }

    super.onCreate();
  }


  /** The preferences as the released app left them, before this app started and could write to them. */
  public Map<String, ?> preferencesBeforeStart( ZmanimPrefs prefs ) {
    return preferencesBeforeStart.get( prefs );
  }

}
