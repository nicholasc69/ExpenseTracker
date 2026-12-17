package com.spentflow.tracker.utils

import android.content.pm.PackageManager
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit tests for [AppIconManager.resolveCurrentIcon] launcher alias resolution logic.
 */
class AppIconManagerTest {

    /** Verifies [AppIconVariant.FLOW_RECEIPT] is returned when no alias state is explicitly enabled. */
    @Test
    fun testDefaultFallbackReturnsFlowReceipt() {
        val states = emptyMap<AppIconVariant, Int>()
        val current = AppIconManager.resolveCurrentIcon(states)
        assertEquals(AppIconVariant.FLOW_RECEIPT, current)
    }

    /** Verifies [AppIconVariant.BOARDING_PASS] is resolved when its activity-alias is enabled. */
    @Test
    fun testExplicitlyEnabledBoardingPass() {
        val states = mapOf(
            AppIconVariant.FLOW_RECEIPT to PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            AppIconVariant.BOARDING_PASS to PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            AppIconVariant.S_FLOW to PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        )
        val current = AppIconManager.resolveCurrentIcon(states)
        assertEquals(AppIconVariant.BOARDING_PASS, current)
    }

    /** Verifies [AppIconVariant.S_FLOW] is resolved when its activity-alias is enabled. */
    @Test
    fun testExplicitlyEnabledSFlow() {
        val states = mapOf(
            AppIconVariant.FLOW_RECEIPT to PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            AppIconVariant.BOARDING_PASS to PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            AppIconVariant.S_FLOW to PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        )
        val current = AppIconManager.resolveCurrentIcon(states)
        assertEquals(AppIconVariant.S_FLOW, current)
    }
}
