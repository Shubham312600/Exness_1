package com.example.ui

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.AppLockScreen
import com.example.ui.components.ConnectionStatusBanner
import com.example.ui.components.ExnessWebView
import com.example.ui.components.OfflineRecoveryScreen
import com.example.ui.components.QuickTradingToolbar
import com.example.ui.components.SplashOverlay
import com.example.ui.components.TerminalControlsSheet
import com.example.ui.components.TopLoadingProgressBar

@Composable
fun ExnessApp(
    viewModel: TradingViewModel,
    onRequestBiometricAuth: () -> Unit,
    onExitApp: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var lastBackPressedMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(uiState.biometricPromptTrigger) {
        if (
            uiState.biometricPromptTrigger > 0 &&
            uiState.canUseBiometricUnlock &&
            !uiState.showSplash
        ) {
            onRequestBiometricAuth()
        }
    }

    BackHandler(enabled = true) {
        when {
            uiState.showSplash -> {
                if (uiState.splashCanSkip) {
                    viewModel.dismissSplash()
                }
            }
            uiState.activePinFlow != null && !uiState.isLocked -> {
                viewModel.cancelPinSetupFlow()
            }
            uiState.showSettingsSheet -> {
                viewModel.closeSettingsSheet()
            }
            uiState.isToolbarExpanded -> {
                viewModel.collapseToolbar()
            }
            !uiState.isLocked && !uiState.hasLoadError && uiState.canGoBack -> {
                viewModel.webGoBack()
            }
            else -> {
                val now = SystemClock.elapsedRealtime()
                if (now - lastBackPressedMs < 2_000L) {
                    onExitApp()
                } else {
                    lastBackPressedMs = now
                    Toast.makeText(
                        context,
                        context.getString(R.string.press_back_again_to_exit),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Layer 1: Persistent full-screen Exness Web Trading terminal
        ExnessWebView(
            preferencesLoaded = uiState.preferencesLoaded,
            desktopModeEnabled = uiState.preferences.desktopModeEnabled,
            webCommands = viewModel.webCommands,
            onProgressChanged = viewModel::onWebProgressChanged,
            onPageStarted = viewModel::onWebPageStarted,
            onPageFinished = viewModel::onWebPageFinished,
            onNavigationUpdated = viewModel::onWebNavigationUpdated,
            onMainFrameError = viewModel::onWebMainFrameError,
            onBeforeLaunchSystemPicker = viewModel::suppressNextLockOnce,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        )

        // Layer 2: Top loading bar, connection status pill, and collapsible quick trading toolbar
        if (!uiState.shouldShowPinGate && !uiState.showSplash) {
            TopLoadingProgressBar(
                isLoading = uiState.isPageLoading && !uiState.hasLoadError,
                progress = uiState.webLoadProgress,
                modifier = Modifier.align(Alignment.TopCenter),
            )

            ConnectionStatusBanner(
                isOnline = uiState.isOnline,
                showReconnectedBanner = uiState.showReconnectedBanner,
                modifier = Modifier.align(Alignment.TopCenter),
            )

            if (!uiState.hasLoadError) {
                QuickTradingToolbar(
                    isExpanded = uiState.isToolbarExpanded,
                    isOnline = uiState.isOnline,
                    canGoBack = uiState.canGoBack,
                    canGoForward = uiState.canGoForward,
                    desktopModeEnabled = uiState.preferences.desktopModeEnabled,
                    keepScreenAwake = uiState.preferences.keepScreenAwake,
                    handleBias = uiState.preferences.toolbarHandleBias,
                    onExpand = viewModel::toggleToolbar,
                    onCollapse = viewModel::collapseToolbar,
                    onHandleBiasChange = viewModel::updateToolbarHandleBias,
                    onHandleBiasCommit = viewModel::persistToolbarHandleBias,
                    onBack = viewModel::webGoBack,
                    onForward = viewModel::webGoForward,
                    onReload = viewModel::webReload,
                    onHome = viewModel::webGoHome,
                    onToggleDesktopMode = viewModel::toggleDesktopMode,
                    onToggleKeepAwake = viewModel::toggleKeepScreenAwake,
                    onOpenControls = viewModel::openSettingsSheet,
                )
            }
        }

        // Layer 3a: Offline recovery screen
        AnimatedVisibility(
            visible = uiState.hasLoadError && !uiState.shouldShowPinGate,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.fillMaxSize(),
        ) {
            OfflineRecoveryScreen(
                isOnline = uiState.isOnline,
                errorDescription = uiState.errorDescription,
                onRetry = viewModel::retryConnection,
            )
        }

        // Layer 3b: Controls & Security modal bottom sheet
        if (uiState.showSettingsSheet && !uiState.shouldShowPinGate) {
            TerminalControlsSheet(
                preferences = uiState.preferences,
                biometricAvailable = uiState.biometricAvailable,
                currentUrl = uiState.currentUrl,
                onDismiss = viewModel::closeSettingsSheet,
                onToggleDesktopMode = viewModel::toggleDesktopMode,
                onToggleKeepScreenAwake = viewModel::toggleKeepScreenAwake,
                onToggleAppLockRequested = viewModel::onToggleAppLockRequested,
                onToggleBiometric = viewModel::toggleBiometricEnabled,
                onSelectGraceSeconds = viewModel::setAutoLockGraceSeconds,
                onChangePin = viewModel::startChangePinFlow,
                onLockNow = viewModel::lockNow,
                onClearCache = {
                    viewModel.clearWebCache()
                    viewModel.closeSettingsSheet()
                    Toast.makeText(
                        context,
                        context.getString(R.string.sheet_cache_cleared),
                        Toast.LENGTH_SHORT,
                    ).show()
                },
                onOpenInBrowser = {
                    val targetUrl = uiState.currentUrl.ifBlank { EXNESS_WEBTRADING_URL }
                    viewModel.closeSettingsSheet()
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                    }
                },
            )
        }

        // Layer 3c: App Lock & PIN configuration gate
        AnimatedVisibility(
            visible = uiState.shouldShowPinGate,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.fillMaxSize(),
        ) {
            AppLockScreen(
                mode = uiState.effectivePinMode,
                enteredPinLength = uiState.enteredPin.length,
                errorMessageRes = uiState.pinErrorMessageRes,
                errorShakeTrigger = uiState.pinErrorShakeTrigger,
                canUseBiometric = uiState.canUseBiometricUnlock,
                showCancelButton = !uiState.isLocked && uiState.activePinFlow != null,
                onDigitPressed = viewModel::onPinDigitPressed,
                onBackspacePressed = viewModel::onPinBackspacePressed,
                onBiometricPressed = viewModel::requestBiometricPrompt,
                onCancelPressed = viewModel::cancelPinSetupFlow,
            )
        }

        // Layer 4: Animated gold Exness splash screen
        SplashOverlay(
            visible = uiState.showSplash,
            canSkip = uiState.splashCanSkip,
            loadProgress = uiState.webLoadProgress,
            onDismiss = viewModel::dismissSplash,
        )
    }
}
