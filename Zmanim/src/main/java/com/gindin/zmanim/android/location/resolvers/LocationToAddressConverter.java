/*
 * Copyright (c) 2021. Jay R. Gindin
 */

package com.gindin.zmanim.android.location.resolvers;

import com.gindin.zmanim.android.R;
import com.gindin.zmanim.android.di.AppGraph;
import com.gindin.zmanim.android.location.LocationError;
import com.gindin.zmanim.android.location.ZmanLocationUtil;
import com.gindin.zmanim.android.location.store.LocationAnswer;
import com.gindin.zmanim.android.location.store.LocationStore;
import com.gindin.zmanlib.location.ZmanimLocation;

import android.content.Context;
import android.content.Intent;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.app.SafeJobIntentService;

/**
 * Names a location, or finds the place the user typed, through {@link PlaceResolution}'s chain: the cache, the
 *  system geocoder, then the place data bundled with the app. What it finds, or that it found nothing, is the location
 *  request's answer in the {@link LocationStore}.
 */
public class LocationToAddressConverter
  extends SafeJobIntentService {

  /** Actions which this service can handle. */
  public enum Actions {
    RESOLVE_PLACE,

    /** Dummy in case somehow something unexpected is handed into the value() method. */
    NONE;


    /** Better than valueOf() since it won't throw any exception. */
    static Actions value( @Nullable String actionName ) {

      // Shouldn't ever be null. But...allowing the param to be nullable makes the code that calls this
      //  method cleaner...no warnings...
      if ( actionName == null ) {
        return NONE;
      }

      try {
        return Actions.valueOf( actionName );
      }
      catch ( Exception e ) {
        //Ignore this request...
        return NONE;
      }
    }
  }


  private enum ActionParams {
    LOCATION,

    /** The number of the location request the work answers. */
    REQUEST
  }



  /** Sometimes, after an upgrade, we need to wipe the cache. */
  public static boolean                                     wipeCacheOnStart = false;

  private static final int                                  JOB_ID = 606;

  private PlaceNamer                                        namer;

  private LocationStore                                     store;



  /** Sends {@code location} to be named or found as the answer to the location request numbered {@code request}. */
  public static void enqueueWork(
    Context         context,
    ZmanimLocation  location,
    Actions         action,
    long            request
  ) {

    Intent resolveLocation = new Intent( context, LocationToAddressConverter.class );
    resolveLocation.setAction( action.name() );
    resolveLocation.putExtra( ActionParams.LOCATION.name(), ZmanLocationUtil.toBundle( location ) );
    resolveLocation.putExtra( ActionParams.REQUEST.name(), request );

    enqueueWork( context, LocationToAddressConverter.class, JOB_ID, resolveLocation );
  }


  @Override
  public void onCreate() {
    super.onCreate();

    store = AppGraph.from( this ).getLocationStore();
    namePlacesWith( PlaceResolution.create( this ) );
    if ( wipeCacheOnStart ) {
      wipeCacheOnStart = false;
      namer.forgetCachedPlaces();
    }
  }


  /** Names places through {@code resolution} instead of the app's own chain. */
  @VisibleForTesting
  void namePlacesWith( @NonNull PlaceResolution resolution ) {
    namer = new PlaceNamer( resolution, town -> getString( R.string.location_near_place, town ) );
  }


  @Override
  protected void onHandleWork( @NonNull Intent intent ) {

    // Work the released app queued under an action this version no longer has (it only ever named locations that
    //  already had a name) is left alone.
    if ( Actions.value( intent.getAction() ) != Actions.RESOLVE_PLACE ) {
      return;
    }

    ZmanimLocation location = ZmanLocationUtil.fromBundle( intent.getBundleExtra( ActionParams.LOCATION.name() ) );
    ZmanimLocation resolved = resolve( location );

    // Work the released app queued names no request; it answers whichever request is current.
    Long request = intent.hasExtra( ActionParams.REQUEST.name() )
      ? intent.getLongExtra( ActionParams.REQUEST.name(), 0 )
      : null;

    if ( ( resolved == null ) || resolved.isInvalid || !resolved.isResolved() ) {
      LocationError notFound = new LocationError( LocationError.Code.PLACE_NOT_FOUND, location.originalUserName );
      store.publishFirst( new LocationAnswer.Failed( notFound, location ), request );
    }
    else {
      store.publishFirst( new LocationAnswer.Found( resolved ), request );
    }

  }


  @Nullable
  private ZmanimLocation resolve( @NonNull ZmanimLocation location ) {

    return location.hasCoordinates() ? namer.placeForCoordinates( location ) : namer.placeForName( location );
  }


} // End of LocationToAddressConverter class
