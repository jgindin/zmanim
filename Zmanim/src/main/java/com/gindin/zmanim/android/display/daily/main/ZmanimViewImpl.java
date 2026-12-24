/*
 * Copyright (c) 2021. Jay R. Gindin
 */

package com.gindin.zmanim.android.display.daily.main;

import com.gindin.zmanim.android.main.DayItem;
import com.gindin.zmanim.android.zmanList.ZmanRowHolder;
import com.gindin.zmanim.android.zmanList.ZmanimListAdapter;
import com.gindin.zmanim.android.zmanList.ZmanimSelector;
import com.gindin.zmanlib.calendar.HebrewDate;
import com.gindin.zmanlib.location.ZmanimLocation;
import com.gindin.zmanlib.zman.Zman;
import com.gindin.zmanlib.zman.Zmanim;

import android.content.Context;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;
import android.view.View;
import android.widget.ListView;

import java.util.*;
import java.util.function.Consumer;

/**
 * Draws a day's zmanim, and lets the user choose another zman of a kind by tapping its row.
 */
public class ZmanimViewImpl {

  private final ListView                                    listView;

  /** Manages the selection process, allowing the user to select a different zman. */
  private final ZmanimSelector                              selector;

  /** The day and place on screen, which the choices offered for a zman are for. */
  private HebrewDate                                        shownDate;

  @Nullable
  private ZmanimLocation                                    shownLocation;


  public ZmanimViewImpl(
    FragmentActivity      owner,
    final Consumer<Zman>  onZmanChosen,
    final ZmanimSelector  zmanimSelector
  ) {

    selector = zmanimSelector;
    listView = (ListView)owner.findViewById( android.R.id.list );
    listView.setAdapter( new ZmanimViewListAdapter( owner, new ArrayList<Zman>() ) );

    listView.setOnItemClickListener( ( adapterView, view, position, id ) -> {
      ZmanimViewListAdapter adapter = (ZmanimViewListAdapter)adapterView.getAdapter();
      Zman zman = adapter.getItem( position );
      selector.selectFrom( shownDate, shownLocation, zman.type, onZmanChosen::accept );
    } );
  }


  /** Draws {@code items}, the zmanim of {@code date} at {@code location}. */
  public void display(
    List<DayItem>             items,
    HebrewDate                date,
    @Nullable ZmanimLocation  location
  ) {

    shownDate = date;
    shownLocation = location;

    ZmanimViewListAdapter adapter = (ZmanimViewListAdapter)listView.getAdapter();
    List<Zman> zmanim = new ArrayList<>();
    for ( DayItem item : items ) {
      if ( item instanceof DayItem.ZmanItem ) {
        DayItem.ZmanItem zmanItem = (DayItem.ZmanItem)item;
        adapter.updateTimeForZman( zmanItem.getZman(), zmanItem.getTime() );
        zmanim.add( zmanItem.getZman() );
      }
    }
    adapter.updateZmanim( zmanim );
  }


  private static class ZmanimViewListAdapter
    extends ZmanimListAdapter {

    /**
     * Because we're going to update the view asynchronously, we have to be able to find the row holder
     *  once a Zman is done calculating. Note, however, that we must not assume that we'll find any given
     *  Zman in the map. The map will ONLY have an entry if we have a view for that Zman. And...the view can
     *  get recycled and used for different zmanim.
     */
    private final Map<Zmanim.Type,ZmanViewRowHolder>        zmanZmanRowHolderMap = new HashMap<Zmanim.Type, ZmanViewRowHolder>();

    /**
     * Have to keep track of the times; we only display times for the list items which are actually
     *  displayed, but when another time gets scrolled into view, we have to be able to update and
     *  show that time.
     */
    private final Map<Zmanim.Type,String>                   formattedZmanTimes = new HashMap<Zmanim.Type, String>();


    ZmanimViewListAdapter(
      Context     context,
      List<Zman>  zmanim
    ) {
      super( context, zmanim );
    }


    void updateTimeForZman(
      Zman              zman,
      @Nullable String  formattedTime
    ) {

      formattedZmanTimes.put( zman.type, formattedTime );

      ZmanViewRowHolder rowHolder = zmanZmanRowHolderMap.get( zman.type );
      if ( rowHolder != null ) {
        rowHolder.updateTime( formattedTime );
      }
    }


    @Override
    protected void onNewViewCreated(
      View childView,
      Zman zman
    ) {
      super.onNewViewCreated( childView, zman );

      ZmanViewRowHolder zmanViewRowHolder = (ZmanViewRowHolder)childView.getTag();
      zmanZmanRowHolderMap.put( zman.type, zmanViewRowHolder );

      updateTime( zman, zmanViewRowHolder );
    }


    @Override
    protected void onViewRecycled(
      View childView,
      Zman zman
    ) {
      super.onViewRecycled( childView, zman );

      // Find and remove the Zman which was associated with this view.
      ZmanViewRowHolder zmanRowHolder = (ZmanViewRowHolder)childView.getTag();
      for ( Map.Entry<Zmanim.Type, ZmanViewRowHolder> entry : zmanZmanRowHolderMap.entrySet() ) {
        if ( zmanRowHolder.equals( entry.getValue() ) ) {
          zmanZmanRowHolderMap.remove( entry.getKey() );
          break;
        }
      }

      // Update the map, and then if we already know the time to display, show it!
      zmanZmanRowHolderMap.put( zman.type, zmanRowHolder );

      updateTime( zman, zmanRowHolder );
    }


    @Override
    protected ZmanRowHolder createRowHolder( View rowView ) {
      return new ZmanViewRowHolder( rowView );
    }


    private void updateTime(
      Zman              zman,
      ZmanViewRowHolder zmanRowHolder
    ) {

      String formattedTime = formattedZmanTimes.get( zman.type );
      if ( formattedTime == null ) {
        // This will clear out the old time, and we'll update it when the calculation is complete.
        formattedTime = "";
      }

      zmanRowHolder.updateTime( formattedTime );
    }

  }


  private static class ZmanViewRowHolder
    extends ZmanRowHolder {

    ZmanViewRowHolder( View rowView ) {
      super( rowView );
    }


    @Override
    protected void updateTextFields( Zman zman ) {

      // The time will get displayed later...
      nameField.setText( zman.type.displayName );
      descriptionField.setText( zman.name );
    }


    void updateTime( String formattedTime ) {
      timeField.setText( formattedTime );
    }
  }

} // End of ZmanimViewImpl class
