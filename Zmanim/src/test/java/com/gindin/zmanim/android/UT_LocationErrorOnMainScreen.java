/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android;

import com.gindin.zmanim.android.di.AppGraph;
import com.gindin.zmanim.android.location.LocationError;
import com.gindin.zmanim.android.location.resolvers.LocationToAddressConverter;
import com.gindin.zmanim.android.location.store.LocationAnswer;
import com.gindin.zmanim.android.location.store.LocationStore;

import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.ArrayList;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The main screen shows the message that {@link com.gindin.zmanim.android.main.LocationErrorMessages} gives for a
 *  location error, and nothing for an error that has no message.
 */
@RunWith( RobolectricTestRunner.class )
@Config( sdk = 33 )
public class UT_LocationErrorOnMainScreen {

  private final Context                                     context = ApplicationProvider.getApplicationContext();


  /**
   * An earlier test in this JVM that ran the upgrade steps from a version up to 338 can leave this process-wide flag
   *  set.
   */
  @Before
  public void resetProcessWideState() {
    LocationToAddressConverter.wipeCacheOnStart = false;

    // The first run's welcome would hold the screen's answers to the location.
    InstalledApp.upToDate( context );
  }


  @Test
  public void aPlaceThatCannotBeFoundIsNamedInTheMessage() {

    try ( ActivityScenario<ZmanimActivity> scenario = ActivityScenario.launch( ZmanimActivity.class ) ) {
      scenario.onActivity( activity -> {

        publishError( new LocationError( LocationError.Code.PLACE_NOT_FOUND, "Atlantis" ) );

        assertTrue( shows( activity, context.getString( R.string.place_not_found, "Atlantis" ) ) );
        assertTrue( shows( activity, context.getString( R.string.action_dismiss ) ) );
      } );
    }
  }


  @Test
  public void badInputWithoutAMessageShowsNoMessage() {

    try ( ActivityScenario<ZmanimActivity> scenario = ActivityScenario.launch( ZmanimActivity.class ) ) {
      scenario.onActivity( activity -> {

        publishError( new LocationError( LocationError.Code.BAD_INPUT ) );

        assertFalse( shows( activity, context.getString( R.string.action_dismiss ) ) );
      } );
    }
  }


  private static void publishError( LocationError error ) {

    LocationStore store = AppGraph.from( ApplicationProvider.getApplicationContext() ).getLocationStore();
    store.publishFirst( new LocationAnswer.Failed( error, null ), store.beginRequest() );
    Shadows.shadowOf( Looper.getMainLooper() ).idle();
  }


  /** Whether a view showing exactly {@code text} is on screen. */
  private static boolean shows(
    ZmanimActivity  activity,
    String          text
  ) {

    ArrayList<View> matches = new ArrayList<>();
    activity.getWindow().getDecorView().findViewsWithText( matches, text, View.FIND_VIEWS_WITH_TEXT );
    for ( View view : matches ) {
      if ( view.isShown() && ( view instanceof TextView ) && text.contentEquals( ( (TextView)view ).getText() ) ) {
        return true;
      }
    }
    return false;
  }

}  // End of UT_LocationErrorOnMainScreen class
