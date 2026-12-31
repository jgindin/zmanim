/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location.resolvers;

import com.gindin.zmanim.android.DiskAccessKt;
import com.gindin.zmanim.android.location.LocationHandovers;
import com.gindin.zmanim.android.location.ZmanLocationUtil;
import com.gindin.zmanlib.location.ZmanimLocation;

import android.content.Context;
import android.content.Intent;

import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.io.File;
import java.util.Collections;
import java.util.TimeZone;

import kotlin.Unit;

/**
 * {@link LocationToAddressConverter} is created on the main thread, but building the app's place lookup reads the
 *  app's files, so the converter builds it on its worker thread, from its first work.
 */
@RunWith( RobolectricTestRunner.class )
@Config( sdk = 33 )
public class UT_LocationToAddressConverterStartsOnItsWorker {

  private Context                                           context;


  @Before
  public void setup() {

    context = ApplicationProvider.getApplicationContext();
    PlaceResolution.forgetShared();
    LocationToAddressConverter.wipeCacheOnStart = false;
  }


  @After
  public void forgetTheSharedCache() {
    PlaceResolution.forgetShared();
    LocationToAddressConverter.wipeCacheOnStart = false;
  }


  /**
   * StrictMode under Robolectric sees the first {@code getFilesDir()}, which creates the directory, so the test needs it
   *  not to exist yet.
   */
  @Test
  public void creatingTheConverterCreatesNoFilesDirectory() {

    Assert.assertFalse( new File( context.getApplicationInfo().dataDir, "files" ).exists() );
    ServiceController<LocationToAddressConverter> converter = ServiceController.of( new LocationToAddressConverter(), null );

    Assert.assertEquals( Collections.emptyList(), DiskAccessKt.diskAccessDuring( () -> {
      converter.create();
      return Unit.INSTANCE;
    } ) );

    converter.destroy();
  }


  /** With no lookup of a test's own, the first work builds the app's chain and names the place with it. */
  @Test
  public void theFirstWorkNamesThePlaceWithTheAppsOwnLookup() {

    LocationToAddressConverter converter = ServiceController.of( new LocationToAddressConverter(), null ).create().get();

    converter.onHandleWork( findJerusalem() );

    Assert.assertEquals( "Jerusalem, Israel", LocationHandovers.found().getLocationName() );
  }


  /** Work that finds the place typed as "Jerusalem". */
  private Intent findJerusalem() {

    ZmanimLocation typed = new ZmanimLocation.Builder()
      .locationName( "Jerusalem" )
      .userName( "Jerusalem" )
      .inTimeZone( TimeZone.getTimeZone( "Asia/Jerusalem" ) )
      .build();
    Intent work = new Intent( context, LocationToAddressConverter.class );
    work.setAction( LocationToAddressConverter.Actions.RESOLVE_PLACE.name() );
    work.putExtra( "LOCATION", ZmanLocationUtil.toBundle( typed ) );
    return work;
  }


  /** The wipe an upgrade asks for happens before the first lookup, so a converter stopped before any work leaves it. */
  @Test
  public void aConverterStoppedBeforeItsFirstWorkLeavesTheWipeForTheNextOne() {

    LocationToAddressConverter.wipeCacheOnStart = true;

    ServiceController.of( new LocationToAddressConverter(), null ).create().destroy();

    Assert.assertTrue( LocationToAddressConverter.wipeCacheOnStart );
  }

  /** The wipe happens once: a converter that wiped the cache on its first work leaves none for the next one. */
  @Test
  public void aConverterThatWipedOnItsFirstWorkLeavesNoWipe() {

    LocationToAddressConverter.wipeCacheOnStart = true;
    ServiceController<LocationToAddressConverter> converter =
      ServiceController.of( new LocationToAddressConverter(), null ).create();

    converter.get().onHandleWork( findJerusalem() );
    converter.destroy();

    Assert.assertFalse( LocationToAddressConverter.wipeCacheOnStart );
  }

}  // End of UT_LocationToAddressConverterStartsOnItsWorker class
