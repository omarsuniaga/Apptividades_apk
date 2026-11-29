@file:OptIn(ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ActivityTimelineOverride
import com.example.domain.model.CachedActivityRoute
import com.example.domain.model.LabSettings
import com.example.domain.model.Venue
import com.example.domain.rules.NameNormalizer
import com.example.domain.rules.RouteOriginKind
import com.example.domain.rules.SavedVenueSuggestion
import com.example.domain.rules.TrackedRoute
import com.example.domain.rules.TrackedRoutes
import com.example.domain.rules.effectiveDriveMinutes
import com.example.domain.rules.timingOverride
import com.example.domain.rules.withTracked
import com.example.ui.components.MyRouteSection
import com.example.ui.components.NavigationActionButtons
import com.example.ui.components.RouteWarnings
import com.example.ui.components.routeSummaryText
import com.example.ui.theme.ApptividadesThemeDefaults
import java.time.LocalDate
import java.time.LocalTime

@Composable
internal fun ActivityFormVenueRoute(
    isEstimatingRoute: Boolean,
    cachedRoute: CachedActivityRoute?,
    trackedRoutes: Map<String, TrackedRoute>,
    venueName: String,
    eventDate: LocalDate,
    eventTime: LocalTime?,
    settings: LabSettings,
    timingOverride: ActivityTimelineOverride?,
    onSaveTrackedRoute: (venueKey: String, route: TrackedRoute?) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    if (isEstimatingRoute) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                color = colors.accent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(R.string.form_route_calculating),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
            )
        }
    } else if (cachedRoute != null) {
        val trackedRoute = TrackedRoutes.find(trackedRoutes, venueName)
        val route = cachedRoute!!.withTracked(trackedRoute)
        val routeLabel = routeSummaryText(
            distanceKm = route.distanceKm,
            travelMinutes = route.effectiveDriveMinutes,
            originKind = route.originKind,
            originVenueName = route.originVenueName,
            isTrackedDrive = route.trackedDriveMinutes != null,
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = colors.neutralChipBg,
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .testTag("form_route_estimate_badge"),
        ) {
            Text(
                text = routeLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ink,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
        RouteWarnings(
            shortfallMinutes = route.shortfallMinutes,
            unpinnedPreviousVenueName = route.unpinnedPreviousVenueName,
        )
        if (venueName.isNotBlank()) {
            MyRouteSection(
                venueName = venueName.trim(),
                route = route,
                tracked = trackedRoute,
                eventDate = eventDate,
                eventTime = eventTime,
                settings = settings,
                dayOverride = timingOverride,
                onSave = onSaveTrackedRoute,
            )
        }
    }
}

@Composable
internal fun ActivityFormVenueNavigation(
    venueName: String,
    venueAddressText: String,
    latitude: Double?,
    longitude: Double?,
    cachedRoute: CachedActivityRoute?,
) {
    val chainedRoute = cachedRoute?.takeIf { it.originKind == RouteOriginKind.PREVIOUS_EVENT }
    NavigationActionButtons(
        venueName = listOfNotNull(
            venueName.trim().ifBlank { null },
            venueAddressText.trim().ifBlank { null },
        ).joinToString(", ").ifBlank { null },
        latitude = latitude,
        longitude = longitude,
        idTag = "form_venue",
        originLatitude = chainedRoute?.originLat,
        originLongitude = chainedRoute?.originLng,
    )
}

@Composable
internal fun ActivityFormVenueSuggestions(
    venueName: String,
    savedVenues: List<Venue>,
    venueSuggestions: List<SavedVenueSuggestion>,
    onSelectSaved: (Venue) -> Unit,
    onSelectSuggestion: (String) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    val matchedVenueSuggestion = remember(venueName, venueSuggestions) {
        val key = NameNormalizer.normalizeKey(venueName)
        if (key.isEmpty()) null
        else venueSuggestions.firstOrNull {
            it.canonicalKey == key || (key.length >= 5 && it.canonicalKey.startsWith(key))
        }
    }

    val filteredSavedVenues = remember(venueName, savedVenues) {
        val q = venueName.trim().lowercase()
        if (q.isEmpty()) savedVenues.take(4)
        else savedVenues.filter {
            it.name.lowercase().contains(q) && !it.name.equals(venueName.trim(), ignoreCase = true)
        }.take(4)
    }

    val filteredVenueSuggestions = remember(venueName, venueSuggestions, filteredSavedVenues) {
        val savedKeys = filteredSavedVenues.map { NameNormalizer.normalizeKey(it.name) }.toSet()
        val q = venueName.trim().lowercase()
        val base = if (q.isEmpty()) venueSuggestions
        else venueSuggestions.filter {
            it.displayName.lowercase().contains(q) && !it.displayName.equals(venueName.trim(), ignoreCase = true)
        }
        base.filterNot { it.canonicalKey in savedKeys }.take(4)
    }

    if (filteredSavedVenues.isNotEmpty() || filteredVenueSuggestions.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Saved lab_venues with coordinates shown first
            filteredSavedVenues.forEach { saved ->
                Surface(
                    onClick = { onSelectSaved(saved) },
                    shape = RoundedCornerShape(999.dp),
                    color = colors.accentSoft,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.25f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = colors.accentHover,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = saved.name,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accentHover,
                        )
                    }
                }
            }
            filteredVenueSuggestions.forEach { suggestion ->
                Surface(
                    onClick = { onSelectSuggestion(suggestion.displayName) },
                    shape = RoundedCornerShape(999.dp),
                    color = colors.neutralChipBg,
                ) {
                    Text(
                        text = suggestion.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.neutralChipText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    } else if (matchedVenueSuggestion != null) {
        val gigsCount = pluralStringResource(
            R.plurals.gig_count,
            matchedVenueSuggestion.gigCountLast12Months,
            matchedVenueSuggestion.gigCountLast12Months,
        )
        Text(
            text = stringResource(R.string.form_venue_saved_hint, "$gigsCount en 12 meses"),
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted,
        )
    }
}
