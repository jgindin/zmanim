/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.service;

import com.gindin.zmanim.android.location.LocationRequester;

import org.robolectric.android.controller.ServiceController;

/**
 * Creates a {@link ZmanimService} that asks a location requester of the test's own, so that a test decides what each
 *  request's acquirer does. The service waits on the app's own location store, as it does in the app.
 */
final class ServiceWithRequester {

  static ServiceController<ZmanimService> create( LocationRequester requester ) {
    return ServiceController.of( new ZmanimService( requester ), null ).create();
  }


  private ServiceWithRequester() {
  }

}  // End of ServiceWithRequester class
