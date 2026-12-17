package com.spentflow.tracker.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.spentflow.tracker.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Launcher icon variants selectable by the user.
 *
 * Each variant maps to an `<activity-alias>` declared in `AndroidManifest.xml`;
 * exactly one alias should remain enabled at a time via [AppIconManager].
 *
 * @property aliasSimpleName Simple class name suffix of the manifest `<activity-alias>` (prefixed with `com.spentflow.tracker.`).
 * @property label Human-readable icon name displayed in settings.
 * @property description Short visual description of the icon artwork.
 * @property backgroundRes Adaptive icon background drawable resource ID.
 * @property foregroundRes Adaptive icon foreground drawable resource ID.
 * @property enabledInManifest Whether the alias is declared `android:enabled="true"` in `AndroidManifest.xml`.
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
    /** Default launcher icon showing a receipt curling into an upward arrow. */
    FLOW_RECEIPT(
        aliasSimpleName = "LauncherFlowReceipt",
        label = "Flowing Receipt",
        description = "Receipt curling into an upward arrow",
        backgroundRes = R.drawable.ic_launcher_flow_receipt_background,
        foregroundRes = R.drawable.ic_launcher_flow_receipt_foreground,
        enabledInManifest = true
    ),
    /** Travel-themed launcher icon showing a boarding pass with a paper plane. */
    BOARDING_PASS(
        aliasSimpleName = "LauncherBoardingPass",
        label = "Boarding Pass",
        description = "Ticket with a paper plane",
        backgroundRes = R.drawable.ic_launcher_boarding_pass_background,
        foregroundRes = R.drawable.ic_launcher_boarding_pass_foreground,
        enabledInManifest = false
    ),
    /** Minimalist launcher icon featuring a two-tone ribbon "S" monogram. */
    S_FLOW(
        aliasSimpleName = "LauncherSFlow",
        label = "S-Flow",
        description = "Two-tone ribbon \"S\"",
        backgroundRes = R.drawable.ic_launcher_sflow_background,
        foregroundRes = R.drawable.ic_launcher_sflow_foreground,
        enabledInManifest = false
    )
}

/**
 * Manages runtime switching and inspection of the app's launcher icon aliases
 * through Android's [PackageManager].
 */
object AppIconManager {

    private const val ALIAS_PACKAGE = "com.spentflow.tracker"

    /**
     * Builds the [ComponentName] corresponding to [variant]'s manifest `<activity-alias>`.
     *
     * @param context Context providing the application package name.
     * @param variant Launcher icon variant to resolve.
     * @return The [ComponentName] targeting the alias component.
     */
    private fun componentFor(context: Context, variant: AppIconVariant) =
        ComponentName(context.packageName, "$ALIAS_PACKAGE.${variant.aliasSimpleName}")

    /**
     * Queries [PackageManager] to determine which launcher icon variant is currently enabled.
     *
     * Falls back to [AppIconVariant.FLOW_RECEIPT] if component state inspection fails.
     *
     * @param context Context used to access the application's [PackageManager].
     * @return The currently active [AppIconVariant].
     */
    fun getCurrentIcon(context: Context): AppIconVariant {
        return runCatching {
            val pm = context.applicationContext.packageManager
            val states = AppIconVariant.entries.associateWith { variant ->
                pm.getComponentEnabledSetting(componentFor(context, variant))
            }
            resolveCurrentIcon(states)
        }.getOrDefault(AppIconVariant.FLOW_RECEIPT)
    }

    /**
     * Coroutine-friendly variant of [getCurrentIcon] executed on [Dispatchers.IO].
     *
     * @param context Context used to access the application's [PackageManager].
     * @return The currently active [AppIconVariant].
     */
    suspend fun getCurrentIconAsync(context: Context): AppIconVariant = withContext(Dispatchers.IO) {
        getCurrentIcon(context)
    }

    /**
     * Pure, unit-testable resolution logic that determines the active icon from component states.
     *
     * A variant counts as enabled if its runtime state is [PackageManager.COMPONENT_ENABLED_STATE_ENABLED],
     * or if its state is [PackageManager.COMPONENT_ENABLED_STATE_DEFAULT] (or absent from [states])
     * and [AppIconVariant.enabledInManifest] is `true`. Returns the first enabled variant in enum
     * declaration order, or [AppIconVariant.FLOW_RECEIPT] if none are enabled.
     *
     * @param states Map of each [AppIconVariant] to its [PackageManager] enabled-state integer.
     * @return The resolved active [AppIconVariant].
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
     * Switches the active launcher icon to [target].
     *
     * The target `<activity-alias>` is enabled *before* all other aliases are disabled (all with
     * [PackageManager.DONT_KILL_APP]) so there is never an intermediate state with no enabled
     * launcher entry.
     *
     * @param context Context used to access the application's [PackageManager].
     * @param target Desired [AppIconVariant] to activate.
     * @return `true` if all component state updates succeeded, or `false` if an error occurred.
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

    /**
     * Coroutine-friendly variant of [setIcon] executed on [Dispatchers.IO].
     *
     * @param context Context used to access the application's [PackageManager].
     * @param target Desired [AppIconVariant] to activate.
     * @return `true` if the icon switch succeeded, or `false` otherwise.
     */
    suspend fun setIconAsync(context: Context, target: AppIconVariant): Boolean = withContext(Dispatchers.IO) {
        setIcon(context, target)
    }
}
