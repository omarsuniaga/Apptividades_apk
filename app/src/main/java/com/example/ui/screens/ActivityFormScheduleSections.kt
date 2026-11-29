package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.Activity
import com.example.domain.rules.DominicanFormatter
import com.example.ui.theme.ApptividadesThemeDefaults
import java.time.LocalDate
import java.time.LocalTime

@Composable
internal fun ActivityFormDateTimeRow(
    eventDate: LocalDate,
    eventTime: LocalTime?,
    conflict: Activity?,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    // Fecha & Hora row
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1.3f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.form_date_label),
                style = MaterialTheme.typography.labelLarge,
                color = colors.muted,
            )
            Surface(
                onClick = onPickDate,
                shape = RoundedCornerShape(14.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("form_date_picker_button"),
            ) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.padding(horizontal = 14.dp),
                ) {
                    Text(
                        text = DominicanFormatter.formatFormDate(eventDate),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.form_time_label),
                style = MaterialTheme.typography.labelLarge,
                color = colors.muted,
            )
            Surface(
                onClick = onPickTime,
                shape = RoundedCornerShape(14.dp),
                color = colors.surface,
                border = BorderStroke(
                    width = if (conflict != null) 1.5.dp else 1.dp,
                    color = if (conflict != null) colors.danger else colors.line,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("form_time_picker_button"),
            ) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.padding(horizontal = 14.dp),
                ) {
                    Text(
                        text = eventTime?.let { DominicanFormatter.formatTime24(it) }
                            ?: stringResource(R.string.form_time_optional),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = if (conflict != null) colors.dangerText else colors.ink,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ActivityFormConflictWarning(conflict: Activity?) {
    val colors = ApptividadesThemeDefaults.colors
    // Inline schedule conflict warning
    if (conflict != null) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.dangerBg,
            border = BorderStroke(1.dp, colors.dangerBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("form_conflict_warning"),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = colors.danger,
                    modifier = Modifier.size(20.dp),
                )
                val conflictDetails = buildList {
                    if (conflict.supplierName.isNotBlank()) add(conflict.supplierName)
                    if (conflict.venueName.isNotBlank()) add(conflict.venueName)
                }.joinToString(" · ")
                Text(
                    text = "${stringResource(R.string.form_conflict_prefix)} ya tienes $conflictDetails a las ${DominicanFormatter.formatTime24(conflict.eventTime)} ese día.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.dangerText,
                )
            }
        }
    }
}
