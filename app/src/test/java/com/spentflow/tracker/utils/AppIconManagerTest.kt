package com.spentflow.tracker.utils

import android.content.pm.PackageManager
import org.junit.Assert.assertEquals
import org.junit.Test

class AppIconManagerTest {

    @Test
    fun testDefaultFallbackReturnsFlowReceipt() {
        val states = emptyMap<AppIconVariant, Int>()
        val current = AppIconManager.resolveCurrentIcon(states)
        assertEquals(AppIconVariant.FLOW_RECEIPT, current)
    }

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
