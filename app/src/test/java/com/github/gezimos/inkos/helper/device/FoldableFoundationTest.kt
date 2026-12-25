package com.github.gezimos.inkos.helper.device

import com.github.gezimos.inkos.MainViewModel
import com.github.gezimos.inkos.data.Constants
import com.github.gezimos.inkos.helper.AppPair
import com.github.gezimos.inkos.helper.AppPairsHelper
import com.github.gezimos.inkos.helper.WallpaperUtility
import com.github.gezimos.inkos.ui.compose.HomeLayoutVariant
import com.github.gezimos.inkos.ui.compose.computeVerticalSplitMetrics
import com.github.gezimos.inkos.ui.compose.resolveHomeLayoutVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldableFoundationTest {

    @Test
    fun honorMagicV6_coverScreen_isClassifiedAsFolded() {
        // 6.52" 2420x1080 @ ~2.75 density -> ~392x880 dp
        val state = FoldableStateResolver.buildState(
            widthDp = 392,
            heightDp = 880,
            foldState = FoldableStateResolver.RawFoldState.NONE,
            foldOrientation = FoldableStateResolver.RawFoldOrientation.NONE
        )

        assertEquals(FoldPosture.FOLDED, state.posture)
        assertTrue(state.isFolded)
        assertFalse(state.isUnfolded)
        assertFalse(state.isLargeScreen)
        assertFalse(state.supportsDualPane)
    }

    @Test
    fun honorMagicV6_innerScreenFlat_withoutFoldingFeature_isClassifiedAsUnfoldedFlat() {
        // 7.95" 2352x2172 @ ~2.75 density -> ~855x789 dp (some OEMs omit FoldingFeature when flat)
        val state = FoldableStateResolver.buildState(
            widthDp = 855,
            heightDp = 789,
            foldState = FoldableStateResolver.RawFoldState.NONE,
            foldOrientation = FoldableStateResolver.RawFoldOrientation.NONE
        )

        assertEquals(FoldPosture.UNFOLDED_FLAT, state.posture)
        assertTrue(state.isUnfolded)
        assertTrue(state.isLargeScreen)
        assertTrue(state.isExpandedWidth)
        assertTrue(state.supportsDualPane)
    }

    @Test
    fun honorMagicV6_halfOpenedHorizontal_isClassifiedAsTabletopClamshell() {
        val hinge = HingeBounds(
            leftDp = 0f,
            topDp = 390f,
            rightDp = 855f,
            bottomDp = 398f,
            isVertical = false,
            isSeparating = true
        )
        val state = FoldableStateResolver.buildState(
            widthDp = 855,
            heightDp = 789,
            foldState = FoldableStateResolver.RawFoldState.HALF_OPENED,
            foldOrientation = FoldableStateResolver.RawFoldOrientation.HORIZONTAL,
            hingeBounds = hinge
        )

        assertEquals(FoldPosture.HALF_OPENED_TABLETOP, state.posture)
        assertTrue(state.isTabletop)
        assertTrue(state.isUnfolded)
        assertEquals(394f, state.hingeBounds!!.centerYDp, 0.01f)
    }

    @Test
    fun honorMagicV6_halfOpenedVertical_isClassifiedAsBookMode() {
        val hinge = HingeBounds(
            leftDp = 424f,
            topDp = 0f,
            rightDp = 431f,
            bottomDp = 789f,
            isVertical = true,
            isSeparating = true
        )
        val state = FoldableStateResolver.buildState(
            widthDp = 855,
            heightDp = 789,
            foldState = FoldableStateResolver.RawFoldState.HALF_OPENED,
            foldOrientation = FoldableStateResolver.RawFoldOrientation.VERTICAL,
            hingeBounds = hinge
        )

        assertEquals(FoldPosture.HALF_OPENED_BOOK, state.posture)
        assertTrue(state.isBookMode)
        assertTrue(state.supportsDualPane)
    }

    @Test
    fun landscapeSlabPhone_isNotMisclassifiedAsLargeScreen() {
        // Standard phone rotated to landscape: 880x392 dp (smallest width < 600)
        val state = FoldableStateResolver.buildState(
            widthDp = 880,
            heightDp = 392,
            foldState = FoldableStateResolver.RawFoldState.NONE,
            foldOrientation = FoldableStateResolver.RawFoldOrientation.NONE
        )

        assertEquals(FoldPosture.FOLDED, state.posture)
        assertTrue(state.isExpandedWidth)
        assertFalse(state.isLargeScreen)
        assertFalse(state.supportsDualPane)
    }

    @Test
    fun yOffsetClamping_isNonDestructiveAcrossCoverAndInnerHeights() {
        val savedCoverOffset = 220

        // Tall cover screen (880dp): plenty of room
        val coverMax = MainViewModel.computeMaxHomeAppsYOffset(
            screenHeightDp = 880,
            bottomWidgetHeightDp = 120,
            bottomWidgetMarginDp = 32
        )
        assertEquals(288, coverMax)
        assertEquals(220, MainViewModel.effectiveHomeAppsYOffset(savedCoverOffset, coverMax))

        // Shorter landscape / split inner height (500dp): rendered offset clamps to max
        val shortMax = MainViewModel.computeMaxHomeAppsYOffset(
            screenHeightDp = 500,
            bottomWidgetHeightDp = 120,
            bottomWidgetMarginDp = 32
        )
        assertEquals(98, shortMax)
        assertEquals(98, MainViewModel.effectiveHomeAppsYOffset(savedCoverOffset, shortMax))

        // Returning to cover screen restores the full saved offset untouched
        assertEquals(220, MainViewModel.effectiveHomeAppsYOffset(savedCoverOffset, coverMax))
    }

    @Test
    fun resolveHomeLayoutVariant_selectsPdaBookTabletopAndStandardCorrectly() {
        val folded = FoldableStateResolver.buildState(widthDp = 392, heightDp = 880)
        val unfolded = FoldableStateResolver.buildState(widthDp = 855, heightDp = 789)
        val tabletop = FoldableStateResolver.buildState(
            widthDp = 855,
            heightDp = 789,
            foldState = FoldableStateResolver.RawFoldState.HALF_OPENED,
            foldOrientation = FoldableStateResolver.RawFoldOrientation.HORIZONTAL
        )

        // Cover screen stays standard (with optional Pager chrome)
        assertEquals(
            HomeLayoutVariant.STANDARD,
            resolveHomeLayoutVariant(folded, Constants.InnerHomeLayoutMode.PdaDashboard.id, true, false, false)
        )

        // Unfolded honors PDA Dashboard, Book Spread, or Standard
        assertEquals(
            HomeLayoutVariant.PDA_DASHBOARD,
            resolveHomeLayoutVariant(unfolded, Constants.InnerHomeLayoutMode.PdaDashboard.id, true, false, false)
        )
        assertEquals(
            HomeLayoutVariant.BOOK_SPREAD,
            resolveHomeLayoutVariant(unfolded, Constants.InnerHomeLayoutMode.BookSpread.id, true, false, false)
        )
        assertEquals(
            HomeLayoutVariant.STANDARD,
            resolveHomeLayoutVariant(unfolded, Constants.InnerHomeLayoutMode.Standard.id, true, false, false)
        )

        // Half-opened horizontal activates Clamshell Tabletop when enabled, falls back to PDA when disabled
        assertEquals(
            HomeLayoutVariant.TABLETOP_CLAMSHELL,
            resolveHomeLayoutVariant(tabletop, Constants.InnerHomeLayoutMode.PdaDashboard.id, true, false, false)
        )
        assertEquals(
            HomeLayoutVariant.PDA_DASHBOARD,
            resolveHomeLayoutVariant(tabletop, Constants.InnerHomeLayoutMode.PdaDashboard.id, false, false, false)
        )

        // Edit Mode & Previews always stay in STANDARD so cue bars & thumbnails behave consistently
        assertEquals(
            HomeLayoutVariant.STANDARD,
            resolveHomeLayoutVariant(unfolded, Constants.InnerHomeLayoutMode.PdaDashboard.id, true, false, true)
        )
    }

    @Test
    fun verticalSplitMetrics_respectsPhysicalHingeAndFallsBackToEvenSplit() {
        val noHinge = FoldableStateResolver.buildState(widthDp = 855, heightDp = 789)
        val (l1, r1, g1) = computeVerticalSplitMetrics(noHinge)
        assertEquals(0.5f, l1, 0.001f)
        assertEquals(0.5f, r1, 0.001f)
        assertEquals(16f, g1.value, 0.01f)

        val withHinge = FoldableStateResolver.buildState(
            widthDp = 800,
            heightDp = 780,
            foldState = FoldableStateResolver.RawFoldState.HALF_OPENED,
            foldOrientation = FoldableStateResolver.RawFoldOrientation.VERTICAL,
            hingeBounds = HingeBounds(388f, 0f, 412f, 780f, isVertical = true, isSeparating = true)
        )
        val (l2, r2, g2) = computeVerticalSplitMetrics(withHinge)
        assertEquals(0.485f, l2, 0.005f)
        assertEquals(0.515f, r2, 0.005f)
        assertEquals(24f, g2.value, 0.01f)
    }

    @Test
    fun foldableLayoutAndPaneEnums_resolveIdsAndFallbackSafely() {
        assertEquals(Constants.InnerHomeLayoutMode.PdaDashboard, Constants.InnerHomeLayoutMode.fromId(0))
        assertEquals(Constants.InnerHomeLayoutMode.BookSpread, Constants.InnerHomeLayoutMode.fromId(1))
        assertEquals(Constants.InnerHomeLayoutMode.Standard, Constants.InnerHomeLayoutMode.fromId(2))
        assertEquals(Constants.InnerHomeLayoutMode.PdaDashboard, Constants.InnerHomeLayoutMode.fromId(99))

        assertEquals(Constants.PdaRightPaneMode.AgendaAndInbox, Constants.PdaRightPaneMode.fromId(0))
        assertEquals(Constants.PdaRightPaneMode.PagerInbox, Constants.PdaRightPaneMode.fromId(1))
        assertEquals(Constants.PdaRightPaneMode.AgendaOnly, Constants.PdaRightPaneMode.fromId(2))
        assertEquals(Constants.PdaRightPaneMode.SystemAndWidget, Constants.PdaRightPaneMode.fromId(3))
        assertEquals(Constants.PdaRightPaneMode.AgendaAndInbox, Constants.PdaRightPaneMode.fromId(-1))
    }

    @Test
    fun appPairs_serializeAndParseRoundTripCleanly() {
        val pairs = listOf(
            AppPair("com.a|com.b", "Notes + Browser", "com.a", "com.b"),
            AppPair("com.c|com.d", "Calendar + Mail", "com.c", "com.d")
        )
        val json = AppPairsHelper.serializePairs(pairs)
        val parsed = AppPairsHelper.parsePairs(json)

        assertEquals(2, parsed.size)
        assertEquals("Notes + Browser", parsed[0].label)
        assertEquals("com.a", parsed[0].primaryPackage)
        assertEquals("com.b", parsed[0].secondaryPackage)
        assertEquals("Calendar + Mail", parsed[1].label)
        assertTrue(AppPairsHelper.parsePairs("not-json").isEmpty())
    }

    @Test
    fun wallpaperUtility_identifiesProceduralPatternIdsAccurately() {
        assertTrue(WallpaperUtility.isGeneratedPatternId(WallpaperUtility.GRID_RIGHT))
        assertTrue(WallpaperUtility.isGeneratedPatternId(WallpaperUtility.DOTS_CENTER))
        assertTrue(WallpaperUtility.isGeneratedPatternId(WallpaperUtility.SCATTER_RIGHT))
        assertFalse(WallpaperUtility.isGeneratedPatternId(0))
        assertFalse(WallpaperUtility.isGeneratedPatternId(-1)) // Solid White
        assertFalse(WallpaperUtility.isGeneratedPatternId(-2)) // Solid Black
    }
}
