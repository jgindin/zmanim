/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.snapshot;

import com.github.takahirom.roborazzi.RoborazziContextKt;
import com.github.takahirom.roborazzi.RoborazziKt;
import com.github.takahirom.roborazzi.RoborazziOptions;

import com.gindin.zmanim.android.ExactAlarmPermission;
import com.gindin.zmanim.android.NotificationPermission;
import com.gindin.zmanim.android.R;
import com.gindin.zmanim.android.InstalledApp;
import com.gindin.zmanim.android.ZmanimActivity;
import com.gindin.zmanim.android.di.AppComponent;
import com.gindin.zmanim.android.di.AppGraph;
import com.gindin.zmanim.android.location.resolvers.LocationToAddressConverter;
import com.gindin.zmanim.android.location.store.LocationAnswer;
import com.gindin.zmanim.android.location.store.LocationStore;
import com.gindin.zmanim.android.main.MainScreenViewModel;
import com.gindin.zmanim.android.prefs.LocationProviders;
import com.gindin.zmanim.android.prefs.PersonalPreferences;
import com.gindin.zmanim.android.prefs.ZmanimPrefs;
import com.gindin.zmanlib.calendar.HebrewCalendar;
import com.gindin.zmanlib.calendar.HebrewDate;
import com.gindin.zmanlib.location.ZmanimLocation;

import android.Manifest;
import android.app.Application;
import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;

import androidx.lifecycle.ViewModelProvider;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlarmManager;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Roborazzi baseline snapshots of two {@code :Zmanim} screens: the main daily zmanim list and the
 *  personal preferences screen.
 *<p/>
 *
 * {@link ZmanimActivity} determines "today" via {@link HebrewCalendar#today()} (real wall-clock
 *  time) and acquires its location asynchronously through a chain of {@code SafeJobIntentService}
 *  work (see {@code ZmanimService}) that talks to Google Play Services location APIs -- none of
 *  which is available, or safely triggerable, inside a Robolectric JVM test.
 *<p/>
 *
 * Rather than fighting that pipeline, this test uses the same seams the production code itself
 *  uses: the activity's {@link MainScreenViewModel} for the day shown, and the app's {@link LocationStore}
 *  for the location. {@link ZmanimActivity}'s own {@code refresh()} call in {@code onResume()} still
 *  fires (it enqueues work against {@code ZmanimService}), but under Robolectric that enqueue is a
 *  observable no-op (no {@code JobScheduler}/service actually runs), so it never races with, or
 *  overwrites, the fixed values we push moments later. We then select a fixed date (September 7,
 *  2026) and publish a fixed location (Yonkers, NY) as the answer to a request, so the rendered
 *  screen depends only on values this test controls, never on the machine's clock or
 *  network/location state.
 *<p/>
 *
 * {@code qualifiers = "w411dp-h869dp"} sizes the simulated device to a modern phone (Robolectric's
 *  un-configured default is a much smaller/shorter screen); without it, {@code capturePreferencesScreen()}
 *  would cut off before showing any of the per-zman notification sliders this test captures.
 */
@RunWith( RobolectricTestRunner.class )
@Config( sdk = 33, qualifiers = "w411dp-h869dp" )
public class ZmanimSnapshotTest {

  /** Yonkers, NY -- an arbitrary, fixed test location, matching the reference screenshot. */
  private static final double  YONKERS_LATITUDE = 40.9312;
  private static final double  YONKERS_LONGITUDE = -73.8988;

  /** Fixed so the astronomical zmanim calculated for "the day" never depend on when this test runs. */
  private static final int     FIXED_YEAR = 2026;
  private static final int     FIXED_MONTH = Calendar.SEPTEMBER;
  private static final int     FIXED_DAY_OF_MONTH = 7;


  /**
   * Robolectric starts from a fresh install without the notification permission and without exact alarms, so the main
   *  screen would explain why it wants each as soon as a location arrives, and the preferences would show the row for
   *  alerts that may be late. The snapshots are of the screens themselves, so record that both questions were already
   *  answered and let the app set exact alarms.
   */
  @Before
  public void answerThePermissionQuestions() {
    NotificationPermission.markAsked( ApplicationProvider.<Context>getApplicationContext() );
    ExactAlarmPermission.markAsked( ApplicationProvider.<Context>getApplicationContext() );
    ShadowAlarmManager.setCanScheduleExactAlarms( true );

    // Nor is the first run's welcome part of these screens.
    InstalledApp.upToDate( ApplicationProvider.<Context>getApplicationContext() );
  }


  /**
   * The app's upgrade steps from a version up to 338 leave this process-wide flag set. Clear it so that tests running
   *  later in the same JVM that start the converter see a loaded cache.
   */
  @After
  public void clearProcessWideUpgradeFlag() {
    LocationToAddressConverter.wipeCacheOnStart = false;
  }


  @Test
  public void captureMainScreen() {

    try ( ActivityScenario<ZmanimActivity> scenario = ActivityScenario.launch( ZmanimActivity.class ) ) {

      scenario.onActivity( this::showFixedDateAndLocation );

      scenario.onActivity( activity -> {

        ListView zmanimList = activity.findViewById( android.R.id.list );
        waitForZmanimToRender( zmanimList );

        View root = activity.findViewById( android.R.id.content );
        capture( root, "screenshots/zmanim.png" );
      } );
    }
  }


  /** The main screen with the device's location under an approximate-only grant, which shows the warning. */
  @Test
  public void captureMainScreenWithApproximateLocationWarning() {

    Context context = ApplicationProvider.getApplicationContext();
    Shadows.shadowOf( (Application)context ).grantPermissions( Manifest.permission.ACCESS_COARSE_LOCATION );
    context.getSharedPreferences( ZmanimPrefs.LOCATION_MANAGEMENT.name(), Context.MODE_PRIVATE ).edit()
      .putBoolean( LocationProviders.DYNAMIC_POSITION.name(), true )
      .commit();

    try ( ActivityScenario<ZmanimActivity> scenario = ActivityScenario.launch( ZmanimActivity.class ) ) {

      scenario.onActivity( this::showFixedDateAndLocation );

      scenario.onActivity( activity -> {

        ListView zmanimList = activity.findViewById( android.R.id.list );
        waitForZmanimToRender( zmanimList );

        View root = activity.findViewById( android.R.id.content );
        capture( root, "screenshots/zmanim-approximate-location.png" );
      } );
    }
  }


  @Test
  public void capturePreferencesScreen() {

    try ( ActivityScenario<PersonalPreferences> scenario = ActivityScenario.launch( PersonalPreferences.class ) ) {

      scenario.onActivity( activity -> {

        // The preference screen is added as a Fragment transaction, which is asynchronous;
        //  force it to run before we capture, so the sliders/categories are actually attached.
        activity.getSupportFragmentManager().executePendingTransactions();
        Shadows.shadowOf( Looper.getMainLooper() ).idle();

        View root = activity.findViewById( android.R.id.content );
        capture( root, "screenshots/preferences.png" );
      } );
    }
  }


  /**
   * Selects the fixed date first, through the activity's own ViewModel, then publishes the fixed location to the
   *  app's location store, which the activity is already watching by the time {@code ActivityScenario.launch()}
   *  returns.
   *
   * NOTE: this fixes the *calendar* date/location used for zman calculation, but
   *  {@code HebrewDate.isToday()}'s holiday-description branch still compares against the real
   *  system clock rather than this fixed date. That's a narrow, self-healing edge case (it can
   *  only mis-render on the one calendar day where the two disagree) and isn't itself fixed here.
   */
  private void showFixedDateAndLocation( ZmanimActivity activity ) {

    HebrewDate fixedDate = HebrewCalendar.getForDate( FIXED_YEAR, FIXED_MONTH, FIXED_DAY_OF_MONTH );

    ZmanimLocation fixedLocation = new ZmanimLocation.Builder()
      .locationName( "Yonkers, NY" )
      .atLatitude( YONKERS_LATITUDE )
      .atLongitude( YONKERS_LONGITUDE )
      .atElevation( 0 )
      .inTimeZone( TimeZone.getTimeZone( "America/New_York" ) )
      .at( 0L ) // Fixed & unused by anything this test renders -- just avoiding System.currentTimeMillis().
      .build();

    AppComponent graph = AppGraph.from( activity );
    new ViewModelProvider( activity, graph.getMainScreenViewModelFactory() ).get( MainScreenViewModel.class )
      .selectDate( fixedDate );

    LocationStore store = graph.getLocationStore();
    store.publishFirst( new LocationAnswer.Found( fixedLocation ), store.beginRequest() );
  }


  /**
   * The ViewModel calculates the day's zmanim off the main thread, on a real JVM thread, and its
   *  result is posted back to the paused main looper. So we poll: idle the main looper, and check
   *  whether the rows actually have a formatted time yet, with a generous bound (this is pure
   *  string formatting -- it never takes anywhere close to this long in practice).
   */
  private void waitForZmanimToRender(
    ListView listView
  ) {

    for ( int attempt = 0; attempt < 200; attempt++ ) {

      Shadows.shadowOf( Looper.getMainLooper() ).idle();

      if ( ( listView.getChildCount() > 0 ) && allVisibleRowsHaveTimes( listView ) ) {
        return;
      }

      try {
        Thread.sleep( 20 );
      }
      catch ( InterruptedException interrupted ) {
        Thread.currentThread().interrupt();
        return;
      }
    }
  }


  /**
   * Checks every currently-visible row, not just the first, so that a row drawn before the day's
   *  times arrived cannot pass for a finished screen.
   */
  private boolean allVisibleRowsHaveTimes(
    ListView listView
  ) {

    for ( int i = 0, count = listView.getChildCount(); i < count; i++ ) {

      TextView timeField = listView.getChildAt( i ).findViewById( R.id.zman_time );
      if ( ( timeField == null ) || ( timeField.getText().length() == 0 ) ) {
        return false;
      }
    }

    return true;
  }


  private void capture(
    View    view,
    String  filePath
  ) {

    RoborazziOptions options = RoborazziContextKt.provideRoborazziContext().getOptions();
    RoborazziKt.captureRoboImage( view, filePath, options );
  }

} // End of ZmanimSnapshotTest class
