@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.Activity
import com.example.ui.theme.ApptividadesThemeDefaults
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@Composable
internal fun ActivityFormDatePickerDialog(
    eventDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    val initialMillis = eventDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = { onDismiss() },
        confirmButton = {
            TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        onDateSelected(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    onDismiss()
                }
            ) { Text(stringResource(R.string.form_confirm), color = colors.accentHover) }
        },
        dismissButton = {
            TextButton(onClick = { onDismiss() }) {
                Text(stringResource(R.string.form_cancel), color = colors.muted)
            }
        },
    ) {
        DatePicker(state = datePickerState)
    }
}

@Composable
internal fun ActivityFormTimePickerDialog(
    eventTime: LocalTime?,
    onTimeSelected: (LocalTime?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    val initialHour = eventTime?.hour ?: 18
    val initialMin = eventTime?.minute ?: 0
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMin,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = { onDismiss() },
        containerColor = colors.surface,
        title = { Text(stringResource(R.string.form_time_label), style = MaterialTheme.typography.titleMedium) },
        text = { TimePicker(state = timePickerState) },
        confirmButton = {
            TextButton(
                onClick = {
                    onTimeSelected(LocalTime.of(timePickerState.hour, timePickerState.minute))
                    onDismiss()
                }
            ) { Text(stringResource(R.string.form_confirm), color = colors.accentHover) }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        onTimeSelected(null)
                        onDismiss()
                    }
                ) { Text(stringResource(R.string.form_time_optional), color = colors.muted) }
                TextButton(onClick = { onDismiss() }) {
                    Text(stringResource(R.string.form_cancel), color = colors.muted)
                }
            }
        },
    )
}

@Composable
internal fun ActivityFormDeleteDialog(
    existingActivity: Activity,
    onDelete: (wholeSeries: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    val hasSeries = !existingActivity.seriesId.isNullOrBlank()
    AlertDialog(
        onDismissRequest = { onDismiss() },
        containerColor = colors.surface,
        title = {
            Text(
                text = stringResource(R.string.form_delete_confirm_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.ink,
            )
        },
        text = {
            Text(
                text = stringResource(
                    if (hasSeries) R.string.form_delete_series_confirm_body
                    else R.string.form_delete_confirm_body
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
            )
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasSeries) {
                    OutlinedButton(
                        onClick = { onDelete(true) },
                        border = BorderStroke(1.dp, colors.dangerBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.dangerText),
                    ) {
                        Text(stringResource(R.string.form_delete_all_series))
                    }
                }
                Button(
                    onClick = { onDelete(false) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.danger,
                        contentColor = colors.surface,
                    ),
                ) {
                    Text(
                        stringResource(
                            if (hasSeries) R.string.form_delete_only_this else R.string.action_delete
                        )
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { onDismiss() }) {
                Text(stringResource(R.string.form_cancel), color = colors.muted)
            }
        },
    )
}
