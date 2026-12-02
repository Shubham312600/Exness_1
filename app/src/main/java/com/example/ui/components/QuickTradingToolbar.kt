package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalExnessColors
import kotlin.math.roundToInt

@Composable
fun TopLoadingProgressBar(
    isLoading: Boolean,
    progress: Int,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (progress.coerceIn(5, 100)) / 100f,
        animationSpec = tween(durationMillis = 180),
        label = "web_top_progress",
    )

    AnimatedVisibility(
        visible = isLoading && progress < 100,
        enter = fadeIn(tween(140)),
        exit = fadeOut(tween(260)),
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding(),
    ) {
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .testTag("top_loading_progress"),
            color = MaterialTheme.colorScheme.primary,
            trackColor = Color.Transparent,
        )
    }
}

@Composable
fun ConnectionStatusBanner(
    isOnline: Boolean,
    showReconnectedBanner: Boolean,
    modifier: Modifier = Modifier,
) {
    val exnessColors = LocalExnessColors.current
    val visible = !isOnline || showReconnectedBanner
    val isOfflineState = !isOnline

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 8.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(tween(200)),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(tween(200)),
        ) {
            Surface(
                color = if (isOfflineState) {
                    exnessColors.warningAmberContainer
                } else {
                    exnessColors.liveGreenContainer
                },
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isOfflineState) {
                        exnessColors.warningAmber.copy(alpha = 0.55f)
                    } else {
                        exnessColors.liveGreen.copy(alpha = 0.55f)
                    },
                ),
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("connection_status_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (isOfflineState) Icons.Rounded.WifiOff else Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = if (isOfflineState) exnessColors.warningAmber else exnessColors.liveGreen,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(
                            if (isOfflineState) {
                                R.string.status_offline_banner
                            } else {
                                R.string.status_reconnected_banner
                            },
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isOfflineState) exnessColors.warningAmber else exnessColors.liveGreen,
                    )
                }
            }
        }
    }
}

@Composable
fun QuickTradingToolbar(
    isExpanded: Boolean,
    isOnline: Boolean,
    canGoBack: Boolean,
    canGoForward: Boolean,
    desktopModeEnabled: Boolean,
    keepScreenAwake: Boolean,
    handleBias: Float,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onHandleBiasChange: (Float) -> Unit,
    onHandleBiasCommit: (Float) -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onHome: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onToggleKeepAwake: () -> Unit,
    onOpenControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val exnessColors = LocalExnessColors.current
    val density = LocalDensity.current
    val latestBias by rememberUpdatedState(handleBias)
    val latestOnBiasChange by rememberUpdatedState(onHandleBiasChange)
    val latestOnBiasCommit by rememberUpdatedState(onHandleBiasCommit)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val availableHeightPx = with(density) { maxHeight.toPx() }
        val handleHeightPx = with(density) { 64.dp.toPx() }
        val usableRangePx = (availableHeightPx - handleHeightPx).coerceAtLeast(1f)
        val clampedBias = handleBias.coerceIn(0.12f, 0.88f)
        val handleOffsetYPx = (usableRangePx * clampedBias).roundToInt()

        // Tap-outside scrim to collapse toolbar
        AnimatedVisibility(
            visible = isExpanded,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val scrimInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.24f))
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = onCollapse,
                    ),
            )
        }

        // Collapsed draggable edge handle
        AnimatedVisibility(
            visible = !isExpanded,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(tween(180)),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, handleOffsetYPx) },
        ) {
            val handleShape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
            Surface(
                color = exnessColors.glassSurface,
                shape = handleShape,
                border = BorderStroke(1.dp, exnessColors.goldHairline),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .width(48.dp)
                    .height(64.dp)
                    .clip(handleShape)
                    .pointerInput(usableRangePx) {
                        var dragBias = latestBias
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragBias = latestBias
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                dragBias = (dragBias + (dragAmount / usableRangePx)).coerceIn(0.12f, 0.88f)
                                latestOnBiasChange(dragBias)
                            },
                            onDragEnd = {
                                latestOnBiasCommit(dragBias)
                            },
                            onDragCancel = {
                                latestOnBiasCommit(dragBias)
                            },
                        )
                    }
                    .clickable(
                        role = Role.Button,
                        onClick = onExpand,
                    )
                    .testTag("toolbar_expand_handle"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 6.dp, end = 4.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (isOnline) exnessColors.liveGreen else MaterialTheme.colorScheme.error,
                            ),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.toolbar_toggle_expand),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        // Expanded floating obsidian-glass quick toolbar
        AnimatedVisibility(
            visible = isExpanded,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            ) + fadeIn(tween(180)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(180),
            ) + fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            Surface(
                color = exnessColors.glassSurface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, exnessColors.goldHairline),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .testTag("quick_trading_toolbar"),
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ToolbarActionButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.toolbar_back),
                        enabled = canGoBack,
                        active = false,
                        testTag = "toolbar_back_button",
                        onClick = onBack,
                    )
                    ToolbarActionButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(R.string.toolbar_forward),
                        enabled = canGoForward,
                        active = false,
                        testTag = "toolbar_forward_button",
                        onClick = onForward,
                    )
                    ToolbarActionButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.toolbar_reload),
                        enabled = true,
                        active = false,
                        testTag = "toolbar_reload_button",
                        onClick = onReload,
                    )
                    ToolbarActionButton(
                        icon = Icons.Rounded.Home,
                        contentDescription = stringResource(R.string.toolbar_home),
                        enabled = true,
                        active = false,
                        testTag = "toolbar_home_button",
                        onClick = onHome,
                    )

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .width(1.dp)
                            .height(26.dp)
                            .background(MaterialTheme.colorScheme.outline),
                    )

                    ToolbarActionButton(
                        icon = Icons.Rounded.DesktopWindows,
                        contentDescription = stringResource(R.string.toolbar_desktop_mode),
                        enabled = true,
                        active = desktopModeEnabled,
                        testTag = "toolbar_desktop_button",
                        onClick = onToggleDesktopMode,
                    )
                    ToolbarActionButton(
                        icon = Icons.Rounded.LightMode,
                        contentDescription = stringResource(R.string.toolbar_keep_awake),
                        enabled = true,
                        active = keepScreenAwake,
                        testTag = "toolbar_awake_button",
                        onClick = onToggleKeepAwake,
                    )
                    ToolbarActionButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.toolbar_controls),
                        enabled = true,
                        active = false,
                        testTag = "toolbar_controls_button",
                        onClick = onOpenControls,
                    )
                    ToolbarActionButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.toolbar_toggle_collapse),
                        enabled = true,
                        active = false,
                        testTag = "toolbar_collapse_button",
                        onClick = onCollapse,
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolbarActionButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val containerColor = when {
        active -> MaterialTheme.colorScheme.primaryContainer
        else -> Color.Transparent
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f)
        active -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val border = if (active) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    } else {
        null
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = border,
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
