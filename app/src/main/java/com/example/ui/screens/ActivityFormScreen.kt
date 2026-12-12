package com.example.ui.screens

import com.example.domain.model.setBreaksOnly
import com.example.domain.model.breakTotalMinutes
import com.example.ui.components.EventTypeSelection
import com.example.domain.rules.ShortcutKind
import com.example.domain.rules.ShortcutItem
import com.example.domain.rules.ShortcutChoices
import com.example.domain.rules.ShortcutAction
import com.example.domain.rules.timingOverride
import com.example.domain.rules.TrackedRoute
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import com.example.R
import com.example.data.port.PlacePrediction
import com.example.data.port.ResolvedPlace
import com.example.domain.model.Activity
import com.example.domain.model.ActivityDraft
import com.example.domain.model.ActivityFinancialRecord
import com.example.domain.model.ActivityTimelineOverride
import com.example.domain.model.ActivityType
import com.example.domain.model.CachedActivityRoute
import com.example.domain.model.Currency
import com.example.domain.model.GigCategory
import com.example.domain.model.LabSettings
import com.example.domain.model.PaymentStatus
import com.example.domain.model.Venue
import com.example.domain.rules.CurrencyConverter
import com.example.domain.rules.DominicanFormatter
import com.example.domain.rules.FixedActivityPlanner
import com.example.domain.rules.FrequentSupplier
import com.example.domain.rules.NameNormalizer
import com.example.domain.rules.SavedVenueSuggestion
import com.example.ui.components.ActivityFinanceSection
import com.example.ui.components.ErrorBanner
import com.example.ui.theme.ApptividadesThemeDefaults
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ActivityFormScreen(
    existingActivity: Activity?,
    initialDate: LocalDate,
    defaultCurrency: Currency,
    frequentSuppliers: List<FrequentSupplier>,
    venueSuggestions: List<SavedVenueSuggestion>,
    isMutating: Boolean,
    usualRateProvider: (String, Currency) -> BigDecimal?,
    conflictChecker: (LocalDate, LocalTime?, String?, String?, Int?) -> Activity?,
    onDismiss: () -> Unit,
    onSaveNew: (ActivityDraft, Int, CachedActivityRoute?, (Result<Unit>) -> Unit) -> Unit,
    onUpdateExisting: (String, String?, Boolean, ActivityDraft, CachedActivityRoute?, (Result<Unit>) -> Unit) -> Unit,
    onDeleteExisting: (String, String?, Boolean, (Result<Unit>) -> Unit) -> Unit,
    savedVenues: List<Venue> = emptyList(),
    initialCachedRoute: CachedActivityRoute? = null,
    venuesFeaturePending: Boolean = false,
    onSearchPlaces: suspend (String) -> Result<List<PlacePrediction>> = { Result.success(emptyList()) },
    onFetchPlaceDetails: suspend (String) -> Result<ResolvedPlace> = {
        Result.failure(IllegalStateException("Map search unavailable"))
    },
    onEstimateRoute: suspend (Double, Double, String?) -> CachedActivityRoute? = { _, _, _ -> null },
    onUpsertVenue: (Venue, (Venue) -> Unit) -> Unit = { v, cb -> cb(v) },
    settings: LabSettings = LabSettings(),
    initialTimingOverride: ActivityTimelineOverride? = null,
    onTimingOverrideChanged: (ActivityTimelineOverride?) -> Unit = {},
    onSaveDefaultSettings: (LabSettings) -> Unit = {},
    onQuickMessageSupplier: ((Activity) -> Unit)? = null,
    onExportToCalendar: ((Activity) -> Unit)? = null,
    defaultUsdToDopRate: BigDecimal = CurrencyConverter.DEFAULT_USD_TO_DOP_RATE,
    initialFinancialRecord: ActivityFinancialRecord = ActivityFinancialRecord(),
    today: LocalDate = DominicanFormatter.todaySantoDomingo(),
    onFinancialRecordChanged: (ActivityFinancialRecord) -> Unit = {},
    trackedRoutes: Map<String, TrackedRoute> = emptyMap(),
    onSaveTrackedRoute: (venueKey: String, route: TrackedRoute?) -> Unit = { _, _ -> },
    supplierChoices: ShortcutChoices = ShortcutChoices(
        visible = frequentSuppliers.map { ShortcutItem(it.canonicalKey, it.displayName) },
    ),
    typeChoices: ShortcutChoices = ShortcutChoices(
        visible = GigCategory.entries.map { ShortcutItem(NameNormalizer.normalizeKey(it.label), it.label) },
    ),
    knownActivities: List<Activity> = emptyList(),
    onShortcutAction: (ShortcutKind, String, ShortcutAction) -> Unit = { _, _, _ -> },
    onConvertToFixedSeries: ((String, ActivityDraft, List<LocalDate>, CachedActivityRoute?, (Result<Unit>) -> Unit) -> Unit)? = null,
) {
    val colors = ApptividadesThemeDefaults.colors
    val isEditing = existingActivity != null

    var showMapPicker by remember { mutableStateOf(false) }

    BackHandler(enabled = !showMapPicker, onBack = onDismiss)

    var selectedSupplierName by remember(existingActivity?.id) {
        mutableStateOf(existingActivity?.supplierName.orEmpty())
    }
    var customSupplierMode by remember(existingActivity?.id) {
        val existingName = existingActivity?.supplierName.orEmpty()
        mutableStateOf(
            existingName.isNotBlank() &&
                supplierChoices.visible.none {
                    NameNormalizer.normalizeKey(it.label) == NameNormalizer.normalizeKey(existingName)
                }
        )
    }
    val typeSelection = remember(existingActivity?.id) { EventTypeSelection(existingActivity) }
    var eventDate by remember(existingActivity?.id, initialDate) {
        mutableStateOf(existingActivity?.eventDate ?: initialDate)
    }
    var eventTime by remember(existingActivity?.id) {
        mutableStateOf(existingActivity?.eventTime ?: LocalTime.of(18, 0))
    }
    var venueName by remember(existingActivity?.id) {
        mutableStateOf(existingActivity?.venueName.orEmpty())
    }
    var venueId by remember(existingActivity?.id) {
        mutableStateOf(existingActivity?.venueId)
    }
    var venueAddressText by remember(existingActivity?.id) {
        mutableStateOf(existingActivity?.venueAddress.orEmpty())
    }
    var latitude by remember(existingActivity?.id) {
        mutableStateOf(existingActivity?.latitude)
    }
    var longitude by remember(existingActivity?.id) {
        mutableStateOf(existingActivity?.longitude)
    }
    var cachedRoute by remember(existingActivity?.id, initialCachedRoute) {
        mutableStateOf(initialCachedRoute)
    }
    var isEstimatingRoute by remember { mutableStateOf(false) }

    // Fetch & store OSRM estimate once per coordinate pair (reusing cached result if unchanged)
    // Saved routes change the departure times, which can change where the trip starts.
    LaunchedEffect(latitude, longitude, trackedRoutes) {
        val lat = latitude
        val lng = longitude
        if (lat == null || lng == null) {
            cachedRoute = null
            isEstimatingRoute = false
            return@LaunchedEffect
        }
        // A saved activity is always asked again: its origin depends on the other events of
        // the day. The resolver answers from the cache when nothing changed.
        val existing = cachedRoute.takeIf { existingActivity == null }
        if (existing != null &&
            kotlin.math.abs(existing.destLat - lat) < 0.0005 &&
            kotlin.math.abs(existing.destLng - lng) < 0.0005
        ) {
            return@LaunchedEffect
        }
        isEstimatingRoute = cachedRoute == null
        val estimated = runCatching { onEstimateRoute(lat, lng, existingActivity?.id) }.getOrNull()
        isEstimatingRoute = false
        if (estimated != null) {
            cachedRoute = estimated
        }
    }
    var description by remember(existingActivity?.id) {
        mutableStateOf(existingActivity?.description.orEmpty())
    }
    var timingOverride by remember(existingActivity?.id, initialTimingOverride) {
        mutableStateOf(initialTimingOverride)
    }
    val effectiveEventMinutes = timingOverride?.eventMinutes ?: settings.eventMinutes
    var currency by remember(existingActivity?.id, defaultCurrency) {
        mutableStateOf(existingActivity?.currency ?: defaultCurrency)
    }
    var amountText by remember(existingActivity?.id) {
        mutableStateOf(
            existingActivity?.amount?.stripTrailingZeros()?.toPlainString().orEmpty()
        )
    }
    var isPaid by remember(existingActivity?.id) {
        mutableStateOf(existingActivity?.paymentStatus == PaymentStatus.PAGADO)
    }
    var financialRecord by remember(existingActivity?.id, initialFinancialRecord) {
        mutableStateOf(initialFinancialRecord)
    }
    var exchangeRateText by remember(
        existingActivity?.id,
        initialFinancialRecord.exchangeRateToDop,
        defaultUsdToDopRate,
    ) {
        val initialRate = initialFinancialRecord.exchangeRateToDop ?: defaultUsdToDopRate
        mutableStateOf(initialRate.stripTrailingZeros().toPlainString())
    }
    var repeatWeekly by remember(existingActivity?.id) { mutableStateOf(false) }
    var repeatWeeks by remember(existingActivity?.id) { mutableIntStateOf(4) }
    var updateWholeSeries by remember(existingActivity?.id) { mutableStateOf(false) }
    // Fixed activities repeat on the same weekday until the end of the month.
    // When editing, default ON only if the user is converting a non-fixed activity.
    var fixedRepeatInMonth by remember(existingActivity?.id) {
        mutableStateOf(existingActivity == null || existingActivity.activityType != ActivityType.FIJO)
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }


    val conflict = remember(eventDate, eventTime, existingActivity?.id, updateWholeSeries, effectiveEventMinutes, timingOverride.breakTotalMinutes) {
        conflictChecker(
            eventDate,
            eventTime,
            existingActivity?.id,
            if (updateWholeSeries) existingActivity?.seriesId else null,
            effectiveEventMinutes + timingOverride.breakTotalMinutes,
        )
    }

    fun applySupplierSelection(name: String) {
        selectedSupplierName = name
        customSupplierMode = false
        val rate = usualRateProvider(name, currency)
        if (rate != null) {
            amountText = rate.stripTrailingZeros().toPlainString()
        }
    }

    val validationVenueMsg = stringResource(R.string.form_validation_venue)
    val validationAmountMsg = stringResource(R.string.form_validation_amount)

    val isFixedCategory = typeSelection.category == GigCategory.ACTIVIDAD_FIJA
    val fixedMonthDates = remember(eventDate) { FixedActivityPlanner.remainingDatesInMonth(eventDate) }
    val canConvertExistingToFixed = isEditing && existingActivity?.seriesId.isNullOrBlank() && onConvertToFixedSeries != null
    val showFixedRepeatCard = isFixedCategory && (!isEditing || canConvertExistingToFixed)
    val fixedExtraDates = fixedMonthDates.drop(1)

    fun submitForm() {
        val cleanVenue = venueName.trim()
        if (cleanVenue.isEmpty()) {
            formError = validationVenueMsg
            return
        }
        val cleanAmount = amountText.replace(",", "").trim()
        val parsedAmount = if (cleanAmount.isEmpty()) BigDecimal.ZERO else cleanAmount.toBigDecimalOrNull()
        if (parsedAmount == null || parsedAmount < BigDecimal.ZERO) {
            formError = validationAmountMsg
            return
        }
        formError = null

        val draft = ActivityDraft(
            supplierName = selectedSupplierName.trim(),
            category = typeSelection.category,
            eventDate = eventDate,
            eventTime = eventTime,
            venueId = venueId?.takeIf { it.isNotBlank() },
            venueName = cleanVenue,
            description = typeSelection.descriptionToSave(description),
            typeLabel = typeSelection.labelToSave(),
            amount = parsedAmount,
            currency = currency,
            isPaid = isPaid,
            venueSubLocation = existingActivity?.venueSubLocation,
            venueAddress = venueAddressText.trim().ifBlank { null },
            city = existingActivity?.city,
            notes = existingActivity?.notes,
            tags = existingActivity?.tags.orEmpty(),
            latitude = latitude,
            longitude = longitude,
        )

        val callback: (Result<Unit>) -> Unit = { result ->
            result.onSuccess { onDismiss() }
                .onFailure { err -> formError = err.message ?: "No se pudo guardar la actividad." }
        }

        val routeToPersist = cachedRoute?.takeIf {
            latitude != null && longitude != null &&
                kotlin.math.abs(it.destLat - latitude!!) < 0.0005 &&
                kotlin.math.abs(it.destLng - longitude!!) < 0.0005
        }

        if (currency == Currency.USD) {
            val parsedRate = exchangeRateText.replace(",", ".").trim().toBigDecimalOrNull()
                ?.takeIf { it > BigDecimal.ZERO }
                ?: defaultUsdToDopRate
            if (financialRecord.exchangeRateToDop?.compareTo(parsedRate) != 0) {
                val updatedFinance = financialRecord.copy(exchangeRateToDop = parsedRate)
                financialRecord = updatedFinance
                onFinancialRecordChanged(updatedFinance)
            }
        }

        if (existingActivity == null) {
            val weeks = when {
                isFixedCategory -> if (fixedRepeatInMonth) fixedMonthDates.size else 1
                repeatWeekly -> repeatWeeks
                else -> 1
            }
            onSaveNew(draft, weeks, routeToPersist, callback)
        } else if (canConvertExistingToFixed && isFixedCategory && fixedRepeatInMonth && fixedExtraDates.isNotEmpty()) {
            onConvertToFixedSeries?.invoke(existingActivity.id, draft, fixedExtraDates, routeToPersist, callback)
        } else {
            onUpdateExisting(
                existingActivity.id,
                existingActivity.seriesId,
                updateWholeSeries,
                draft,
                routeToPersist,
                callback,
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.ground)
            .statusBarsPadding()
            .imePadding(),
    ) {
        ActivityFormTopBar(isEditing, onDismiss, onDeleteClick = { showDeleteDialog = true })

        // Scrollable form body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (!formError.isNullOrBlank()) {
                    ErrorBanner(message = formError!!)
                }

                ActivityFormSupplierSection(
                    supplierChoices = supplierChoices,
                    selectedSupplierName = selectedSupplierName,
                    customSupplierMode = customSupplierMode,
                    onSelectSupplier = { applySupplierSelection(it) },
                    onOpenOther = {
                        customSupplierMode = true
                        if (supplierChoices.visible.any {
                                it.key == NameNormalizer.normalizeKey(selectedSupplierName)
                            }
                        ) {
                            selectedSupplierName = ""
                        }
                    },
                    onType = { selectedSupplierName = it },
                    onShortcutAction = onShortcutAction,
                )

                ActivityFormTypeSection(typeSelection, typeChoices, knownActivities, onShortcutAction)

                ActivityFormDateTimeRow(
                    eventDate = eventDate,
                    eventTime = eventTime,
                    conflict = conflict,
                    onPickDate = { showDatePicker = true },
                    onPickTime = { showTimePicker = true },
                )

                DurationSection(
                    activityId = existingActivity?.id.orEmpty(),
                    override = timingOverride,
                    settings = settings,
                    onChange = { updated ->
                        timingOverride = updated
                        onTimingOverrideChanged(updated)
                    },
                )

                ActivityFormConflictWarning(conflict)

                ActivityFormVenueSection(
                    venueName = venueName,
                    venueAddressText = venueAddressText,
                    latitude = latitude,
                    longitude = longitude,
                    cachedRoute = cachedRoute,
                    isEstimatingRoute = isEstimatingRoute,
                    trackedRoutes = trackedRoutes,
                    savedVenues = savedVenues,
                    venueSuggestions = venueSuggestions,
                    eventDate = eventDate,
                    eventTime = eventTime,
                    settings = settings,
                    timingOverride = timingOverride,
                    onSaveTrackedRoute = onSaveTrackedRoute,
                    onPickOnMap = { showMapPicker = true },
                    onVenueNameChange = {
                        venueName = it
                        // If user edits venue manually after picking a saved place, clear stale venueId
                        if (venueId != null && savedVenues.none { v -> v.id == venueId && v.name.equals(it.trim(), ignoreCase = true) }) {
                            venueId = null
                        }
                        if (it.isBlank()) {
                            latitude = null
                            longitude = null
                            cachedRoute = null
                        }
                    },
                    onAddressChange = { venueAddressText = it },
                    onClearPin = {
                        venueId = null
                        latitude = null
                        longitude = null
                        cachedRoute = null
                    },
                    onSelectSaved = { saved ->
                        venueId = saved.id
                        venueName = saved.name
                        venueAddressText = saved.address.orEmpty()
                        latitude = saved.latitude
                        longitude = saved.longitude
                    },
                    onSelectSuggestion = { venueName = it },
                )

                ActivityFormAmountSection(
                    selectedSupplierName = selectedSupplierName,
                    currency = currency,
                    amountText = amountText,
                    exchangeRateText = exchangeRateText,
                    defaultUsdToDopRate = defaultUsdToDopRate,
                    usualRateProvider = usualRateProvider,
                    onSelectCurrency = { curr ->
                        currency = curr
                        if (selectedSupplierName.isNotBlank()) {
                            val rate = usualRateProvider(selectedSupplierName, curr)
                            if (rate != null && amountText.isBlank()) {
                                amountText = rate.stripTrailingZeros().toPlainString()
                            }
                        }
                    },
                    onAmountChange = { amountText = it },
                    onExchangeRateChange = { next ->
                        exchangeRateText = next
                        val parsed = next.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
                        if (parsed != null) {
                            val updated = financialRecord.copy(exchangeRateToDop = parsed)
                            financialRecord = updated
                            onFinancialRecordChanged(updated)
                        }
                    },
                )

                ActivityFormDescriptionSection(description, onDescriptionChange = { description = it })

                ActivityFormTimelineSection(
                    eventDate = eventDate,
                    eventTime = eventTime,
                    settings = settings,
                    cachedRoute = cachedRoute,
                    trackedRoutes = trackedRoutes,
                    venueName = venueName,
                    timingOverride = timingOverride,
                    onApplyActivityOverride = { updatedOverride ->
                        timingOverride = updatedOverride
                        onTimingOverrideChanged(updatedOverride)
                    },
                    onSaveDefaultSettings = { updatedSettings ->
                        timingOverride = timingOverride.setBreaksOnly()
                        onSaveDefaultSettings(updatedSettings)
                    },
                )

                ActivityFormEditActions(existingActivity, onQuickMessageSupplier, onExportToCalendar)

                // Partial payments (anticipos/señas), receipts & per-activity expenses
                ActivityFinanceSection(
                    totalAmount = amountText.replace(",", "").trim().toBigDecimalOrNull() ?: BigDecimal.ZERO,
                    currency = currency,
                    isPaid = isPaid,
                    record = financialRecord,
                    today = today,
                    onRecordChanged = { updated ->
                        financialRecord = updated
                        onFinancialRecordChanged(updated)
                    },
                    onAutoMarkPaid = { isPaid = true },
                )

                ActivityFormPaidRow(isPaid, onToggle = { isPaid = !isPaid }, onPaidChange = { isPaid = it })

                ActivityFormFixedRepeatSection(
                    visible = showFixedRepeatCard,
                    isEditing = isEditing,
                    eventDate = eventDate,
                    monthDates = fixedMonthDates,
                    extraDates = fixedExtraDates,
                    checked = fixedRepeatInMonth,
                    onCheckedChange = { fixedRepeatInMonth = it },
                )

                ActivityFormRepeatSection(
                    isEditing = isEditing,
                    isFixedCategory = isFixedCategory,
                    repeatWeekly = repeatWeekly,
                    repeatWeeks = repeatWeeks,
                    onRepeatWeeklyChange = { repeatWeekly = it },
                    onFewerWeeks = { if (repeatWeeks > 2) repeatWeeks-- },
                    onMoreWeeks = { if (repeatWeeks < 26) repeatWeeks++ },
                )

                ActivityFormSeriesScope(existingActivity?.seriesId, updateWholeSeries, onScopeChange = { updateWholeSeries = it })


                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        ActivityFormSubmitBar(isEditing, isMutating, onSubmit = { submitForm() })
    }


    if (showMapPicker) {
        VenueMapPickerScreen(
            title = stringResource(R.string.map_picker_title),
            initialName = venueName,
            initialAddress = venueAddressText.trim().ifBlank { null },
            initialLatitude = latitude,
            initialLongitude = longitude,
            savedVenues = savedVenues,
            venuesFeaturePending = venuesFeaturePending,
            isHomePicker = false,
            onSearchPlaces = onSearchPlaces,
            onFetchPlaceDetails = onFetchPlaceDetails,
            onConfirmVenue = { picked ->
                onUpsertVenue(picked) { saved ->
                    venueId = saved.id.takeIf { it.isNotBlank() }
                    venueName = saved.name
                    venueAddressText = saved.address.orEmpty()
                    latitude = saved.latitude
                    longitude = saved.longitude
                    showMapPicker = false
                }
            },
            onConfirmManualAddress = { manualName, manualAddr ->
                venueId = null
                venueName = manualName
                venueAddressText = manualAddr.orEmpty()
                latitude = null
                longitude = null
                cachedRoute = null
                showMapPicker = false
            },
            onDismiss = { showMapPicker = false },
        )
    }

    if (showDatePicker) {
        ActivityFormDatePickerDialog(eventDate, onDateSelected = { eventDate = it }, onDismiss = { showDatePicker = false })
    }

    if (showTimePicker) {
        ActivityFormTimePickerDialog(eventTime, onTimeSelected = { eventTime = it }, onDismiss = { showTimePicker = false })
    }

    if (showDeleteDialog && existingActivity != null) {
        ActivityFormDeleteDialog(
            existingActivity = existingActivity,
            onDelete = { wholeSeries ->
                showDeleteDialog = false
                onDeleteExisting(existingActivity.id, existingActivity.seriesId, wholeSeries) { r ->
                    r.onSuccess { onDismiss() }.onFailure { formError = it.message }
                }
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
}

@Composable
internal fun SelectablePillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val colors = ApptividadesThemeDefaults.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) colors.ink else colors.surface,
        border = BorderStroke(1.dp, if (selected) colors.ink else colors.line),
        modifier = Modifier
            .height(44.dp)
            .testTag(testTag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colors.surface else colors.ink,
            )
        }
    }
}

@Composable
internal fun formFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = ApptividadesThemeDefaults.colors.surface,
    unfocusedContainerColor = ApptividadesThemeDefaults.colors.surface,
    focusedBorderColor = ApptividadesThemeDefaults.colors.ink,
    unfocusedBorderColor = ApptividadesThemeDefaults.colors.line,
    cursorColor = ApptividadesThemeDefaults.colors.accent,
)
