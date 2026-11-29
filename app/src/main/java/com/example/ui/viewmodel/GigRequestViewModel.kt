package com.example.ui.viewmodel

import com.example.domain.model.performanceMinutes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.EventRouteResolver
import com.example.data.port.GigRequestPort
import com.example.data.port.GroqAiPort
import com.example.data.port.MapsAndLocationPort
import com.example.domain.model.Activity
import com.example.domain.model.ActivityTimelineOverride
import com.example.domain.model.LabSettings
import com.example.domain.model.Venue
import com.example.domain.rules.GigAvailability
import com.example.domain.rules.GigRequest
import com.example.domain.rules.GigRequestParser
import com.example.domain.rules.GigVenueMatcher
import com.example.domain.rules.RouteOriginKind
import com.example.domain.rules.ScheduleConflictChecker
import com.example.domain.rules.TrackedRoute
import com.example.domain.rules.durationMinutes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate

data class GigRequestUiState(
    val drafts: List<GigRequest> = emptyList(),
    val availability: Map<String, GigAvailability> = emptyMap(),
    val isAnalyzing: Boolean = false,
    val error: String? = null,
    val lastAnalysisFoundNothing: Boolean = false,
)

/** Everything the availability check needs from the main state. */
data class AgendaSnapshot(
    val activities: List<Activity>,
    val settings: LabSettings,
    val timings: Map<String, ActivityTimelineOverride>,
    val trackedRoutes: Map<String, TrackedRoute>,
    val venues: List<Venue>,
)

class GigRequestViewModel(
    private val requestPort: GigRequestPort,
    private val groqAiPort: GroqAiPort?,
    private val maps: MapsAndLocationPort,
) : ViewModel() {

    val saved: StateFlow<List<GigRequest>> = requestPort.observeGigRequests()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _state = MutableStateFlow(GigRequestUiState())
    val state: StateFlow<GigRequestUiState> = _state.asStateFlow()

    fun analyze(conversation: String, supplierName: String, receivedOn: LocalDate, agenda: AgendaSnapshot) {
        val port = groqAiPort ?: return
        if (conversation.isBlank() || _state.value.isAnalyzing) return
        _state.update { it.copy(isAnalyzing = true, error = null, lastAnalysisFoundNothing = false) }
        viewModelScope.launch {
            val result = port.extractJson(
                systemPrompt = GigRequestParser.SYSTEM_PROMPT,
                userContent = GigRequestParser.userContent(conversation, supplierName, receivedOn),
            ).mapCatching { raw -> GigRequestParser.parse(raw, receivedOn, supplierName).getOrThrow() }
            result.onSuccess { requests ->
                _state.update {
                    it.copy(
                        isAnalyzing = false,
                        drafts = requests,
                        lastAnalysisFoundNothing = requests.isEmpty(),
                    )
                }
                requests.forEach { checkAvailability(it, agenda) }
            }.onFailure { err ->
                _state.update { it.copy(isAnalyzing = false, error = err.message ?: "No se pudo leer la conversación.") }
            }
        }
    }

    fun updateDraft(request: GigRequest, agenda: AgendaSnapshot) {
        _state.update { s -> s.copy(drafts = s.drafts.map { if (it.id == request.id) request else it }) }
        checkAvailability(request, agenda)
    }

    fun discardDraft(id: String) {
        _state.update { s -> s.copy(drafts = s.drafts.filterNot { it.id == id }) }
    }

    fun save(request: GigRequest) {
        viewModelScope.launch {
            requestPort.saveGigRequest(request)
            _state.update { s -> s.copy(drafts = s.drafts.filterNot { it.id == request.id }) }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch { requestPort.deleteGigRequest(id) }
    }

    fun clearError() = _state.update { it.copy(error = null) }

    /** Agenda clash first, then whether the artist arrives in time from the previous gig. */
    fun checkAvailability(request: GigRequest, agenda: AgendaSnapshot) {
        viewModelScope.launch {
            val date = request.date
            val start = request.startTime
            if (date == null || start == null) {
                setAvailability(request.id, GigAvailability.Unknown)
                return@launch
            }
            val duration = request.durationMinutes
            val clash = ScheduleConflictChecker.findConflict(
                candidateDate = date,
                candidateTime = start,
                existingActivities = agenda.activities,
                settings = agenda.settings,
                candidateEventMinutes = duration,
                activityEventMinutesProvider = { agenda.timings[it.id].performanceMinutes(agenda.settings) },
            )
            var shortfall = 0
            var previousVenue: String? = null
            val venue = GigVenueMatcher.match(request.venueName, agenda.venues).venue
            if (clash == null && venue != null) {
                val candidate = Activity(
                    id = "gig-request-${request.id}",
                    ownerId = "",
                    title = request.venueName,
                    eventDate = date,
                    eventTime = start,
                    venueName = venue.name,
                    amount = request.amount ?: BigDecimal.ZERO,
                    latitude = venue.latitude,
                    longitude = venue.longitude,
                )
                val timings = if (duration != null) {
                    agenda.timings + (candidate.id to ActivityTimelineOverride(candidate.id, eventMinutes = duration))
                } else {
                    agenda.timings
                }
                val route = runCatching {
                    EventRouteResolver(maps).resolve(
                        target = candidate,
                        activities = agenda.activities + candidate,
                        settings = agenda.settings,
                        overrides = timings,
                        cached = null,
                        forceRefresh = false,
                        trackedRoutes = agenda.trackedRoutes,
                    )
                }.getOrNull()
                if (route?.originKind == RouteOriginKind.PREVIOUS_EVENT) {
                    shortfall = route.shortfallMinutes
                    previousVenue = route.originVenueName
                }
            }
            setAvailability(request.id, GigAvailability.of(clash, shortfall, hasDateAndTime = true, previousVenue))
        }
    }

    private fun setAvailability(id: String, availability: GigAvailability) {
        _state.update { it.copy(availability = it.availability + (id to availability)) }
    }

    class Factory(
        private val requestPort: GigRequestPort,
        private val groqAiPort: GroqAiPort?,
        private val maps: MapsAndLocationPort,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            GigRequestViewModel(requestPort, groqAiPort, maps) as T
    }
}
