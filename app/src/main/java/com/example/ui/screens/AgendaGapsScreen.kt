package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.domain.rules.AgendaDay
import com.example.domain.rules.AgendaGapReport
import com.example.domain.rules.AgendaGapText
import com.example.domain.rules.CrmAccount
import com.example.domain.rules.DominicanFormatter
import com.example.domain.rules.GapHotelSuggestion
import com.example.domain.rules.GapOfferReason
import com.example.domain.rules.SeasonLevel
import com.example.domain.rules.WeekendGap
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UtilityIconTile
import com.example.ui.theme.ApptividadesThemeDefaults
import java.math.BigDecimal
import java.time.LocalDate

@Composable
fun AgendaGapsScreen(
    report: AgendaGapReport,
    suggestions: Map<LocalDate, List<GapHotelSuggestion>>,
    onBack: () -> Unit,
    onSendWhatsApp: (CrmAccount, WeekendGap) -> Unit,
    onMarkContacted: (CrmAccount, WeekendGap) -> Unit,
    onOpenCrm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ApptividadesThemeDefaults.colors
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            UtilityIconTile(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.nav_back),
                onClick = onBack,
                testTag = "gaps_back",
                borderColor = colors.line,
                backgroundColor = colors.surface,
                tint = colors.ink,
            )
            Text(
                text = stringResource(R.string.gaps_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("gaps_list"),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { SummaryCard(report) }

            if (!report.hasEnoughAgenda) {
                item {
                    Text(
                        text = stringResource(R.string.gaps_not_enough_agenda),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                        modifier = Modifier.testTag("gaps_not_enough_agenda"),
                    )
                }
            }

            if (report.weekends.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.CalendarMonth,
                        title = stringResource(R.string.gaps_empty_title),
                        body = stringResource(R.string.gaps_empty_body),
                    )
                }
            } else {
                items(report.weekends, key = { it.friday.toString() }) { weekend ->
                    WeekendCard(
                        weekend = weekend,
                        report = report,
                        suggestions = suggestions[weekend.friday].orEmpty(),
                        onSendWhatsApp = { onSendWhatsApp(it, weekend) },
                        onMarkContacted = { onMarkContacted(it, weekend) },
                    )
                }
            }

            item {
                OutlinedButton(
                    onClick = onOpenCrm,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier.testTag("gaps_open_crm"),
                ) { Text(stringResource(R.string.gaps_open_crm), color = colors.ink) }
            }
        }
    }
}

@Composable
private fun SummaryCard(report: AgendaGapReport) {
    val colors = ApptividadesThemeDefaults.colors
    val weeks = java.time.temporal.ChronoUnit.DAYS.between(report.today, report.horizonEnd).toInt() / 7
    val reference = report.weekends.mapNotNull { it.referenceValue }.takeIf { it.isNotEmpty() }
        ?.fold(BigDecimal.ZERO, BigDecimal::add)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.heroCardBg,
        modifier = Modifier.fillMaxWidth().testTag("gaps_summary"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.gaps_summary_title, weeks),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onDarkMuted,
            )
            Text(
                text = stringResource(R.string.gaps_summary_weekends, report.weekends.size),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.heroCardText,
                modifier = Modifier.testTag("gaps_summary_weekends"),
            )
            Text(
                stringResource(R.string.gaps_summary_days, report.totalFreeDays),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.heroCardText,
                modifier = Modifier.testTag("gaps_summary_days"),
            )
            Text(
                stringResource(R.string.gaps_summary_full, report.fullyFreeWeekends),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onDarkMuted,
            )
            if (reference != null) {
                Text(
                    stringResource(R.string.gaps_summary_reference, DominicanFormatter.formatMoney(reference, report.currency)),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onDarkMuted,
                    modifier = Modifier.testTag("gaps_summary_reference"),
                )
            }
        }
    }
}

private fun shortDay(date: LocalDate): String =
    AgendaGapText.weekdayName(date).take(3).replaceFirstChar { it.uppercase() }

private fun weekendTitle(w: WeekendGap): String {
    val s = w.start
    val e = w.end
    val sMonth = DominicanFormatter.formatShortMonth(s.month)
    val eMonth = DominicanFormatter.formatShortMonth(e.month)
    return if (s == e) {
        "${shortDay(s)} ${s.dayOfMonth} $sMonth"
    } else if (s.month == e.month) {
        "${shortDay(s)} ${s.dayOfMonth} – ${shortDay(e)} ${e.dayOfMonth} $eMonth"
    } else {
        "${shortDay(s)} ${s.dayOfMonth} $sMonth – ${shortDay(e)} ${e.dayOfMonth} $eMonth"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekendCard(
    weekend: WeekendGap,
    report: AgendaGapReport,
    suggestions: List<GapHotelSuggestion>,
    onSendWhatsApp: (CrmAccount) -> Unit,
    onMarkContacted: (CrmAccount) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, if (weekend.isFullyFree) colors.accent else colors.line),
        modifier = Modifier.fillMaxWidth().testTag("gaps_weekend_${weekend.friday}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = weekendTitle(weekend),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                weekend.level?.let { level ->
                    StatusPill(
                        label = levelLabel(level),
                        backgroundColor = if (level == SeasonLevel.ALTA) colors.successBg else colors.neutralChipBg,
                        textColor = if (level == SeasonLevel.ALTA) colors.successText else colors.neutralChipText,
                        modifier = Modifier.testTag("gaps_level_${weekend.friday}"),
                    )
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                weekend.days.forEach { DayChip(it) }
            }

            weekend.referenceValue?.let {
                Text(
                    text = stringResource(R.string.gaps_reference_line, DominicanFormatter.formatMoney(it, report.currency)),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                    modifier = Modifier.testTag("gaps_reference_${weekend.friday}"),
                )
            }

            HorizontalDivider(color = colors.line)
            Text(
                text = stringResource(R.string.gaps_offer_to),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ink,
            )
            if (suggestions.isEmpty()) {
                Text(
                    text = stringResource(R.string.gaps_no_hotels),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                    modifier = Modifier.testTag("gaps_no_hotels_${weekend.friday}"),
                )
            } else {
                suggestions.forEach { s ->
                    SuggestionRow(
                        weekend = weekend,
                        suggestion = s,
                        report = report,
                        onSendWhatsApp = { onSendWhatsApp(s.account) },
                        onMarkContacted = { onMarkContacted(s.account) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DayChip(day: AgendaDay) {
    val colors = ApptividadesThemeDefaults.colors
    val booked = !day.isFree
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (booked) colors.neutralChipBg else colors.successBg,
        modifier = Modifier.testTag("gaps_day_${day.date}"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = "${shortDay(day.date)} ${day.date.dayOfMonth}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (booked) colors.neutralChipText else colors.successText,
            )
            Text(
                text = if (booked) {
                    day.activities.first().venueName.ifBlank { stringResource(R.string.gaps_day_booked) }
                } else {
                    stringResource(R.string.gaps_day_free)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (booked) colors.neutralChipText else colors.successText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuggestionRow(
    weekend: WeekendGap,
    suggestion: GapHotelSuggestion,
    report: AgendaGapReport,
    onSendWhatsApp: () -> Unit,
    onMarkContacted: () -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    val key = "${weekend.friday}_${suggestion.account.accountKey}"
    Column(
        modifier = Modifier.fillMaxWidth().testTag("gaps_hotel_$key"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = suggestion.account.displayName,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = colors.ink,
        )
        Text(
            text = reasonText(suggestion, weekend, report),
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted,
            modifier = Modifier.testTag("gaps_reason_$key"),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(
                onClick = onSendWhatsApp,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.ink, contentColor = colors.surface),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.height(36.dp).testTag("gaps_whatsapp_$key"),
            ) { Text(stringResource(R.string.gaps_action_whatsapp), fontWeight = FontWeight.SemiBold) }
            OutlinedButton(
                onClick = onMarkContacted,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.line),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.height(36.dp).testTag("gaps_contacted_$key"),
            ) { Text(stringResource(R.string.gaps_action_contacted), color = colors.ink) }
        }
    }
}

@Composable
private fun levelLabel(level: SeasonLevel): String = when (level) {
    SeasonLevel.ALTA -> stringResource(R.string.gaps_level_high)
    SeasonLevel.MEDIA -> stringResource(R.string.gaps_level_medium)
    SeasonLevel.BAJA -> stringResource(R.string.gaps_level_low)
}

@Composable
private fun reasonText(s: GapHotelSuggestion, weekend: WeekendGap, report: AgendaGapReport): String = when (s.reason) {
    GapOfferReason.WORKED_THAT_MONTH -> {
        val month = AgendaGapText.monthName(weekend.freeDays.first().month).replaceFirstChar { it.uppercase() }
        stringResource(
            R.string.gaps_reason_worked,
            month,
            s.amount?.let { DominicanFormatter.formatMoney(it, report.currency) }.orEmpty(),
        )
    }
    GapOfferReason.DORMANT -> stringResource(R.string.gaps_reason_dormant)
    GapOfferReason.ACTIVE -> stringResource(R.string.gaps_reason_active)
    GapOfferReason.PROSPECT -> stringResource(R.string.gaps_reason_prospect)
    GapOfferReason.INACTIVE -> stringResource(R.string.gaps_reason_inactive)
}
