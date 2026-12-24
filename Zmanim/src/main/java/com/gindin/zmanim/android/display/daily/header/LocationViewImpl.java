/*
 * Copyright (c) 2021. Jay R. Gindin
 */

package com.gindin.zmanim.android.display.daily.header;

import com.gindin.zmanim.android.R;
import com.gindin.zmanim.android.main.DayHeader;

import android.app.AlertDialog;
import android.app.Dialog;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentActivity;
import android.view.View;
import android.widget.TextView;

/**
 * Draws the name of the place, shows its details on a long click, and hands a click on to whoever lets the user
 *  change how the location is found.
 */
public class LocationViewImpl {

  private final FragmentActivity                            owner;

  private final TextView                                    locationView;

  /** What a long click on the place shows. */
  @Nullable
  private String                                            locationDetails;


  public LocationViewImpl(
    Runnable          onEditLocation,
    FragmentActivity  owner
  ) {

    this.owner = owner;
    locationView = (TextView)owner.findViewById( R.id.location );

    // When the user clicks on the location, they're indicating they want to change it.
    locationView.setOnClickListener( view -> onEditLocation.run() );

    // When the user long-clicks on the location, they're indicating they want to see some details about it.
    locationView.setOnLongClickListener( view -> {
      showLocationDetails( locationDetails );
      return true;
    } );
  }


  /** Draws {@code header}'s place. With no place yet, the screen keeps what it shows. */
  public void display( DayHeader header ) {

    locationDetails = header.getPlaceDetails();

    if ( header.getPlaceName() != null ) {
      locationView.setText( header.getPlaceName() );
    }
  }


  private void showLocationDetails( @Nullable String details ) {

    ShowLocationDetailsDialogFragment fragment = new ShowLocationDetailsDialogFragment();
    Bundle args = new Bundle();
    args.putString( ShowLocationDetailsDialogFragment.LOCATION_ARG, details );

    fragment.setArguments( args );
    fragment.show( owner.getSupportFragmentManager(), "showLocationDetails" );
  }



  public static class ShowLocationDetailsDialogFragment
    extends DialogFragment {

    static final String                                     LOCATION_ARG = "location";


    public ShowLocationDetailsDialogFragment() {
    }


    @NonNull
    @Override
    public Dialog onCreateDialog( Bundle savedInstanceState ) {

      AlertDialog.Builder builder = new AlertDialog.Builder( getActivity() );
      builder.setTitle( R.string.current_location_title );

      builder.setMessage( getArguments().getString( LOCATION_ARG ) );

      return builder.create();
    }
  }


} // End of LocationViewImpl class
