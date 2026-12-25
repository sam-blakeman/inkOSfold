package com.github.gezimos.inkos.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.gezimos.inkos.data.Constants
import com.github.gezimos.inkos.helper.CalendarEventsHelper
import com.github.gezimos.inkos.helper.device.FoldableUiState
import com.github.gezimos.inkos.helper.utils.VibrationHelper
import com.github.gezimos.inkos.services.NotificationManager
import com.github.gezimos.inkos.style.Theme
import com.github.gezimos.inkos.style.rememberScreenScale
import com.github.gezimos.inkos.style.scaled
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HomeLayoutVariant {
    STANDARD,
    PDA_DASHBOARD,
    BOOK_SPREAD,
    TABLETOP_CLAMSHELL
}

/**
 * Pure decision helper determining which home layout to render based on hardware posture
 * and user foldable preferences.
 */
fun resolveHomeLayoutVariant(
    foldableState: FoldableUiState,
    innerHomeLayoutMode: Int,
    tabletopClamshellEnabled: Boolean,
    isPreview: Boolean,
    showEditMode: Boolean
): HomeLayoutVariant {
    if (isPreview || showEditMode) return HomeLayoutVariant.STANDARD
    if (foldableState.isTabletop && tabletopClamshellEnabled) {
        return HomeLayoutVariant.TABLETOP_CLAMSHELL
    }
    if (foldableState.supportsDualPane) {
        return when (Constants.InnerHomeLayoutMode.fromId(innerHomeLayoutMode)) {
            Constants.InnerHomeLayoutMode.PdaDashboard -> HomeLayoutVariant.PDA_DASHBOARD
            Constants.InnerHomeLayoutMode.BookSpread -> HomeLayoutVariant.BOOK_SPREAD
            Constants.InnerHomeLayoutMode.Standard -> HomeLayoutVariant.STANDARD
        }
    }
    return HomeLayoutVariant.STANDARD
}

/**
 * Computes left/right pane weights and hinge gutter width in dp, keeping content clear of the crease.
 */
internal fun computeVerticalSplitMetrics(foldableState: FoldableUiState): Triple<Float, Float, Dp> {
    val hinge = foldableState.hingeBounds
    if (hinge != null && hinge.isVertical && foldableState.widthDp > 0) {
        val leftWeight = (hinge.leftDp / foldableState.widthDp.toFloat()).coerceIn(0.42f, 0.58f)
        val rightWeight = (1f - leftWeight).coerceAtLeast(0.42f)
        val gutterDp = hinge.widthDp.dp.coerceAtLeast(16.dp)
        return Triple(leftWeight, rightWeight, gutterDp)
    }
    return Triple(0.5f, 0.5f, 16.dp)
}

/**
 * Optional 90s Pager status strip & bottom soft-key bar for the folded cover display.
 */
@Composable
internal fun RetroPagerCoverTopBar(
    state: HomeUiRenderState,
    callbacks: HomeUiCallbacks,
    modifier: Modifier = Modifier
) {
    val textColor = Theme.colors.text
    val batLabel = state.batteryText.ifBlank { "--%" }
    val msgCount = state.notificationCount.coerceAtLeast(state.notifications.size)
    val monoFont = rememberRetroFont(state)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PAGER",
                color = textColor.copy(alpha = 0.78f),
                fontSize = 11.sp,
                fontFamily = monoFont,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MSG:$msgCount",
                    color = textColor.copy(alpha = if (msgCount > 0) 0.95f else 0.6f),
                    fontSize = 11.sp,
                    fontFamily = monoFont,
                    modifier = Modifier.clickable {
                        try { VibrationHelper.trigger(VibrationHelper.Effect.CLICK) } catch (_: Exception) {}
                        callbacks.onOpenInbox()
                    }
                )
                Text(
                    text = if (state.isCharging) "CHG:$batLabel" else "BAT:$batLabel",
                    color = textColor.copy(alpha = 0.78f),
                    fontSize = 11.sp,
                    fontFamily = monoFont,
                    modifier = Modifier.clickable {
                        try { VibrationHelper.trigger(VibrationHelper.Effect.CLICK) } catch (_: Exception) {}
                        callbacks.onOpenHub()
                    }
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = textColor.copy(alpha = 0.35f))
    }
}

@Composable
internal fun RetroPagerCoverBottomBar(
    state: HomeUiRenderState,
    callbacks: HomeUiCallbacks,
    modifier: Modifier = Modifier
) {
    val textColor = Theme.colors.text
    val monoFont = rememberRetroFont(state)
    val msgCount = state.notificationCount.coerceAtLeast(state.notifications.size)

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = textColor.copy(alpha = 0.35f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RetroSoftKey(label = "APPS", fontFamily = monoFont, color = textColor) {
                callbacks.onOpenAppDrawer()
            }
            RetroSoftKey(
                label = if (msgCount > 0) "INBOX($msgCount)" else "INBOX",
                fontFamily = monoFont,
                color = textColor
            ) {
                callbacks.onOpenInbox()
            }
            RetroSoftKey(label = "HUB", fontFamily = monoFont, color = textColor) {
                callbacks.onOpenHub()
            }
            RetroSoftKey(label = "RECENT", fontFamily = monoFont, color = textColor) {
                callbacks.onOpenRecents()
            }
        }
    }
}

@Composable
private fun RetroSoftKey(
    label: String,
    fontFamily: FontFamily,
    color: Color,
    bordered: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val boxMod = if (bordered) {
        modifier
            .border(1.dp, color.copy(alpha = 0.55f), RectangleShape)
            .clickable {
                try { VibrationHelper.trigger(VibrationHelper.Effect.CLICK) } catch (_: Exception) {}
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 8.dp)
    } else {
        modifier
            .clickable {
                try { VibrationHelper.trigger(VibrationHelper.Effect.CLICK) } catch (_: Exception) {}
                onClick()
            }
            .padding(horizontal = 4.dp, vertical = 4.dp)
    }
    Box(modifier = boxMod, contentAlignment = Alignment.Center) {
        Text(
            text = if (bordered) label else "[$label]",
            color = color.copy(alpha = 0.85f),
            fontSize = 11.sp,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.8.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RetroPaneHeader(
    leftTitle: String,
    rightMeta: String? = null,
    fontFamily: FontFamily,
    onRightClick: (() -> Unit)? = null
) {
    val textColor = Theme.colors.text
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = leftTitle,
                color = textColor.copy(alpha = 0.78f),
                fontSize = 11.sp,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!rightMeta.isNullOrBlank()) {
                Text(
                    text = rightMeta,
                    color = textColor.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                    fontFamily = fontFamily,
                    letterSpacing = 0.8.sp,
                    modifier = if (onRightClick != null) {
                        Modifier.clickable {
                            try { VibrationHelper.trigger(VibrationHelper.Effect.CLICK) } catch (_: Exception) {}
                            onRightClick()
                        }
                    } else Modifier
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = textColor.copy(alpha = 0.35f))
    }
}

/**
 * Unfolded 90s PDA Two-Pane Workspace (Left: Clock + Launcher, Right: Live Agenda / Inbox / Telemetry).
 */
@Composable
internal fun PdaDashboardHomeContent(
    state: HomeUiRenderState,
    foldableState: FoldableUiState,
    callbacks: HomeUiCallbacks,
    selectedAppId: Int?,
    showDpadMode: Boolean,
    dpadActivatedAppId: Int?,
    onDpadActivatedHandled: (Int) -> Unit,
    onHomeAppsBoundsChanged: (Rect?) -> Unit,
    focusZone: FocusZone?,
    selectedMediaButton: Int?,
    topInsetPadding: Dp,
    bottomInsetPadding: Dp
) {
    val screenScale = rememberScreenScale()
    val monoFont = rememberRetroFont(state)
    val textColor = Theme.colors.text
    val (leftWeight, rightWeight, gutterDp) = remember(foldableState) {
        computeVerticalSplitMetrics(foldableState)
    }

    val outerPadH = 20.dp.scaled(screenScale)
    val topPad = maxOf(topInsetPadding, 16.dp)
    val bottomPad = maxOf(bottomInsetPadding, 16.dp)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = outerPadH,
                end = outerPadH,
                top = topPad,
                bottom = bottomPad
            )
    ) {
        // --- LEFT PANE: Clock, Date & Launcher Apps ---
        Column(
            modifier = Modifier
                .weight(leftWeight)
                .fillMaxHeight()
                .padding(end = gutterDp / 2),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (state.retroPdaChrome) {
                    val pageMeta = if (state.totalPages > 1) {
                        "P${state.currentPage + 1}/${state.totalPages}"
                    } else {
                        state.batteryText.ifBlank { "PDA" }
                    }
                    RetroPaneHeader(
                        leftTitle = "PDA // LAUNCHER",
                        rightMeta = pageMeta,
                        fontFamily = monoFont,
                        onRightClick = { callbacks.onOpenHub() }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                HomeHeader(
                    state = state,
                    onClockClick = callbacks.onClockClick,
                    onDateClick = callbacks.onDateClick,
                    onBatteryClick = callbacks.onBatteryClick,
                    onNotificationCountClick = callbacks.onNotificationCountClick,
                    modifier = Modifier.fillMaxWidth(),
                    isClockFocused = showDpadMode && focusZone == FocusZone.CLOCK,
                    isDateFocused = showDpadMode && focusZone == FocusZone.DATE,
                    showTextIslands = state.textIslands,
                    showEditMode = false
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                HomeAppsPager(
                    state = state,
                    callbacks = callbacks,
                    selectedAppId = selectedAppId,
                    showDpadMode = showDpadMode,
                    dpadActivatedAppId = dpadActivatedAppId,
                    onDpadActivatedHandled = onDpadActivatedHandled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coordinates ->
                            onHomeAppsBoundsChanged(coordinates.boundsInParent())
                        }
                )

                if (state.pageIndicatorVisible && state.totalPages > 1) {
                    PageIndicator(
                        currentPage = state.currentPage,
                        totalPages = state.totalPages,
                        color = textColor,
                        showTextIslands = state.textIslands,
                        textIslandsInverted = state.textIslandsInverted,
                        textIslandsShape = state.textIslandsShape,
                        dotSize = state.pageIndicatorDotSize.dp.scaled(screenScale),
                        dotSpacing = (state.pageIndicatorDotSize * 0.8f).dp.scaled(screenScale),
                        borderWidth = (state.pageIndicatorDotSize / 6f).dp.scaled(screenScale),
                        modifier = Modifier.align(
                            if (state.homeAlignment == 2) Alignment.CenterStart else Alignment.CenterEnd
                        )
                    )
                }
            }

            if (state.retroPdaChrome) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 1.dp, color = textColor.copy(alpha = 0.3f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        RetroSoftKey("APPS", monoFont, textColor) { callbacks.onOpenAppDrawer() }
                        RetroSoftKey("HUB", monoFont, textColor) { callbacks.onOpenHub() }
                        RetroSoftKey("RECENT", monoFont, textColor) { callbacks.onOpenRecents() }
                    }
                }
            }
        }

        // --- CENTER CREASE DIVIDER ---
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(
                    textColor.copy(alpha = if (state.retroPdaChrome) 0.30f else 0.14f)
                )
        )

        // --- RIGHT PANE: Live PDA Companion Panel ---
        Column(
            modifier = Modifier
                .weight(rightWeight)
                .fillMaxHeight()
                .padding(start = gutterDp / 2),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            val paneMode = Constants.PdaRightPaneMode.fromId(state.pdaRightPaneMode)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (paneMode) {
                    Constants.PdaRightPaneMode.AgendaAndInbox -> {
                        PdaAgendaSection(
                            state = state,
                            callbacks = callbacks,
                            monoFont = monoFont,
                            maxEvents = 4
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        PdaInboxSection(
                            state = state,
                            callbacks = callbacks,
                            monoFont = monoFont,
                            maxMessages = 5
                        )
                        PdaAppPairsStrip(monoFont = monoFont)
                    }
                    Constants.PdaRightPaneMode.PagerInbox -> {
                        PdaInboxSection(
                            state = state,
                            callbacks = callbacks,
                            monoFont = monoFont,
                            maxMessages = 10
                        )
                    }
                    Constants.PdaRightPaneMode.AgendaOnly -> {
                        PdaAgendaSection(
                            state = state,
                            callbacks = callbacks,
                            monoFont = monoFont,
                            maxEvents = 8
                        )
                    }
                    Constants.PdaRightPaneMode.SystemAndWidget -> {
                        PdaTelemetrySection(
                            state = state,
                            callbacks = callbacks,
                            monoFont = monoFont
                        )
                        PdaAppPairsStrip(monoFont = monoFont)
                        if (state.androidWidgetId != -1) {
                            Spacer(modifier = Modifier.height(6.dp))
                            HomeAndroidWidget(
                                widgetHeight = state.androidWidgetHeight.coerceAtLeast(160),
                                marginStart = 0,
                                marginEnd = 0,
                                hasWidget = true,
                                isEditMode = false,
                                onClick = callbacks.onBottomWidgetClick,
                                onHeightChange = callbacks.onAndroidWidgetHeightChange,
                                onMarginStartChange = callbacks.onAndroidWidgetMarginStartChange,
                                onMarginEndChange = callbacks.onAndroidWidgetMarginEndChange
                            )
                        } else if (state.quoteText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            QuoteBlock(
                                state = state,
                                onClick = callbacks.onBottomWidgetClick,
                                isFocused = false,
                                showTextIslands = state.textIslands,
                                showEditMode = false
                            )
                        }
                    }
                }
            }

            // Dock media controls cleanly at bottom of right pane when audio is active
            if (state.showMediaWidget && state.mediaInfo != null) {
                Spacer(modifier = Modifier.height(10.dp))
                HomeMediaWidget(
                    state = state,
                    callbacks = callbacks,
                    selectedButtonIndex = if (showDpadMode && focusZone == FocusZone.MEDIA_WIDGET) selectedMediaButton else null,
                    showTextIslands = state.textIslands,
                    textIslandsInverted = state.textIslandsInverted,
                    textIslandsShape = state.textIslandsShape,
                    showEditMode = false
                )
            }
        }
    }
}

/**
 * Unfolded Open-Book Two-Page Spread (Page N on Left | Page N+1 on Right across the crease).
 */
@Composable
internal fun BookSpreadHomeContent(
    state: HomeUiRenderState,
    foldableState: FoldableUiState,
    callbacks: HomeUiCallbacks,
    selectedAppId: Int?,
    showDpadMode: Boolean,
    dpadActivatedAppId: Int?,
    onDpadActivatedHandled: (Int) -> Unit,
    onHomeAppsBoundsChanged: (Rect?) -> Unit,
    focusZone: FocusZone?,
    selectedMediaButton: Int?,
    topInsetPadding: Dp,
    bottomInsetPadding: Dp
) {
    val screenScale = rememberScreenScale()
    val monoFont = rememberRetroFont(state)
    val textColor = Theme.colors.text
    val (leftWeight, rightWeight, gutterDp) = remember(foldableState) {
        computeVerticalSplitMetrics(foldableState)
    }

    val leftPage = state.currentPage.coerceIn(0, maxOf(state.totalPages - 1, 0))
    val hasRightPage = state.totalPages > 1
    val rightPage = if (hasRightPage) (leftPage + 1) % state.totalPages else -1

    val outerPadH = 20.dp.scaled(screenScale)
    val topPad = maxOf(topInsetPadding, 16.dp)
    val bottomPad = maxOf(bottomInsetPadding, 16.dp)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = outerPadH,
                end = outerPadH,
                top = topPad,
                bottom = bottomPad
            )
    ) {
        // Left page
        Column(
            modifier = Modifier
                .weight(leftWeight)
                .fillMaxHeight()
                .padding(end = gutterDp / 2),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (state.retroPdaChrome) {
                    RetroPaneHeader(
                        leftTitle = "PAGE ${leftPage + 1} / ${state.totalPages.coerceAtLeast(1)}",
                        rightMeta = state.batteryText.ifBlank { null },
                        fontFamily = monoFont,
                        onRightClick = { callbacks.onOpenHub() }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                HomeHeader(
                    state = state,
                    onClockClick = callbacks.onClockClick,
                    onDateClick = callbacks.onDateClick,
                    onBatteryClick = callbacks.onBatteryClick,
                    onNotificationCountClick = callbacks.onNotificationCountClick,
                    modifier = Modifier.fillMaxWidth(),
                    isClockFocused = showDpadMode && focusZone == FocusZone.CLOCK,
                    isDateFocused = showDpadMode && focusZone == FocusZone.DATE,
                    showTextIslands = state.textIslands,
                    showEditMode = false
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.CenterStart
            ) {
                HomeAppsPager(
                    state = state,
                    callbacks = callbacks,
                    selectedAppId = selectedAppId,
                    showDpadMode = showDpadMode,
                    dpadActivatedAppId = dpadActivatedAppId,
                    onDpadActivatedHandled = onDpadActivatedHandled,
                    pageIndexOverride = leftPage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { onHomeAppsBoundsChanged(it.boundsInParent()) }
                )
            }
        }

        // Center crease divider
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(textColor.copy(alpha = if (state.retroPdaChrome) 0.28f else 0.14f))
        )

        // Right page
        Column(
            modifier = Modifier
                .weight(rightWeight)
                .fillMaxHeight()
                .padding(start = gutterDp / 2),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (state.retroPdaChrome) {
                RetroPaneHeader(
                    leftTitle = if (hasRightPage) "PAGE ${rightPage + 1} / ${state.totalPages}" else "INBOX",
                    rightMeta = "MSG:${state.notificationCount.coerceAtLeast(state.notifications.size)}",
                    fontFamily = monoFont,
                    onRightClick = { callbacks.onOpenInbox() }
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.CenterStart
            ) {
                if (hasRightPage) {
                    HomeAppsPager(
                        state = state,
                        callbacks = callbacks,
                        selectedAppId = null,
                        showDpadMode = false,
                        dpadActivatedAppId = null,
                        onDpadActivatedHandled = {},
                        pageIndexOverride = rightPage,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    PdaInboxSection(
                        state = state,
                        callbacks = callbacks,
                        monoFont = monoFont,
                        maxMessages = 6
                    )
                }
            }

            if (state.showMediaWidget && state.mediaInfo != null) {
                HomeMediaWidget(
                    state = state,
                    callbacks = callbacks,
                    selectedButtonIndex = if (showDpadMode && focusZone == FocusZone.MEDIA_WIDGET) selectedMediaButton else null,
                    showTextIslands = state.textIslands,
                    textIslandsInverted = state.textIslandsInverted,
                    textIslandsShape = state.textIslandsShape,
                    showEditMode = false
                )
            }
        }
    }
}

/**
 * Half-Opened Horizontal Clamshell / Tabletop Mode (90s Psion Series 5mx / Desk Pager Display).
 * Top half = crisp clock + status + next event/message; Bottom half = tactile soft-keys + media deck or OLED dim.
 */
@Composable
internal fun TabletopClamshellHomeContent(
    state: HomeUiRenderState,
    foldableState: FoldableUiState,
    callbacks: HomeUiCallbacks,
    topInsetPadding: Dp,
    bottomInsetPadding: Dp
) {
    val textColor = Theme.colors.text
    val monoFont = rememberRetroFont(state)
    var dimBottomConsole by remember { mutableStateOf(false) }

    val hinge = foldableState.hingeBounds
    val topWeight = if (hinge != null && !hinge.isVertical && foldableState.heightDp > 0) {
        (hinge.topDp / foldableState.heightDp.toFloat()).coerceIn(0.42f, 0.58f)
    } else 0.5f
    val bottomWeight = (1f - topWeight).coerceAtLeast(0.42f)
    val creaseGap = if (hinge != null && !hinge.isVertical) hinge.heightDp.dp.coerceAtLeast(12.dp) else 12.dp

    val nextEvent = state.eventsList.firstOrNull()
    val latestNotif = remember(state.notifications) {
        state.notifications.entries.maxByOrNull { it.value.timestamp }
    }
    val msgCount = state.notificationCount.coerceAtLeast(state.notifications.size)

    Column(modifier = Modifier.fillMaxSize()) {
        // --- TOP HALF: Clamshell Desk Screen ---
        Column(
            modifier = Modifier
                .weight(topWeight)
                .fillMaxWidth()
                .padding(
                    start = 24.dp,
                    end = 24.dp,
                    top = maxOf(topInsetPadding, 16.dp),
                    bottom = creaseGap / 2
                ),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RetroPaneHeader(
                leftTitle = "CLAMSHELL // DESK",
                rightMeta = "${if (state.isCharging) "CHG " else "BAT "}${state.batteryText.ifBlank { "--%" }}  •  MSG $msgCount",
                fontFamily = monoFont,
                onRightClick = { callbacks.onOpenInbox() }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                HomeHeader(
                    state = state.copy(clockAlignment = 1, dateAlignment = 1),
                    onClockClick = callbacks.onClockClick,
                    onDateClick = callbacks.onDateClick,
                    onBatteryClick = callbacks.onBatteryClick,
                    onNotificationCountClick = callbacks.onNotificationCountClick,
                    modifier = Modifier.fillMaxWidth(),
                    isClockFocused = false,
                    isDateFocused = false,
                    showTextIslands = state.textIslands,
                    showEditMode = false
                )
            }

            // Single-line pager ticker for next event or incoming message
            val tickerText = when {
                latestNotif != null -> {
                    val sender = latestNotif.value.title?.takeIf { it.isNotBlank() }
                        ?: resolveAppName(LocalContext.current, latestNotif.key)
                    val body = latestNotif.value.text.orEmpty()
                    "MSG [$sender]: $body"
                }
                nextEvent != null -> {
                    val timeStr = formatEventTimeShort(nextEvent.beginTime, state.is24Hour)
                    "NEXT [$timeStr]: ${nextEvent.title}"
                }
                else -> "READY  •  TODAY ${state.totalUsageText}"
            }

            Text(
                text = tickerText,
                color = textColor.copy(alpha = 0.8f),
                fontSize = 13.sp,
                fontFamily = monoFont,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (latestNotif != null) callbacks.onOpenInbox()
                        else if (nextEvent != null) callbacks.onEventsEventClick(nextEvent)
                    }
                    .padding(vertical = 4.dp)
            )
        }

        // Physical hinge rule
        HorizontalDivider(thickness = 1.dp, color = textColor.copy(alpha = 0.35f))

        // --- BOTTOM HALF: Tactile Soft-Key Console (or OLED Blackout) ---
        if (dimBottomConsole) {
            Box(
                modifier = Modifier
                    .weight(bottomWeight)
                    .fillMaxWidth()
                    .background(Color.Black)
                    .clickable { dimBottomConsole = false }
                    .padding(bottom = bottomInsetPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "[ TAP TO WAKE CONSOLE ]",
                    color = Color.White.copy(alpha = 0.22f),
                    fontSize = 11.sp,
                    fontFamily = monoFont,
                    letterSpacing = 1.2.sp
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(bottomWeight)
                    .fillMaxWidth()
                    .padding(
                        start = 24.dp,
                        end = 24.dp,
                        top = creaseGap / 2 + 8.dp,
                        bottom = maxOf(bottomInsetPadding, 16.dp)
                    ),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                if (state.showMediaWidget && state.mediaInfo != null) {
                    HomeMediaWidget(
                        state = state,
                        callbacks = callbacks,
                        selectedButtonIndex = null,
                        showTextIslands = state.textIslands,
                        textIslandsInverted = state.textIslandsInverted,
                        textIslandsShape = state.textIslandsShape,
                        showEditMode = false
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RetroSoftKey(
                            label = "F1  APPS",
                            fontFamily = monoFont,
                            color = textColor,
                            bordered = true,
                            modifier = Modifier.weight(1f)
                        ) { callbacks.onOpenAppDrawer() }
                        RetroSoftKey(
                            label = "F2  INBOX ($msgCount)",
                            fontFamily = monoFont,
                            color = textColor,
                            bordered = true,
                            modifier = Modifier.weight(1f)
                        ) { callbacks.onOpenInbox() }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RetroSoftKey(
                            label = "F3  HUB",
                            fontFamily = monoFont,
                            color = textColor,
                            bordered = true,
                            modifier = Modifier.weight(1f)
                        ) { callbacks.onOpenHub() }
                        RetroSoftKey(
                            label = "F4  RECENTS",
                            fontFamily = monoFont,
                            color = textColor,
                            bordered = true,
                            modifier = Modifier.weight(1f)
                        ) { callbacks.onOpenRecents() }
                    }
                    RetroSoftKey(
                        label = "OLED NIGHT DIM",
                        fontFamily = monoFont,
                        color = textColor,
                        bordered = true,
                        modifier = Modifier.fillMaxWidth()
                    ) { dimBottomConsole = true }
                }
            }
        }
    }
}

@Composable
private fun PdaAgendaSection(
    state: HomeUiRenderState,
    callbacks: HomeUiCallbacks,
    monoFont: FontFamily,
    maxEvents: Int
) {
    val textColor = Theme.colors.text
    val events = state.eventsList.take(maxEvents)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        RetroPaneHeader(
            leftTitle = if (state.retroPdaChrome) "AGENDA // SCHEDULE" else "AGENDA",
            rightMeta = "CALENDAR",
            fontFamily = monoFont,
            onRightClick = { callbacks.onEventsCalendarClick() }
        )

        if (!state.hasCalendarPermission) {
            Text(
                text = "[ GRANT CALENDAR ACCESS ]",
                color = textColor.copy(alpha = 0.8f),
                fontSize = 13.sp,
                fontFamily = monoFont,
                modifier = Modifier
                    .clickable { callbacks.onEventsGrantPermissionClick() }
                    .padding(vertical = 6.dp)
            )
        } else if (events.isEmpty()) {
            Text(
                text = "No upcoming events",
                color = textColor.copy(alpha = 0.55f),
                fontSize = 13.sp,
                fontFamily = monoFont,
                modifier = Modifier
                    .clickable { callbacks.onEventsCalendarClick() }
                    .padding(vertical = 4.dp)
            )
        } else {
            events.forEach { event ->
                PdaEventRow(
                    event = event,
                    is24Hour = state.is24Hour,
                    fontFamily = monoFont,
                    textColor = textColor,
                    onClick = { callbacks.onEventsEventClick(event) }
                )
            }
        }
    }
}

@Composable
private fun PdaEventRow(
    event: CalendarEventsHelper.CalendarEvent,
    is24Hour: Boolean,
    fontFamily: FontFamily,
    textColor: Color,
    onClick: () -> Unit
) {
    val timeLabel = remember(event.beginTime, is24Hour) {
        formatEventTimeShort(event.beginTime, is24Hour)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                try { VibrationHelper.trigger(VibrationHelper.Effect.CLICK) } catch (_: Exception) {}
                onClick()
            }
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = timeLabel,
            color = textColor.copy(alpha = 0.65f),
            fontSize = 12.sp,
            fontFamily = fontFamily,
            maxLines = 1
        )
        Text(
            text = event.title.ifBlank { "(Untitled)" },
            color = textColor,
            fontSize = 13.sp,
            fontFamily = fontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PdaInboxSection(
    state: HomeUiRenderState,
    callbacks: HomeUiCallbacks,
    monoFont: FontFamily,
    maxMessages: Int
) {
    val context = LocalContext.current
    val textColor = Theme.colors.text
    val sortedEntries = remember(state.notifications) {
        state.notifications.entries
            .sortedByDescending { it.value.timestamp }
            .take(maxMessages)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        RetroPaneHeader(
            leftTitle = if (state.retroPdaChrome) "PAGER // INBOX" else "INBOX",
            rightMeta = "${state.notifications.size} ACTIVE",
            fontFamily = monoFont,
            onRightClick = { callbacks.onOpenInbox() }
        )

        if (sortedEntries.isEmpty()) {
            Text(
                text = "No pending messages",
                color = textColor.copy(alpha = 0.55f),
                fontSize = 13.sp,
                fontFamily = monoFont,
                modifier = Modifier
                    .clickable { callbacks.onOpenInbox() }
                    .padding(vertical = 4.dp)
            )
        } else {
            sortedEntries.forEach { (pkg, info) ->
                PdaNotificationRow(
                    appName = resolveAppName(context, pkg),
                    info = info,
                    fontFamily = monoFont,
                    textColor = textColor,
                    onClick = { callbacks.onOpenNotificationPackage(pkg) }
                )
            }
        }
    }
}

@Composable
private fun PdaNotificationRow(
    appName: String,
    info: NotificationManager.NotificationInfo,
    fontFamily: FontFamily,
    textColor: Color,
    onClick: () -> Unit
) {
    val header = buildString {
        append(appName.uppercase(Locale.getDefault()))
        if (info.count > 1) append(" (${info.count})")
    }
    val snippet = buildString {
        if (!info.title.isNullOrBlank() && !info.title.equals(appName, ignoreCase = true)) {
            append(info.title)
            if (!info.text.isNullOrBlank()) append(": ")
        }
        if (!info.text.isNullOrBlank()) append(info.text)
    }.ifBlank { "New notification" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                try { VibrationHelper.trigger(VibrationHelper.Effect.CLICK) } catch (_: Exception) {}
                onClick()
            }
            .padding(vertical = 3.dp)
    ) {
        Text(
            text = header,
            color = textColor.copy(alpha = 0.72f),
            fontSize = 11.sp,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = snippet,
            color = textColor,
            fontSize = 13.sp,
            fontFamily = fontFamily,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PdaAppPairsStrip(monoFont: FontFamily) {
    val context = LocalContext.current
    val textColor = Theme.colors.text
    val pairs = remember(com.github.gezimos.inkos.data.Prefs(context).pdaAppPairsJson) {
        com.github.gezimos.inkos.helper.AppPairsHelper.loadPairs(context)
    }
    if (pairs.isEmpty()) return

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        RetroPaneHeader(
            leftTitle = "SPLIT // APP PAIRS",
            rightMeta = "${pairs.size} READY",
            fontFamily = monoFont
        )
        pairs.forEach { pair ->
            RetroSoftKey(
                label = pair.label.uppercase(Locale.getDefault()),
                fontFamily = monoFont,
                color = textColor,
                bordered = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                com.github.gezimos.inkos.helper.AppPairsHelper.launchAppPair(context, pair)
            }
        }
    }
}

@Composable
private fun PdaTelemetrySection(
    state: HomeUiRenderState,
    callbacks: HomeUiCallbacks,
    monoFont: FontFamily
) {
    val textColor = Theme.colors.text
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        RetroPaneHeader(
            leftTitle = "SYSTEM // STATUS",
            rightMeta = "OPEN HUB",
            fontFamily = monoFont,
            onRightClick = { callbacks.onOpenHub() }
        )
        TelemetryLine("POWER", "${state.batteryText.ifBlank { "--%" }}${if (state.isCharging) " [CHG]" else ""}", monoFont, textColor)
        TelemetryLine("USAGE", state.totalUsageText, monoFont, textColor)
        TelemetryLine("INBOX", "${state.notificationCount.coerceAtLeast(state.notifications.size)} MSG", monoFont, textColor)
        TelemetryLine("AGENDA", "${state.eventsList.size} UPCOMING", monoFont, textColor)
    }
}

@Composable
private fun TelemetryLine(
    label: String,
    value: String,
    fontFamily: FontFamily,
    textColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = textColor.copy(alpha = 0.65f),
            fontSize = 12.sp,
            fontFamily = fontFamily
        )
        Text(
            text = value,
            color = textColor,
            fontSize = 13.sp,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun rememberRetroFont(state: HomeUiRenderState): FontFamily {
    val context = LocalContext.current
    val typeface = remember(state.notificationFont, state.notificationCustomFontPath) {
        try {
            state.notificationFont.getFont(context, state.notificationCustomFontPath)
        } catch (_: Exception) {
            null
        }
    }
    return remember(typeface) {
        typeface?.let { FontFamily(it) } ?: FontFamily.Monospace
    }
}

private fun resolveAppName(context: android.content.Context, packageName: String): String {
    return try {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    } catch (_: Exception) {
        packageName.substringAfterLast('.')
    }
}

private fun formatEventTimeShort(timeMs: Long, is24Hour: Boolean): String {
    val pattern = if (is24Hour) "EEE HH:mm" else "EEE h:mma"
    return try {
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timeMs))
    } catch (_: Exception) {
        ""
    }
}
