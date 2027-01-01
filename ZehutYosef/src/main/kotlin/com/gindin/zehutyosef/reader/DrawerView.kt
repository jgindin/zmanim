/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gindin.prayerengine.model.Section
import com.gindin.zehutyosef.R

/** A view of the reader's drawer. The drawer shows the last of a stack of them. */
internal sealed interface DrawerView {
  /**
   * The day's prayers, the way to the bookmarks and to the whole book, and the shown prayer's
   * headings.
   */
  data object Main : DrawerView

  /** The saved bookmarks. */
  data object Bookmarks : DrawerView

  /** The sections under the one whose id is [parentId], or the book's top sections for null. */
  data class Sections(val parentId: String?) : DrawerView
}

/**
 * The title of the section that opens the prayer [prayerId] (the first one, depth first, that names
 * it with no anchor), or null when no section does.
 */
internal fun prayerTitle(sections: List<Section>, prayerId: String): String? =
  sections.firstNotNullOfOrNull { section ->
    if (section.prayerId == prayerId && section.anchorId == null) section.title
    else prayerTitle(section.children, prayerId)
  }

private const val INDENT_DP = 16

private const val ROW_DP = 40

/** A prayer's headings are many and short, so they stand closer together than the other rows. */
private const val COMPACT_ROW_DP = 36

/**
 * The drawer's content: the last view of [views], which slides in from the end when a view is
 * opened and from the start on the way back up, and a settings row pinned under it when there is
 * [onSettings]. Back, while [open], goes up one view. Opening a whole prayer from the sections or
 * from [today] (listed under [todayTitle]) returns to the first view, which lists its headings. The
 * first view offers the book's sections under "All prayers" when [listsAllPrayers].
 */
@Composable
internal fun DrawerContent(
  state: ReaderActions,
  title: String,
  today: List<TodayPrayer>,
  todayTitle: String,
  views: MutableState<List<DrawerView>>,
  open: Boolean,
  onSettings: (() -> Unit)?,
  listsAllPrayers: Boolean,
) {
  val stack = views.value
  val back = { views.value = stack.dropLast(1) }
  val push = { view: DrawerView -> views.value = stack + view }
  val openSection = { section: Section ->
    state.openSection(section)
    // A whole prayer is shown by its contents, which are on the first view.
    if (section.anchorId == null) views.value = listOf(DrawerView.Main)
  }
  BackHandler(enabled = open && stack.size > 1, onBack = back)
  val groups = remember(state.sections) { anyTimeGroups(state.sections) }
  // A group chosen from Today lists its prayers until the drawer closes or a service is chosen.
  var chosenGroup by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(open) { if (!open) chosenGroup = null }
  val shownGroup =
    groups.firstOrNull { it.id == chosenGroup }
      ?: groups.firstOrNull { group -> group.children.any { it.prayerId == state.prayerId } }
  val today = Today(today, todayTitle, groups, shownGroup) { chosenGroup = it?.id }
  Column(Modifier.fillMaxSize()) {
    AnimatedContent(
      targetState = stack,
      modifier = Modifier.weight(1f),
      transitionSpec = {
        val forward = targetState.size >= initialState.size
        slideInHorizontally { if (forward) it else -it } togetherWith
          slideOutHorizontally { if (forward) -it else it }
      },
      label = "drawer view",
    ) { shown ->
      when (val view = shown.last()) {
        DrawerView.Main -> MainView(state, title, today, listsAllPrayers, push, openSection)
        DrawerView.Bookmarks -> BookmarksView(state, back)
        is DrawerView.Sections -> SectionsView(state, view.parentId, push, back, openSection)
      }
    }
    if (onSettings != null) {
      HorizontalDivider()
      DrawerRow(
        stringResource(R.string.reader_settings_button),
        icon = R.drawable.ic_settings,
        onClick = onSettings,
      )
      // The sheet keeps clear of the navigation bar, but a rounded corner can reach higher and
      // would cut off the settings icon.
      val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
      Spacer(Modifier.height(cornerBeyondInset(navigationBar)))
    }
  }
}

/**
 * What the drawer's first view lists at its top: the day's [prayers] under [title], then the
 * [groups] of prayers said at any time. The [shown] group's prayers take the place of the prayer's
 * headings; [choose] picks the group to show, or none.
 */
private class Today(
  val prayers: List<TodayPrayer>,
  val title: String,
  val groups: List<Section>,
  val shown: Section?,
  val choose: (Section?) -> Unit,
)

@Composable
private fun MainView(
  state: ReaderActions,
  title: String,
  today: Today,
  listsAllPrayers: Boolean,
  push: (DrawerView) -> Unit,
  openSection: (Section) -> Unit,
) {
  val now = stringResource(R.string.reader_now)
  LazyColumn(Modifier.fillMaxSize().padding(vertical = 8.dp)) {
    if (today.prayers.isNotEmpty() || today.groups.isNotEmpty()) {
      item { Caption(today.title) }
      items(today.prayers, key = { "today:${it.service}" }) { prayer ->
        DrawerRow(prayer.section.title, trailing = now.takeIf { prayer.isNow }) {
          today.choose(null)
          openSection(prayer.section)
        }
      }
      items(today.groups, key = { "group:${it.id}" }) { group ->
        DrawerRow(group.title) { today.choose(group) }
      }
      item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
    }
    item {
      DrawerRow(
        stringResource(R.string.reader_bookmarks),
        icon = R.drawable.ic_bookmark_border,
        trailing = state.saved.size.takeIf { it > 0 }?.toString(),
        opensView = true,
      ) {
        push(DrawerView.Bookmarks)
      }
    }
    if (listsAllPrayers) {
      item {
        DrawerRow(stringResource(R.string.reader_all_prayers), opensView = true) {
          push(DrawerView.Sections(null))
        }
      }
    }
    item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
    val group = today.shown
    if (group != null) {
      item { Caption(group.title) }
      items(group.children, key = { "member:${it.id}" }) { member ->
        DrawerRow(member.title) { openSection(member) }
      }
    } else {
      headingRows(state, title)
    }
  }
}

/** The shown prayer's headings, under its [title], each scrolling to its place. */
private fun LazyListScope.headingRows(state: ReaderActions, title: String) {
  item { Caption(title) }
  items(state.headings, key = { "heading:${it.id}" }) { heading ->
    DrawerRow(
      heading.text,
      indent = (heading.level - 1).coerceAtLeast(0) * INDENT_DP,
      compact = true,
    ) {
      state.scrollTo(heading.id)
    }
  }
}

@Composable
private fun BookmarksView(state: ReaderActions, back: () -> Unit) {
  LazyColumn(Modifier.fillMaxSize().padding(vertical = 8.dp)) {
    item { ViewHeader(stringResource(R.string.reader_bookmarks), back) }
    if (state.saved.isEmpty()) {
      item {
        Text(
          stringResource(R.string.reader_no_bookmarks),
          Modifier.padding(16.dp),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    items(state.saved, key = { "bookmark:${it.headingId}" }) { bookmark ->
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
          Modifier.weight(1f)
            .clickable { state.openBookmark(bookmark) }
            .heightIn(min = ROW_DP.dp)
            .padding(start = 16.dp, top = 6.dp, bottom = 6.dp),
          verticalArrangement = Arrangement.Center,
        ) {
          // Full width, so a right-to-left label lines up on the right like the other rows.
          Text(
            bookmark.label,
            Modifier.fillMaxWidth(),
            style = TextStyle(textDirection = TextDirection.Content),
          )
          state.prayerTitle(bookmark.prayerId)?.let {
            Text(
              it,
              Modifier.fillMaxWidth(),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 12.sp,
              style = TextStyle(textDirection = TextDirection.Content),
            )
          }
        }
        IconButton(onClick = { state.remove(bookmark) }) {
          Icon(
            painterResource(R.drawable.ic_bookmark),
            stringResource(R.string.reader_remove_bookmark, bookmark.label),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun SectionsView(
  state: ReaderActions,
  parentId: String?,
  push: (DrawerView) -> Unit,
  back: () -> Unit,
  openSection: (Section) -> Unit,
) {
  val parent = parentId?.let { state.section(it) }
  val sections = parent?.children ?: state.sections
  LazyColumn(Modifier.fillMaxSize().padding(vertical = 8.dp)) {
    item { ViewHeader(parent?.title ?: stringResource(R.string.reader_all_prayers), back) }
    // A section that opens a prayer and has sections under it opens the prayer from its own view.
    if (parent?.prayerId != null) {
      item { DrawerRow(parent.title) { openSection(parent) } }
    }
    sectionRows(sections, push, openSection)
  }
}

private fun LazyListScope.sectionRows(
  sections: List<Section>,
  push: (DrawerView) -> Unit,
  openSection: (Section) -> Unit,
) {
  items(sections, key = { "section:${it.id}" }) { section ->
    if (section.children.isNotEmpty()) {
      DrawerRow(section.title, opensView = true) { push(DrawerView.Sections(section.id)) }
    } else {
      DrawerRow(section.title, enabled = section.prayerId != null) { openSection(section) }
    }
  }
}

/** A sub-view's first row: a back arrow and the view's [title]. */
@Composable
private fun ViewHeader(title: String, back: () -> Unit) {
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    IconButton(onClick = back) {
      Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.reader_drawer_back))
    }
    Text(
      title,
      fontWeight = FontWeight.Bold,
      style = TextStyle(textDirection = TextDirection.Content),
    )
  }
}

@Composable
private fun Caption(text: String) {
  Text(
    text,
    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Content),
  )
}

/**
 * A row of the drawer, 40dp tall: an optional [icon], [text], an optional [trailing] word such as a
 * count, and a chevron when it [opensView].
 */
@Composable
private fun DrawerRow(
  text: String,
  @DrawableRes icon: Int? = null,
  indent: Int = 0,
  enabled: Boolean = true,
  trailing: String? = null,
  opensView: Boolean = false,
  compact: Boolean = false,
  onClick: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val color = if (enabled) colors.onSurface else colors.onSurfaceVariant
  Row(
    Modifier.fillMaxWidth()
      .clickable(enabled = enabled, onClick = onClick)
      .heightIn(min = if (compact) COMPACT_ROW_DP.dp else ROW_DP.dp)
      .padding(start = (16 + indent).dp, end = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      Icon(painterResource(icon), null, Modifier.padding(end = 16.dp).size(24.dp), tint = color)
    }
    Text(
      text,
      Modifier.weight(1f),
      color = color,
      style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
    )
    if (trailing != null) Text(trailing, color = colors.onSurfaceVariant)
    if (opensView) {
      Icon(painterResource(R.drawable.ic_chevron_right), null, tint = colors.onSurfaceVariant)
    }
  }
}
