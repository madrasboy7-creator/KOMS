package com.koms.app.feature.masterportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiState
import com.koms.app.domain.model.MasterAchievement
import com.koms.app.domain.model.MasterCertificate
import com.koms.app.domain.model.MasterStudentSummary
import com.koms.app.domain.repository.MasterPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MasterAchievementsCertificatesUiState(
    val dojoId: String = "",
    val achievementsResource: AsyncResource<List<MasterAchievement>> = AsyncResource.Loading,
    val certificatesResource: AsyncResource<List<MasterCertificate>> = AsyncResource.Loading,
    val students: List<MasterStudentSummary> = emptyList(),
    val isSubmitting: Boolean = false,
    val actionMessage: String? = null,
    val actionError: String? = null,
) : UiState

@HiltViewModel
class MasterAchievementsCertificatesViewModel @Inject constructor(
    private val repository: MasterPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MasterAchievementsCertificatesUiState())
    val uiState: StateFlow<MasterAchievementsCertificatesUiState> = _uiState.asStateFlow()

    fun loadAll(dojoId: String) {
        _uiState.update {
            it.copy(
                dojoId = dojoId,
                achievementsResource = AsyncResource.Loading,
                certificatesResource = AsyncResource.Loading,
                actionError = null,
            )
        }
        viewModelScope.launch {
            val achDeferred = async { repository.loadAchievements(dojoId) }
            val certDeferred = async { repository.loadCertificates(dojoId) }
            val studentsDeferred = async { repository.loadStudents(dojoId, status = "ACTIVE", limit = 100) }
            val achRes = achDeferred.await()
            val certRes = certDeferred.await()
            val students = studentsDeferred.await().getOrNull()?.data?.items.orEmpty()

            _uiState.update { state ->
                state.copy(
                    achievementsResource = achRes.fold(
                        onSuccess = { AsyncResource.Success(it) },
                        onFailure = { AsyncResource.Error(it.toMasterMessage("Unable to load achievements"), it) },
                    ),
                    certificatesResource = certRes.fold(
                        onSuccess = { AsyncResource.Success(it) },
                        onFailure = { AsyncResource.Error(it.toMasterMessage("Unable to load certificates"), it) },
                    ),
                    students = students,
                )
            }
        }
    }

    fun awardAchievement(
        dojoId: String,
        membershipId: String,
        title: String,
        category: String?,
        description: String?,
    ) {
        if (membershipId.isBlank() || title.isBlank()) {
            _uiState.update { it.copy(actionError = "Select a student and provide an achievement title.") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.awardAchievement(
                dojoId = dojoId,
                membershipId = membershipId,
                title = title.trim(),
                category = category?.trim()?.ifBlank { null },
                description = description?.trim()?.ifBlank { null },
                notes = null,
            )
                .onSuccess {
                    _uiState.update { it.copy(isSubmitting = false, actionMessage = "Achievement awarded.") }
                    loadAll(dojoId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, actionError = error.toMasterMessage("Failed to award achievement"))
                    }
                }
        }
    }

    fun issueCertificate(
        dojoId: String,
        membershipId: String,
        title: String,
        issuedFor: String?,
        issuedDate: String,
    ) {
        if (membershipId.isBlank() || title.isBlank() || issuedDate.isBlank()) {
            _uiState.update { it.copy(actionError = "Student, certificate title, and issue date are required.") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.issueCertificate(
                dojoId = dojoId,
                membershipId = membershipId,
                title = title.trim(),
                issuedFor = issuedFor?.trim()?.ifBlank { null },
                issuedDate = issuedDate.trim(),
            )
                .onSuccess { certNumber ->
                    _uiState.update {
                        it.copy(isSubmitting = false, actionMessage = "Issued certificate $certNumber.")
                    }
                    loadAll(dojoId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, actionError = error.toMasterMessage("Failed to issue certificate"))
                    }
                }
        }
    }
}
