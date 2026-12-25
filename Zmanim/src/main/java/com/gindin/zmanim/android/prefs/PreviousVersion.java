/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.prefs;

/**
 * The version code the app last ran as, which says which upgrade steps its saved data needs.
 */
public final class PreviousVersion {

  /** No version code has been recorded yet: this is the first run after a fresh install. */
  public static final int                                   NOT_INSTALLED_BEFORE = -1;


  private PreviousVersion() {
  }


  /**
   * Whether the app is being upgraded from {@code version} or an earlier one. A fresh install is not: it has no saved
   *  data for a migration step to move, rename or remove.
   */
  public static boolean upgradingFromAtMost(
    int lastKnownCodeVersion,
    int version
  ) {
    return ( lastKnownCodeVersion != NOT_INSTALLED_BEFORE ) && ( lastKnownCodeVersion <= version );
  }

}  // End of PreviousVersion class
