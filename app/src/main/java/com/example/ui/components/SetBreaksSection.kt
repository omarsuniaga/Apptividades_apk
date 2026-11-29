package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.domain.model.MAX_SET_BREAK_MINUTES
import com.example.domain.model.breakTotalMinutes
import com.example.domain.model.hasSetBreaks
import com.example.ui.theme.ApptividadesThemeDefaults

private const val DEFAULT_SETS = 2
private const val DEFAULT_BREAK_MINUTES = 30
private val SET_OPTIONS = listOf(2, 3, 4)
private val BREAK_OPTIONS = listOf(15, 20, 30, 45)

/**
 * "Intermission between sets" switch. The event duration stays the playing time; the
 * breaks are added on top.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetBreaksSection(
    override: ActivityTimelineOverride?,
    playingMinutes: Int,
    onChange: (ActivityTimelineOverride?) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    val enabled = override.hasSetBreaks
    val sets = override?.setCount ?: DEFAULT_SETS
    val breakMinutes = override?.setBreakMinutes ?: DEFAULT_BREAK_MINUTES
    var typedBreak by remember(enabled) { mutableStateOf(breakMinutes.toString()) }

    fun apply(newSets: Int?, newBreak: Int?) {
        val base = override ?: ActivityTimelineOverride()
        onChange(base.copy(setCount = newSets, setBreakMinutes = newBreak).takeIf { it.hasAnyOverride })
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.set_breaks_switch),
                style = MaterialTheme.typography.labelLarge,
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = enabled,
                onCheckedChange = { on ->
                    if (on) apply(DEFAULT_SETS, DEFAULT_BREAK_MINUTES) else apply(null, null)
                },
                modifier = Modifier.testTag("set_breaks_switch"),
            )
        }
        if (!enabled) return@Column

        Text(stringResource(R.string.set_breaks_sets), style = MaterialTheme.typography.bodySmall, color = colors.muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SET_OPTIONS.forEach { option ->
                FilterChip(
                    selected = sets == option,
                    onClick = { apply(option, breakMinutes) },
                    label = { Text(stringResource(R.string.set_breaks_sets_option, option)) },
                    modifier = Modifier.testTag("set_breaks_sets_$option"),
                )
            }
        }
        Text(stringResource(R.string.set_breaks_length), style = MaterialTheme.typography.bodySmall, color = colors.muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BREAK_OPTIONS.forEach { option ->
                FilterChip(
                    selected = breakMinutes == option,
                    onClick = {
                        typedBreak = option.toString()
                        apply(sets, option)
                    },
                    label = { Text(stringResource(R.string.set_breaks_minutes_option, option)) },
                    modifier = Modifier.testTag("set_breaks_minutes_$option"),
                )
            }
        }
        OutlinedTextField(
            value = typedBreak,
            onValueChange = { text ->
                typedBreak = text.filter(Char::isDigit).take(3)
                typedBreak.toIntOrNull()
                    ?.takeIf { it in 1..MAX_SET_BREAK_MINUTES }
                    ?.let { apply(sets, it) }
            },
            label = { Text(stringResource(R.string.set_breaks_custom)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("set_breaks_custom_input"),
        )
        Text(
            text = stringResource(
                R.string.set_breaks_summary,
                playingMinutes,
                sets,
                override.breakTotalMinutes,
                playingMinutes + override.breakTotalMinutes,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.accentHover,
            modifier = Modifier.testTag("set_breaks_summary"),
        )
    }
}
