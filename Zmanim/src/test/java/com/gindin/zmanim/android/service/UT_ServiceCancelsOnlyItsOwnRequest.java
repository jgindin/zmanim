/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.service;

import com.gindin.zmanim.android.di.AppGraph;
import com.gindin.zmanim.android.location.CachedLocationUsage;
import com.gindin.zmanim.android.location.LocationRequester;
import com.gindin.zmanim.android.location.acquirers.LocationAcquirer;
import com.gindin.zmanim.android.location.store.LocationAnswer;
import com.gindin.zmanim.android.location.store.LocationStore;
import com.gindin.zmanim.android.prefs.ZmanimPrefs;
import com.gindin.zmanlib.location.ZmanimLocation;

import android.app.Application;
import android.content.Context;
import android.content.Intent;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The location requester belongs to the whole app, so the service, going away, stops the request it started and
 *  never one begun after it by someone else.
 */
@RunWith( RobolectricTestRunner.class )
@Config( sdk = 24 )
public class UT_ServiceCancelsOnlyItsOwnRequest {

  private static final ZmanimLocation                       ALBANY = new ZmanimLocation.Builder()
    .locationName( "Albany, New York" )
    .atLatitude( 42.6526 )
    .atLongitude( -73.7562 )
    .build();

  private final Application                                 context = ApplicationProvider.getApplicationContext();

  private final Deque<LocationAcquirer>                     acquirers = new ArrayDeque<>();

  private LocationStore                                     store;

  private LocationRequester                                 requester;

  private ServiceController<ZmanimService>                  service;


  @Before
  public void setup() {

    store = AppGraph.from( context ).getLocationStore();
    requester = new LocationRequester(
      context.getSharedPreferences( ZmanimPrefs.LOCATION_MANAGEMENT.name(), Context.MODE_PRIVATE ),
      store,
      type -> acquirers.removeFirst() );

    service = ServiceWithRequester.create( requester );
  }


  /** An acquirer that answers at once, as a typed place does. */
  private LocationAcquirer anAcquirerThatAnswers() {

    LocationAcquirer acquirer = Mockito.mock( LocationAcquirer.class );
    Mockito.doAnswer( invocation -> {
      store.publishFirst( new LocationAnswer.Found( ALBANY ) );
      return null;
    } ).when( acquirer ).acquire( Mockito.any( CachedLocationUsage.class ) );
    acquirers.addLast( acquirer );
    return acquirer;
  }


  private void findTheLocation() {

    Intent work = new Intent( context, ZmanimService.class );
    work.setAction( ZmanimService.Actions.FIND_LOCATION.name() );
    service.get().onHandleWork( work );
  }


  @Test
  public void goingAwayStopsTheServicesOwnRequest() {

    LocationAcquirer own = anAcquirerThatAnswers();
    findTheLocation();

    service.destroy();

    Mockito.verify( own ).cancel();
  }


  @Test
  public void goingAwayLeavesANewerRequestRunning() {

    anAcquirerThatAnswers();
    findTheLocation();
    LocationAcquirer newer = anAcquirerThatAnswers();
    requester.request( CachedLocationUsage.PREFER );

    service.destroy();

    Mockito.verify( newer, Mockito.never() ).cancel();
  }

}  // End of UT_ServiceCancelsOnlyItsOwnRequest class
