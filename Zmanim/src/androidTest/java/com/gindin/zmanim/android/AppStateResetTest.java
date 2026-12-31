/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android;

import com.gindin.zmanim.android.di.AppGraph;
import com.gindin.zmanim.android.location.store.LocationAnswer;
import com.gindin.zmanim.android.location.store.LocationStore;
import com.gindin.zmanlib.location.ZmanimLocation;
import com.gindin.zmanlib.notification.NotifiedZmanim;
import com.gindin.zmanlib.zman.Zmanim;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Calendar;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Checks that {@link AppState#reset()} clears the state the app keeps in memory for the whole process, so that no test
 *  sees what an earlier one left behind.
 */
@RunWith( AndroidJUnit4.class )
public class AppStateResetTest {

  @Before
  public void startFromNothing() throws Exception {
    AppState.assumeSafeToWipe();
    AppState.reset();
  }


  @After
  public void clearState() throws Exception {
    AppState.reset();
  }


  /** A known place is published only while no request waits for its answer, so it shows what reset left. */
  @Test
  public void resetLeavesNoLocationRequestWaiting() throws Exception {

    LocationStore store = AppGraph.from( InstrumentationRegistry.getInstrumentation().getTargetContext() )
      .getLocationStore();
    store.beginRequest();

    AppState.reset();

    ZmanimLocation albany = new ZmanimLocation.Builder()
      .locationName( "Albany, New York" )
      .atLatitude( 42.65 )
      .atLongitude( -73.76 )
      .build();
    assertTrue( "a known place published after a reset", store.publishKnown( new LocationAnswer.Found( albany ) ) );
  }


  @Test
  public void resetForgetsTheZmanimAlreadyNotified() throws Exception {

    Calendar today = Calendar.getInstance();
    NotifiedZmanim.manager.get( today ).notified( Zmanim.Type.Shkia );

    AppState.reset();

    assertFalse( NotifiedZmanim.manager.get( today ).contains( Zmanim.Type.Shkia ) );
  }

}
