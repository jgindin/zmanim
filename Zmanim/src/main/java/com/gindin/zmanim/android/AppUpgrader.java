/*
 * Copyright (c) 2021. Jay R. Gindin
 */

package com.gindin.zmanim.android;

import com.gindin.util.LogUtils;
import kotlin.Pair;
import com.gindin.zmanim.android.location.resolvers.LocationToAddressConverter;
import com.gindin.zmanim.android.prefs.*;
import com.gindin.zmanlib.zman.Hanetz;
import com.gindin.zmanlib.zman.Shkia;
import com.gindin.zmanlib.zman.Zmanim;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.StringRes;
import com.google.android.material.snackbar.Snackbar;
import androidx.appcompat.app.AlertDialog;
import android.view.View;


/**
 * Used from the main activity to check if any database, preferences, or other data needs to be upgraded.
 */
class AppUpgrader {

  private static final String                               LAST_KNOWN_CODE_VERSION = "lastKnownCodeVersion";

  /**
   * The last released version whose privacy policy said the developers never receive the user's location. Anyone
   *  upgrading from it or earlier is told that the feedback email includes it. This must be the version code of the
   *  last release before the one that brings back Send Feedback.
   */
  private static final int                                  LAST_VERSION_WITHOUT_FEEDBACK_EMAIL = 409;


  @SuppressWarnings( "MagicNumber" )
  public static void handle(
    ZmanimActivity              zmanimActivity,
    PersonalPrefsManager        personalPrefsManager,
    ZmanimSelectionPrefsManager zmanimSelectionPrefsManager,
    Runnable                    welcome
  ) {

    // Compare our version to the the last known version and see if anything needs to be upgraded.
    int thisCodeVersion = BuildConfig.VERSION_CODE;

    SharedPreferences prefs = zmanimActivity.getSharedPreferences( ZmanimPrefs.VERSION.name(), Context.MODE_PRIVATE );
    int lastKnownCodeVersion = prefs.getInt( LAST_KNOWN_CODE_VERSION, PreviousVersion.NOT_INSTALLED_BEFORE );

    if ( thisCodeVersion > lastKnownCodeVersion ) {
      try {

        int personalPrefsUpgradeId = personalPrefsManager.onHandleUpgrade( thisCodeVersion, lastKnownCodeVersion );
        int zmanPrefsUpgradeId = zmanimSelectionPrefsManager.onHandleUpgrade( thisCodeVersion, lastKnownCodeVersion );
        upgradeElevationPref( zmanimActivity, lastKnownCodeVersion );


        int locationFixes = -1;
        if ( lastKnownCodeVersion < 279 ) {
          locationFixes = R.string.upgrade_from_279;
        }

        int privacyPolicy = -1;
        if ( lastKnownCodeVersion <= 377 ) {
          privacyPolicy = R.string.added_privacy_policy;
        }

        // Someone installing for the first time reads the current policy, so only an upgrade is a change for them.
        int feedbackEmailPolicy = -1;
        if ( PreviousVersion.upgradingFromAtMost( lastKnownCodeVersion, LAST_VERSION_WITHOUT_FEEDBACK_EMAIL ) ) {
          feedbackEmailPolicy = R.string.privacy_policy_feedback_email;
        }

        int droppedZmanim = zmanimSelectionPrefsManager.removeDroppedZmanim();
        int renamedZmanim = zmanimSelectionPrefsManager.renameZmanim();

        // Someone installing for the first time has nothing to compare with, so they are welcomed instead.
        if ( lastKnownCodeVersion == PreviousVersion.NOT_INSTALLED_BEFORE ) {
          welcome.run();
        }
        else {
          showUpgradeNotes( zmanimActivity, personalPrefsUpgradeId, zmanPrefsUpgradeId, locationFixes, privacyPolicy,
            feedbackEmailPolicy, droppedZmanim, renamedZmanim );
        }

      }
      catch ( Throwable e ) {
        LogUtils.logError( "doUpgrade", "", e,
          new Pair<>( "ver", Integer.toString( thisCodeVersion ) ),
          new Pair<>( "old", Integer.toString( lastKnownCodeVersion ) )
        );
      }
    }

    final SharedPreferences.Editor editor = prefs.edit();
    editor.putInt( LAST_KNOWN_CODE_VERSION, thisCodeVersion );
    editor.apply();
  }


  // Moving and then removing the old Use Elevation preferences is what their deprecated keys are still for.
  @SuppressWarnings( { "MagicNumber", "deprecation" } )
  private static void upgradeElevationPref(
    ZmanimActivity  zmanimActivity,
    int             lastKnownCodeVersion
  ) {

    // In v320 we moved the Use Elevation property from the personal prefs into the location management prefs.
    if ( PreviousVersion.upgradingFromAtMost( lastKnownCodeVersion, 319 ) ) {
      final SharedPreferences personalPrefs = zmanimActivity.getSharedPreferences( ZmanimPrefs.PERSONAL.name(), Context.MODE_PRIVATE );
      final SharedPreferences locationManagementPrefs = zmanimActivity.getSharedPreferences( ZmanimPrefs.LOCATION_MANAGEMENT.name(), Context.MODE_PRIVATE );

      final SharedPreferences.Editor editor = locationManagementPrefs.edit();
      editor.putBoolean( LocationProviders.DynamicProviderOptions.USE_ELEVATION.name(),
        personalPrefs.getBoolean( PersonalPreferences.Prefs.USE_ELEVATION.name(), false ) );
      editor.apply();
    }

    // In v335, we no longer use the Use Elevation setting. Instead, there are explicit zmanim for Hanetz & Shkia to
    //  account for elevation.
    if ( PreviousVersion.upgradingFromAtMost( lastKnownCodeVersion, 338 ) ) {

      final SharedPreferences locationPrefs = zmanimActivity.getSharedPreferences( ZmanimPrefs.LOCATION_MANAGEMENT.name(), Context.MODE_PRIVATE );
      final boolean useElevation = locationPrefs.getBoolean( LocationProviders.DynamicProviderOptions.USE_ELEVATION.name(), false );
      if ( useElevation ) {
        final SharedPreferences zmanPrefs = zmanimActivity.getSharedPreferences( ZmanimPrefs.ZMANIM_SELECTION.name(), Context.MODE_PRIVATE );
        final SharedPreferences.Editor editor = zmanPrefs.edit();
        editor.putString( Zmanim.Type.Hanetz.displayName , Hanetz.ZMAN_WITH_ELEVATION );
        editor.putString( Zmanim.Type.Shkia.displayName, Shkia.ZMAN_WITH_ELEVATION );

        editor.apply();
      }

      SharedPreferences.Editor editor = locationPrefs.edit();
      editor.remove( LocationProviders.DynamicProviderOptions.USE_ELEVATION.name() );
      editor.apply();

      final SharedPreferences personalPrefs = zmanimActivity.getSharedPreferences( ZmanimPrefs.PERSONAL.name(), Context.MODE_PRIVATE );
      editor = personalPrefs.edit();
      editor.remove( PersonalPreferences.Prefs.USE_ELEVATION.name() );
      editor.apply();

      LocationToAddressConverter.wipeCacheOnStart = true;
    }
  }


  private static void showUpgradeNotes(
      final ZmanimActivity  zmanimActivity,
      final @StringRes int ... noteIds
  ) {

    if ( ( noteIds == null ) || ( noteIds.length == 0 ) ) {
      return;
    }

    boolean haveANote = false;
    for ( int noteId : noteIds ) {
      if ( noteId != -1 ) {
        haveANote = true;
        break;
      }
    }

    if ( !haveANote ) {
      return;
    }

    String header = zmanimActivity.getString( R.string.upgrade_header );
    final Snackbar snackbar = Snackbar
      .make( zmanimActivity.findViewById( android.R.id.content ), header, Snackbar.LENGTH_INDEFINITE );

    View.OnClickListener listener = v -> {

      StringBuilder message = new StringBuilder();
      for ( int noteId : noteIds ) {
        if ( noteId != -1 ) {
          message.append( zmanimActivity.getString( noteId ) ).append( "\n\n" );
        }
      }

      if ( message.length() == 0 ) {
        return;
      }

      AlertDialog.Builder builder = new AlertDialog.Builder( zmanimActivity );
      builder
        .setTitle( R.string.upgrade_header )
        .setMessage( message )
        .create()
        .show();
    };


    snackbar.setAction( "View", listener );
    snackbar.show();
  }

}  // End of AppUpgrader class
