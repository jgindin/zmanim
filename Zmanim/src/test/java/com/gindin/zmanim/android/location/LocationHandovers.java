/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location;

import com.gindin.zmanim.android.di.AppGraph;
import com.gindin.zmanim.android.location.resolvers.LocationToAddressConverter;
import com.gindin.zmanim.android.location.store.LocationAnswer;
import com.gindin.zmanim.android.location.store.LocationSnapshot;
import com.gindin.zmanlib.location.ZmanimLocation;

import android.app.Application;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Assert;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowApplication;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads what the location code hands over: an answer in the app's location store, or a location sent to
 *  {@link LocationToAddressConverter} to be named or found. Below API 26 {@code JobIntentService}
 *  starts the service with the work's intent, and Robolectric records it; tests that use this run with
 *  {@code @Config( sdk = 24 )}.
 */
public final class LocationHandovers {

  /** The name of {@code LocationToAddressConverter.ActionParams.LOCATION}, which is private. */
  private static final String                               LOCATION = "LOCATION";

  /** The name of {@code LocationToAddressConverter.ActionParams.REQUEST}, which is private. */
  private static final String                               REQUEST = "REQUEST";


  /** One location sent to the place namer. */
  public static final class PlaceLookup {

    public final String                                     action;

    public final ZmanimLocation                             location;

    /** The request the lookup answers, or null when the work names none. */
    @Nullable
    public final Long                                       request;

    PlaceLookup( Intent intent ) {
      action = intent.getAction();
      request = intent.hasExtra( REQUEST ) ? intent.getLongExtra( REQUEST, 0 ) : null;

      Bundle locationBundle = intent.getBundleExtra( LOCATION );
      location = ZmanLocationUtil.fromBundle( locationBundle );
    }
  }


  /** The answer to the latest location request, or null when it has none. */
  @Nullable
  public static LocationAnswer answer() {

    Application application = ApplicationProvider.getApplicationContext();
    LocationSnapshot snapshot = AppGraph.from( application ).getLocationStore().getState().getValue();
    return snapshot.getAnswered() ? snapshot.getAnswer() : null;
  }


  /** The answer to the latest location request, which must be an error. */
  public static LocationAnswer.Failed failure() {

    LocationAnswer answer = answer();
    Assert.assertTrue( "Expected an error, got " + answer, answer instanceof LocationAnswer.Failed );
    return (LocationAnswer.Failed)answer;
  }


  /** The answer to the latest location request, which must be a location. */
  public static ZmanimLocation found() {

    LocationAnswer answer = answer();
    Assert.assertTrue( "Expected a location, got " + answer, answer instanceof LocationAnswer.Found );
    return ( (LocationAnswer.Found)answer ).getLocation();
  }


  /** Every location sent to the place namer since the last call, oldest first. */
  public static List<PlaceLookup> drainPlaceLookups() {

    List<PlaceLookup> lookups = new ArrayList<>();
    for ( Intent intent : startingService( drainIntents(), LocationToAddressConverter.class ) ) {
      lookups.add( new PlaceLookup( intent ) );
    }
    return lookups;
  }


  /** The one location sent to the place namer since the last call, with no answer given yet. */
  public static PlaceLookup onlyPlaceLookup() {

    List<PlaceLookup> lookups = drainPlaceLookups();
    Assert.assertEquals( 1, lookups.size() );
    Assert.assertNull( "The place namer answers, not the acquirer", answer() );
    return lookups.get( 0 );
  }


  /** Every intent that started any service since the last call, oldest first. */
  public static List<Intent> drainIntents() {

    ShadowApplication application = Shadows.shadowOf( (Application)ApplicationProvider.getApplicationContext() );

    List<Intent> intents = new ArrayList<>();
    for ( Intent intent = application.getNextStartedService(); intent != null; intent = application.getNextStartedService() ) {
      intents.add( intent );
    }
    return intents;
  }


  /** The intents that start the given service. */
  public static List<Intent> startingService( List<Intent> intents, Class<?> serviceClass ) {

    List<Intent> starting = new ArrayList<>();
    for ( Intent intent : intents ) {
      if ( ( intent.getComponent() != null ) && serviceClass.getName().equals( intent.getComponent().getClassName() ) ) {
        starting.add( intent );
      }
    }
    return starting;
  }


  private LocationHandovers() {
  }

}  // End of LocationHandovers class
