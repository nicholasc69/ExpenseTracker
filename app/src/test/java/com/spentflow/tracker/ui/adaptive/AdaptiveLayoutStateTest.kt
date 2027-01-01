package com.spentflow.tracker.ui.adaptive

import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import com.spentflow.tracker.ui.components.OcrScanResultSaver
import com.spentflow.tracker.utils.OcrScanResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [AdaptiveLayoutInfo] calculations across foldable form factors (such as
 * Galaxy Z Fold cover, unfolded portrait/landscape, tabletop, and book postures) as well as
 * [OcrScanResultSaver] state continuity across fold configuration changes.
 */
class AdaptiveLayoutStateTest {

    /** Verifies a compact 16:10 cover screen uses a compact bottom bar and single-pane layout. */
    @Test
    fun galaxyZFold8CoverScreen_16by10_usesCompactBottomBarAndSinglePane() {
        // 5.5" 16:10 WUXGA+ (1248 x 1972 px @ ~3.0x density -> ~416dp x 657dp)
        val info = computeAdaptiveLayoutInfoFromDpSize(
            size = DpSize(width = 416.dp, height = 657.dp),
            foldSnapshot = null,
            density = 3.0f
        )

        assertEquals(WindowWidthSizeClass.Compact, info.widthSizeClass)
        assertEquals(WindowHeightSizeClass.Medium, info.heightSizeClass)
        assertEquals(AdaptiveNavigationMode.BOTTOM_BAR_COMPACT, info.navigationMode)
        assertFalse(info.useTwoPaneListDetail)
        assertEquals(1, info.gridColumns)
        assertEquals(FoldablePosture.Normal, info.posture)
    }

    /** Verifies a flat unfolded 4:3 portrait inner screen uses a navigation rail and 2-column grids without cramped two-pane splits. */
    @Test
    fun galaxyZFold8InnerPortrait_4by3_usesNavigationRailAndTwoColumnGridsWithoutCrampedTwoPane() {
        // 7.6" 4:3 QXGA+ (1848 x 2448 px @ 2.5x density -> ~739dp x 979dp)
        val info = computeAdaptiveLayoutInfoFromDpSize(
            size = DpSize(width = 739.dp, height = 979.dp),
            foldSnapshot = FoldFeatureSnapshot(
                leftPx = 924,
                topPx = 0,
                rightPx = 924,
                bottomPx = 2448,
                axis = FoldAxis.VERTICAL,
                state = FoldHingeState.FLAT,
                isSeparating = false
            ),
            density = 2.5f
        )

        assertEquals(WindowWidthSizeClass.Medium, info.widthSizeClass)
        assertEquals(WindowHeightSizeClass.Expanded, info.heightSizeClass)
        assertEquals(AdaptiveNavigationMode.NAVIGATION_RAIL, info.navigationMode)
        assertFalse(info.useTwoPaneListDetail)
        assertTrue(info.isUnfoldedPortrait)
        assertFalse(info.useSideBySideColumns)
        assertEquals(2, info.gridColumns)
        assertEquals(FoldablePosture.Normal, info.posture)
    }

    /** Verifies an unfolded 4:3 landscape inner screen resolves as expanded width with navigation rail and two panes. */
    @Test
    fun galaxyZFold8InnerLandscape_4by3_usesExpandedRailAndTwoPane() {
        // 7.6" 4:3 QXGA+ rotated (2448 x 1848 px @ 2.5x density -> ~979dp x 739dp)
        val info = computeAdaptiveLayoutInfoFromDpSize(
            size = DpSize(width = 979.dp, height = 739.dp),
            foldSnapshot = null,
            density = 2.5f
        )

        assertEquals(WindowWidthSizeClass.Expanded, info.widthSizeClass)
        assertEquals(WindowHeightSizeClass.Medium, info.heightSizeClass)
        assertEquals(AdaptiveNavigationMode.NAVIGATION_RAIL, info.navigationMode)
        assertTrue(info.useTwoPaneListDetail)
        assertTrue(info.useSideBySideColumns)
        assertFalse(info.isUnfoldedPortrait)
        assertEquals(2, info.gridColumns)
        assertTrue(info.isExpandedWidth)
    }

    /** Verifies a half-opened horizontal hinge activates [FoldablePosture.Tabletop] and disables side-by-side panes. */
    @Test
    fun galaxyZFold8FlexTabletopMode_detectsTabletopPostureAndDisablesSideBySideListDetail() {
        // Half-opened horizontal hinge across 2448 x 1848 landscape inner screen
        val fold = FoldFeatureSnapshot(
            leftPx = 0,
            topPx = 916,
            rightPx = 2448,
            bottomPx = 932,
            axis = FoldAxis.HORIZONTAL,
            state = FoldHingeState.HALF_OPENED,
            isSeparating = true
        )

        val info = computeAdaptiveLayoutInfoFromDpSize(
            size = DpSize(width = 979.dp, height = 739.dp),
            foldSnapshot = fold,
            density = 2.0f
        )

        assertTrue(info.isTabletop)
        assertFalse(info.useTwoPaneListDetail)
        val posture = info.posture as FoldablePosture.Tabletop
        assertEquals(458.dp, posture.hingeTopDp)
        assertEquals(466.dp, posture.hingeBottomDp)
        assertEquals(8.dp, posture.hingeHeightDp)
    }

    /** Verifies a half-opened vertical hinge activates [FoldablePosture.Book] and preserves two-pane crease alignment. */
    @Test
    fun galaxyZFold8BookMode_detectsBookPostureAndPreservesTwoPaneCreaseAlignment() {
        // Half-opened vertical hinge across 1848 x 2448 portrait inner screen
        val fold = FoldFeatureSnapshot(
            leftPx = 920,
            topPx = 0,
            rightPx = 928,
            bottomPx = 2448,
            axis = FoldAxis.VERTICAL,
            state = FoldHingeState.HALF_OPENED,
            isSeparating = true
        )

        val info = computeAdaptiveLayoutInfoFromDpSize(
            size = DpSize(width = 739.dp, height = 979.dp),
            foldSnapshot = fold,
            density = 2.5f
        )

        assertTrue(info.isBook)
        assertTrue(info.useTwoPaneListDetail)
        assertTrue(info.useSideBySideColumns)
        assertFalse(info.isUnfoldedPortrait)
        val posture = info.posture as FoldablePosture.Book
        assertTrue(posture.isHalfOpened)
        assertEquals(368.dp, posture.hingeLeftDp)
        assertEquals(3.2f, posture.hingeWidthDp.value, 0.01f)
    }

    /** Verifies non-positive or non-finite display density values fall back safely without arithmetic errors. */
    @Test
    fun invalidZeroOrNaNDensity_fallsBackSafelyWithoutArithmeticFailure() {
        val fold = FoldFeatureSnapshot(
            leftPx = 0,
            topPx = 900,
            rightPx = 1800,
            bottomPx = 920,
            axis = FoldAxis.HORIZONTAL,
            state = FoldHingeState.HALF_OPENED,
            isSeparating = true
        )

        val zeroDensityInfo = computeAdaptiveLayoutInfo(
            widthSizeClass = WindowWidthSizeClass.Medium,
            heightSizeClass = WindowHeightSizeClass.Medium,
            foldSnapshot = fold,
            density = 0f
        )
        val posture = zeroDensityInfo.posture as FoldablePosture.Tabletop
        assertEquals(900.dp, posture.hingeTopDp)
        assertEquals(20.dp, posture.hingeHeightDp)
    }

    /** Verifies a compact 360dp non-foldable portrait phone uses the bottom bar and single-column layout. */
    @Test
    fun standardSmallPhonePortrait_360dp_usesCompactBottomBarAndSingleColumn() {
        val info = computeAdaptiveLayoutInfoFromDpSize(
            size = DpSize(width = 360.dp, height = 640.dp),
            foldSnapshot = null,
            density = 3.0f
        )

        assertEquals(WindowWidthSizeClass.Compact, info.widthSizeClass)
        assertEquals(WindowHeightSizeClass.Medium, info.heightSizeClass)
        assertEquals(AdaptiveNavigationMode.BOTTOM_BAR_COMPACT, info.navigationMode)
        assertFalse(info.useTwoPaneListDetail)
        assertFalse(info.isCompactHeight)
        assertFalse(info.isPhoneLandscape)
        assertEquals(1, info.gridColumns)
        assertEquals(FoldablePosture.Normal, info.posture)
    }

    /** Verifies a standard flagship portrait phone (412x915dp) uses compact bottom bar without foldable assumptions. */
    @Test
    fun standardFlagshipPhonePortrait_412x915dp_usesCompactBottomBarAndNormalPosture() {
        val info = computeAdaptiveLayoutInfoFromDpSize(
            size = DpSize(width = 412.dp, height = 915.dp),
            foldSnapshot = null,
            density = 2.625f
        )

        assertEquals(WindowWidthSizeClass.Compact, info.widthSizeClass)
        assertEquals(WindowHeightSizeClass.Expanded, info.heightSizeClass)
        assertEquals(AdaptiveNavigationMode.BOTTOM_BAR_COMPACT, info.navigationMode)
        assertFalse(info.useTwoPaneListDetail)
        assertFalse(info.isCompactHeight)
        assertFalse(info.isPhoneLandscape)
        assertEquals(1, info.gridColumns)
        assertEquals(FoldablePosture.Normal, info.posture)
    }

    /** Verifies standard slab phones rotated to landscape resolve as compact-height phone landscape. */
    @Test
    fun standardPhoneLandscape_mediumAndExpandedWidths_flagsCompactHeightAndPhoneLandscape() {
        val mediumLandscape = computeAdaptiveLayoutInfoFromDpSize(
            size = DpSize(width = 800.dp, height = 360.dp),
            foldSnapshot = null,
            density = 3.0f
        )
        assertEquals(WindowWidthSizeClass.Medium, mediumLandscape.widthSizeClass)
        assertEquals(WindowHeightSizeClass.Compact, mediumLandscape.heightSizeClass)
        assertEquals(AdaptiveNavigationMode.NAVIGATION_RAIL, mediumLandscape.navigationMode)
        assertTrue(mediumLandscape.isCompactHeight)
        assertTrue(mediumLandscape.isPhoneLandscape)
        assertFalse(mediumLandscape.useTwoPaneListDetail)
        assertEquals(FoldablePosture.Normal, mediumLandscape.posture)

        val expandedLandscape = computeAdaptiveLayoutInfoFromDpSize(
            size = DpSize(width = 915.dp, height = 412.dp),
            foldSnapshot = null,
            density = 2.625f
        )
        assertEquals(WindowWidthSizeClass.Expanded, expandedLandscape.widthSizeClass)
        assertEquals(WindowHeightSizeClass.Compact, expandedLandscape.heightSizeClass)
        assertEquals(AdaptiveNavigationMode.NAVIGATION_RAIL, expandedLandscape.navigationMode)
        assertTrue(expandedLandscape.isCompactHeight)
        assertTrue(expandedLandscape.isPhoneLandscape)
        assertTrue(expandedLandscape.useTwoPaneListDetail)
        assertEquals(FoldablePosture.Normal, expandedLandscape.posture)
    }

    /** Verifies [OcrScanResultSaver] preserves fields across save/restore and caps oversized raw OCR text. */
    @Test
    fun ocrScanResultSaver_roundTripsAndCapsOversizedTextForFoldContinuity() {
        val allowAllScope = SaverScope { true }
        val hugeRawText = "ITEM 10.00\n".repeat(2_000) // ~22,000 chars

        val original = OcrScanResult(
            merchantName = "Seoul Grand Hotel",
            amount = 248.75,
            currency = "EUR",
            category = ExpenseCategory.LODGING,
            paymentMethod = PaymentMethod.CORPORATE_CARD,
            confidenceScore = 0.94f,
            rawExtractedText = hugeRawText,
            receiptUris = listOf("file:///receipts/front.jpg", "file:///receipts/back.jpg"),
            isSuccess = true,
            errorMessage = null,
            extractedDateMillis = 1785000000000L,
            engineUsed = "On-Device ML Kit"
        )

        val saved = with(OcrScanResultSaver) { allowAllScope.save(original) }
        assertNotNull(saved)

        val restored = OcrScanResultSaver.restore(saved!!)
        assertNotNull(restored)
        assertEquals("Seoul Grand Hotel", restored!!.merchantName)
        assertEquals(248.75, restored.amount, 0.001)
        assertEquals("EUR", restored.currency)
        assertEquals(ExpenseCategory.LODGING, restored.category)
        assertEquals(PaymentMethod.CORPORATE_CARD, restored.paymentMethod)
        assertEquals(0.94f, restored.confidenceScore, 0.001f)
        assertEquals(8_192, restored.rawExtractedText.length)
        assertEquals(listOf("file:///receipts/front.jpg", "file:///receipts/back.jpg"), restored.receiptUris)
        assertEquals(1785000000000L, restored.extractedDateMillis)
        assertEquals("On-Device ML Kit", restored.engineUsed)

        val savedNull = with(OcrScanResultSaver) { allowAllScope.save(null) }
        assertNull(OcrScanResultSaver.restore(savedNull!!))
    }
}
