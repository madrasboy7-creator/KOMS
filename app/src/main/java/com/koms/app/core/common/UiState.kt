package com.koms.app.core.common

/**
 * Base contracts for Unidirectional Data Flow (UDF) across KOMS ViewModels.
 */
interface UiState

interface UiEvent

sealed interface AsyncResource<out T> {
    data object Idle : AsyncResource<Nothing>
    data object Loading : AsyncResource<Nothing>
    data class Success<T>(val data: T) : AsyncResource<T>
    data class Error(val message: String, val cause: Throwable? = null) : AsyncResource<Nothing>
}
