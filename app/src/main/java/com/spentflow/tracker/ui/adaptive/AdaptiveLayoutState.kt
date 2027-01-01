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
    /** Compact 5-tab bottom navigation bar with Settings accessible from screen headers. */
    BOTTOM_BAR_COMPACT,

    /** Persistent 6-destination vertical navigation rail along the leading edge. */
    NAVIGATION_RAIL
}

/**
 * Physical orientation of a foldable display's hinge or fold line.
 */
enum class FoldAxis {
    /** Fold runs horizontally across the display (top/bottom halves, e.g. Tabletop posture). */
    HORIZONTAL,

    /** Fold runs vertically down the display (left/right halves, e.g. Book posture). */
    VERTICAL
}

/**
 * Physical hinge angle classification for a foldable device.
 */
enum class FoldHingeState {
    /** Display is fully unfolded and flat (180 degrees). */
    FLAT,

    /** Display is partially folded at an intermediate angle (e.g. ~90-135 degrees). */
    HALF_OPENED
}

/**
 * Pure Kotlin snapshot of a [FoldingFeature] in Activity window coordinates so posture math
 * can be deterministically unit-tested on the JVM without Android framework Rect mocks.
 *
 * @property leftPx Left edge of the folding feature in window pixels.
 * @property topPx Top edge of the folding feature in window pixels.
 * @property rightPx Right edge of the folding feature in window pixels.
 * @property bottomPx Bottom edge of the folding feature in window pixels.
 * @property axis Orientation of the fold ([FoldAxis.HORIZONTAL] or [FoldAxis.VERTICAL]).
 * @property state Physical hinge state ([FoldHingeState.FLAT] or [FoldHingeState.HALF_OPENED]).
 * @property isSeparating Whether the folding feature physically separates the display into two logical areas.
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
    /** Non-negative width of the folding feature in pixels. */
    val widthPx: Int get() = (rightPx - leftPx).coerceAtLeast(0)

    /** Non-negative height of the folding feature in pixels. */
    val heightPx: Int get() = (bottomPx - topPx).coerceAtLeast(0)
}

/**
 * Semantic foldable physical posture derived from Jetpack WindowManager's [FoldingFeature].
 */
@Immutable
sealed interface FoldablePosture {
    /** Standard flat or non-foldable display posture with no active separating hinge. */
    data object Normal : FoldablePosture

    /**
     * Device is half-opened horizontally on a flat surface (Flex / Tabletop Mode).
     * Bounds are expressed in both Activity window pixels and Dp.
     *
     * @property hingeTopPx Top coordinate of the horizontal hinge in Activity window pixels.
     * @property hingeBottomPx Bottom coordinate of the horizontal hinge in Activity window pixels.
     * @property hingeTopDp Top coordinate of the horizontal hinge in [Dp].
     * @property hingeBottomDp Bottom coordinate of the horizontal hinge in [Dp].
     * @property hingeHeightDp Vertical thickness of the horizontal hinge in [Dp].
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
     *
     * @property hingeLeftPx Left coordinate of the vertical hinge in Activity window pixels.
     * @property hingeRightPx Right coordinate of the vertical hinge in Activity window pixels.
     * @property hingeLeftDp Left coordinate of the vertical hinge in [Dp].
     * @property hingeRightDp Right coordinate of the vertical hinge in [Dp].
     * @property hingeWidthDp Horizontal thickness of the vertical hinge in [Dp].
     * @property isHalfOpened `true` when the hinge is physically half-opened, `false` when flat but separating.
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
 *
 * @property widthSizeClass Material 3 [WindowWidthSizeClass] for the current Activity window.
 * @property heightSizeClass Material 3 [WindowHeightSizeClass] for the current Activity window.
 * @property posture Derived [FoldablePosture] for hinge-aware layout adaptation.
 * @property navigationMode Navigation chrome style ([AdaptiveNavigationMode]) for the current width class.
 * @property useTwoPaneListDetail Whether list/detail screens should render side-by-side two-pane layouts.
 * @property gridColumns Recommended number of content columns for card grids (`1` on compact, `2` on wider displays).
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
    /** `true` when the window width falls in [WindowWidthSizeClass.Compact]. */
    val isCompactWidth: Boolean
        get() = widthSizeClass == WindowWidthSizeClass.Compact

    /** `true` when the window width falls in [WindowWidthSizeClass.Medium] (e.g. unfolded Z Fold portrait). */
    val isMediumWidth: Boolean
        get() = widthSizeClass == WindowWidthSizeClass.Medium

    /** `true` when the window width falls in [WindowWidthSizeClass.Expanded]. */
    val isExpandedWidth: Boolean
        get() = widthSizeClass == WindowWidthSizeClass.Expanded

    /** `true` when the window height falls in [WindowHeightSizeClass.Compact] (< 480dp, e.g. phone in landscape). */
    val isCompactHeight: Boolean
        get() = heightSizeClass == WindowHeightSizeClass.Compact

    /** `true` for wide, short viewports typical of a standard non-foldable phone rotated to landscape. */
    val isPhoneLandscape: Boolean
        get() = !isCompactWidth && isCompactHeight && !isTabletop

    /** `true` when the device is currently in [FoldablePosture.Tabletop] posture. */
    val isTabletop: Boolean
        get() = posture is FoldablePosture.Tabletop

    /** `true` when the device is currently in [FoldablePosture.Book] posture. */
    val isBook: Boolean
        get() = posture is FoldablePosture.Book

    /**
     * `true` for a flat unfolded portrait display (`Medium` width, neither `Book` nor `Tabletop`),
     * where single-pane 2-column card grids and full-width charts work better than narrow side-by-side panes.
     */
    val isUnfoldedPortrait: Boolean
        get() = isMediumWidth && !isBook && !isTabletop

    /**
     * `true` when there is enough horizontal width (or a separating vertical Book hinge) to place
     * multi-column dashboards, side-by-side analytics charts, or two-column settings side-by-side.
     */
    val useSideBySideColumns: Boolean
        get() = (isExpandedWidth || isBook) && !isTabletop
}

/**
 * CompositionLocal providing the current [AdaptiveLayoutInfo] down the Compose hierarchy.
 * Defaults to a compact, normal-posture [AdaptiveLayoutInfo] for previews and tests.
 */
val LocalAdaptiveLayoutInfo = compositionLocalOf { AdaptiveLayoutInfo() }

/**
 * Pure computation of [AdaptiveLayoutInfo] from [WindowSizeClass], optional [FoldFeatureSnapshot], and display density.
 *
 * Breakpoint mapping on Samsung Galaxy Z Fold 8:
 * - Cover screen (5.5" 16:10, 1248x1972 px -> ~412x652dp): `Compact` -> 5-tab bottom bar, single pane, 1 column.
 * - Inner screen portrait flat (7.6" 4:3, 1848x2448 px -> ~736x975dp): `Medium` -> 6-item rail, single-pane 2-column adaptive grids, full-width charts.
 * - Inner screen landscape (7.6" 4:3, 2448x1848 px -> ~975x736dp): `Expanded` -> 6-item rail, two-pane list-detail, side-by-side columns.
 * - Book posture (`HALF_OPENED` / separating `VERTICAL` hinge): 6-item rail, hinge-snapped two-pane list-detail.
 * - Flex / Tabletop (`HALF_OPENED` + `HORIZONTAL`): `FoldablePosture.Tabletop`, disables horizontal list-detail split.
 *
 * @param widthSizeClass Current horizontal window size class.
 * @param heightSizeClass Current vertical window size class.
 * @param foldSnapshot Optional snapshot of the active [FoldingFeature], or `null` if none is reported.
 * @param density Display pixel density (`px / dp`) used to convert hinge bounds to [Dp]. Non-positive or non-finite values default to `1f`.
 * @return Computed [AdaptiveLayoutInfo] describing posture, chrome mode, two-pane eligibility, and grid columns.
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

    val useTwoPane = (widthSizeClass == WindowWidthSizeClass.Expanded || posture is FoldablePosture.Book) &&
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

/**
 * Convenience overload that derives a [WindowSizeClass] from a raw [DpSize] and computes
 * the corresponding [AdaptiveLayoutInfo]. Primarily useful for unit tests and previews.
 *
 * @param size Viewport dimensions in [DpSize].
 * @param foldSnapshot Optional snapshot of the active [FoldingFeature].
 * @param density Display pixel density (`px / dp`) used to convert hinge bounds to [Dp].
 * @return Computed [AdaptiveLayoutInfo] for the given [size] and posture.
 */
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

/**
 * Observes [activity] window size classes and Jetpack WindowManager [FoldingFeature] updates,
 * returning a remembered [AdaptiveLayoutInfo] that recomposes on resize, rotation, or fold transitions.
 *
 * @param activity Host [Activity] whose window metrics and layout features are observed.
 * @return Live [AdaptiveLayoutInfo] for [activity].
 */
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

/**
 * Converts an Android Jetpack WindowManager [FoldingFeature] into a platform-independent [FoldFeatureSnapshot].
 */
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
