package com.koms.app.feature.studentportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.StudentAchievement
import com.koms.app.domain.model.StudentDataResult
import com.koms.app.domain.repository.StudentPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudentAchievementsUiState(
    val selectedCategory: String? = null,
    val categories: List<String> = emptyList(),
    val selectedAchievement: StudentAchievement? = null,
    val resource: AsyncResource<StudentDataResult<PaginatedList<StudentAchievement>>> = AsyncResource.Loading,
) : UiState

sealed interface StudentAchievementsEvent : UiEvent {
    data class SelectCategory(val category: String?) : StudentAchievementsEvent
    data class SelectAchievement(val achievement: StudentAchievement?) : StudentAchievementsEvent
    data object Refresh : StudentAchievementsEvent
}

@HiltViewModel
class StudentAchievementsViewModel @Inject constructor(
    private val repository: StudentPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentAchievementsUiState())
    val uiState: StateFlow<StudentAchievementsUiState> = _uiState.asStateFlow()

    init {
        loadAchievements()
    }

    fun onEvent(event: StudentAchievementsEvent) {
        when (event) {
            is StudentAchievementsEvent.SelectCategory -> {
                val next = if (_uiState.value.selectedCategory == event.category) null else event.category
                _uiState.update { it.copy(selectedCategory = next) }
                loadAchievements()
            }
            is StudentAchievementsEvent.SelectAchievement -> {
                _uiState.update { it.copy(selectedAchievement = event.achievement) }
            }
            StudentAchievementsEvent.Refresh -> loadAchievements()
        }
    }

    private fun loadAchievements() {
        val category = _uiState.value.selectedCategory
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading) }
            repository.loadAchievements(category = category, page = 1, limit = 50)
                .onSuccess { result ->
                    val cats = (_uiState.value.categories + result.data.items.mapNotNull {
                        it.category?.trim()?.takeIf(String::isNotBlank)
                    }).distinct().sorted()
                    _uiState.update {
                        it.copy(
                            categories = cats,
                            resource = AsyncResource.Success(result),
                        )
                    }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load achievements"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
    }
}
