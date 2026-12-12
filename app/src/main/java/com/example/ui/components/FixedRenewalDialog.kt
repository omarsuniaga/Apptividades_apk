package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.rules.DominicanFormatter
import com.example.domain.rules.FixedRenewalPrompt
import com.example.ui.theme.ApptividadesThemeDefaults
import java.math.BigDecimal
import java.time.format.TextStyle
import java.util.Locale

/**
 * Asked once at the start of each month: which fixed activities from last month continue.
 * Every series starts checked; confirming adds all of its dates in the new month to the agenda.
 */
@Composable
fun FixedRenewalDialog(
    prompt: FixedRenewalPrompt,
    onConfirm: (Set<String>) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    val spanish = remember { Locale("es", "DO") }
    var selected by remember(prompt) { mutableStateOf(prompt.templates.map { it.key }.toSet()) }
    val monthName = prompt.targetMonth.month.getDisplayName(TextStyle.FULL, spanish)
    val selectedTemplates = prompt.templates.filter { it.key in selected }
    val totalsByCurrency = selectedTemplates
        .groupBy { it.blueprint.currency }
        .mapValues { (_, list) ->
            list.fold(BigDecimal.ZERO) { acc, t -> acc + t.blueprint.amount.multiply(BigDecimal(t.targetDates.size)) }
        }

    AlertDialog(
        // Must be answered: dismissing without a choice would leave the month undecided.
        onDismissRequest = {},
        containerColor = colors.surface,
        modifier = Modifier.testTag("fixed_renewal_dialog"),
        title = {
            Text(
                text = stringResource(R.string.fixed_renewal_title, monthName),
                style = MaterialTheme.typography.titleLarge,
                color = colors.ink,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.fixed_renewal_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
                prompt.templates.forEach { template ->
                    val checked = template.key in selected
                    val toggle = {
                        selected = if (checked) selected - template.key else selected + template.key
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = toggle)
                            .testTag("fixed_renewal_item_${template.key}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { toggle() },
                            colors = CheckboxDefaults.colors(
                                checkedColor = colors.ink,
                                uncheckedColor = colors.muted,
                                checkmarkColor = colors.surface,
                            ),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val who = template.blueprint.supplierName.ifBlank { template.blueprint.venueName }
                            Text(
                                text = "$who — ${template.blueprint.venueName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.ink,
                            )
                            val day = template.dayOfWeek.getDisplayName(TextStyle.FULL, spanish)
                                .replaceFirstChar { it.titlecase(spanish) }
                            val time = DominicanFormatter.formatTime12h(template.eventTime)
                            Text(
                                text = stringResource(R.string.fixed_renewal_dates, day, time, template.targetDates.size) +
                                    " · " + DominicanFormatter.formatMoney(template.blueprint.amount, template.blueprint.currency),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        }
                    }
                }
                if (totalsByCurrency.isNotEmpty()) {
                    Text(
                        text = "Total del mes: " + totalsByCurrency.entries.joinToString(" + ") { (cur, amount) ->
                            DominicanFormatter.formatMoney(amount, cur)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink,
                        modifier = Modifier.testTag("fixed_renewal_total"),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selected) },
                enabled = selected.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.ink, contentColor = colors.surface),
                modifier = Modifier.testTag("fixed_renewal_confirm"),
            ) { Text(stringResource(R.string.fixed_renewal_confirm)) }
        },
        dismissButton = {
            TextButton(
                onClick = { onConfirm(emptySet()) },
                modifier = Modifier.testTag("fixed_renewal_none"),
            ) { Text(stringResource(R.string.fixed_renewal_none), color = colors.muted) }
        },
    )
}
