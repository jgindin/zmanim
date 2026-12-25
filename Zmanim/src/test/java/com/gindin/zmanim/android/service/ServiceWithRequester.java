/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.service;

import com.gindin.zmanim.android.di.AppGraph;
import com.gindin.zmanim.android.location.LocationRequester;
import com.gindin.zmanim.android.location.store.LocationStore;

import androidx.test.core.app.ApplicationProvider;

import org.robolectric.android.controller.ServiceController;

import kotlin.coroutines.EmptyCoroutineContext;

/**
 * Creates a {@link ZmanimService} whose alarm path asks a location requester of the test's own, so that a test decides
 *  what each request's acquirer does. The alarm path waits on the app's own location store, as it does in the app.
 */
final class ServiceWithRequester {

  static ServiceController<ZmanimService> create( LocationRequester requester ) {

    LocationStore store = AppGraph.from( ApplicationProvider.getApplicationContext() ).getLocationStore();
    ZmanimService service = new ZmanimService(
      scheduler -> new AlertScheduling( store, requester, EmptyCoroutineContext.INSTANCE, scheduler ) );
    return ServiceController.of( service, null ).create();
  }


  private ServiceWithRequester() {
  }

}  // End of ServiceWithRequester class
