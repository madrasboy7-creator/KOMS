package com.koms.app.core.common

/**
 * Application-specific runtime configuration provided by each app module (:app, :management).
 */
data class KomsAppConfig(
    val apiBaseUrl: String,
    val isDebug: Boolean,
    val appTitle: String,
    val appSubtitle: String,
    val allowedRoles: Set<com.koms.app.domain.model.PortalRole>,
    val rejectedRoleMessage: String,
)
