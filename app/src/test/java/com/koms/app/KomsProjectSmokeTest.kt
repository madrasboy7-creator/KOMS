package com.koms.app

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Minimal unit test verifying test runner configuration for KOMS.
 */
class KomsProjectSmokeTest {
    @Test
    fun applicationPackageNameIsExpected() {
        assertEquals("com.koms.app", KomsApplication::class.java.`package`?.name)
    }
}
