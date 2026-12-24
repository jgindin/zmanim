/*
 * Copyright (c) 2021. Jay R. Gindin
 */

package com.gindin.zmanim.android.display.daily.header;

import com.gindin.zmanim.android.R;
import com.gindin.zmanim.android.main.DayHeader;
import com.gindin.zmanlib.calendar.HebrewCalendar;
import com.gindin.zmanlib.calendar.HebrewDate;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentActivity;
import android.text.Html;
import android.view.View;
import android.widget.DatePicker;
import android.widget.TextView;

import java.util.function.Consumer;

/**
 * Draws the Hebrew and secular dates and the description of the day, and lets the user pick another day by tapping
 *  the secular date.
 */
public class DateViewImpl {

  private final FragmentActivity                            owner;

  private final TextView                                    hebrewDateView;
  private final TextView                                    secularDateView;
  private final TextView                                    dateDescriptionView;

  private final DatePickerDialog.OnDateSetListener          dateSetListener;

  /** The day on screen, which the date picker starts at. */
  private HebrewDate                                        shownDate;


  public DateViewImpl(
    Consumer<HebrewDate>  onDatePicked,
    FragmentActivity      owner
  ) {
    this.owner = owner;

    dateSetListener = new DatePickerDialog.OnDateSetListener() {
      public void onDateSet(
        DatePicker datePicker,
        int year,
        int month,
        int date
      ) {

        // The picker can report the same day more than once; only a different day is a change.
        if ( ( shownDate == null ) ||
             ( shownDate.getGregorianYear() != year ) ||
             ( shownDate.getGregorianMonth() != month ) ||
             ( shownDate.getGregorianDayOfMonth() != date ) ) {
          onDatePicked.accept( HebrewCalendar.getForDate( year, month, date ) );
        }
      }
    };

    secularDateView = (TextView)owner.findViewById( R.id.secular_date );
    secularDateView.setOnClickListener(
      new View.OnClickListener() {
        public void onClick( View v ) {
          allowUserToChangeDate();
        }
      }
    );

    hebrewDateView = (TextView)owner.findViewById( R.id.hebrew_date );
    dateDescriptionView = (TextView)owner.findViewById( R.id.holiday );
  }


  /**
   * Draws {@code header}'s dates and description for {@code date}. The dates stay off the screen until there is a
   *  place, since the Hebrew date depends on whether the place's sunset has passed.
   */
  public void display(
    DayHeader   header,
    HebrewDate  date
  ) {

    shownDate = date;

    if ( header.getPlaceName() != null ) {
      hebrewDateView.setText( header.getHebrewDate() );
      secularDateView.setText(  Html.fromHtml( "<u>" + header.getCivilDate() + "</u>" ) );
    }

    displayDescriptionOfTheDay( header.getDayDescription() );
  }


  private void allowUserToChangeDate() {

    // Yes...I know that I should be using Fragment#setArguments, but that's just overkill.
    ChangeDateFragment changeDateFragment = new ChangeDateFragment();
    changeDateFragment.init( shownDate, dateSetListener );

    changeDateFragment.show( owner.getSupportFragmentManager(), "secularDatePicker" );
  }


  private void displayDescriptionOfTheDay( @Nullable final String descriptionOfTheDay ) {

    if ( ( descriptionOfTheDay == null ) || descriptionOfTheDay.trim().isEmpty() ) {
      owner.findViewById( R.id.holiday_row ).setVisibility( View.GONE );
    }
    else {
      owner.findViewById( R.id.holiday_row ).setVisibility( View.VISIBLE );
      dateDescriptionView.setText( descriptionOfTheDay );
    }
  }


  public static class ChangeDateFragment
    extends DialogFragment {

    private HebrewDate                                  currentDate;

    private DatePickerDialog.OnDateSetListener          dateSetListener;


    public ChangeDateFragment() {
      setRetainInstance( true );
    }


    void init(
      HebrewDate                          currentDate,
      DatePickerDialog.OnDateSetListener  dateSetListener
    ) {
      this.currentDate = currentDate;
      this.dateSetListener = dateSetListener;
    }



    @NonNull
    @Override
    public Dialog onCreateDialog( Bundle savedInstanceState ) {

      // I don't know how it's possible...I'm guessing that somehow this fragment got weirded out???
      //  After all, if you look at how this is called, the allowUserToChangeDate() method is already
      //  only invoked if the HebrewDate is not null.
      // Nonetheless, I have stack traces:
      //  java.lang.NullPointerException: Attempt to invoke virtual method 'int com.gindin.zmanlib.calendar.HebrewDate.getGregorianYear()' on a null object reference
      if ( currentDate == null ) {
        // Uh...just default to today's date...
        currentDate = HebrewCalendar.today();
      }

      return new DatePickerDialog( getActivity(), dateSetListener,
        currentDate.getGregorianYear(), currentDate.getGregorianMonth(), currentDate.getGregorianDayOfMonth() );
    }

  }


} // End of DateViewImpl class
