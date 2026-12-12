package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.rules.AgendaGapReport
import com.example.domain.rules.AgendaGapText
import com.example.ui.theme.ApptividadesThemeDefaults

/** Inicio alert: free weekends in the next weeks, with a shortcut to offer them. */
@Composable
fun AgendaGapAlertCard(
    report: AgendaGapReport,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ApptividadesThemeDefaults.colors
    val first = report.weekends.firstOrNull() ?: return
    val firstLabel = "${AgendaGapText.weekdayName(first.start)} ${first.start.dayOfMonth} de ${AgendaGapText.monthName(first.start.month)}"
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.accentSoft,
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth().testTag("inicio_gap_alert"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.gaps_alert_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.ink,
            )
            Text(
                text = pluralStringResource(R.plurals.gaps_alert_body, report.weekends.size, report.weekends.size, firstLabel),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.ink,
                modifier = Modifier.testTag("inicio_gap_alert_body"),
            )
            Button(
                onClick = onOpen,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.ink, contentColor = colors.surface),
                modifier = Modifier.testTag("inicio_gap_alert_cta"),
            ) { Text(stringResource(R.string.gaps_alert_cta), fontWeight = FontWeight.SemiBold) }
        }
    }
}
