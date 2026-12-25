/*
 * Copyright (c) 2014. Jay R. Gindin
 */

package com.gindin.zmanim.android.location;

import com.gindin.eventBus.Event;
import com.gindin.eventBus.EventCacheControl;
import com.gindin.eventBus.EventHandler;

/**
 * Fired by {@link com.gindin.zmanim.android.location.store.LocationStoreBusBridge} when a location request begins, so
 *  that the main screen shows that it is determining the location and no screen catches up on an answer to an earlier
 *  request. Temporary, like the bridge: it goes when the main screen reads the location store itself.
 */
public class RequestLocationUpdateEvent
  extends Event<RequestLocationUpdateEvent.Handler> {

  public static abstract class Handler implements EventHandler<RequestLocationUpdateEvent> {

    public abstract void onLocationUpdateRequested( final RequestLocationUpdateEvent event );


    @Override
    public Class<RequestLocationUpdateEvent> getAssociatedType() {
      return RequestLocationUpdateEvent.class;
    }
  }


  @Override
  public boolean isCachable() {
    return false;
  }


  @Override
  public void preDispatch( EventCacheControl cacheControl ) {
    super.preDispatch( cacheControl );

    // Need to ensure that any prior location acquisition events are removed from the cache because we need
    //  to get a fresh start.
    cacheControl.clearCacheForType( LocationAcquiredEvent.class );
  }


  @Override
  public void dispatch( Handler handler ) {
    handler.onLocationUpdateRequested( this );
  }

} // End of RequestLocationUpdateEvent class
