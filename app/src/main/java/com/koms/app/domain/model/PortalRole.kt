package com.koms.app.domain.model

/**
 * Authoritative five-portal definitions for KOMS.
 * Authenticated hierarchy: GRAND_MASTER -> MASTER -> SENIOR -> STUDENT.
 * PUBLIC sits outside the authenticated administrative hierarchy.
 */
enum class PortalRole(
    val hierarchyRank: Int?,
    val requiresAuthentication: Boolean,
) {
    GRAND_MASTER(hierarchyRank = 1, requiresAuthentication = true),
    MASTER(hierarchyRank = 2, requiresAuthentication = true),
    SENIOR(hierarchyRank = 3, requiresAuthentication = true),
    STUDENT(hierarchyRank = 4, requiresAuthentication = true),
    PUBLIC(hierarchyRank = null, requiresAuthentication = false),
    ;

    fun isHigherAuthorityThan(other: PortalRole): Boolean {
        val thisRank = hierarchyRank ?: return false
        val otherRank = other.hierarchyRank ?: return true
        return thisRank < otherRank
    }
}
