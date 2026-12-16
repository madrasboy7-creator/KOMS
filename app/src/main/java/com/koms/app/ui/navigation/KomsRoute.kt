package com.koms.app.ui.navigation

import com.koms.app.domain.model.PortalRole
import kotlinx.serialization.Serializable

/**
 * Single role-based navigation contract covering all five official KOMS portals.
 */
sealed interface KomsRoute {
    @Serializable
    data object PublicPortal : KomsRoute

    @Serializable
    data object StudentPortal : KomsRoute

    @Serializable
    data object SeniorPortal : KomsRoute

    @Serializable
    data object MasterPortal : KomsRoute

    @Serializable
    data object GrandMasterPortal : KomsRoute
}

object PortalDestinationResolver {
    fun resolveStartDestination(role: PortalRole): KomsRoute = when (role) {
        PortalRole.GRAND_MASTER -> KomsRoute.GrandMasterPortal
        PortalRole.MASTER -> KomsRoute.MasterPortal
        PortalRole.SENIOR -> KomsRoute.SeniorPortal
        PortalRole.STUDENT -> KomsRoute.StudentPortal
        PortalRole.PUBLIC -> KomsRoute.PublicPortal
    }
}
