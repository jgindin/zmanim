/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import com.gindin.prayerengine.model.Block
import com.gindin.prayerengine.model.Book
import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Section
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.bookmarks.Bookmark
import com.gindin.zehutyosef.bookmarks.BookmarkStore
import com.gindin.zehutyosef.bookmarks.BookmarkTarget
import com.gindin.zehutyosef.bookmarks.locateBookmark
import com.gindin.zehutyosef.bookmarks.newBookmark
import com.gindin.zehutyosef.day.LiturgicalDay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The test tag of the drawer's sheet. */
internal const val DRAWER_TAG = "contents-drawer"

/**
 * How much of the screen's width the drawer takes. Material's own width (up to 360dp) nearly fills
 * a phone and hides the text behind it; the sheet still keeps Material's minimum of 240dp.
 */
private const val DRAWER_WIDTH_FRACTION = 0.75f

/**
 * The most of the top bar's width the date takes. At the largest text sizes the date wraps rather
 * than leave the title no room at all.
 */
private const val DATE_MAX_WIDTH_FRACTION = 0.6f

/** The headings among [blocks], paired with their positions in it. */
internal fun headingEntries(blocks: List<Block>): List<Pair<Int, Heading>> =
  blocks.mapIndexedNotNull { index, block ->
    (block as? Heading)?.let { index to it }
  }

/**
 * The reader with its top bar and a drawer whose views list the shown prayer's headings, the
 * bookmarks and the book's sections (see [DrawerContent]). The toggle beside each heading saves or
 * removes its bookmark in [bookmarks]. A section or bookmark of another prayer calls [onOpenPrayer]
 * with the prayer id and the anchor id (a block id, or a bookmark's heading id), since this screen
 * shows one prayer; once the caller shows that prayer, the screen scrolls to the place. The top bar
 * shows [day]'s Hebrew date; [onChooseDate] hears the civil date picked ([chosenDate] is the one
 * shown, null for today), or null for a return to today. With [onOpenSettings], the drawer has a
 * settings row at its bottom. [choices] and [onPickWording] are the prayer's changeable wordings
 * and what to do when one is picked (see [PrayerScreen]), and [chosen] and [onChoose] the options
 * of its selections, each asked under its heading in [selectionHeadings]. The drawer lists [today],
 * the shown day's prayers, first, and offers the book's sections when [listsAllPrayers].
 */
@Composable
fun ReaderScreen(
  book: Book,
  prayer: Prayer,
  style: ReaderStyle,
  bookmarks: BookmarkStore,
  onOpenPrayer: (prayerId: String, anchorId: String?) -> Unit,
  day: LiturgicalDay,
  chosenDate: LocalDate? = null,
  onChooseDate: (LocalDate?) -> Unit = {},
  onOpenSettings: (() -> Unit)? = null,
  choices: Map<String, Choice> = emptyMap(),
  onPickWording: (choiceId: String, optionId: String) -> Unit = { _, _ -> },
  today: List<TodayPrayer> = emptyList(),
  chosen: Set<String>? = null,
  onChoose: (Set<String>) -> Unit = {},
  selectionHeadings: Map<String, String> = emptyMap(),
  listsAllPrayers: Boolean = booleanResource(R.bool.reader_lists_all_prayers),
) {
  ReaderTheme(style.theme) {
    ReaderContent(
      book,
      prayer,
      style,
      bookmarks,
      onOpenPrayer,
      day,
      chosenDate,
      onChooseDate,
      DrawerSetup(today, onOpenSettings, listsAllPrayers),
      PrayerAnswers(choices, onPickWording, chosen, onChoose, selectionHeadings),
    )
  }
}

/**
 * What the drawer offers beside the shown prayer's headings: [today], the shown day's prayers,
 * first; a settings row that calls [onOpenSettings], when there is one; and the book's sections,
 * when [listsAllPrayers].
 */
private class DrawerSetup(
  val today: List<TodayPrayer>,
  val onOpenSettings: (() -> Unit)?,
  val listsAllPrayers: Boolean,
)

/**
 * What the reader may answer in the shown prayer: its changeable wordings ([choices], with
 * [onPickWording]) and the options of its selections ([chosen], with [onChoose]), each asked under
 * its heading in [selectionHeadings].
 */
private class PrayerAnswers(
  val choices: Map<String, Choice>,
  val onPickWording: (choiceId: String, optionId: String) -> Unit,
  val chosen: Set<String>?,
  val onChoose: (Set<String>) -> Unit,
  val selectionHeadings: Map<String, String>,
)

/** A place in a prayer that is not shown yet: a section's anchor block or a bookmark's heading. */
internal data class Pending(val prayerId: String, val anchorId: String?, val bookmark: Bookmark?)

/**
 * Where a prayer was last read: the block at the top of the screen, and how far it was scrolled.
 */
internal data class Place(val blockId: String, val offset: Int)

/**
 * Back while the reader is shown: it closes the open drawer, or else returns to the prayer left
 * last when there [isHistory]; otherwise it is left to the system, which leaves the app.
 */
@Composable
private fun ReaderBack(state: ReaderActions, drawerState: DrawerState, isHistory: Boolean) {
  val scope = rememberCoroutineScope()
  BackHandler(enabled = drawerState.isOpen || isHistory) {
    if (drawerState.isOpen) scope.launch { drawerState.close() } else state.goBack()
  }
}

/** How many prayers Back can return through. */
internal const val MAX_HISTORY = 50

/** Adds [prayerId] to this history of prayers left, dropping the oldest past [MAX_HISTORY]. */
internal fun MutableList<String>.addLeft(prayerId: String) {
  add(prayerId)
  if (size > MAX_HISTORY) removeAt(0)
}

/** Keeps the history of prayers left, for Back, across the activity being recreated. */
private val HISTORY_SAVER =
  listSaver<SnapshotStateList<String>, String>(
    save = { it.toList() },
    restore = { it.toMutableStateList() },
  )

/** Keeps each prayer's [Place] across the activity being recreated, as a flat list. */
private val PLACES_SAVER =
  listSaver<MutableMap<String, Place>, Any>(
    save = { places -> places.flatMap { (id, place) -> listOf(id, place.blockId, place.offset) } },
    restore = { flat ->
      flat.chunked(3).associateTo(mutableMapOf()) { (id, block, offset) ->
        id as String to Place(block as String, offset as Int)
      }
    },
  )

@Composable
private fun ReaderContent(
  book: Book,
  prayer: Prayer,
  style: ReaderStyle,
  bookmarks: BookmarkStore,
  onOpenPrayer: (prayerId: String, anchorId: String?) -> Unit,
  day: LiturgicalDay,
  chosenDate: LocalDate?,
  onChooseDate: (LocalDate?) -> Unit,
  drawer: DrawerSetup,
  answers: PrayerAnswers,
) {
  val scope = rememberCoroutineScope()
  var pending by remember { mutableStateOf<Pending?>(null) }
  val listState = rememberLazyListState()
  val drawerState = rememberDrawerState(DrawerValue.Closed)
  val snackbar = remember { SnackbarHostState() }
  val places = rememberSaveable(saver = PLACES_SAVER) { mutableMapOf() }
  val history = rememberSaveable(saver = HISTORY_SAVER) { mutableStateListOf() }
  val latestOpenPrayer by rememberUpdatedState(onOpenPrayer)
  val latestResources by rememberUpdatedState(LocalResources.current)
  val state =
    remember(book, prayer, bookmarks) {
      ReaderActions(
        book,
        prayer,
        bookmarks,
        listState,
        drawerState,
        snackbar,
        scope,
        places,
        history,
        text = { id, arg -> latestResources.getString(id, arg) },
      ) { id, anchor, bookmark ->
        pending = Pending(id, anchor, bookmark)
        latestOpenPrayer(id, bookmark?.headingId ?: anchor)
      }
    }
  // The shown prayer is replaced before the place in it can be scrolled to.
  LaunchedEffect(prayer.id, pending) {
    pending
      ?.takeIf { it.prayerId == prayer.id }
      ?.let {
        pending = null
        state.arrive(it)
      }
  }
  // Composed before the drawer, so the drawer's own Back, which goes up its views, comes first.
  ReaderBack(state, drawerState, history.isNotEmpty())
  ModalNavigationDrawer(
    drawerState = drawerState,
    drawerContent = { ReaderDrawer(state, prayer.title, drawer, chosenDate, drawerState) },
  ) {
    Column(Modifier.fillMaxSize()) {
      TopBar(prayer.title, onContents = state::openDrawer) {
        TopBarDate(day, chosenDate, onChooseDate)
      }
      PrayerWithSnackbar(
        Modifier.weight(1f),
        state,
        prayer,
        style,
        listState,
        snackbar,
        answers,
      )
    }
  }
}

/** The prayer under the top bar, its headings' bookmark toggles kept by [state], and [snackbar]. */
@Composable
private fun PrayerWithSnackbar(
  modifier: Modifier,
  state: ReaderActions,
  prayer: Prayer,
  style: ReaderStyle,
  listState: LazyListState,
  snackbar: SnackbarHostState,
  answers: PrayerAnswers,
) {
  Box(modifier) {
    PrayerContent(
      prayer,
      style,
      listState,
      state.bookmarked,
      state::toggle,
      insetTop = false,
      answers.choices,
      answers.onPickWording,
      answers.chosen,
      answers.onChoose,
      answers.selectionHeadings,
    )
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
  }
}

/** What the reader's drawer and bookmark toggles do, over the prayer's scroll and snackbar. */
internal class ReaderActions(
  private val book: Book,
  private val prayer: Prayer,
  private val bookmarks: BookmarkStore,
  private val listState: LazyListState,
  private val drawerState: DrawerState,
  private val snackbar: SnackbarHostState,
  private val scope: CoroutineScope,
  /** Where each prayer was last read, by prayer id. */
  private val places: MutableMap<String, Place>,
  /** The prayers left for another, the last most recent, for Back to return to. */
  private val history: MutableList<String>,
  /** The string resource [id] with its one format argument [arg]. */
  private val text: (id: Int, arg: String) -> String,
  private val onOpenPrayer: (prayerId: String, anchorId: String?, bookmark: Bookmark?) -> Unit,
) {
  val blocks: List<Block> = flatten(prayer.blocks)
  var saved by mutableStateOf(bookmarks.all())
    private set

  /** The ids of the bookmarked headings. */
  val bookmarked: Set<String>
    get() = saved.mapTo(mutableSetOf()) { it.headingId }

  val sections: List<Section> = book.sections

  /** The id of the prayer shown. */
  val prayerId: String = prayer.id

  /** The section [id] anywhere in the book, or null. */
  fun section(id: String): Section? = findSection(book.sections, id)

  /** The name of the prayer [prayerId] in the book, or null. */
  fun prayerTitle(prayerId: String): String? = prayerTitle(book.sections, prayerId)

  val headings = headingEntries(blocks).map { it.second }

  fun openDrawer() {
    scope.launch { drawerState.open() }
  }

  /** Closes the drawer and scrolls to block [blockId], when this prayer has it. */
  fun scrollTo(blockId: String) {
    val index = blocks.indexOfFirst { it.id == blockId }
    scope.launch {
      drawerState.close()
      if (index >= 0) listState.animateScrollToItem(index)
    }
  }

  private fun say(message: String) {
    scope.launch {
      snackbar.currentSnackbarData?.dismiss()
      snackbar.showSnackbar(message)
    }
  }

  /** Bookmarks the heading [headingId] of this prayer, or removes its bookmark. */
  fun toggle(headingId: String) {
    if (saved.any { it.headingId == headingId }) bookmarks.remove(headingId)
    else newBookmark(prayer, book.sections, headingId)?.let(bookmarks::add)
    saved = bookmarks.all()
  }

  fun remove(bookmark: Bookmark) {
    bookmarks.remove(bookmark.headingId)
    saved = bookmarks.all()
  }

  /**
   * Goes to [section]'s place in its prayer. A section with no anchor is a whole prayer: it is
   * opened, at its start, if it is not the shown one, and the drawer stays open on its contents.
   */
  fun openSection(section: Section) {
    val target = section.prayerId ?: return
    val anchor = section.anchorId
    when {
      target != prayer.id -> {
        if (anchor != null) scope.launch { drawerState.close() }
        leave(target, anchor, null)
      }
      anchor != null -> scrollTo(anchor)
    }
  }

  /**
   * Opens the prayer [target] at [anchor] or [bookmark], keeping the place this one was read at
   * and, unless [goingBack], this prayer in the history for Back.
   */
  private fun leave(
    target: String,
    anchor: String?,
    bookmark: Bookmark?,
    goingBack: Boolean = false,
  ) {
    blocks.getOrNull(listState.firstVisibleItemIndex)?.let {
      places[prayer.id] = Place(it.id, listState.firstVisibleItemScrollOffset)
    }
    if (!goingBack) history.addLeft(prayer.id)
    onOpenPrayer(target, anchor, bookmark)
  }

  /** Returns to the prayer left last, at the place it was read, if there is one. */
  fun goBack() {
    history.removeLastOrNull()?.let { leave(it, null, null, goingBack = true) }
  }

  /**
   * Scrolls to the place that [pending] names, now that its prayer is shown: its anchor or
   * bookmark, or else where the prayer was last read, or its start.
   */
  fun arrive(pending: Pending) {
    val bookmark = pending.bookmark
    when {
      bookmark != null -> showBookmark(bookmark)
      pending.anchorId != null -> scrollTo(pending.anchorId)
      else -> {
        // A place whose block the day's text no longer has falls back to the start.
        val kept =
          places[prayer.id]?.let { place ->
            blocks.indexOfFirst { it.id == place.blockId }.takeIf { it >= 0 }?.to(place.offset)
          }
        scope.launch { listState.scrollToItem(kept?.first ?: 0, kept?.second ?: 0) }
      }
    }
  }

  fun openBookmark(bookmark: Bookmark) {
    if (bookmark.prayerId != prayer.id) {
      scope.launch { drawerState.close() }
      leave(bookmark.prayerId, null, bookmark)
    } else {
      showBookmark(bookmark)
    }
  }

  private fun showBookmark(bookmark: Bookmark) {
    when (val target = locateBookmark(bookmark, prayer, book.sections)) {
      is BookmarkTarget.Found -> scrollTo(target.blockId)
      is BookmarkTarget.Fallback -> {
        scrollTo(target.blockId)
        say(text(R.string.reader_bookmark_not_in_text, target.sectionTitle))
      }
    }
  }
}

/**
 * The reader's top bar, in its own color: the menu button, [title], and [date] at the end. The
 * title gives up its room first, so the date stays whole.
 */
@Composable
private fun TopBar(title: String, onContents: () -> Unit, date: @Composable () -> Unit) {
  val colors = MaterialTheme.colorScheme
  BoxWithConstraints(
    Modifier.fillMaxWidth().background(colors.primaryContainer).statusBarsPadding()
  ) {
    val dateWidth = maxWidth * DATE_MAX_WIDTH_FRACTION
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      BarButton(R.drawable.ic_menu, stringResource(R.string.reader_contents_button), onContents)
      Text(
        title,
        Modifier.weight(1f),
        color = colors.onPrimaryContainer,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(textDirection = TextDirection.Content),
      )
      Box(Modifier.widthIn(max = dateWidth)) { date() }
    }
  }
}

@Composable
private fun BarButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
  IconButton(onClick = onClick) {
    Icon(painterResource(icon), label, tint = MaterialTheme.colorScheme.onPrimaryContainer)
  }
}

private fun findSection(sections: List<Section>, id: String): Section? =
  sections.firstNotNullOfOrNull {
    if (it.id == id) it else findSection(it.children, id)
  }

/** The drawer's stack of views, which goes back to the first view whenever the drawer closes. */
@Composable
private fun rememberDrawerStack(drawerState: DrawerState): MutableState<List<DrawerView>> {
  val stack = remember { mutableStateOf<List<DrawerView>>(listOf(DrawerView.Main)) }
  LaunchedEffect(drawerState.isClosed) {
    if (drawerState.isClosed) stack.value = listOf(DrawerView.Main)
  }
  return stack
}

/**
 * The drawer's sheet: [DrawerContent] for the prayer [title], set up by [drawer], with its day's
 * prayers headed by [chosenDate] or "Today", and a settings row that closes the drawer before
 * opening the settings.
 */
@Composable
private fun ReaderDrawer(
  state: ReaderActions,
  title: String,
  drawer: DrawerSetup,
  chosenDate: LocalDate?,
  drawerState: DrawerState,
) {
  val scope = rememberCoroutineScope()
  val drawerStack = rememberDrawerStack(drawerState)
  val openSettings = drawer.onOpenSettings?.let { settingsOpener(scope, drawerState, it) }
  ModalDrawerSheet(Modifier.fillMaxWidth(DRAWER_WIDTH_FRACTION).testTag(DRAWER_TAG)) {
    DrawerContent(
      state,
      title,
      drawer.today,
      todayTitle(chosenDate),
      drawerStack,
      drawerState.isOpen,
      openSettings,
      drawer.listsAllPrayers,
    )
  }
}

/** Closes the drawer and calls [open], for the drawer's settings row. */
private fun settingsOpener(
  scope: CoroutineScope,
  drawerState: DrawerState,
  open: () -> Unit,
): () -> Unit = {
  scope.launch { drawerState.close() }
  open()
}

/** The heading of the drawer's Today section: "Today", or the [chosenDate] shown instead. */
@Composable
private fun todayTitle(chosenDate: LocalDate?): String {
  val today = stringResource(R.string.reader_today)
  if (chosenDate == null) return today
  val locale = LocalConfiguration.current.locales[0]
  return remember(chosenDate, locale) {
    val pattern = DateFormat.getBestDateTimePattern(locale, "EEEMMMd")
    chosenDate.format(DateTimeFormatter.ofPattern(pattern, locale))
  }
}
