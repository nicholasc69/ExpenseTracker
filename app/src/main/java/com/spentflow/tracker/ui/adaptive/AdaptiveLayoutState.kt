package com.spentflow.tracker.ui.adaptive

import android.app.Activity
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

/**
 * Primary navigation chrome selection:
 * - [BOTTOM_BAR_COMPACT]: 5-tab bottom NavigationBar + top-header Settings icon (e.g. Z Fold 8 5.5" 16:10 cover screen).
 * - [NAVIGATION_RAIL]: 6-item left NavigationRail (e.g. Z Fold 8 7.6" 4:3 inner screen in portrait/landscape & Samsung DeX).
 */
enum class AdaptiveNavigationMode {
    BOTTOM_BAR_COMPACT,
    NAVIGATION_RAIL
}

enum class FoldAxis {
    HORIZONTAL,
    VERTICAL
}

enum class FoldHingeState {
    FLAT,
    HALF_OPENED
}

/**
 * Pure Kotlin snapshot of a [FoldingFeature] in Activity window coordinates so posture math
 * can be deterministically unit-tested on the JVM without Android framework Rect mocks.
 */
@Immutable
data class FoldFeatureSnapshot(
    val leftPx: Int,
    val topPx: Int,
    val rightPx: Int,
    val bottomPx: Int,
    val axis: FoldAxis,
    val state: FoldHingeState,
    val isSeparating: Boolean
) {
    val widthPx: Int get() = (rightPx - leftPx).coerceAtLeast(0)
    val heightPx: Int get() = (bottomPx - topPx).coerceAtLeast(0)
}

/**
 * Semantic foldable physical posture derived from Jetpack WindowManager's [FoldingFeature].
 */
@Immutable
sealed interface FoldablePosture {
    data object Normal : FoldablePosture

    /**
     * Device is half-opened horizontally on a flat surface (Flex / Tabletop Mode).
     * Bounds are expressed in both Activity window pixels and Dp.
     */
    @Immutable
    data class Tabletop(
        val hingeTopPx: Int,
        val hingeBottomPx: Int,
        val hingeTopDp: Dp,
        val hingeBottomDp: Dp,
        val hingeHeightDp: Dp
    ) : FoldablePosture

    /**
     * Device has a vertical fold (half-opened Book posture or separating dual-pane crease).
     * Bounds are expressed in both Activity window pixels and Dp.
     */
    @Immutable
    data class Book(
        val hingeLeftPx: Int,
        val hingeRightPx: Int,
        val hingeLeftDp: Dp,
        val hingeRightDp: Dp,
        val hingeWidthDp: Dp,
        val isHalfOpened: Boolean
    ) : FoldablePosture
}

/**
 * Unified adaptive window and foldable posture state consumed across SpentFlow screens and modals.
 */
@Immutable
data class AdaptiveLayoutInfo(
    val widthSizeClass: WindowWidthSizeClass = WindowWidthSizeClass.Compact,
    val heightSizeClass: WindowHeightSizeClass = WindowHeightSizeClass.Medium,
    val posture: FoldablePosture = FoldablePosture.Normal,
    val navigationMode: AdaptiveNavigationMode = AdaptiveNavigationMode.BOTTOM_BAR_COMPACT,
    val useTwoPaneListDetail: Boolean = false,
    val gridColumns: Int = 1
) {
    val isCompactWidth: Boolean
        get() = widthSizeClass == WindowWidthSizeClass.Compact

    val isExpandedWidth: Boolean
        get() = widthSizeClass == WindowWidthSizeClass.Expanded

    val isTabletop: Boolean
        get() = posture is FoldablePosture.Tabletop

    val isBook: Boolean
        get() = posture is FoldablePosture.Book
}

val LocalAdaptiveLayoutInfo = compositionLocalOf { AdaptiveLayoutInfo() }

/**
 * Pure computation of [AdaptiveLayoutInfo] from [WindowSizeClass], optional [FoldFeatureSnapshot], and display density.
 *
 * Breakpoint mapping on Samsung Galaxy Z Fold 8:
 * - Cover screen (5.5" 16:10, 1248x1972 px -> ~412x652dp): `Compact` -> 5-tab bottom bar, single pane, 1 column.
 * - Inner screen portrait (7.6" 4:3, 1848x2448 px -> ~736x975dp): `Medium` -> 6-item rail, two-pane list-detail, 2 columns.
 * - Inner screen landscape (7.6" 4:3, 2448x1848 px -> ~975x736dp): `Expanded` -> 6-item rail, two-pane list-detail, 2 columns.
 * - Flex / Tabletop (`HALF_OPENED` + `HORIZONTAL`): `FoldablePosture.Tabletop`, disables horizontal list-detail split.
 */
fun computeAdaptiveLayoutInfo(
    widthSizeClass: WindowWidthSizeClass,
    heightSizeClass: WindowHeightSizeClass,
    foldSnapshot: FoldFeatureSnapshot? = null,
    density: Float = 1f
): AdaptiveLayoutInfo {
    val safeDensity = density.takeIf { it.isFinite() && it > 0f } ?: 1f

    val posture: FoldablePosture = when {
        foldSnapshot == null -> FoldablePosture.Normal
        foldSnapshot.axis == FoldAxis.HORIZONTAL && foldSnapshot.state == FoldHingeState.HALF_OPENED -> {
            val topDp = (foldSnapshot.topPx / safeDensity).dp
            val bottomDp = (foldSnapshot.bottomPx / safeDensity).dp
            val heightDp = (foldSnapshot.heightPx / safeDensity).dp
            FoldablePosture.Tabletop(
                hingeTopPx = foldSnapshot.topPx,
                hingeBottomPx = foldSnapshot.bottomPx,
                hingeTopDp = topDp,
                hingeBottomDp = bottomDp,
                hingeHeightDp = heightDp
            )
        }
        foldSnapshot.axis == FoldAxis.VERTICAL &&
            (foldSnapshot.state == FoldHingeState.HALF_OPENED || foldSnapshot.isSeparating) -> {
            val leftDp = (foldSnapshot.leftPx / safeDensity).dp
            val rightDp = (foldSnapshot.rightPx / safeDensity).dp
            val widthDp = (foldSnapshot.widthPx / safeDensity).dp
            FoldablePosture.Book(
                hingeLeftPx = foldSnapshot.leftPx,
                hingeRightPx = foldSnapshot.rightPx,
                hingeLeftDp = leftDp,
                hingeRightDp = rightDp,
                hingeWidthDp = widthDp,
                isHalfOpened = foldSnapshot.state == FoldHingeState.HALF_OPENED
            )
        }
        else -> FoldablePosture.Normal
    }

    val navigationMode = if (widthSizeClass == WindowWidthSizeClass.Compact) {
        AdaptiveNavigationMode.BOTTOM_BAR_COMPACT
    } else {
        AdaptiveNavigationMode.NAVIGATION_RAIL
    }

    val useTwoPane = widthSizeClass != WindowWidthSizeClass.Compact &&
        posture !is FoldablePosture.Tabletop

    val gridColumns = if (widthSizeClass == WindowWidthSizeClass.Compact) 1 else 2

    return AdaptiveLayoutInfo(
        widthSizeClass = widthSizeClass,
        heightSizeClass = heightSizeClass,
        posture = posture,
        navigationMode = navigationMode,
        useTwoPaneListDetail = useTwoPane,
        gridColumns = gridColumns
    )
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
fun computeAdaptiveLayoutInfoFromDpSize(
    size: DpSize,
    foldSnapshot: FoldFeatureSnapshot? = null,
    density: Float = 1f
): AdaptiveLayoutInfo {
    val sizeClass = WindowSizeClass.calculateFromSize(size)
    return computeAdaptiveLayoutInfo(
        widthSizeClass = sizeClass.widthSizeClass,
        heightSizeClass = sizeClass.heightSizeClass,
        foldSnapshot = foldSnapshot,
        density = density
    )
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun rememberAdaptiveLayoutInfo(activity: Activity): AdaptiveLayoutInfo {
    val windowSizeClass = calculateWindowSizeClass(activity)
    val density = LocalDensity.current.density

    val layoutInfoFlow = remember(activity) {
        WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity)
    }
    val windowLayoutInfo by layoutInfoFlow.collectAsStateWithLifecycle(initialValue = null)

    val foldSnapshot = remember(windowLayoutInfo) {
        val foldingFeature = windowLayoutInfo?.displayFeatures
            ?.filterIsInstance<FoldingFeature>()
            ?.firstOrNull()

        foldingFeature?.toSnapshot()
    }

    return remember(windowSizeClass, foldSnapshot, density) {
        computeAdaptiveLayoutInfo(
            widthSizeClass = windowSizeClass.widthSizeClass,
            heightSizeClass = windowSizeClass.heightSizeClass,
            foldSnapshot = foldSnapshot,
            density = density
        )
    }
}

private fun FoldingFeature.toSnapshot(): FoldFeatureSnapshot {
    val rect = bounds
    val axis = if (orientation == FoldingFeature.Orientation.HORIZONTAL) {
        FoldAxis.HORIZONTAL
    } else {
        FoldAxis.VERTICAL
    }
    val hingeState = if (state == FoldingFeature.State.HALF_OPENED) {
        FoldHingeState.HALF_OPENED
    } else {
        FoldHingeState.FLAT
    }
    return FoldFeatureSnapshot(
        leftPx = rect.left,
        topPx = rect.top,
        rightPx = rect.right,
        bottomPx = rect.bottom,
        axis = axis,
        state = hingeState,
        isSeparating = isSeparating
    )
}
