package com.koms.app.feature.masterportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiState
import com.koms.app.domain.model.MasterDataResult
import com.koms.app.domain.model.MasterStudentDetail
import com.koms.app.domain.model.MasterStudentSummary
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.repository.MasterPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MasterStudentsUiState(
    val dojoId: String = "",
    val query: String = "",
    val selectedStatus: String = "ALL",
    val listResource: AsyncResource<MasterDataResult<PaginatedList<MasterStudentSummary>>> = AsyncResource.Loading,
    val detailResource: AsyncResource<MasterStudentDetail> = AsyncResource.Idle,
    val isUpdatingMembership: Boolean = false,
    val updateMessage: String? = null,
    val updateError: String? = null,
) : UiState

@HiltViewModel
class MasterStudentsViewModel @Inject constructor(
    private val repository: MasterPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MasterStudentsUiState())
    val uiState: StateFlow<MasterStudentsUiState> = _uiState.asStateFlow()

    fun loadStudents(
        dojoId: String,
        query: String = _uiState.value.query,
        status: String = _uiState.value.selectedStatus,
    ) {
        _uiState.update {
            it.copy(
                dojoId = dojoId,
                query = query,
                selectedStatus = status,
                listResource = AsyncResource.Loading,
            )
        }
        viewModelScope.launch {
            repository.loadStudents(
                dojoId = dojoId,
                query = query.trim().ifBlank { null },
                status = status.takeIf { it != "ALL" },
            )
                .onSuccess { result ->
                    _uiState.update { it.copy(listResource = AsyncResource.Success(result)) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(listResource = AsyncResource.Error(error.toMasterMessage("Unable to load dojo students"), error))
                    }
                }
        }
    }

    fun loadStudentDetail(dojoId: String, membershipId: String) {
        _uiState.update {
            it.copy(
                dojoId = dojoId,
                detailResource = AsyncResource.Loading,
                updateMessage = null,
                updateError = null,
            )
        }
        viewModelScope.launch {
            repository.loadStudentDetail(dojoId, membershipId)
                .onSuccess { detail ->
                    _uiState.update { it.copy(detailResource = AsyncResource.Success(detail)) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(detailResource = AsyncResource.Error(error.toMasterMessage("Unable to load student profile"), error))
                    }
                }
        }
    }

    fun updateMembershipStatus(
        dojoId: String,
        membershipId: String,
        newStatus: String,
        reason: String,
        phone: String? = null,
        email: String? = null,
    ) {
        _uiState.update { it.copy(isUpdatingMembership = true, updateMessage = null, updateError = null) }
        viewModelScope.launch {
            repository.updateStudentMembership(
                dojoId = dojoId,
                membershipId = membershipId,
                membershipStatus = newStatus,
                reason = reason.trim().ifBlank { null },
                phone = phone,
                email = email,
            )
                .onSuccess { updated ->
                    _uiState.update {
                        it.copy(
                            isUpdatingMembership = false,
                            detailResource = AsyncResource.Success(updated),
                            updateMessage = "Membership updated to ${updated.status}.",
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isUpdatingMembership = false,
                            updateError = error.toMasterMessage("Unable to update membership status"),
                        )
                    }
                }
        }
    }
}
