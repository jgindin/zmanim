/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.service;

import com.gindin.zmanim.android.di.AppGraph;
import com.gindin.zmanim.android.location.AcquirerType;
import com.gindin.zmanim.android.location.LocationError;
import com.gindin.zmanim.android.location.LocationRequester;
import com.gindin.zmanim.android.location.acquirers.LocationAcquirer;
import com.gindin.zmanim.android.location.store.LocationAnswer;
import com.gindin.zmanim.android.location.store.LocationStore;
import com.gindin.zmanim.android.prefs.ZmanimPrefs;
import com.gindin.zmanlib.location.ZmanimLocation;
import com.gindin.zmanlib.zman.Zmanim;

import android.content.Context;
import android.content.Intent;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Returning to the main screen reschedules the alerts from the location the app already has, so a change to the
 *  alert settings takes effect at once, without looking for the location again.
 */
@RunWith( RobolectricTestRunner.class )
@Config( sdk = 33 )
public class UT_ScheduleFromCurrentLocation extends NotificationTestBase {

  private LocationStore                                     store;

  private final List<AcquirerType>                          acquirersAskedFor = new ArrayList<>();


  @Before
  public void everyZmanWantsAnAlert() {

    // Whatever the time of day, some zman still lies ahead.
    Map<Zmanim.Type, Integer> alertMinutes = new EnumMap<>( Zmanim.Type.class );
    for ( Zmanim.Type type : Zmanim.Type.values() ) {
      alertMinutes.put( type, 0 );
    }
    givenPreferences( true, false, false, alertMinutes );

    store = AppGraph.from( context ).getLocationStore();
    startService( aRequesterThatRecordsAnyAcquisition() );
  }


  private LocationRequester aRequesterThatRecordsAnyAcquisition() {

    return new LocationRequester(
      context.getSharedPreferences( ZmanimPrefs.LOCATION_MANAGEMENT.name(), Context.MODE_PRIVATE ),
      store,
      type -> {
        acquirersAskedFor.add( type );
        return Mockito.mock( LocationAcquirer.class );
      } );
  }


  private void returnToTheMainScreen() {

    Intent work = new Intent( context, ZmanimService.class );
    work.setAction( ZmanimService.Actions.SCHEDULE_FROM_CURRENT_LOCATION.name() );
    service().onHandleWork( work );
  }


  @Test
  public void aFoundLocationSchedulesTheAlerts() {

    store.publishKnown( new LocationAnswer.Found( ALBANY ) );

    returnToTheMainScreen();

    Assert.assertFalse( scheduledAlarms().isEmpty() );
  }


  @Test
  public void aFailureSchedulesNothing() {

    store.publishKnown( new LocationAnswer.Failed( new LocationError( LocationError.Code.CANNOT_DETERMINE_LOCATION ), ALBANY ) );

    returnToTheMainScreen();

    Assert.assertTrue( scheduledAlarms().isEmpty() );
  }


  /** As the app has before the user has answered the permission prompt. */
  @Test
  public void anInvalidLocationSchedulesNothing() {

    store.publishKnown( new LocationAnswer.Found( new ZmanimLocation.Builder().invalidLocation() ) );

    returnToTheMainScreen();

    Assert.assertTrue( scheduledAlarms().isEmpty() );
  }


  @Test
  public void noLocationYetSchedulesNothing() {

    returnToTheMainScreen();

    Assert.assertTrue( scheduledAlarms().isEmpty() );
  }


  @Test
  public void theLocationIsNotLookedForAgain() {

    store.publishKnown( new LocationAnswer.Found( ALBANY ) );
    long request = store.getState().getValue().getRequest();

    returnToTheMainScreen();

    Assert.assertEquals( List.of(), acquirersAskedFor );
    Assert.assertEquals( request, store.getState().getValue().getRequest() );
  }

}  // End of UT_ScheduleFromCurrentLocation class
