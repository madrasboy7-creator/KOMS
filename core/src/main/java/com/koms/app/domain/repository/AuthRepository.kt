package com.koms.app.domain.repository

import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.SessionState
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val sessionState: StateFlow<SessionState>

    suspend fun restoreSession()

    suspend fun login(
        identifier: String,
        password: String,
        rememberMe: Boolean,
    ): Result<AuthenticatedSession>

    suspend fun forgotPassword(email: String): Result<String>

    suspend fun changePassword(currentPassword: String, newPassword: String): Result<String>

    suspend fun logout()

    fun clearNotice()
}
