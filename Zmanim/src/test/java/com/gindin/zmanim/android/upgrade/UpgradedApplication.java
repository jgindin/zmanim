/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.upgrade;

import com.gindin.zmanim.android.ZmanimApplication;

import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * The app, started in a process whose data directory already holds the saved state the released app left, as after
 *  an upgrade from the Play Store. The app reads some preferences as it starts and keeps them in memory, so the
 *  files must be in place before then.
 */
public class UpgradedApplication
  extends ZmanimApplication {

  @Override
  public void onCreate() {

    try {
      UpgradeFixtures.install( this );
    }
    catch ( IOException e ) {
      throw new UncheckedIOException( e );
    }

    super.onCreate();
  }

}
