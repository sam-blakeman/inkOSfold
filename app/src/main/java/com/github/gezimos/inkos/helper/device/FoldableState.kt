package com.github.gezimos.inkos.helper.device

import android.app.Activity
import android.content.Context
import android.graphics.Rect
import androidx.compose.runtime.compositionLocalOf
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo
import androidx.window.layout.WindowMetricsCalculator

/**
 * High-level hardware posture for foldable devices (e.g. Honor Magic V6)
 * as well as standard phones and tablets.
 */
enum class FoldPosture {
    /** Compact / cover display (e.g. Magic V6 6.52" 20:9 screen — single-pane / pocket mode). */
    FOLDED,

    /** Expanded inner display laid flat (e.g. Magic V6 7.95" ~9.75:9 canvas). */
    UNFOLDED_FLAT,

    /** Half-opened with a horizontal hinge (clamshell / tabletop / desk clock mode). */
    HALF_OPENED_TABLETOP,

    /** Half-opened with a vertical hinge (open-book mode). */
    HALF_OPENED_BOOK
}

/**
 * Physical crease / hinge rectangle converted into dp coordinates relative to the current window.
 */
data class HingeBounds(
    val leftDp: Float,
    val topDp: Float,
    val rightDp: Float,
    val bottomDp: Float,
    val isVertical: Boolean,
    val isSeparating: Boolean
) {
    val widthDp: Float get() = (rightDp - leftDp).coerceAtLeast(0f)
    val heightDp: Float get() = (bottomDp - topDp).coerceAtLeast(0f)
    val centerXDp: Float get() = (leftDp + rightDp) / 2f
    val centerYDp: Float get() = (topDp + bottomDp) / 2f
}

/**
 * Reactive snapshot of the current display geometry and foldable posture.
 */
data class FoldableUiState(
    val posture: FoldPosture = FoldPosture.FOLDED,
    val widthDp: Int = 0,
    val heightDp: Int = 0,
    val isExpandedWidth: Boolean = false,
    val isLargeScreen: Boolean = false,
    val hingeBounds: HingeBounds? = null
) {
    val isFolded: Boolean get() = posture == FoldPosture.FOLDED
    val isUnfolded: Boolean get() = posture != FoldPosture.FOLDED
    val isTabletop: Boolean get() = posture == FoldPosture.HALF_OPENED_TABLETOP
    val isBookMode: Boolean get() = posture == FoldPosture.HALF_OPENED_BOOK
    val supportsDualPane: Boolean get() = isLargeScreen || posture == FoldPosture.HALF_OPENED_BOOK
}

val LocalFoldableState = compositionLocalOf { FoldableUiState() }

object FoldableStateResolver {

    const val EXPANDED_WIDTH_DP = 600

    enum class RawFoldState {
        NONE,
        FLAT,
        HALF_OPENED
    }

    enum class RawFoldOrientation {
        NONE,
        HORIZONTAL,
        VERTICAL
    }

    /**
     * Pure posture classification helper (unit-testable without Android framework).
     */
    fun classifyPosture(
        widthDp: Int,
        heightDp: Int,
        foldState: RawFoldState = RawFoldState.NONE,
        foldOrientation: RawFoldOrientation = RawFoldOrientation.NONE
    ): FoldPosture {
        if (foldState == RawFoldState.HALF_OPENED) {
            return when (foldOrientation) {
                RawFoldOrientation.HORIZONTAL -> FoldPosture.HALF_OPENED_TABLETOP
                RawFoldOrientation.VERTICAL -> FoldPosture.HALF_OPENED_BOOK
                RawFoldOrientation.NONE -> {
                    if (widthDp >= heightDp) FoldPosture.HALF_OPENED_BOOK
                    else FoldPosture.HALF_OPENED_TABLETOP
                }
            }
        }

        val smallestDp = minOf(widthDp, heightDp)
        if (foldState == RawFoldState.FLAT || smallestDp >= EXPANDED_WIDTH_DP) {
            return FoldPosture.UNFOLDED_FLAT
        }

        return FoldPosture.FOLDED
    }

    fun buildState(
        widthDp: Int,
        heightDp: Int,
        foldState: RawFoldState = RawFoldState.NONE,
        foldOrientation: RawFoldOrientation = RawFoldOrientation.NONE,
        hingeBounds: HingeBounds? = null
    ): FoldableUiState {
        val safeW = widthDp.coerceAtLeast(0)
        val safeH = heightDp.coerceAtLeast(0)
        val smallestDp = minOf(safeW, safeH)
        val posture = classifyPosture(safeW, safeH, foldState, foldOrientation)
        return FoldableUiState(
            posture = posture,
            widthDp = safeW,
            heightDp = safeH,
            isExpandedWidth = safeW >= EXPANDED_WIDTH_DP,
            isLargeScreen = smallestDp >= EXPANDED_WIDTH_DP,
            hingeBounds = hingeBounds
        )
    }

    /**
     * Computes [FoldableUiState] from the current [Activity] window metrics and optional
     * Jetpack WindowManager [WindowLayoutInfo].
     */
    fun resolve(activity: Activity, layoutInfo: WindowLayoutInfo? = null): FoldableUiState {
        val metrics = WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(activity)
        val bounds: Rect = metrics.bounds
        val density = activity.resources.displayMetrics.density.coerceAtLeast(0.5f)
        val widthDp = (bounds.width() / density).toInt()
        val heightDp = (bounds.height() / density).toInt()

        val foldingFeature = layoutInfo?.displayFeatures
            ?.filterIsInstance<FoldingFeature>()
            ?.firstOrNull()

        val rawState = when (foldingFeature?.state) {
            FoldingFeature.State.FLAT -> RawFoldState.FLAT
            FoldingFeature.State.HALF_OPENED -> RawFoldState.HALF_OPENED
            else -> RawFoldState.NONE
        }

        val rawOrientation = when (foldingFeature?.orientation) {
            FoldingFeature.Orientation.HORIZONTAL -> RawFoldOrientation.HORIZONTAL
            FoldingFeature.Orientation.VERTICAL -> RawFoldOrientation.VERTICAL
            else -> RawFoldOrientation.NONE
        }

        val hinge = foldingFeature?.let { feature ->
            val r = feature.bounds
            HingeBounds(
                leftDp = r.left / density,
                topDp = r.top / density,
                rightDp = r.right / density,
                bottomDp = r.bottom / density,
                isVertical = feature.orientation == FoldingFeature.Orientation.VERTICAL,
                isSeparating = feature.isSeparating
            )
        }

        return buildState(
            widthDp = widthDp,
            heightDp = heightDp,
            foldState = rawState,
            foldOrientation = rawOrientation,
            hingeBounds = hinge
        )
    }

    /**
     * Fallback resolver for non-Activity contexts (e.g. ViewModel initialization).
     */
    fun resolveFromContext(context: Context): FoldableUiState {
        val dm = context.resources.displayMetrics
        val density = dm.density.coerceAtLeast(0.5f)
        val widthDp = (dm.widthPixels / density).toInt()
        val heightDp = (dm.heightPixels / density).toInt()
        return buildState(widthDp = widthDp, heightDp = heightDp)
    }
}
