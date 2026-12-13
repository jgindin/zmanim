/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.gindin.zehutyosef.bookmarks.topSegmentId
import com.gindin.zehutyosef.day.LiturgicalDay
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The test tag of the drawer's sheet. */
internal const val DRAWER_TAG = "contents-drawer"

private const val INDENT_DP = 16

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

/** A section of the table of contents and how deep in the tree it is. */
internal data class TocEntry(val section: Section, val depth: Int)

/** The sections of [sections] and all below them, in reading order, with their depths. */
internal fun tocEntries(sections: List<Section>, depth: Int = 0): List<TocEntry> =
  sections.flatMap {
    listOf(TocEntry(it, depth)) + tocEntries(it.children, depth + 1)
  }

/** The headings among [blocks], paired with their positions in it. */
internal fun headingEntries(blocks: List<Block>): List<Pair<Int, Heading>> =
  blocks.mapIndexedNotNull { index, block ->
    (block as? Heading)?.let { index to it }
  }

/**
 * The reader with its top bar and a drawer that lists the book's sections, the shown prayer's
 * headings and the bookmarks. A long press on a paragraph, or the top bar's bookmark button for the
 * paragraph at the top, saves a bookmark in [bookmarks]. A section or bookmark of another prayer
 * calls [onOpenPrayer] with the prayer id and the anchor id (a block id, or a bookmark's segment
 * id), since this screen shows one prayer; once the caller shows that prayer, the screen scrolls to
 * the place. The top bar shows [day]'s Hebrew date; [onChooseDate] hears the civil date picked
 * ([chosenDate] is the one shown, null for today), or null for a return to today. With
 * [onOpenSettings], the top bar has a settings button. [choices] and [onPickWording] are the
 * prayer's changeable wordings and what to do when one is picked (see [PrayerScreen]).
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
      onOpenSettings,
      choices,
      onPickWording,
    )
  }
}

/** A place in a prayer that is not shown yet: a section's anchor block or a bookmark's segment. */
private data class Pending(val prayerId: String, val anchorId: String?, val bookmark: Bookmark?)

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
  onOpenSettings: (() -> Unit)?,
  choices: Map<String, Choice>,
  onPickWording: (choiceId: String, optionId: String) -> Unit,
) {
  val scope = rememberCoroutineScope()
  var pending by remember { mutableStateOf<Pending?>(null) }
  val listState = rememberLazyListState()
  val drawerState = rememberDrawerState(DrawerValue.Closed)
  val snackbar = remember { SnackbarHostState() }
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
        text = { id, arg -> latestResources.getString(id, arg) },
      ) { id, anchor, bookmark ->
        pending = Pending(id, anchor, bookmark)
        latestOpenPrayer(id, bookmark?.segmentId ?: anchor)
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
  ModalNavigationDrawer(
    drawerState = drawerState,
    drawerContent = {
      ModalDrawerSheet(Modifier.fillMaxWidth(DRAWER_WIDTH_FRACTION).testTag(DRAWER_TAG)) {
        DrawerContent(state)
      }
    },
  ) {
    Column(Modifier.fillMaxSize()) {
      TopBar(
        prayer.title,
        onContents = state::openDrawer,
        onBookmark = state::saveTop,
        onSettings = onOpenSettings,
      ) {
        TopBarDate(day, chosenDate, onChooseDate)
      }
      Box(Modifier.weight(1f)) {
        PrayerContent(prayer, style, listState, state::save, false, choices, onPickWording)
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
      }
    }
  }
}

/** What the reader's drawer and bookmark buttons do, over the prayer's scroll and snackbar. */
private class ReaderActions(
  private val book: Book,
  private val prayer: Prayer,
  private val bookmarks: BookmarkStore,
  private val listState: LazyListState,
  private val drawerState: DrawerState,
  private val snackbar: SnackbarHostState,
  private val scope: CoroutineScope,
  /** The string resource [id] with its one format argument [arg]. */
  private val text: (id: Int, arg: String) -> String,
  private val onOpenPrayer: (prayerId: String, anchorId: String?, bookmark: Bookmark?) -> Unit,
) {
  val blocks: List<Block> = flatten(prayer.blocks)
  var saved by mutableStateOf(bookmarks.all())
    private set

  val toc = tocEntries(book.sections)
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

  fun save(segmentId: String?) {
    val bookmark = segmentId?.let { newBookmark(prayer, book.sections, it) } ?: return
    bookmarks.add(bookmark)
    saved = bookmarks.all()
    say(text(R.string.reader_bookmarked, bookmark.label))
  }

  fun saveTop() = save(topSegmentId(blocks, listState.firstVisibleItemIndex))

  fun remove(bookmark: Bookmark) {
    bookmarks.remove(bookmark.segmentId)
    saved = bookmarks.all()
  }

  fun openSection(section: Section) {
    val target = section.prayerId ?: return
    val anchor = section.anchorId
    when {
      target != prayer.id -> {
        scope.launch { drawerState.close() }
        onOpenPrayer(target, anchor, null)
      }
      anchor != null -> scrollTo(anchor)
      else -> blocks.firstOrNull()?.let { scrollTo(it.id) }
    }
  }

  /** Scrolls to the place that [pending] names, now that its prayer is shown. */
  fun arrive(pending: Pending) {
    val bookmark = pending.bookmark
    when {
      bookmark != null -> showBookmark(bookmark)
      pending.anchorId != null -> scrollTo(pending.anchorId)
      else -> blocks.firstOrNull()?.let { scrollTo(it.id) }
    }
  }

  fun openBookmark(bookmark: Bookmark) {
    if (bookmark.prayerId != prayer.id) {
      scope.launch { drawerState.close() }
      onOpenPrayer(bookmark.prayerId, null, bookmark)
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
 * The reader's top bar, in its own color: the menu button, [title], the bookmark and settings
 * buttons, and [date] at the end. The title gives up its room first, so the date stays whole.
 */
@Composable
private fun TopBar(
  title: String,
  onContents: () -> Unit,
  onBookmark: () -> Unit,
  onSettings: (() -> Unit)?,
  date: @Composable () -> Unit,
) {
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
      BarButton(
        R.drawable.ic_bookmark_border,
        stringResource(R.string.reader_add_bookmark),
        onBookmark,
      )
      if (onSettings != null) {
        BarButton(
          R.drawable.ic_settings,
          stringResource(R.string.reader_settings_button),
          onSettings,
        )
      }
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

@Composable
private fun DrawerContent(state: ReaderActions) {
  LazyColumn(Modifier.fillMaxSize().padding(vertical = 12.dp)) {
    item { DrawerTitle(stringResource(R.string.reader_contents_title)) }
    items(state.toc, key = { "section:${it.section.id}" }) { entry ->
      DrawerRow(
        entry.section.title,
        indent = entry.depth * INDENT_DP,
        enabled = entry.section.prayerId != null,
      ) {
        state.openSection(entry.section)
      }
    }
    if (state.headings.isNotEmpty()) {
      item { DrawerTitle(stringResource(R.string.reader_in_this_prayer)) }
      items(state.headings, key = { "heading:${it.id}" }) { heading ->
        DrawerRow(heading.text, indent = (heading.level - 1).coerceAtLeast(0) * INDENT_DP) {
          state.scrollTo(heading.id)
        }
      }
    }
    if (state.saved.isNotEmpty()) {
      item { DrawerTitle(stringResource(R.string.reader_bookmarks)) }
      items(state.saved, key = { "bookmark:${it.segmentId}" }) { bookmark ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.weight(1f)) { DrawerRow(bookmark.label) { state.openBookmark(bookmark) } }
          val removeLabel = stringResource(R.string.reader_remove_bookmark, bookmark.label)
          TextButton(onClick = { state.remove(bookmark) }) {
            Text(
              "×",
              Modifier.semantics { contentDescription = removeLabel },
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DrawerTitle(text: String) {
  Text(
    text,
    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontWeight = FontWeight.Bold,
    style = TextStyle(textDirection = TextDirection.Content),
  )
}

@Composable
private fun DrawerRow(
  text: String,
  indent: Int = 0,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  Text(
    text,
    Modifier.fillMaxWidth()
      .clickable(enabled = enabled, onClick = onClick)
      .padding(start = (16 + indent).dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
    color =
      if (enabled) MaterialTheme.colorScheme.onSurface
      else MaterialTheme.colorScheme.onSurfaceVariant,
    style = TextStyle(textDirection = TextDirection.Content),
  )
}
