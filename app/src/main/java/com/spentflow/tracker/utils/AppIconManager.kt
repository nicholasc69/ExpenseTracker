package com.spentflow.tracker.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.spentflow.tracker.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Launcher icon variants. Each maps to an `<activity-alias>` declared in AndroidManifest.xml.
 * Exactly one alias should be enabled at a time.
 */
enum class AppIconVariant(
    val aliasSimpleName: String,
    val label: String,
    val description: String,
    @DrawableRes val backgroundRes: Int,
    @DrawableRes val foregroundRes: Int,
    /** Whether the alias is `android:enabled="true"` in the manifest. */
    val enabledInManifest: Boolean
) {
    FLOW_RECEIPT(
        aliasSimpleName = "LauncherFlowReceipt",
        label = "Flowing Receipt",
        description = "Receipt curling into an upward arrow",
        backgroundRes = R.drawable.ic_launcher_flow_receipt_background,
        foregroundRes = R.drawable.ic_launcher_flow_receipt_foreground,
        enabledInManifest = true
    ),
    BOARDING_PASS(
        aliasSimpleName = "LauncherBoardingPass",
        label = "Boarding Pass",
        description = "Ticket with a paper plane",
        backgroundRes = R.drawable.ic_launcher_boarding_pass_background,
        foregroundRes = R.drawable.ic_launcher_boarding_pass_foreground,
        enabledInManifest = false
    ),
    S_FLOW(
        aliasSimpleName = "LauncherSFlow",
        label = "S-Flow",
        description = "Two-tone ribbon \"S\"",
        backgroundRes = R.drawable.ic_launcher_sflow_background,
        foregroundRes = R.drawable.ic_launcher_sflow_foreground,
        enabledInManifest = false
    )
}

object AppIconManager {

    private const val ALIAS_PACKAGE = "com.spentflow.tracker"

    private fun componentFor(context: Context, variant: AppIconVariant) =
        ComponentName(context.packageName, "$ALIAS_PACKAGE.${variant.aliasSimpleName}")

    /** Returns the icon variant whose launcher alias is currently enabled. */
    fun getCurrentIcon(context: Context): AppIconVariant {
        return runCatching {
            val pm = context.applicationContext.packageManager
            val states = AppIconVariant.entries.associateWith { variant ->
                pm.getComponentEnabledSetting(componentFor(context, variant))
            }
            resolveCurrentIcon(states)
        }.getOrDefault(AppIconVariant.FLOW_RECEIPT)
    }

    suspend fun getCurrentIconAsync(context: Context): AppIconVariant = withContext(Dispatchers.IO) {
        getCurrentIcon(context)
    }

    /**
     * Pure resolution logic (unit-testable): an alias counts as enabled if it was explicitly
     * enabled at runtime, or left at DEFAULT and enabled in the manifest.
     */
    fun resolveCurrentIcon(states: Map<AppIconVariant, Int>): AppIconVariant {
        val enabled = AppIconVariant.entries.filter { variant ->
            when (states[variant] ?: PackageManager.COMPONENT_ENABLED_STATE_DEFAULT) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> variant.enabledInManifest
                else -> false
            }
        }
        return enabled.firstOrNull() ?: AppIconVariant.FLOW_RECEIPT
    }

    /**
     * Switches the launcher icon. The new alias is enabled *before* the others are disabled so
     * there is never a moment with no launcher entry.
     */
    fun setIcon(context: Context, target: AppIconVariant): Boolean {
        return runCatching {
            val pm = context.applicationContext.packageManager
            pm.setComponentEnabledSetting(
                componentFor(context, target),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            AppIconVariant.entries.filter { it != target }.forEach { other ->
                pm.setComponentEnabledSetting(
                    componentFor(context, other),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
            true
        }.getOrDefault(false)
    }

    suspend fun setIconAsync(context: Context, target: AppIconVariant): Boolean = withContext(Dispatchers.IO) {
        setIcon(context, target)
    }
}
