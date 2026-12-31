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

import java.util.concurrent.atomic.AtomicBoolean;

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

  // Built by the first work, off the main thread, since building the app's chain reads the app's files; a test sets
  //  it through namePlacesWith before any work. Used only by the work, which runs one item at a time on the service's
  //  worker threads; each processor starts after the last one finishes, so it needs no volatile.
  @Nullable
  private PlaceNamer                                        namer;

  private LocationStore                                     store;

  // Whether the cache is still to be wiped before the first lookup. Atomic because onDestroy, on the main thread,
  //  reads it while the work may be taking it.
  private final AtomicBoolean                               wipeCachePending = new AtomicBoolean( false );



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
    if ( wipeCacheOnStart ) {
      wipeCacheOnStart = false;
      wipeCachePending.set( true );
    }
  }


  @Override
  public void onDestroy() {

    // Stopped before any work wiped the cache: the next start wipes it.
    if ( wipeCachePending.getAndSet( false ) ) {
      wipeCacheOnStart = true;
    }

    super.onDestroy();
  }


  /** Names places through {@code resolution} instead of the app's own chain. */
  @VisibleForTesting
  void namePlacesWith( @NonNull PlaceResolution resolution ) {
    namer = new PlaceNamer( resolution, town -> getString( R.string.location_near_place, town ) );
  }


  @Override
  protected void onHandleWork( @NonNull Intent intent ) {

    PlaceNamer placeNamer = startedNamer();

    // Work the released app queued under an action this version no longer has (it only ever named locations that
    //  already had a name) is left alone.
    if ( Actions.value( intent.getAction() ) != Actions.RESOLVE_PLACE ) {
      return;
    }

    ZmanimLocation location = ZmanLocationUtil.fromBundle( intent.getBundleExtra( ActionParams.LOCATION.name() ) );
    ZmanimLocation resolved = resolve( placeNamer, location );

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


  /**
   * The namer, built on the first work from the app's chain unless a test set one, with the cache wiped first when an
   *  upgrade asked for it.
   */
  @NonNull
  private PlaceNamer startedNamer() {

    PlaceNamer placeNamer = namer;
    if ( placeNamer == null ) {
      namePlacesWith( PlaceResolution.create( this ) );
      placeNamer = namer;
    }

    if ( wipeCachePending.getAndSet( false ) ) {
      placeNamer.forgetCachedPlaces();
    }

    return placeNamer;
  }


  @Nullable
  private static ZmanimLocation resolve(
    @NonNull PlaceNamer     placeNamer,
    @NonNull ZmanimLocation location
  ) {

    return location.hasCoordinates() ? placeNamer.placeForCoordinates( location ) : placeNamer.placeForName( location );
  }


} // End of LocationToAddressConverter class
