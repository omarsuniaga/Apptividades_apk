package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ApptividadesThemeDefaults
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
internal fun ActivityFormPaidRow(
    isPaid: Boolean,
    onToggle: () -> Unit,
    onPaidChange: (Boolean) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    // Ya me pagaron toggle
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("form_already_paid_row"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.form_already_paid),
                style = MaterialTheme.typography.titleSmall,
                color = colors.ink,
            )
            Checkbox(
                checked = isPaid,
                onCheckedChange = onPaidChange,
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.ink,
                    uncheckedColor = colors.muted,
                    checkmarkColor = colors.surface,
                ),
            )
        }
    }
}

@Composable
internal fun ActivityFormRepeatSection(
    isEditing: Boolean,
    isFixedCategory: Boolean,
    repeatWeekly: Boolean,
    repeatWeeks: Int,
    onRepeatWeeklyChange: (Boolean) -> Unit,
    onFewerWeeks: () -> Unit,
    onMoreWeeks: () -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    // Weekly series creation (only when creating new, non-fixed: fixed activities repeat within the month)
    if (!isEditing && !isFixedCategory) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.form_repeat_weekly),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink,
                    )
                    Switch(
                        checked = repeatWeekly,
                        onCheckedChange = onRepeatWeeklyChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.surface,
                            checkedTrackColor = colors.accent,
                        ),
                        modifier = Modifier.testTag("form_repeat_weekly_switch"),
                    )
                }
                if (repeatWeekly) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.form_repeat_weeks_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = onFewerWeeks,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(40.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            ) { Text("−", color = colors.ink) }
                            Text(
                                text = repeatWeeks.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.ink,
                                modifier = Modifier.width(28.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                            OutlinedButton(
                                onClick = onMoreWeeks,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(40.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            ) { Text("+", color = colors.ink) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fixed activity: repeat on the same weekday until the end of the month (new activity), or convert an
 * existing non-fixed activity into a fixed series (editing).
 */
@Composable
internal fun ActivityFormFixedRepeatSection(
    visible: Boolean,
    isEditing: Boolean,
    eventDate: LocalDate,
    monthDates: List<LocalDate>,
    extraDates: List<LocalDate>,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    if (!visible) return
    val colors = ApptividadesThemeDefaults.colors
    val spanish = Locale("es", "DO")
    val dayName = eventDate.dayOfWeek.getDisplayName(TextStyle.FULL, spanish)
    val datesLabel = monthDates.joinToString(", ") { it.dayOfMonth.toString() } +
        " de " + eventDate.month.getDisplayName(TextStyle.FULL, spanish)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        if (isEditing) R.string.form_fixed_convert_title else R.string.form_fixed_repeat_title,
                        dayName,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    enabled = extraDates.isNotEmpty(),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.surface,
                        checkedTrackColor = colors.accent,
                    ),
                    modifier = Modifier.testTag("form_fixed_repeat_switch"),
                )
            }
            Text(
                text = if (extraDates.isEmpty()) {
                    stringResource(R.string.form_fixed_repeat_last_week, dayName)
                } else {
                    stringResource(R.string.form_fixed_repeat_dates, datesLabel)
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
            )
        }
    }
}

@Composable
internal fun ActivityFormSeriesScope(
    seriesId: String?,
    updateWholeSeries: Boolean,
    onScopeChange: (Boolean) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    // Series edit scope (when editing an activity with seriesId)
    if (seriesId != null) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.form_series_scope_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.muted,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onScopeChange(false) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = !updateWholeSeries,
                        onClick = { onScopeChange(false) },
                        colors = RadioButtonDefaults.colors(selectedColor = colors.ink),
                    )
                    Text(
                        text = stringResource(R.string.form_series_only_this),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.ink,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onScopeChange(true) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = updateWholeSeries,
                        onClick = { onScopeChange(true) },
                        colors = RadioButtonDefaults.colors(selectedColor = colors.ink),
                    )
                    Text(
                        text = stringResource(R.string.form_series_all),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.ink,
                    )
                }
            }
        }
    }
}
