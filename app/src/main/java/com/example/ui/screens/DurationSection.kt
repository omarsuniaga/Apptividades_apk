package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ActivityTimelineOverride
import com.example.domain.model.LabSettings
import com.example.ui.components.SetBreaksSection
import com.example.ui.theme.ApptividadesThemeDefaults

private val DURATION_PRESETS = listOf(45, 60, 90, 120)
private val DURATION_RANGE = 15..720

/**
 * Playing time and intermissions of an event. It lives apart from the form on purpose: the
 * form function is so large that D8 emitted invalid register code for it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DurationSection(
    activityId: String,
    override: ActivityTimelineOverride?,
    settings: LabSettings,
    onChange: (ActivityTimelineOverride?) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    val minutes = override?.eventMinutes ?: settings.eventMinutes
    var otherChosen by remember(activityId) { mutableStateOf(false) }
    var typed by remember(activityId) { mutableStateOf(minutes.toString()) }
    val customMode = otherChosen || minutes !in DURATION_PRESETS
    // The adjust-times dialog can change the duration too.
    LaunchedEffect(minutes) {
        if (typed.toIntOrNull() != minutes) typed = minutes.toString()
    }

    fun applyMinutes(value: Int) {
        val safe = value.coerceIn(DURATION_RANGE)
        val base = override ?: ActivityTimelineOverride(activityId = activityId)
        val updated = base.copy(eventMinutes = safe.takeIf { it != settings.eventMinutes })
        onChange(updated.takeIf { it.hasAnyOverride })
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.form_duration_label),
                style = MaterialTheme.typography.labelLarge,
                color = colors.muted,
            )
            Text(
                text = stringResource(R.string.form_duration_default_hint, settings.eventMinutes),
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DURATION_PRESETS.forEach { presetMin ->
                SelectablePillChip(
                    label = stringResource(R.string.form_duration_chip_min, presetMin),
                    selected = !customMode && minutes == presetMin,
                    onClick = {
                        otherChosen = false
                        typed = presetMin.toString()
                        applyMinutes(presetMin)
                    },
                    testTag = "form_duration_chip_$presetMin",
                )
            }
            SelectablePillChip(
                label = stringResource(R.string.form_duration_other),
                selected = customMode,
                onClick = {
                    otherChosen = true
                    typed = minutes.toString()
                },
                testTag = "form_duration_chip_other",
            )
        }
        if (customMode) {
            OutlinedTextField(
                value = typed,
                onValueChange = { raw ->
                    if (raw.length <= 3 && raw.all { it.isDigit() }) {
                        otherChosen = true
                        typed = raw
                        raw.toIntOrNull()?.takeIf { it in DURATION_RANGE }?.let(::applyMinutes)
                    }
                },
                placeholder = { Text(stringResource(R.string.form_duration_custom_hint)) },
                suffix = { Text("min", color = colors.muted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                colors = formFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_duration_custom_input"),
            )
        }
        SetBreaksSection(override = override, playingMinutes = minutes, onChange = onChange)
    }
}
