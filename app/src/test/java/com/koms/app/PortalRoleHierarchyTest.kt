package com.koms.app

import com.koms.app.domain.model.PortalRole
import com.koms.app.ui.navigation.KomsRoute
import com.koms.app.ui.navigation.PortalDestinationResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortalRoleHierarchyTest {
    @Test
    fun authorityOrderFollowsGrandMasterToMasterToSeniorToStudent() {
        assertTrue(PortalRole.GRAND_MASTER.isHigherAuthorityThan(PortalRole.MASTER))
        assertTrue(PortalRole.MASTER.isHigherAuthorityThan(PortalRole.SENIOR))
        assertTrue(PortalRole.SENIOR.isHigherAuthorityThan(PortalRole.STUDENT))
        assertFalse(PortalRole.SENIOR.isHigherAuthorityThan(PortalRole.MASTER))
        assertFalse(PortalRole.PUBLIC.isHigherAuthorityThan(PortalRole.STUDENT))
    }

    @Test
    fun publicPortalSitsOutsideAuthenticatedHierarchy() {
        assertFalse(PortalRole.PUBLIC.requiresAuthentication)
        assertTrue(PortalRole.STUDENT.requiresAuthentication)
        assertTrue(PortalRole.SENIOR.requiresAuthentication)
        assertTrue(PortalRole.MASTER.requiresAuthentication)
        assertTrue(PortalRole.GRAND_MASTER.requiresAuthentication)
    }

    @Test
    fun destinationResolverMapsAllFivePortals() {
        assertEquals(
            KomsRoute.PublicPortal,
            PortalDestinationResolver.resolveStartDestination(PortalRole.PUBLIC),
        )
        assertEquals(
            KomsRoute.StudentPortal,
            PortalDestinationResolver.resolveStartDestination(PortalRole.STUDENT),
        )
        assertEquals(
            KomsRoute.SeniorPortal,
            PortalDestinationResolver.resolveStartDestination(PortalRole.SENIOR),
        )
        assertEquals(
            KomsRoute.MasterPortal,
            PortalDestinationResolver.resolveStartDestination(PortalRole.MASTER),
        )
        assertEquals(
            KomsRoute.GrandMasterPortal,
            PortalDestinationResolver.resolveStartDestination(PortalRole.GRAND_MASTER),
        )
    }
}
