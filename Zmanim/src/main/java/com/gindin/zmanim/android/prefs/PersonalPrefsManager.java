/*
 * Copyright (c) 2021. Jay R. Gindin
 */

package com.gindin.zmanim.android.prefs;

import com.gindin.zmanim.android.R;
import com.gindin.zmanim.android.ZmanimActivity;
import com.gindin.zmanlib.notification.NotificationDefaults;
import com.gindin.zmanlib.zman.Zmanim;

import android.content.SharedPreferences;
import androidx.annotation.StringRes;

/**
 * Reads the user's personal preferences and upgrades them from earlier versions of the app.
 */
public class PersonalPrefsManager
  extends AbstractPrefsManager {


  public PersonalPrefsManager( ZmanimActivity activity ) {
    super( ZmanimPrefs.PERSONAL, activity );

  }


  // Upgrading from v66 or earlier sets the old Use Elevation preference, which is what its deprecated key is still for.
  @Override
  @SuppressWarnings( { "MagicNumber", "deprecation" } )
  public @StringRes int onHandleUpgrade(
    int   thisCodeVersion,
    int   lastKnownCodeVersion
  ) {

    int upgradeNotesId = -1;

    if ( PreviousVersion.upgradingFromAtMost( lastKnownCodeVersion, 66 ) ) {
      final SharedPreferences.Editor editor = prefs.edit();
      editor.putBoolean( PersonalPreferences.Prefs.USE_ELEVATION.name(), false );
      editor.apply();
    }

    // Also on a fresh install: it writes the default, which is what the notification code assumes when it is missing.
    if ( lastKnownCodeVersion <= 229 ) {
      final SharedPreferences.Editor editor = prefs.edit();
      editor.putBoolean( PersonalPreferences.Prefs.SHOW_NOTIFICATIONS.name(), true );
      editor.apply();

      upgradeNotesId = R.string.notification_info;
    }


    // Also on a fresh install, which gets the default alert for each zman from here; a zman with none is not alerted.
    if ( lastKnownCodeVersion <= 285 ) {

      // Early beta versions only allowed the alerts to be on or off.
      final SharedPreferences.Editor editor = prefs.edit();

      NotificationDefaults notificationDefaults = new NotificationDefaults();

      for ( Zmanim.Type type : Zmanim.Type.values() ) {
        editor.remove( type.name() );
        editor.putInt( type.name(), notificationDefaults.getDefaultZmanAlertTime( type ) );
      }

      editor.apply();
    }

    return upgradeNotesId;
  }


}  // End of PersonalPrefsManager class
