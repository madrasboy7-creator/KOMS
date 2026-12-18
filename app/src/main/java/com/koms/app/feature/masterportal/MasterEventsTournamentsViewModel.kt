package com.koms.app.feature.masterportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiState
import com.koms.app.domain.model.MasterEvent
import com.koms.app.domain.model.MasterEventRegistration
import com.koms.app.domain.model.MasterSenior
import com.koms.app.domain.model.MasterStudentSummary
import com.koms.app.domain.model.MasterTournamentDetail
import com.koms.app.domain.model.MasterTournamentSummary
import com.koms.app.domain.repository.MasterPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MasterEventsTournamentsUiState(
    val dojoId: String = "",
    val eventsResource: AsyncResource<List<MasterEvent>> = AsyncResource.Loading,
    val eventRegistrations: List<MasterEventRegistration> = emptyList(),
    val tournamentsResource: AsyncResource<List<MasterTournamentSummary>> = AsyncResource.Loading,
    val tournamentDetailResource: AsyncResource<MasterTournamentDetail> = AsyncResource.Idle,
    val students: List<MasterStudentSummary> = emptyList(),
    val seniors: List<MasterSenior> = emptyList(),
    val isSubmitting: Boolean = false,
    val actionMessage: String? = null,
    val actionError: String? = null,
) : UiState

@HiltViewModel
class MasterEventsTournamentsViewModel @Inject constructor(
    private val repository: MasterPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MasterEventsTournamentsUiState())
    val uiState: StateFlow<MasterEventsTournamentsUiState> = _uiState.asStateFlow()

    fun loadEvents(dojoId: String) {
        _uiState.update { it.copy(dojoId = dojoId, eventsResource = AsyncResource.Loading, actionError = null) }
        viewModelScope.launch {
            repository.loadEvents(dojoId)
                .onSuccess { list -> _uiState.update { it.copy(eventsResource = AsyncResource.Success(list)) } }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(eventsResource = AsyncResource.Error(error.toMasterMessage("Unable to load events"), error))
                    }
                }
        }
    }

    fun createEvent(
        dojoId: String,
        title: String,
        eventType: String,
        location: String?,
        startsAt: String,
        endsAt: String,
        isPublic: Boolean,
        description: String?,
    ) {
        if (title.isBlank() || startsAt.isBlank() || endsAt.isBlank()) {
            _uiState.update { it.copy(actionError = "Event title, start ISO timestamp, and end timestamp are required.") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.createEvent(
                dojoId = dojoId,
                title = title.trim(),
                description = description?.trim()?.ifBlank { null },
                eventType = eventType,
                location = location?.trim()?.ifBlank { null },
                startsAt = startsAt.trim(),
                endsAt = endsAt.trim(),
                isPublic = isPublic,
                maxParticipants = null,
            )
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = if (isPublic) "Event published to Public & Dojo Portals." else "Draft event saved.",
                        )
                    }
                    loadEvents(dojoId)
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isSubmitting = false, actionError = error.toMasterMessage("Failed to create event")) }
                }
        }
    }

    fun toggleEventVisibility(dojoId: String, eventId: String, isPublic: Boolean) {
        viewModelScope.launch {
            repository.toggleEventVisibility(dojoId, eventId, isPublic)
                .onSuccess {
                    _uiState.update {
                        it.copy(actionMessage = if (isPublic) "Event published." else "Event moved to internal draft.")
                    }
                    loadEvents(dojoId)
                }
                .onFailure { error ->
                    _uiState.update { it.copy(actionError = error.toMasterMessage("Unable to update visibility")) }
                }
        }
    }

    fun loadEventRegistrations(dojoId: String, eventId: String) {
        viewModelScope.launch {
            repository.loadEventRegistrations(dojoId, eventId)
                .onSuccess { list -> _uiState.update { it.copy(eventRegistrations = list) } }
                .onFailure { error ->
                    _uiState.update { it.copy(actionError = error.toMasterMessage("Unable to load event participants")) }
                }
        }
    }

    fun loadTournaments(dojoId: String) {
        _uiState.update { it.copy(dojoId = dojoId, tournamentsResource = AsyncResource.Loading, actionError = null) }
        viewModelScope.launch {
            repository.loadTournaments(dojoId)
                .onSuccess { list -> _uiState.update { it.copy(tournamentsResource = AsyncResource.Success(list)) } }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(tournamentsResource = AsyncResource.Error(error.toMasterMessage("Unable to load tournaments"), error))
                    }
                }
        }
    }

    fun createTournament(
        dojoId: String,
        title: String,
        venue: String?,
        tournamentDate: String,
        isPublic: Boolean,
        description: String?,
    ) {
        if (title.isBlank() || tournamentDate.isBlank()) {
            _uiState.update { it.copy(actionError = "Tournament title and date (YYYY-MM-DD) are required.") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.createTournament(
                dojoId = dojoId,
                title = title.trim(),
                description = description?.trim()?.ifBlank { null },
                venue = venue?.trim()?.ifBlank { null },
                tournamentDate = tournamentDate.trim(),
                isPublic = isPublic,
            )
                .onSuccess {
                    _uiState.update { it.copy(isSubmitting = false, actionMessage = "Tournament created.") }
                    loadTournaments(dojoId)
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isSubmitting = false, actionError = error.toMasterMessage("Failed to create tournament")) }
                }
        }
    }

    fun loadTournamentDetail(dojoId: String, tournamentId: String) {
        _uiState.update { it.copy(dojoId = dojoId, tournamentDetailResource = AsyncResource.Loading, actionError = null) }
        viewModelScope.launch {
            val detailDeferred = async { repository.loadTournamentDetail(dojoId, tournamentId) }
            val studentsDeferred = async { repository.loadStudents(dojoId, status = "ACTIVE", limit = 100) }
            val seniorsDeferred = async { repository.loadSeniors(dojoId) }

            val detail = detailDeferred.await()
            val students = studentsDeferred.await().getOrNull()?.data?.items.orEmpty()
            val seniors = seniorsDeferred.await().getOrNull().orEmpty()

            detail
                .onSuccess { data ->
                    _uiState.update {
                        it.copy(
                            tournamentDetailResource = AsyncResource.Success(data),
                            students = students,
                            seniors = seniors,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(tournamentDetailResource = AsyncResource.Error(error.toMasterMessage("Unable to load tournament"), error))
                    }
                }
        }
    }

    fun addCategory(
        dojoId: String,
        tournamentId: String,
        categoryType: String,
        kobudoEquipment: String?,
        divisionName: String,
        ageGroup: String?,
        beltGroup: String?,
    ) {
        if (divisionName.isBlank()) {
            _uiState.update { it.copy(actionError = "Division name is required.") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.addTournamentCategory(
                dojoId = dojoId,
                tournamentId = tournamentId,
                categoryType = categoryType,
                kobudoEquipment = if (categoryType == "KOBUDO") kobudoEquipment?.trim()?.ifBlank { null } else null,
                divisionName = divisionName.trim(),
                ageGroup = ageGroup?.trim()?.ifBlank { null },
                beltGroup = beltGroup?.trim()?.ifBlank { null },
            )
                .onSuccess {
                    _uiState.update { it.copy(isSubmitting = false, actionMessage = "Category '$divisionName' added.") }
                    loadTournamentDetail(dojoId, tournamentId)
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isSubmitting = false, actionError = error.toMasterMessage("Unable to add category")) }
                }
        }
    }

    fun registerParticipant(dojoId: String, tournamentId: String, categoryId: String, membershipId: String) {
        if (membershipId.isBlank()) {
            _uiState.update { it.copy(actionError = "Select a dojo student first.") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.registerTournamentParticipant(dojoId, tournamentId, categoryId, membershipId)
                .onSuccess {
                    _uiState.update { it.copy(isSubmitting = false, actionMessage = "Student registered into category.") }
                    loadTournamentDetail(dojoId, tournamentId)
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isSubmitting = false, actionError = error.toMasterMessage("Registration failed")) }
                }
        }
    }

    fun assignJudge(dojoId: String, tournamentId: String, categoryId: String, judgeUserId: String, judgeSlot: Int) {
        if (judgeUserId.isBlank() || judgeSlot !in 1..5) {
            _uiState.update { it.copy(actionError = "Select an instructor and judge slot (1..5).") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.assignJudgeSlot(dojoId, tournamentId, categoryId, judgeUserId, judgeSlot)
                .onSuccess {
                    _uiState.update { it.copy(isSubmitting = false, actionMessage = "Judge assigned to slot $judgeSlot.") }
                    loadTournamentDetail(dojoId, tournamentId)
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isSubmitting = false, actionError = error.toMasterMessage("Judge assignment failed")) }
                }
        }
    }

    fun submitScore(
        dojoId: String,
        tournamentId: String,
        categoryId: String,
        participantId: String,
        rawScoreText: String,
    ) {
        val score = rawScoreText.trim().toDoubleOrNull()
        if (score == null || score < 1.0 || score > 10.0) {
            _uiState.update { it.copy(actionError = "Score must be between 1.00 and 10.00.") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.submitJudgeScore(dojoId, tournamentId, categoryId, participantId, score)
                .onSuccess { calc ->
                    val summary = if (calc != null) {
                        "Score $score recorded. 5/5 judges complete — Final: ${calc.finalScore} (dropped ${calc.droppedLowestScore} & ${calc.droppedHighestScore})."
                    } else {
                        "Judge score $score recorded."
                    }
                    _uiState.update { it.copy(isSubmitting = false, actionMessage = summary) }
                    loadTournamentDetail(dojoId, tournamentId)
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isSubmitting = false, actionError = error.toMasterMessage("Score submission failed")) }
                }
        }
    }
}
