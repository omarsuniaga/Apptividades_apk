package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.Activity
import com.example.domain.model.ActivityTimelineOverride
import com.example.domain.model.CachedActivityRoute
import com.example.domain.model.LabSettings
import com.example.domain.rules.RouteOriginKind
import com.example.domain.rules.TrackedRoute
import com.example.domain.rules.TrackedRoutes
import com.example.domain.rules.effectiveDriveMinutes
import com.example.domain.rules.timingOverride
import com.example.domain.rules.withTracked
import com.example.ui.components.EventTimelineCard
import com.example.ui.theme.ApptividadesThemeDefaults
import java.time.LocalDate
import java.time.LocalTime

@Composable
internal fun ActivityFormDescriptionSection(
    description: String,
    onDescriptionChange: (String) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    // Optional description
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.form_description_label),
            style = MaterialTheme.typography.labelLarge,
            color = colors.muted,
        )
        OutlinedTextField(
            value = description,
            onValueChange = onDescriptionChange,
            placeholder = { Text(stringResource(R.string.form_description_hint)) },
            minLines = 2,
            maxLines = 3,
            shape = RoundedCornerShape(14.dp),
            colors = formFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("form_description_input"),
        )
    }
}

@Composable
internal fun ActivityFormTimelineSection(
    eventDate: LocalDate,
    eventTime: LocalTime?,
    settings: LabSettings,
    cachedRoute: CachedActivityRoute?,
    trackedRoutes: Map<String, TrackedRoute>,
    venueName: String,
    timingOverride: ActivityTimelineOverride?,
    onApplyActivityOverride: (ActivityTimelineOverride?) -> Unit,
    onSaveDefaultSettings: (LabSettings) -> Unit,
) {
    // Artist Event Timeline (from preparation through getting free, with inline timing adjustment)
    EventTimelineCard(
        eventDate = eventDate,
        eventTime = eventTime,
        settings = settings,
        routeTravelMinutes = cachedRoute
            ?.withTracked(TrackedRoutes.find(trackedRoutes, venueName))
            ?.effectiveDriveMinutes,
        routeDistanceKm = cachedRoute?.distanceKm,
        displayOverride = cachedRoute
            ?.withTracked(TrackedRoutes.find(trackedRoutes, venueName))
            .timingOverride(timingOverride),
        chainedFromVenue = cachedRoute
            ?.takeIf { it.originKind == RouteOriginKind.PREVIOUS_EVENT }
            ?.originVenueName,
        timingOverride = timingOverride,
        onApplyActivityOverride = onApplyActivityOverride,
        onSaveDefaultSettings = onSaveDefaultSettings,
    )
}

@Composable
internal fun ActivityFormEditActions(
    existingActivity: Activity?,
    onQuickMessageSupplier: ((Activity) -> Unit)?,
    onExportToCalendar: ((Activity) -> Unit)?,
) {
    val colors = ApptividadesThemeDefaults.colors
    // Quick Supplier Communication (Arrival / Finished / Open Situation) when editing
    if (existingActivity != null && onQuickMessageSupplier != null) {
        OutlinedButton(
            onClick = { onQuickMessageSupplier(existingActivity) },
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, colors.success.copy(alpha = 0.4f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = colors.successBg,
                contentColor = colors.successText,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("form_quick_message_supplier_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.ChatBubbleOutline,
                contentDescription = null,
                tint = colors.successText,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.supplier_msg_form_cta),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    // Quick native Calendar export (zero-permission ACTION_INSERT) when editing
    if (existingActivity != null && onExportToCalendar != null) {
        OutlinedButton(
            onClick = { onExportToCalendar(existingActivity) },
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, colors.line),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = colors.surface,
                contentColor = colors.ink,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("form_export_calendar_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Event,
                contentDescription = null,
                tint = colors.ink,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.calendar_export_cta),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
