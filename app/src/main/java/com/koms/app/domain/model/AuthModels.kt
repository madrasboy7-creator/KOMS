package com.koms.app.domain.model

data class RoleAssignmentSummary(
    val assignmentId: String,
    val portalRole: PortalRole,
    val organisationId: String,
    val organisationName: String,
    val dojoId: String?,
    val dojoName: String?,
    val hierarchyRank: Int,
)

data class AuthenticatedSession(
    val userId: String,
    val fullName: String,
    val email: String,
    val phone: String?,
    val accountCode: String? = null,
    val avatarUrl: String? = null,
    val mustChangePassword: Boolean = false,
    val portalRole: PortalRole,
    val organisationId: String,
    val organisationName: String,
    val dojoId: String?,
    val dojoName: String?,
    val permissions: List<String>,
    val assignments: List<RoleAssignmentSummary>,
)

sealed interface SessionState {
    data object Restoring : SessionState
    data class Unauthenticated(val notice: String? = null) : SessionState
    data class Authenticated(val session: AuthenticatedSession) : SessionState

    val activeRole: PortalRole
        get() = when (this) {
            is Authenticated -> session.portalRole
            Restoring, is Unauthenticated -> PortalRole.PUBLIC
        }

    fun isAuthorisedFor(role: PortalRole): Boolean {
        if (role == PortalRole.PUBLIC) return true
        return this is Authenticated && this.session.portalRole == role
    }
}
