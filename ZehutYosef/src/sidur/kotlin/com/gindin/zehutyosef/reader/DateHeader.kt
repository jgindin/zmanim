/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.day.LiturgicalDay
import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter
import com.kosherjava.zmanim.hebrewcalendar.JewishDate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The test tag of the date header's tappable date. */
internal const val DATE_HEADER_TAG = "date-header"

/**
 * The Hebrew date in Hebrew letters, with the year in digits after it, for readers who know the
 * year better by its number: "י׳ טבת תשפ״ז (5787)".
 */
internal fun hebrewDateText(day: LiturgicalDay): String {
  val date = day.date
  val letters =
    HebrewDateFormatter()
      .apply { isHebrewFormat = true }
      .format(JewishDate(date.hebrewYear, date.hebrewMonth, date.hebrewDayOfMonth))
  return "$letters (${date.hebrewYear})"
}

/**
 * What is special about [day], as the Zmanim app names it ("Rosh Chodesh", "Asara B'Tevet"); null
 * on an ordinary weekday.
 */
internal fun dayDescription(day: LiturgicalDay): String? =
  day.date.getDescription().trim().takeIf { it.isNotEmpty() }

/**
 * The Hebrew date whose rules the reader follows, with what is special about the day under it.
 * Tapping it opens a calendar to choose another day; [chosenDate] is the civil date chosen, or null
 * for today. A chosen date is outlined, and a "Today" button beside it calls [onChooseDate] with
 * null.
 */
@Composable
internal fun DateHeader(
  day: LiturgicalDay,
  chosenDate: LocalDate?,
  onChooseDate: (LocalDate?) -> Unit,
) {
  var picking by remember { mutableStateOf(false) }
  val colors = MaterialTheme.colorScheme
  val chooseLabel = stringResource(R.string.reader_choose_date)
  val chosenLabel = stringResource(R.string.reader_date_chosen)
  Row(
    Modifier.fillMaxWidth().background(colors.background).padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    val shape = RoundedCornerShape(8.dp)
    val outline =
      if (chosenDate != null) Modifier.border(BorderStroke(1.dp, colors.primary), shape)
      else Modifier
    val description = dayDescription(day)
    Column(
      Modifier.then(outline)
        .clickable { picking = true }
        .padding(horizontal = 12.dp, vertical = 8.dp)
        .semantics(mergeDescendants = true) {
          contentDescription = chooseLabel
          if (chosenDate != null) stateDescription = chosenLabel
        }
        .testTag(DATE_HEADER_TAG),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        hebrewDateText(day),
        color = colors.onBackground,
        style = MaterialTheme.typography.titleMedium,
      )
      if (description != null) {
        Text(
          description,
          color = colors.onSurfaceVariant,
          style = MaterialTheme.typography.bodySmall,
        )
      }
    }
    if (chosenDate != null) {
      TextButton(onClick = { onChooseDate(null) }) { Text(stringResource(R.string.reader_today)) }
    }
  }
  if (picking) {
    DatePickerSheet(chosenDate ?: LocalDate.now(), { picking = false }) {
      picking = false
      onChooseDate(it)
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerSheet(
  initial: LocalDate,
  onDismiss: () -> Unit,
  onPicked: (LocalDate) -> Unit,
) {
  val state = rememberDatePickerState(initialSelectedDateMillis = initial.toPickerMillis())
  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(
        enabled = state.selectedDateMillis != null,
        onClick = { state.selectedDateMillis?.let { onPicked(it.toPickedDate()) } },
      ) {
        Text(stringResource(android.R.string.ok))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
    },
  ) {
    DatePicker(state)
  }
}

// The picker counts days as midnight UTC.
private fun LocalDate.toPickerMillis(): Long =
  atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toPickedDate(): LocalDate =
  Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
