package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ActivityTimelineOverride
import com.example.domain.model.CachedActivityRoute
import com.example.domain.model.LabSettings
import com.example.domain.model.Venue
import com.example.domain.rules.SavedVenueSuggestion
import com.example.domain.rules.TrackedRoute
import com.example.domain.rules.timingOverride
import com.example.ui.theme.ApptividadesThemeDefaults
import java.time.LocalDate
import java.time.LocalTime

@Composable
internal fun ActivityFormVenueSection(
    venueName: String,
    venueAddressText: String,
    latitude: Double?,
    longitude: Double?,
    cachedRoute: CachedActivityRoute?,
    isEstimatingRoute: Boolean,
    trackedRoutes: Map<String, TrackedRoute>,
    savedVenues: List<Venue>,
    venueSuggestions: List<SavedVenueSuggestion>,
    eventDate: LocalDate,
    eventTime: LocalTime?,
    settings: LabSettings,
    timingOverride: ActivityTimelineOverride?,
    onSaveTrackedRoute: (venueKey: String, route: TrackedRoute?) -> Unit,
    onPickOnMap: () -> Unit,
    onVenueNameChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onClearPin: () -> Unit,
    onSelectSaved: (Venue) -> Unit,
    onSelectSuggestion: (String) -> Unit,
) {
    // Lugar + saved venue suggestions + map picker
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ActivityFormVenueHeader(onPickOnMap)
        ActivityFormVenueFields(venueName, venueAddressText, onVenueNameChange, onAddressChange)
        ActivityFormVenuePinBadge(latitude, longitude, onClearPin)
        ActivityFormVenueRoute(
            isEstimatingRoute = isEstimatingRoute,
            cachedRoute = cachedRoute,
            trackedRoutes = trackedRoutes,
            venueName = venueName,
            eventDate = eventDate,
            eventTime = eventTime,
            settings = settings,
            timingOverride = timingOverride,
            onSaveTrackedRoute = onSaveTrackedRoute,
        )
        ActivityFormVenueNavigation(venueName, venueAddressText, latitude, longitude, cachedRoute)
        ActivityFormVenueSuggestions(venueName, savedVenues, venueSuggestions, onSelectSaved, onSelectSuggestion)
    }
}

@Composable
internal fun ActivityFormVenueHeader(onPickOnMap: () -> Unit) {
    val colors = ApptividadesThemeDefaults.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.form_venue_label),
            style = MaterialTheme.typography.labelLarge,
            color = colors.muted,
        )
        Surface(
            onClick = onPickOnMap,
            shape = RoundedCornerShape(10.dp),
            color = colors.accentSoft,
            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
            modifier = Modifier.testTag("form_pick_on_map_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Map,
                    contentDescription = null,
                    tint = colors.accentHover,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.form_pick_on_map),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accentHover,
                )
            }
        }
    }
}

@Composable
internal fun ActivityFormVenueFields(
    venueName: String,
    venueAddressText: String,
    onVenueNameChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = venueName,
        onValueChange = onVenueNameChange,
        placeholder = { Text(stringResource(R.string.form_venue_hint)) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = formFieldColors(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("form_venue_input"),
    )

    OutlinedTextField(
        value = venueAddressText,
        onValueChange = onAddressChange,
        label = { Text(stringResource(R.string.form_venue_address_label)) },
        placeholder = { Text(stringResource(R.string.form_venue_address_hint)) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = formFieldColors(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("form_venue_address_input"),
    )
}

@Composable
internal fun ActivityFormVenuePinBadge(
    latitude: Double?,
    longitude: Double?,
    onClearPin: () -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    if (latitude != null && longitude != null) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("form_venue_coords_badge"),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = colors.success,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.form_venue_coords_saved),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.successText,
                )
            }
            TextButton(
                onClick = onClearPin,
                modifier = Modifier.testTag("form_clear_pin_button"),
            ) {
                Text(
                    text = stringResource(R.string.form_venue_clear_pin),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.muted,
                )
            }
        }
    }
}
