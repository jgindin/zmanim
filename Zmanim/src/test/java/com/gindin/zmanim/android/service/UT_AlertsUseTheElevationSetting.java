/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.service;

import com.gindin.zmanim.android.ZmanimApplication;
import com.gindin.zmanim.android.prefs.LocationProviders;
import com.gindin.zmanim.android.prefs.ZmanimPrefs;
import com.gindin.zmanlib.calendar.HebrewCalendar;
import com.gindin.zmanlib.location.ZmanimLocation;
import com.gindin.zmanlib.zman.Zmanim;
import com.gindin.zmanlib.zman.ZmanimCalculator;
import com.gindin.zmanlib.zman.ZmanimFactory;

import android.content.Context;
import android.content.SharedPreferences;

import org.junit.After;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlarmManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The alarm path alone, with no main screen, schedules the alerts with the user's elevation setting: the process
 *  starts with the setting saved as on, as it does when Android starts the app for an alarm.
 */
@RunWith( RobolectricTestRunner.class )
@Config( sdk = 33, application = UT_AlertsUseTheElevationSetting.ElevationOnApplication.class )
public class UT_AlertsUseTheElevationSetting extends NotificationTestBase {

  /** The app, started in a process whose saved settings already have elevation turned on. */
  public static class ElevationOnApplication extends ZmanimApplication {

    @Override
    public void onCreate() {
      getSharedPreferences( ZmanimPrefs.LOCATION_MANAGEMENT.name(), Context.MODE_PRIVATE )
        .edit()
        .putBoolean( LocationProviders.USE_ELEVATION.name(), true )
        .commit();
      super.onCreate();
    }
  }


  /** An ordinary Tuesday, with no Yom Tov or fast within a few days of it. */
  private static final int                                  YEAR = 2026;
  private static final int                                  MONTH = Calendar.AUGUST;
  private static final int                                  DAY = 4;

  private static final int                                  OFFSET_MINUTES = 10;

  /** The GR'A's latest time for the Shema, which moves with an elevation that is applied. */
  private static final String                               GRA = "GR'A";

  /** Albany, high enough above sea level for elevation to move the zmanim by minutes. */
  private static final ZmanimLocation                       HIGH_ALBANY = new ZmanimLocation.Builder()
    .from( ALBANY )
    .atElevation( 800 )
    .build();


  @After
  public void leaveElevationOff() {
    ZmanimFactory.useElevation( false );
  }


  @Test
  public void theAlarmsAreScheduledWithElevationWhenTheSettingIsOn() throws Exception {

    List<Long> scheduled = scheduleShemaAlarm();

    assertElevationMovesTheShema();
    Assert.assertEquals( List.of( shemaMillis( true ) - OFFSET_MINUTES * MINUTE_MS ), scheduled );
  }


  @Test
  public void turningTheSettingOffWhileTheAppRunsReachesTheAlarms() throws Exception {

    SharedPreferences locationPrefs = context.getSharedPreferences( ZmanimPrefs.LOCATION_MANAGEMENT.name(), Context.MODE_PRIVATE );
    Assert.assertTrue( locationPrefs.edit().putBoolean( LocationProviders.USE_ELEVATION.name(), false ).commit() );

    List<Long> scheduled = scheduleShemaAlarm();

    assertElevationMovesTheShema();
    Assert.assertEquals( List.of( shemaMillis( false ) - OFFSET_MINUTES * MINUTE_MS ), scheduled );
  }


  /** Has the service schedule an alert before the GR'A's Shema at the high place, and says when it goes off. */
  private List<Long> scheduleShemaAlarm() throws Exception {

    Map<Zmanim.Type, Integer> alertMinutes = new EnumMap<>( Zmanim.Type.class );
    alertMinutes.put( Zmanim.Type.SofZmanShema, OFFSET_MINUTES );
    givenPreferences( true, false, false, alertMinutes );
    SharedPreferences selection = context.getSharedPreferences( ZmanimPrefs.ZMANIM_SELECTION.name(), Context.MODE_PRIVATE );
    Assert.assertTrue( selection.edit().putString( Zmanim.Type.SofZmanShema.displayName, GRA ).commit() );

    startService();
    scheduleAlarmsAsOf( HIGH_ALBANY, timeIs( NEW_YORK_ZONE, YEAR, MONTH, DAY, 0, 1 ) );

    List<Long> times = new ArrayList<>();
    for ( ShadowAlarmManager.ScheduledAlarm alarm : scheduledAlarms() ) {
      times.add( alarm.getTriggerAtMs() );
    }
    return times;
  }


  private static void assertElevationMovesTheShema() {
    Assert.assertNotEquals( "elevation must move the Shema for these tests to mean anything",
      shemaMillis( true ), shemaMillis( false ) );
  }


  /**
   * The GR'A's Shema at the high place, worked out with elevation used or not by a calculator of its own, so that the
   *  app's switch for the calculations stays as the app set it.
   */
  private static long shemaMillis( boolean withElevation ) {

    ZmanimCalculator calculator = new ZmanimCalculator( HIGH_ALBANY, HebrewCalendar.getForDate( YEAR, MONTH, DAY ) );
    calculator.setUseElevation( withElevation );
    return Zmanim.Type.SofZmanShema.get( calculator )
      .getByName( GRA )
      .getTime()
      .getTimeInMillis();
  }
}
