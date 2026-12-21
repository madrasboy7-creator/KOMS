package com.koms.app.data.repository

import com.koms.app.core.common.DispatcherProvider
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.ApiException
import com.koms.app.core.network.AuthUserSessionDto
import com.koms.app.core.network.ChangePasswordRequestDto
import com.koms.app.core.network.ForgotPasswordRequestDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.LoginRequestDto
import com.koms.app.core.network.RefreshTokenRequestDto
import com.koms.app.core.network.SessionExpiryNotifier
import com.koms.app.core.security.StoredAuthTokens
import com.koms.app.core.security.TokenStorage
import com.koms.app.data.local.MasterCacheDao
import com.koms.app.data.local.SessionPreferencesRepository
import com.koms.app.data.local.StudentCacheDao
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.RoleAssignmentSummary
import com.koms.app.domain.model.SessionState
import com.koms.app.domain.repository.AuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val apiService: KomsApiService,
    private val tokenStorage: TokenStorage,
    private val sessionPreferences: SessionPreferencesRepository,
    private val studentCacheDao: StudentCacheDao,
    private val masterCacheDao: MasterCacheDao,
    private val sessionExpiryNotifier: SessionExpiryNotifier,
    private val errorParser: ApiErrorParser,
    private val dispatchers: DispatcherProvider,
) : AuthRepository {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val _sessionState = MutableStateFlow<SessionState>(SessionState.Restoring)
    override val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

    init {
        scope.launch {
            sessionExpiryNotifier.expiredEvents.collect { reason ->
                tokenStorage.clearTokens()
                sessionPreferences.clearSessionPreferences()
                studentCacheDao.clearAllStudentSnapshots()
                masterCacheDao.clearAllMasterSnapshots()
                _sessionState.value = SessionState.Unauthenticated(notice = reason)
            }
        }
    }

    override suspend fun restoreSession() = withContext(dispatchers.io) {
        _sessionState.value = SessionState.Restoring
        val storedTokens = tokenStorage.getTokens()
        if (storedTokens == null) {
            sessionPreferences.clearSessionPreferences()
            _sessionState.value = SessionState.Unauthenticated()
            return@withContext
        }

        val nowMs = System.currentTimeMillis()
        val isExpiredOrExpiring = nowMs >= (storedTokens.expiresAtEpochMs - EXPIRY_SKEW_MS)

        val resolvedResult = runCatching {
            if (isExpiredOrExpiring) {
                val refresh = storedTokens.refreshToken
                if (refresh.isNullOrBlank()) {
                    throw IllegalStateException("Session expired")
                }
                val refreshed = apiService.refreshToken(RefreshTokenRequestDto(refresh))
                val session = mapSession(refreshed.session)
                tokenStorage.saveTokens(
                    StoredAuthTokens(
                        accessToken = refreshed.accessToken,
                        refreshToken = refreshed.refreshToken ?: refresh,
                        expiresAtEpochMs = refreshed.expiresAtEpochMs,
                        rememberSession = storedTokens.rememberSession,
                    ),
                )
                session
            } else {
                val dto = apiService.getCurrentSession()
                mapSession(dto)
            }
        }

        resolvedResult.onSuccess { session ->
            studentCacheDao.clearOtherUsers(session.userId)
            masterCacheDao.clearOtherUsers(session.userId)
            sessionPreferences.setActivePortal(session.portalRole)
            _sessionState.value = SessionState.Authenticated(session)
        }.onFailure { throwable ->
            val apiError = errorParser.parse(throwable)
            if (apiError.isUnauthorized || apiError.isForbidden || throwable is IllegalStateException) {
                tokenStorage.clearTokens()
                sessionPreferences.clearSessionPreferences()
                studentCacheDao.clearAllStudentSnapshots()
                masterCacheDao.clearAllMasterSnapshots()
                _sessionState.value = SessionState.Unauthenticated(
                    notice = "Your session has expired. Please sign in again.",
                )
            } else {
                // Never unlock privileged portals solely from local storage when backend verification fails.
                _sessionState.value = SessionState.Unauthenticated(
                    notice = "Unable to verify session with server. Continue in Public Portal or try signing in.",
                )
            }
        }
    }

    override suspend fun login(
        identifier: String,
        password: String,
        rememberMe: Boolean,
    ): Result<AuthenticatedSession> = withContext(dispatchers.io) {
        runCatching {
            val response = apiService.login(
                LoginRequestDto(
                    identifier = identifier.trim(),
                    password = password,
                    rememberMe = rememberMe,
                ),
            )
            val session = mapSession(response.session)
            tokenStorage.saveTokens(
                StoredAuthTokens(
                    accessToken = response.accessToken,
                    refreshToken = response.refreshToken,
                    expiresAtEpochMs = response.expiresAtEpochMs,
                    rememberSession = rememberMe,
                ),
            )
            sessionPreferences.setActivePortal(session.portalRole)
            studentCacheDao.clearOtherUsers(session.userId)
            masterCacheDao.clearOtherUsers(session.userId)
            _sessionState.value = SessionState.Authenticated(session)
            session
        }.recoverCatching { throwable ->
            throw ApiException(errorParser.parse(throwable), throwable)
        }
    }

    override suspend fun forgotPassword(email: String): Result<String> = withContext(dispatchers.io) {
        runCatching {
            val response = apiService.forgotPassword(ForgotPasswordRequestDto(email = email.trim()))
            response.message
        }.recoverCatching { throwable ->
            throw ApiException(errorParser.parse(throwable), throwable)
        }
    }

    override suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
    ): Result<String> = withContext(dispatchers.io) {
        runCatching {
            val response = apiService.changePassword(
                ChangePasswordRequestDto(
                    currentPassword = currentPassword,
                    newPassword = newPassword,
                ),
            )
            val current = _sessionState.value
            if (current is SessionState.Authenticated) {
                _sessionState.value = SessionState.Authenticated(
                    current.session.copy(mustChangePassword = false),
                )
            }
            response.message
        }.recoverCatching { throwable ->
            throw ApiException(errorParser.parse(throwable), throwable)
        }
    }

    override suspend fun logout() = withContext(dispatchers.io) {
        if (tokenStorage.getTokens() != null) {
            runCatching { apiService.logout() }
        }
        tokenStorage.clearTokens()
        sessionPreferences.clearSessionPreferences()
        studentCacheDao.clearAllStudentSnapshots()
        masterCacheDao.clearAllMasterSnapshots()
        _sessionState.value = SessionState.Unauthenticated()
    }

    override fun clearNotice() {
        val current = _sessionState.value
        if (current is SessionState.Unauthenticated && current.notice != null) {
            _sessionState.value = SessionState.Unauthenticated(notice = null)
        }
    }

    private fun mapSession(dto: AuthUserSessionDto): AuthenticatedSession {
        val resolvedRole = PortalRole.entries.firstOrNull { it.name == dto.portalRole }
            ?.takeIf { it.requiresAuthentication }
            ?: throw IllegalStateException("Server returned invalid portal role: ${dto.portalRole}")

        val assignments = dto.assignments.mapNotNull { item ->
            val role = PortalRole.entries.firstOrNull { it.name == item.portalRole } ?: return@mapNotNull null
            RoleAssignmentSummary(
                assignmentId = item.assignmentId,
                portalRole = role,
                organisationId = item.organisationId,
                organisationName = item.organisationName,
                dojoId = item.dojoId,
                dojoName = item.dojoName,
                hierarchyRank = item.hierarchyRank,
            )
        }

        return AuthenticatedSession(
            userId = dto.userId,
            fullName = dto.fullName,
            email = dto.email,
            phone = dto.phone,
            accountCode = dto.accountCode,
            avatarUrl = dto.avatarUrl,
            mustChangePassword = dto.mustChangePassword,
            portalRole = resolvedRole,
            organisationId = dto.organisationId,
            organisationName = dto.organisationName,
            dojoId = dto.dojoId,
            dojoName = dto.dojoName,
            permissions = dto.permissions,
            assignments = assignments,
        )
    }

    private companion object {
        const val EXPIRY_SKEW_MS = 30_000L
    }
}
