package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.Currency
import com.example.domain.model.GigCategory
import com.example.domain.model.Venue
import com.example.domain.rules.DominicanFormatter
import com.example.domain.rules.GigAvailability
import com.example.domain.rules.GigReplyBuilder
import com.example.domain.rules.GigRequest
import com.example.domain.rules.GigRequestParser
import com.example.domain.rules.GigRequestStatus
import com.example.domain.rules.GigVenueMatcher
import com.example.domain.rules.durationMinutes
import com.example.ui.theme.ApptividadesThemeDefaults
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** What the screen needs to add a request to the agenda. */
data class GigAgendaEntry(
    val request: GigRequest,
    val venue: Venue?,
    val category: GigCategory,
    val amount: BigDecimal,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GigRequestsScreen(
    drafts: List<GigRequest>,
    saved: List<GigRequest>,
    availability: Map<String, GigAvailability>,
    isAnalyzing: Boolean,
    error: String?,
    foundNothing: Boolean,
    hasGroqKey: Boolean,
    suppliers: List<String>,
    venues: List<Venue>,
    today: LocalDate,
    usualRate: (String, Currency) -> BigDecimal?,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onAnalyze: (conversation: String, supplier: String, receivedOn: LocalDate) -> Unit,
    onUpdateDraft: (GigRequest) -> Unit,
    onDiscardDraft: (String) -> Unit,
    onSave: (GigRequest) -> Unit,
    onDelete: (String) -> Unit,
    onCheckSaved: (GigRequest) -> Unit,
    onAddToAgenda: (GigAgendaEntry) -> Unit,
    onCopy: (String) -> Unit,
    onOpenWhatsApp: (supplier: String, message: String) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    var conversation by rememberSaveable { mutableStateOf("") }
    var supplier by rememberSaveable { mutableStateOf(suppliers.firstOrNull().orEmpty()) }
    var receivedOn by remember { mutableStateOf(today) }
    var pickReceivedOn by remember { mutableStateOf(false) }
    var openSavedId by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.ground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.nav_back))
            }
            Text(
                text = stringResource(R.string.gig_requests_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.ink,
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("gig_requests_list"),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Section {
                    if (!hasGroqKey) {
                        Text(stringResource(R.string.gig_requests_needs_key), color = colors.dangerText)
                        OutlinedButton(onClick = onOpenSettings) { Text(stringResource(R.string.gig_requests_open_settings)) }
                    }
                    Text(stringResource(R.string.gig_requests_supplier), color = colors.muted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        suppliers.forEach { name ->
                            FilterChip(selected = supplier == name, onClick = { supplier = name }, label = { Text(name) })
                        }
                    }
                    OutlinedTextField(
                        value = supplier,
                        onValueChange = { supplier = it },
                        label = { Text(stringResource(R.string.gig_requests_supplier_field)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = conversation,
                        onValueChange = { conversation = it.take(6_000) },
                        label = { Text(stringResource(R.string.gig_requests_paste)) },
                        minLines = 4,
                        maxLines = 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gig_requests_conversation"),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            stringResource(R.string.gig_requests_received_on, DominicanFormatter.formatChipDate(receivedOn)),
                            color = colors.ink,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { pickReceivedOn = true }) { Text(stringResource(R.string.gig_requests_change)) }
                    }
                    Text(stringResource(R.string.gig_requests_privacy), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    Button(
                        onClick = { onAnalyze(conversation, supplier, receivedOn) },
                        enabled = hasGroqKey && conversation.isNotBlank() && !isAnalyzing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gig_requests_analyze"),
                    ) {
                        if (isAnalyzing) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Text(stringResource(R.string.gig_requests_analyze))
                        }
                    }
                    error?.let { Text(it, color = colors.dangerText) }
                    if (foundNothing) Text(stringResource(R.string.gig_requests_found_nothing), color = colors.muted)
                }
            }

            items(drafts, key = { "draft_${it.id}" }) { request ->
                GigRequestCard(
                    request = request,
                    availability = availability[request.id],
                    venues = venues,
                    usualRate = usualRate,
                    onChange = onUpdateDraft,
                    onCopy = onCopy,
                    onOpenWhatsApp = onOpenWhatsApp,
                    onAddToAgenda = onAddToAgenda,
                    primaryAction = stringResource(R.string.gig_requests_save) to { onSave(request) },
                    secondaryAction = stringResource(R.string.gig_requests_discard) to { onDiscardDraft(request.id) },
                )
            }

            if (saved.isNotEmpty()) {
                item {
                    Text(
                        stringResource(R.string.gig_requests_saved_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.ink,
                    )
                }
            }
            items(saved, key = { "saved_${it.id}" }) { request ->
                if (openSavedId == request.id) {
                    GigRequestCard(
                        request = request,
                        availability = availability[request.id],
                        venues = venues,
                        usualRate = usualRate,
                        onChange = onSave,
                        onCopy = onCopy,
                        onOpenWhatsApp = onOpenWhatsApp,
                        onAddToAgenda = onAddToAgenda,
                        primaryAction = stringResource(R.string.gig_requests_close) to { openSavedId = null },
                        secondaryAction = stringResource(R.string.gig_requests_delete) to {
                            openSavedId = null
                            onDelete(request.id)
                        },
                    )
                } else {
                    SavedRow(request) {
                        openSavedId = request.id
                        onCheckSaved(request)
                    }
                }
            }
        }
    }

    if (pickReceivedOn) {
        PickDay(receivedOn, onPick = { receivedOn = it; pickReceivedOn = false }, onDismiss = { pickReceivedOn = false })
    }
}

@Composable
private fun Section(content: @Composable () -> Unit) {
    val colors = ApptividadesThemeDefaults.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun SavedRow(request: GigRequest, onOpen: () -> Unit) {
    val colors = ApptividadesThemeDefaults.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("gig_request_saved_${request.id}"),
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    listOfNotNull(
                        request.date?.let(DominicanFormatter::formatChipDate),
                        request.startTime?.let(DominicanFormatter::formatTime12h),
                        request.venueName.ifBlank { null },
                    ).joinToString(" · ").ifBlank { stringResource(R.string.gig_requests_no_data) },
                    color = colors.ink,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(request.supplierName, style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
            Text(
                if (request.addedToAgenda) stringResource(R.string.gig_requests_in_agenda) else request.status.label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.accentHover,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GigRequestCard(
    request: GigRequest,
    availability: GigAvailability?,
    venues: List<Venue>,
    usualRate: (String, Currency) -> BigDecimal?,
    onChange: (GigRequest) -> Unit,
    onCopy: (String) -> Unit,
    onOpenWhatsApp: (String, String) -> Unit,
    onAddToAgenda: (GigAgendaEntry) -> Unit,
    primaryAction: Pair<String, () -> Unit>,
    secondaryAction: Pair<String, () -> Unit>,
) {
    val colors = ApptividadesThemeDefaults.colors
    var pickDate by remember { mutableStateOf(false) }
    var startText by remember(request.id) { mutableStateOf(request.startTime?.toString().orEmpty()) }
    var endText by remember(request.id) { mutableStateOf(request.endTime?.toString().orEmpty()) }
    val estimate = remember(request.supplierName, request.currency) { usualRate(request.supplierName, request.currency) }
    var amountText by remember(request.id) {
        mutableStateOf((request.amount ?: estimate)?.toPlainString().orEmpty())
    }
    var category by remember(request.id) { mutableStateOf(request.category ?: GigCategory.PRIVADO) }
    val match = remember(request.venueName, venues) { GigVenueMatcher.match(request.venueName, venues) }
    val doubts = remember(request) { (request.doubts + GigRequestParser.codeDoubts(request)).distinct() }
    val suggested = GigReplyBuilder.suggest(request, availability ?: GigAvailability.Unknown)
    var reply by remember(suggested) { mutableStateOf(suggested) }

    fun change(update: GigRequest) {
        onChange(update.copy(doubts = request.doubts.filterNot { it in GigRequestParser.codeDoubts(request) }))
    }

    Section {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                request.date?.let(DominicanFormatter::formatChipDate) ?: stringResource(R.string.gig_requests_no_date),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { pickDate = true }) { Text(stringResource(R.string.gig_requests_change_date)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeField(stringResource(R.string.gig_requests_start), startText, Modifier.weight(1f)) {
                startText = it
                change(request.copy(startTime = parseTime(it)))
            }
            TimeField(stringResource(R.string.gig_requests_end), endText, Modifier.weight(1f)) {
                endText = it
                change(request.copy(endTime = parseTime(it)))
            }
        }
        request.durationMinutes?.let {
            Text(stringResource(R.string.gig_requests_duration, it), style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        OutlinedTextField(
            value = request.venueName,
            onValueChange = { change(request.copy(venueName = it)) },
            label = { Text(stringResource(R.string.gig_requests_venue)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            when {
                match.venue == null -> stringResource(R.string.gig_requests_venue_unknown)
                match.isAmbiguous -> stringResource(R.string.gig_requests_venue_ambiguous, match.venue.name)
                else -> stringResource(R.string.gig_requests_venue_match, match.venue.name)
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (match.venue == null || match.isAmbiguous) colors.dangerText else colors.successText,
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { text ->
                amountText = text.filter { it.isDigit() || it == '.' }
                change(request.copy(amount = amountText.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }))
            },
            label = { Text(stringResource(R.string.gig_requests_amount, request.currency.code)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        if (request.amount == null && estimate != null) {
            Text(stringResource(R.string.gig_requests_amount_estimate), style = MaterialTheme.typography.bodySmall, color = colors.dangerText)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GigRequestStatus.entries.forEach { status ->
                FilterChip(
                    selected = request.status == status,
                    onClick = { change(request.copy(status = status)) },
                    label = { Text(status.label) },
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GigCategory.entries.forEach { option ->
                FilterChip(
                    selected = category == option,
                    onClick = {
                        category = option
                        change(request.copy(category = option))
                    },
                    label = { Text(option.label) },
                )
            }
        }
        doubts.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = colors.dangerText) }
        Text(
            availabilityText(availability),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (availability is GigAvailability.Free) colors.successText else colors.dangerText,
            modifier = Modifier.testTag("gig_request_availability_${request.id}"),
        )
        OutlinedTextField(
            value = reply,
            onValueChange = { reply = it },
            label = { Text(stringResource(R.string.gig_requests_reply)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onCopy(reply) }) { Text(stringResource(R.string.gig_requests_copy)) }
            OutlinedButton(onClick = { onOpenWhatsApp(request.supplierName, reply) }) {
                Text(stringResource(R.string.gig_requests_whatsapp))
            }
        }
        val amount = amountText.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }
        val canAdd = !request.addedToAgenda &&
            request.date != null && request.startTime != null && request.venueName.isNotBlank() && amount != null &&
            availability !is GigAvailability.Clash &&
            request.status != GigRequestStatus.RECHAZADA && request.status != GigRequestStatus.CANCELADA
        Button(
            onClick = { if (amount != null) onAddToAgenda(GigAgendaEntry(request, match.venue, category, amount)) },
            enabled = canAdd,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gig_request_add_${request.id}"),
        ) {
            Text(
                stringResource(
                    if (request.addedToAgenda) R.string.gig_requests_in_agenda else R.string.gig_requests_add_to_agenda,
                ),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = primaryAction.second, modifier = Modifier.weight(1f)) { Text(primaryAction.first) }
            TextButton(onClick = secondaryAction.second, modifier = Modifier.weight(1f)) {
                Text(secondaryAction.first, color = colors.dangerText)
            }
        }
    }

    if (pickDate) {
        PickDay(
            request.date ?: request.receivedOn,
            onPick = {
                change(request.copy(date = it))
                pickDate = false
            },
            onDismiss = { pickDate = false },
        )
    }
}

@Composable
private fun availabilityText(availability: GigAvailability?): String = when (availability) {
    null, GigAvailability.Unknown -> stringResource(R.string.gig_requests_availability_unknown)
    GigAvailability.Free -> stringResource(R.string.gig_requests_availability_free)
    is GigAvailability.Clash -> stringResource(R.string.gig_requests_availability_clash, availability.busyVenue)
    is GigAvailability.Late -> stringResource(
        R.string.gig_requests_availability_late,
        availability.minutes,
        availability.previousVenue,
    )
}

@Composable
private fun TimeField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() || c == ':' }.take(5)) },
        label = { Text(label) },
        placeholder = { Text("19:30") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

private fun parseTime(text: String): LocalTime? =
    runCatching { LocalTime.parse(text.trim().padStart(5, '0')) }.getOrNull()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickDay(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
            }) { Text(stringResource(R.string.form_confirm), fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_cancel)) } },
    ) { DatePicker(state = state) }
}
