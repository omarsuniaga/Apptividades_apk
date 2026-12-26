package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import com.example.R
import com.example.data.health.HealthConnectReader
import com.example.domain.rules.DominicanFormatter
import com.example.domain.rules.GigHealth
import com.example.domain.rules.GigHealthCalculator
import com.example.domain.rules.HealthGig
import com.example.domain.rules.PulseSummary
import com.example.domain.rules.VenueEffort
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UtilityIconTile
import com.example.ui.theme.ApptividadesThemeDefaults
import kotlinx.coroutines.CancellationException

private sealed interface HealthState {
    data object Loading : HealthState
    data object NotSupported : HealthState
    data object UpdateNeeded : HealthState
    data object NoPermission : HealthState
    data object Failed : HealthState
    data class Ready(val items: List<GigHealth>, val someMissing: Boolean) : HealthState
}

/** Reads on opening. Nothing is saved: leaving the screen drops the readings. */
@Composable
fun GigHealthScreen(gigs: List<HealthGig>, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ApptividadesThemeDefaults.colors
    val context = LocalContext.current
    val reader = remember { HealthConnectReader(context) }
    var state by remember { mutableStateOf<HealthState>(HealthState.Loading) }
    var reload by remember { mutableIntStateOf(0) }
    val askPermission = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { reload++ }

    LaunchedEffect(reload, gigs) {
        state = HealthState.Loading
        state = when (reader.availability()) {
            HealthConnectReader.Availability.NOT_SUPPORTED -> HealthState.NotSupported
            HealthConnectReader.Availability.UPDATE_NEEDED -> HealthState.UpdateNeeded
            HealthConnectReader.Availability.READY -> try {
                val granted = reader.grantedPermissions()
                if (granted.isEmpty()) {
                    HealthState.NoPermission
                } else {
                    HealthState.Ready(
                        items = reader.read(gigs, granted).filter { it.hasData },
                        someMissing = granted.size < HealthConnectReader.PERMISSIONS.size,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                HealthState.Failed
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize().background(colors.ground).statusBarsPadding().navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            UtilityIconTile(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.nav_back),
                onClick = onBack,
                testTag = "health_back_button",
                borderColor = colors.line,
                backgroundColor = colors.surface,
                tint = colors.ink,
            )
            Text(
                text = stringResource(R.string.health_title),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
            UtilityIconTile(
                icon = Icons.Outlined.Refresh,
                contentDescription = stringResource(R.string.health_refresh),
                onClick = { reload++ },
                testTag = "health_refresh_button",
                borderColor = colors.line,
                backgroundColor = colors.surface,
                tint = colors.ink,
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (val current = state) {
                HealthState.Loading -> item { Note(stringResource(R.string.health_loading)) }
                HealthState.NotSupported -> item { Message(stringResource(R.string.health_not_supported)) }
                HealthState.UpdateNeeded -> item {
                    Message(stringResource(R.string.health_update_needed), stringResource(R.string.health_open_store)) {
                        val store = Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata")
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, store)) }
                    }
                }
                HealthState.NoPermission -> item {
                    Message(stringResource(R.string.health_permission_body), stringResource(R.string.health_allow)) {
                        askPermission.launch(HealthConnectReader.PERMISSIONS)
                    }
                }
                HealthState.Failed -> item {
                    Message(stringResource(R.string.health_failed), stringResource(R.string.health_refresh)) { reload++ }
                }
                is HealthState.Ready -> {
                    if (current.someMissing) {
                        item {
                            Message(stringResource(R.string.health_some_missing), stringResource(R.string.health_allow)) {
                                askPermission.launch(HealthConnectReader.PERMISSIONS)
                            }
                        }
                    }
                    if (current.items.isEmpty()) {
                        item { Message(stringResource(R.string.health_empty)) }
                    } else {
                        val effort = GigHealthCalculator.effortByVenue(current.items)
                        if (effort.isNotEmpty()) item { VenueEffortCard(effort) }
                        items(current.items, key = { it.gig.activityId }) { GigHealthCard(it) }
                    }
                }
            }
            item { Note(stringResource(R.string.health_privacy_note)) }
        }
    }
}

@Composable
private fun Message(body: String, action: String? = null, onAction: (() -> Unit)? = null) = EmptyStateCard(
    icon = Icons.Outlined.FavoriteBorder,
    title = stringResource(R.string.health_title),
    body = body,
    actionLabel = action,
    onAction = onAction,
)

@Composable
private fun Note(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.bodySmall,
    color = ApptividadesThemeDefaults.colors.muted,
)

@Composable
private fun HealthCard(title: String, subtitle: String?, content: @Composable () -> Unit) {
    val colors = ApptividadesThemeDefaults.colors
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.ink)
            if (subtitle != null) Note(subtitle)
            content()
        }
    }
}

@Composable
private fun Line(label: String, value: String) {
    val colors = ApptividadesThemeDefaults.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.muted, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.ink, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun VenueEffortCard(effort: List<VenueEffort>) = HealthCard(
    stringResource(R.string.health_by_venue), stringResource(R.string.health_by_venue_note),
) {
    effort.forEach { Line("${it.venue} (${it.gigs})", stringResource(R.string.health_bpm, it.averagePulse)) }
}

@Composable
private fun GigHealthCard(item: GigHealth) = HealthCard(
    item.gig.venue,
    "${DominicanFormatter.formatFormDate(item.gig.date)}, ${DominicanFormatter.formatTime12h(item.gig.time)}",
) {
    item.pulse?.let { PulseLines(it) }
    item.steps?.let { Line(stringResource(R.string.health_steps), it.toString()) }
    item.sleepMinutes?.let {
        Line(stringResource(R.string.health_sleep), stringResource(R.string.health_hours_minutes, it / 60, it % 60))
    }
}

@Composable
private fun PulseLines(pulse: PulseSummary) {
    pulse.before?.let { Line(stringResource(R.string.health_pulse_before), stringResource(R.string.health_bpm, it)) }
    Line(stringResource(R.string.health_pulse_average), stringResource(R.string.health_bpm, pulse.average))
    Line(stringResource(R.string.health_pulse_max), stringResource(R.string.health_bpm, pulse.max))
    pulse.recoveryMinutes?.let { Line(stringResource(R.string.health_recovery), stringResource(R.string.health_minutes, it)) }
}
