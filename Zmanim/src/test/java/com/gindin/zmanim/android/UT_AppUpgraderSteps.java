/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android;

import com.gindin.zmanim.android.location.resolvers.LocationToAddressConverter;
import com.gindin.zmanim.android.prefs.PersonalPrefsManager;
import com.gindin.zmanim.android.prefs.PreviousVersion;
import com.gindin.zmanim.android.prefs.ZmanimPrefs;
import com.gindin.zmanim.android.prefs.ZmanimSelectionPrefsManager;
import com.gindin.zmanlib.notification.NotificationDefaults;
import com.gindin.zmanlib.zman.Hanetz;
import com.gindin.zmanlib.zman.Shkia;
import com.gindin.zmanlib.zman.Zmanim;

import android.content.Context;
import android.content.SharedPreferences;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Map;

/**
 * Which of {@link AppUpgrader}'s steps run on a fresh install, where there is no older saved data to migrate, and
 *  which run on an upgrade from the versions they were written for.
 */
@RunWith( RobolectricTestRunner.class )
@Config( sdk = 33 )
public class UT_AppUpgraderSteps {

  private static final String                               USE_ELEVATION = "USE_ELEVATION";

  private ZmanimActivity                                    activity;

  private int                                               welcomes;


  @Before
  public void buildTheMainScreen() {

    activity = Robolectric.buildActivity( ZmanimActivity.class ).get();

    // Process-wide, and set by any earlier test in this JVM that ran the upgrade steps.
    LocationToAddressConverter.wipeCacheOnStart = false;
  }


  @After
  public void restoreProcessWideState() {
    LocationToAddressConverter.wipeCacheOnStart = false;
  }


  @Test
  public void aFreshInstallKeepsAnElevationSettingSavedBeforeTheUpgradeSteps() {

    edit( ZmanimPrefs.LOCATION_MANAGEMENT ).putBoolean( USE_ELEVATION, true ).commit();

    installAfresh();

    Assert.assertTrue( preferences( ZmanimPrefs.LOCATION_MANAGEMENT ).getBoolean( USE_ELEVATION, false ) );
    Assert.assertFalse( LocationToAddressConverter.wipeCacheOnStart );
  }


  @Test
  public void aFreshInstallIsWelcomed() {

    installAfresh();

    Assert.assertEquals( 1, welcomes );
  }


  @Test
  public void anUpgradeIsNotWelcomed() {

    upgradeFrom( 377 );

    Assert.assertEquals( 0, welcomes );
  }


  @Test
  public void aFreshInstallWritesNoZmanSelections() {

    installAfresh();

    Assert.assertEquals( Map.of(), preferences( ZmanimPrefs.ZMANIM_SELECTION ).getAll() );
  }


  @Test
  public void aFreshInstallWritesNoOldElevationSetting() {

    installAfresh();

    Assert.assertFalse( preferences( ZmanimPrefs.PERSONAL ).contains( USE_ELEVATION ) );
    Assert.assertFalse( preferences( ZmanimPrefs.LOCATION_MANAGEMENT ).contains( USE_ELEVATION ) );
  }


  @Test
  public void theOldestPersonalStepDoesNotRunOnAFreshInstall() {

    new PersonalPrefsManager( activity ).onHandleUpgrade( BuildConfig.VERSION_CODE, PreviousVersion.NOT_INSTALLED_BEFORE );

    Assert.assertFalse( preferences( ZmanimPrefs.PERSONAL ).contains( USE_ELEVATION ) );
  }


  @Test
  public void aFreshInstallGetsTheDefaultAlertsAndNotifications() {

    installAfresh();

    SharedPreferences personal = preferences( ZmanimPrefs.PERSONAL );
    Assert.assertTrue( personal.getBoolean( "SHOW_NOTIFICATIONS", false ) );
    NotificationDefaults defaults = new NotificationDefaults();
    for ( Zmanim.Type type : Zmanim.Type.values() ) {
      Assert.assertEquals( type.name(), defaults.getDefaultZmanAlertTime( type ), personal.getInt( type.name(), -2 ) );
    }
  }


  @Test
  public void upgradingFromVersion66SetsTheOldElevationSettingOff() {

    new PersonalPrefsManager( activity ).onHandleUpgrade( BuildConfig.VERSION_CODE, 66 );

    Assert.assertFalse( preferences( ZmanimPrefs.PERSONAL ).getBoolean( USE_ELEVATION, true ) );
  }


  @Test
  public void upgradingFromVersion92CopiesTheNightfallChoiceToWhenShabbatEnds() {

    edit( ZmanimPrefs.ZMANIM_SELECTION ).putString( Zmanim.Type.TzaitHacochavim.displayName, "Rabbeinu Tam" ).commit();

    upgradeFrom( 92 );

    Assert.assertEquals( "Rabbeinu Tam",
      preferences( ZmanimPrefs.ZMANIM_SELECTION ).getString( Zmanim.Type.ShabbatEnd.displayName, null ) );
  }


  @Test
  public void upgradingFromVersion229MovesTheSeattleNightfallChoiceToTheMergedOne() {

    edit( ZmanimPrefs.ZMANIM_SELECTION ).putString( Zmanim.Type.TzaitHacochavim.displayName, "Seattle EB" ).commit();

    new ZmanimSelectionPrefsManager( activity ).onHandleUpgrade( BuildConfig.VERSION_CODE, 229 );

    Assert.assertEquals( "Seattle Sephardic",
      preferences( ZmanimPrefs.ZMANIM_SELECTION ).getString( Zmanim.Type.TzaitHacochavim.displayName, null ) );
  }


  @Test
  public void upgradingFromVersion338WithElevationOnChoosesTheZmanimWithElevation() {

    edit( ZmanimPrefs.LOCATION_MANAGEMENT ).putBoolean( USE_ELEVATION, true ).commit();

    upgradeFrom( 338 );

    assertTheZmanimWithElevationAreChosen();
    Assert.assertFalse( preferences( ZmanimPrefs.LOCATION_MANAGEMENT ).contains( USE_ELEVATION ) );
    Assert.assertTrue( LocationToAddressConverter.wipeCacheOnStart );
  }


  @Test
  public void upgradingFromBeforeVersion320MovesTheOldElevationSettingToTheZmanimWithElevation() {

    edit( ZmanimPrefs.PERSONAL ).putBoolean( USE_ELEVATION, true ).commit();

    upgradeFrom( 319 );

    assertTheZmanimWithElevationAreChosen();
    Assert.assertFalse( preferences( ZmanimPrefs.PERSONAL ).contains( USE_ELEVATION ) );
    Assert.assertFalse( preferences( ZmanimPrefs.LOCATION_MANAGEMENT ).contains( USE_ELEVATION ) );
  }


  @Test
  public void upgradingFromAfterVersion338KeepsTheElevationSetting() {

    edit( ZmanimPrefs.LOCATION_MANAGEMENT ).putBoolean( USE_ELEVATION, true ).commit();

    upgradeFrom( 339 );

    Assert.assertTrue( preferences( ZmanimPrefs.LOCATION_MANAGEMENT ).getBoolean( USE_ELEVATION, false ) );
    Assert.assertFalse( LocationToAddressConverter.wipeCacheOnStart );
  }


  private void assertTheZmanimWithElevationAreChosen() {

    SharedPreferences selection = preferences( ZmanimPrefs.ZMANIM_SELECTION );
    Assert.assertEquals( Hanetz.ZMAN_WITH_ELEVATION, selection.getString( Zmanim.Type.Hanetz.displayName, null ) );
    Assert.assertEquals( Shkia.ZMAN_WITH_ELEVATION, selection.getString( Zmanim.Type.Shkia.displayName, null ) );
  }


  /** Runs the upgrade steps as the first run after a fresh install does: no version code is recorded. */
  private void installAfresh() {
    handle();
  }


  private void upgradeFrom( int lastKnownCodeVersion ) {

    edit( ZmanimPrefs.VERSION ).putInt( "lastKnownCodeVersion", lastKnownCodeVersion ).commit();
    handle();
  }


  private void handle() {
    AppUpgrader.handle( activity, new PersonalPrefsManager( activity ), new ZmanimSelectionPrefsManager( activity ),
      () -> welcomes++ );
  }


  private SharedPreferences.Editor edit( ZmanimPrefs prefs ) {
    return preferences( prefs ).edit();
  }


  private SharedPreferences preferences( ZmanimPrefs prefs ) {
    return activity.getSharedPreferences( prefs.name(), Context.MODE_PRIVATE );
  }

}
