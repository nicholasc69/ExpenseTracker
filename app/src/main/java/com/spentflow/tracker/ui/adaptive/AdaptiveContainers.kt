package com.spentflow.tracker.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Side-by-side master-detail layout for unfolded foldable displays (e.g. Galaxy Z Fold 8 7.6" 4:3 inner screen).
 *
 * When the device is in [FoldablePosture.Book] and the physical vertical hinge falls inside
 * the central 28%..72% of this container, the pane split snaps directly to the physical hinge
 * coordinates in window space (accounting for any leading NavigationRail offset) so interactive
 * cards and buttons never straddle the fold crease. Otherwise, it falls back to a proportional
 * split using [defaultListWeight] clamped to `0.32f..0.52f`.
 *
 * @param listPane Composable content rendered in the leading list/master pane.
 * @param detailPane Composable content rendered in the trailing detail pane.
 * @param modifier [Modifier] applied to the root two-pane [Row].
 * @param posture Current [FoldablePosture] used to detect vertical book-mode hinges.
 * @param defaultListWeight Fractional width weight for [listPane] when not snapping to a hinge crease.
 */
@Composable
fun HingeAwareTwoPaneLayout(
    listPane: @Composable () -> Unit,
    detailPane: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    posture: FoldablePosture = LocalAdaptiveLayoutInfo.current.posture,
    defaultListWeight: Float = 0.42f
) {
    val density = LocalDensity.current.density.coerceAtLeast(1f)
    var containerLeftPx by remember { mutableFloatStateOf(0f) }
    var containerWidthPx by remember { mutableIntStateOf(0) }

    val bookPosture = posture as? FoldablePosture.Book
    val localHingeLeftPx = if (bookPosture != null && containerWidthPx > 0) {
        bookPosture.hingeLeftPx - containerLeftPx
    } else {
        -1f
    }

    val snapToBookCrease = bookPosture != null &&
        containerWidthPx > 0 &&
        localHingeLeftPx >= containerWidthPx * 0.28f &&
        localHingeLeftPx <= containerWidthPx * 0.72f

    Row(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                containerLeftPx = coordinates.positionInWindow().x
                containerWidthPx = coordinates.size.width
            }
    ) {
        if (bookPosture != null && snapToBookCrease) {
            val leftWidthDp = (localHingeLeftPx / density).dp
            val creaseGutterDp = bookPosture.hingeWidthDp.coerceAtLeast(12.dp)

            Box(
                modifier = Modifier
                    .width(leftWidthDp)
                    .fillMaxHeight()
            ) {
                listPane()
            }

            Box(
                modifier = Modifier
                    .width(creaseGutterDp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                detailPane()
            }
        } else {
            val clampedListWeight = defaultListWeight.coerceIn(0.32f, 0.52f)
            Box(
                modifier = Modifier
                    .weight(clampedListWeight)
                    .fillMaxHeight()
            ) {
                listPane()
            }

            VerticalDivider(
                modifier = Modifier.fillMaxHeight(),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            Box(
                modifier = Modifier
                    .weight(1f - clampedListWeight)
                    .fillMaxHeight()
            ) {
                detailPane()
            }
        }
    }
}

/**
 * Vertical split layout for Flex / Tabletop Mode ([FoldablePosture.Tabletop]) on Galaxy Z Fold 8.
 *
 * Places visual preview content ([topMediaPane]) above the physical horizontal hinge and
 * interactive controls ([bottomControlsPane]) on the flat bottom half of the display,
 * translating window-space hinge bounds into container-local coordinates. Falls back to an
 * even 50/50 split when the measured crease lies outside the central 22%..78% of the container.
 *
 * @param topMediaPane Composable content shown in the upper half above the fold crease.
 * @param bottomControlsPane Composable interactive controls shown in the lower half below the fold crease.
 * @param modifier [Modifier] applied to the root [Column].
 * @param posture Active [FoldablePosture.Tabletop] containing the horizontal hinge coordinates and height.
 */
@Composable
fun TabletopSplitLayout(
    topMediaPane: @Composable () -> Unit,
    bottomControlsPane: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    posture: FoldablePosture.Tabletop
) {
    val density = LocalDensity.current.density.coerceAtLeast(1f)
    var containerTopPx by remember { mutableFloatStateOf(0f) }
    var containerHeightPx by remember { mutableIntStateOf(0) }

    val localHingeTopPx = posture.hingeTopPx - containerTopPx
    val useMeasuredCrease = containerHeightPx > 0 &&
        localHingeTopPx >= containerHeightPx * 0.22f &&
        localHingeTopPx <= containerHeightPx * 0.78f

    Column(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                containerTopPx = coordinates.positionInWindow().y
                containerHeightPx = coordinates.size.height
            }
    ) {
        if (useMeasuredCrease) {
            val topHeightDp = (localHingeTopPx / density).dp
            val creaseGutterDp = posture.hingeHeightDp.coerceAtLeast(12.dp)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topHeightDp)
            ) {
                topMediaPane()
            }

            Spacer(modifier = Modifier.height(creaseGutterDp / 2))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(creaseGutterDp / 2))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                bottomControlsPane()
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.5f)
            ) {
                topMediaPane()
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.5f)
            ) {
                bottomControlsPane()
            }
        }
    }
}

/**
 * Constrains standalone form screens to a comfortable max width ([maxWidth]) centered within
 * expanded foldable viewports so text fields do not stretch edge-to-edge across ~975dp.
 *
 * @param modifier [Modifier] applied to the outer centering [Box].
 * @param maxWidth Maximum width allowed for the inner form container (defaults to `840.dp`).
 * @param content Composable form screen content to render inside the constrained container.
 */
@Composable
fun AdaptiveFormContainer(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 840.dp,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxSize()
        ) {
            content()
        }
    }
}
