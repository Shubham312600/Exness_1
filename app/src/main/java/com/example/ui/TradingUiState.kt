package com.example.ui

import com.example.data.UserPreferences

const val EXNESS_WEBTRADING_URL = "https://my.exness.com/webtrading/"

enum class PinFlowMode {
    UNLOCK,
    CREATE_NEW,
    CONFIRM_NEW,
    VERIFY_DISABLE,
    VERIFY_CURRENT_FOR_CHANGE,
}

sealed interface WebCommand {
    data object GoBack : WebCommand
    data object GoForward : WebCommand
    data object Reload : WebCommand
    data object GoHome : WebCommand
    data object ClearCache : WebCommand
    data class ApplyDesktopMode(val enabled: Boolean) : WebCommand
}

data class TradingUiState(
    val preferences: UserPreferences = UserPreferences(),
    val preferencesLoaded: Boolean = false,
    val showSplash: Boolean = true,
    val splashCanSkip: Boolean = false,
    val isLocked: Boolean = false,
    val isOnline: Boolean = true,
    val showReconnectedBanner: Boolean = false,
    val webLoadProgress: Int = 0,
    val isPageLoading: Boolean = true,
    val hasInitialLoadFinished: Boolean = false,
    val hasLoadError: Boolean = false,
    val errorDescription: String? = null,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val currentUrl: String = EXNESS_WEBTRADING_URL,
    val isToolbarExpanded: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val activePinFlow: PinFlowMode? = null,
    val enteredPin: String = "",
    val pinErrorMessageRes: Int? = null,
    val pinErrorShakeTrigger: Int = 0,
    val biometricAvailable: Boolean = false,
    val biometricPromptTrigger: Int = 0,
) {
    val shouldShowPinGate: Boolean
        get() = isLocked || activePinFlow != null

    val effectivePinMode: PinFlowMode
        get() = activePinFlow ?: PinFlowMode.UNLOCK

    val canUseBiometricUnlock: Boolean
        get() = biometricAvailable &&
            preferences.biometricEnabled &&
            effectivePinMode == PinFlowMode.UNLOCK &&
            isLocked
}
