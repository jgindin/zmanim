/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.sp
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.day.LiturgicalDay
import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter
import com.kosherjava.zmanim.hebrewcalendar.JewishDate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The test tag of the top bar's tappable date. */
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
 * The Hebrew date whose rules the reader follows, at the end of the top bar, with what is special
 * about the day under it in smaller text. Tapping it opens a calendar to choose another day;
 * [chosenDate] is the civil date chosen, or null for today. A chosen date is drawn in the theme's
 * accent color, and the calendar then has a "Today" button, which calls [onChooseDate] with null.
 */
@Composable
internal fun TopBarDate(
  day: LiturgicalDay,
  chosenDate: LocalDate?,
  onChooseDate: (LocalDate?) -> Unit,
  modifier: Modifier = Modifier,
) {
  var picking by remember { mutableStateOf(false) }
  val colors = MaterialTheme.colorScheme
  val chooseLabel = stringResource(R.string.reader_choose_date)
  val chosenLabel = stringResource(R.string.reader_date_chosen)
  val description = dayDescription(day)
  // Too long for their room at the largest text sizes, the lines wrap and stay whole.
  Column(
    modifier
      .clickable { picking = true }
      .padding(horizontal = 12.dp, vertical = 4.dp)
      .semantics(mergeDescendants = true) {
        contentDescription = chooseLabel
        if (chosenDate != null) stateDescription = chosenLabel
      }
      .testTag(DATE_HEADER_TAG),
    horizontalAlignment = Alignment.End,
  ) {
    Text(
      hebrewDateText(day),
      color = if (chosenDate != null) colors.tertiary else colors.onPrimaryContainer,
      fontSize = DATE_SP.sp,
    )
    if (description != null) {
      Text(
        description,
        color = if (chosenDate != null) colors.tertiary else colors.onPrimaryContainer,
        fontSize = DESCRIPTION_SP.sp,
      )
    }
  }
  if (picking) {
    val today =
      if (chosenDate != null)
        ({
          picking = false
          onChooseDate(null)
        })
      else null
    DatePickerSheet(chosenDate ?: LocalDate.now(), today, { picking = false }) {
      picking = false
      onChooseDate(it)
    }
  }
}

private const val DATE_SP = 14
private const val DESCRIPTION_SP = 12

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerSheet(
  initial: LocalDate,
  onToday: (() -> Unit)?,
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
      Row {
        if (onToday != null) {
          TextButton(onClick = onToday) { Text(stringResource(R.string.reader_today)) }
        }
        TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
      }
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
