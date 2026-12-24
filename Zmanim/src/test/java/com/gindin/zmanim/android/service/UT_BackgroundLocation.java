/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.service;

import com.gindin.zmanim.android.di.AppGraph;
import com.gindin.zmanim.android.location.LocationHandovers;
import com.gindin.zmanim.android.location.LocationRequester;
import com.gindin.zmanim.android.location.acquirers.DynamicLocationAcquirer;
import com.gindin.zmanim.android.location.acquirers.UT_DynamicLocationAcquirer;
import com.gindin.zmanim.android.location.store.LocationAnswer;
import com.gindin.zmanim.android.location.store.LocationStore;
import com.gindin.zmanim.android.prefs.ZmanimPrefs;
import com.gindin.zmanlib.location.ZmanimLocation;

import android.Manifest;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.location.Location;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;

import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.LocationSettingsRequest;
import com.google.android.gms.location.LocationSettingsResponse;
import com.google.android.gms.location.SettingsClient;
import com.google.android.gms.tasks.Tasks;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The work that needs the location while the app is in the background: the periodic alarm check from
 *  {@link ZmanimReceiver}, which accepts a recent fix, and booting or a change of the clock, which ask for a fresh one.
 *  Each must get the location under an approximate-only grant, and the service's work must not end before the fix has
 *  been named, or the system may stop the process first. The place namer runs in its own service, which a stand-in
 *  replaces here: it takes the fix sent to be named and answers with it, a little later.
 */
@RunWith( RobolectricTestRunner.class )
@Config( sdk = 24 )
@SuppressWarnings( "MagicNumber" )
public class UT_BackgroundLocation {

  /** How long the fresh fix takes to arrive; longer than the service would take if it did not wait. */
  private static final long                                 FRESH_FIX_DELAY_MS = 300;

  /** How long the stand-in place namer takes to answer; longer than the service would take if it did not wait. */
  private static final long                                 NAMING_DELAY_MS = 300;

  private Application                                       context;

  private MockedStatic<GoogleApiAvailability>               googleApiAvailability;

  private MockedStatic<LocationServices>                    locationServices;

  private FusedLocationProviderClient                       fusedClient;

  private ServiceController<ZmanimService>                  service;

  private LocationStore                                     store;


  @Before
  public void setup() throws Exception {

    context = ApplicationProvider.getApplicationContext();

    GoogleApiAvailability availability = Mockito.mock( GoogleApiAvailability.class );
    Mockito.when( availability.isGooglePlayServicesAvailable( Mockito.any( Context.class ) ) )
      .thenReturn( ConnectionResult.SUCCESS );
    googleApiAvailability = Mockito.mockStatic( GoogleApiAvailability.class );
    googleApiAvailability.when( GoogleApiAvailability::getInstance ).thenReturn( availability );

    fusedClient = Mockito.mock( FusedLocationProviderClient.class );
    SettingsClient settingsClient = Mockito.mock( SettingsClient.class );
    Mockito.when( settingsClient.checkLocationSettings( Mockito.any( LocationSettingsRequest.class ) ) )
      .thenReturn( Tasks.forResult( (LocationSettingsResponse)null ) );
    locationServices = Mockito.mockStatic( LocationServices.class );
    locationServices.when( () -> LocationServices.getFusedLocationProviderClient( Mockito.any( Context.class ) ) )
      .thenReturn( fusedClient );
    locationServices.when( () -> LocationServices.getSettingsClient( Mockito.any( Context.class ) ) )
      .thenReturn( settingsClient );

    // Approximate location only.
    Shadows.shadowOf( context ).grantPermissions( Manifest.permission.ACCESS_COARSE_LOCATION );
    Shadows.shadowOf( context ).denyPermissions( Manifest.permission.ACCESS_FINE_LOCATION );

    store = AppGraph.from( context ).getLocationStore();
    service = ServiceWithRequester.create( aRequesterWhoseAcquirerStartsOnThisThread() );
    LocationHandovers.drainIntents();
  }


  /**
   * Mockito replaces the static Play Services entry points on the test's thread only, so the service is given a location
   *  requester whose device acquirer starts each request on the thread that asks.
   */
  private LocationRequester aRequesterWhoseAcquirerStartsOnThisThread() {

    SharedPreferences prefs = context.getSharedPreferences( ZmanimPrefs.LOCATION_MANAGEMENT.name(), Context.MODE_PRIVATE );
    DynamicLocationAcquirer device = UT_DynamicLocationAcquirer.startingOnThisThread( prefs, context );
    return new LocationRequester( prefs, store, type -> device );
  }


  @After
  public void tearDown() {
    service.destroy();
    locationServices.close();
    googleApiAvailability.close();
  }


  private static Location fixAt( double latitude, long ageMillis ) {

    Location fix = new Location( "fused" );
    fix.setLatitude( latitude );
    fix.setLongitude( -73.76 );
    fix.setTime( System.currentTimeMillis() - ageMillis );
    return fix;
  }


  /** The fixes sent to the stand-in place namer, and whether it had answered when the service's work ended. */
  private static final class Naming {

    final List<LocationHandovers.PlaceLookup>               sent = Collections.synchronizedList( new ArrayList<>() );

    final AtomicBoolean                                     answeredBeforeTheWorkEnded = new AtomicBoolean();
  }


  /**
   * Runs the service's work for an alarm check, as {@link ZmanimReceiver} asks for it, with a stand-in for the place
   *  namer that answers each fix sent to it with the fix, named.
   */
  private Naming checkAlarms( boolean force ) throws InterruptedException {

    Intent work = new Intent( context, ZmanimService.class );
    work.setAction( ZmanimService.Actions.SCHEDULE_ALARM.name() );
    work.putExtra( "FORCE_SCHEDULE", force );

    Naming naming = new Naming();
    AtomicBoolean workEnded = new AtomicBoolean();
    Thread placeNamer = new Thread( () -> nameTheFirstFixSent( naming, workEnded ) );
    placeNamer.start();

    service.get().onHandleWork( work );
    workEnded.set( true );

    placeNamer.join( TimeUnit.SECONDS.toMillis( 10 ) );
    return naming;
  }


  private void nameTheFirstFixSent( Naming naming, AtomicBoolean workEnded ) {

    long giveUpAt = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis( 10 );
    while ( naming.sent.isEmpty() && ( System.currentTimeMillis() < giveUpAt ) ) {
      naming.sent.addAll( LocationHandovers.drainPlaceLookups() );
      pause( 10 );
    }
    if ( naming.sent.isEmpty() ) {
      return;
    }

    pause( NAMING_DELAY_MS );
    ZmanimLocation named = new ZmanimLocation.Builder().from( naming.sent.get( 0 ).location ).locationName( "Albany, New York" ).build();
    naming.answeredBeforeTheWorkEnded.set( !workEnded.get() );
    store.publishFirst( new LocationAnswer.Found( named ) );
  }


  private static void pause( long millis ) {
    try {
      Thread.sleep( millis );
    }
    catch ( InterruptedException e ) {
      Thread.currentThread().interrupt();
    }
  }


  @Test
  public void thePeriodicCheckGetsARecentFix() throws InterruptedException {

    Mockito.when( fusedClient.getLastLocation() ).thenReturn( Tasks.forResult( fixAt( 42.65, 60_000 ) ) );

    Naming naming = checkAlarms( false );

    Assert.assertEquals( 1, naming.sent.size() );
    Assert.assertEquals( "RESOLVE_PLACE", naming.sent.get( 0 ).action );
    Assert.assertEquals( 42.65, naming.sent.get( 0 ).location.getLatitude(), 1e-9 );
    Assert.assertTrue( "The work waits for the place to be named", naming.answeredBeforeTheWorkEnded.get() );
    Mockito.verify( fusedClient, Mockito.never() ).requestLocationUpdates( Mockito.any( LocationRequest.class ),
      Mockito.any( LocationCallback.class ), Mockito.any( Looper.class ) );
  }


  @Test
  public void bootOrAClockChangeWaitsForAFreshFix() throws InterruptedException {

    Mockito.when( fusedClient.requestLocationUpdates( Mockito.any( LocationRequest.class ),
        Mockito.any( LocationCallback.class ), Mockito.any( Looper.class ) ) )
      .thenAnswer( invocation -> {
        LocationCallback callback = invocation.getArgument( 1, LocationCallback.class );
        new Thread( () -> {
          try {
            Thread.sleep( FRESH_FIX_DELAY_MS );
          }
          catch ( InterruptedException e ) {
            Thread.currentThread().interrupt();
          }
          callback.onLocationResult( LocationResult.create( Collections.singletonList( fixAt( 42.66, 0 ) ) ) );
        } ).start();
        return Tasks.forResult( null );
      } );

    Naming naming = checkAlarms( true );

    Assert.assertEquals( 1, naming.sent.size() );
    Assert.assertEquals( "RESOLVE_PLACE", naming.sent.get( 0 ).action );
    Assert.assertEquals( 42.66, naming.sent.get( 0 ).location.getLatitude(), 1e-9 );
    Assert.assertTrue( "The work waits for the place to be named", naming.answeredBeforeTheWorkEnded.get() );
    Mockito.verify( fusedClient, Mockito.never() ).getLastLocation();
  }

}  // End of UT_BackgroundLocation class
