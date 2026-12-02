package com.example.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.PreferencesRepository
import com.example.network.NetworkMonitor
import com.example.security.PinSecurityManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TradingViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val networkMonitor: NetworkMonitor,
    biometricAvailable: Boolean,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TradingUiState(
            isOnline = networkMonitor.isOnline.value,
            biometricAvailable = biometricAvailable,
        ),
    )
    val uiState: StateFlow<TradingUiState> = _uiState.asStateFlow()

    private val _webCommands = MutableSharedFlow<WebCommand>(extraBufferCapacity = 8)
    val webCommands: SharedFlow<WebCommand> = _webCommands.asSharedFlow()

    private var pendingNewPin: String = ""
    private var lastBackgroundElapsedMs: Long = 0L
    private var suppressNextBackgroundLock: Boolean = false
    private var wasOffline: Boolean = !networkMonitor.isOnline.value
    private var reconnectedBannerJob: Job? = null

    init {
        networkMonitor.start()
        observePreferences()
        observeNetwork()
        runSplashTimer()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            var isFirstEmission = true
            preferencesRepository.userPreferencesFlow.collect { prefs ->
                _uiState.update { current ->
                    val lockOnColdStart = isFirstEmission &&
                        prefs.appLockEnabled &&
                        prefs.hasPinConfigured
                    current.copy(
                        preferences = prefs,
                        preferencesLoaded = true,
                        isLocked = if (isFirstEmission) lockOnColdStart else current.isLocked,
                    )
                }
                isFirstEmission = false
            }
        }
    }

    private fun observeNetwork() {
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                val previouslyOffline = wasOffline
                wasOffline = !online
                _uiState.update { it.copy(isOnline = online) }

                if (online && previouslyOffline) {
                    showReconnectedTemporarily()
                    if (_uiState.value.hasLoadError) {
                        retryConnection()
                    }
                }
            }
        }
    }

    private fun showReconnectedTemporarily() {
        reconnectedBannerJob?.cancel()
        reconnectedBannerJob = viewModelScope.launch {
            _uiState.update { it.copy(showReconnectedBanner = true) }
            delay(2_600L)
            _uiState.update { it.copy(showReconnectedBanner = false) }
        }
    }

    private fun runSplashTimer() {
        viewModelScope.launch {
            delay(1_150L)
            _uiState.update { it.copy(splashCanSkip = true) }
            delay(1_550L)
            dismissSplash()
        }
    }

    fun dismissSplash() {
        val state = _uiState.value
        if (!state.showSplash) return
        _uiState.update { current ->
            val triggerBio = current.isLocked &&
                current.biometricAvailable &&
                current.preferences.biometricEnabled
            current.copy(
                showSplash = false,
                biometricPromptTrigger = if (triggerBio) {
                    current.biometricPromptTrigger + 1
                } else {
                    current.biometricPromptTrigger
                },
            )
        }
    }

    fun updateBiometricAvailability(available: Boolean) {
        _uiState.update { it.copy(biometricAvailable = available) }
    }

    fun suppressNextLockOnce() {
        suppressNextBackgroundLock = true
    }

    fun onAppBackgrounded() {
        if (suppressNextBackgroundLock) {
            return
        }
        lastBackgroundElapsedMs = SystemClock.elapsedRealtime()
    }

    fun onAppForegrounded() {
        if (suppressNextBackgroundLock) {
            suppressNextBackgroundLock = false
            return
        }
        val state = _uiState.value
        val prefs = state.preferences
        if (!prefs.appLockEnabled || !prefs.hasPinConfigured || state.isLocked || lastBackgroundElapsedMs == 0L) {
            return
        }
        val elapsedSec = (SystemClock.elapsedRealtime() - lastBackgroundElapsedMs) / 1000L
        if (elapsedSec >= prefs.autoLockGraceSeconds) {
            _uiState.update { current ->
                val triggerBio = !current.showSplash &&
                    current.biometricAvailable &&
                    current.preferences.biometricEnabled
                current.copy(
                    isLocked = true,
                    activePinFlow = null,
                    enteredPin = "",
                    pinErrorMessageRes = null,
                    showSettingsSheet = false,
                    isToolbarExpanded = false,
                    biometricPromptTrigger = if (triggerBio) {
                        current.biometricPromptTrigger + 1
                    } else {
                        current.biometricPromptTrigger
                    },
                )
            }
        }
        lastBackgroundElapsedMs = 0L
    }

    // --- WebView callbacks & controls ---

    fun onWebProgressChanged(progress: Int) {
        _uiState.update { current ->
            current.copy(
                webLoadProgress = progress.coerceIn(0, 100),
                isPageLoading = progress < 100,
                hasInitialLoadFinished = current.hasInitialLoadFinished || progress >= 85,
            )
        }
    }

    fun onWebPageStarted(url: String) {
        _uiState.update {
            it.copy(
                isPageLoading = true,
                currentUrl = url.ifBlank { EXNESS_WEBTRADING_URL },
            )
        }
    }

    fun onWebPageFinished(url: String, canGoBack: Boolean, canGoForward: Boolean) {
        _uiState.update {
            it.copy(
                isPageLoading = false,
                webLoadProgress = 100,
                hasInitialLoadFinished = true,
                currentUrl = url.ifBlank { it.currentUrl },
                canGoBack = canGoBack,
                canGoForward = canGoForward,
            )
        }
    }

    fun onWebNavigationUpdated(canGoBack: Boolean, canGoForward: Boolean, url: String?) {
        _uiState.update {
            it.copy(
                canGoBack = canGoBack,
                canGoForward = canGoForward,
                currentUrl = url?.takeIf { u -> u.isNotBlank() } ?: it.currentUrl,
            )
        }
    }

    fun onWebMainFrameError(description: String?) {
        networkMonitor.refreshNow()
        _uiState.update {
            it.copy(
                isPageLoading = false,
                hasLoadError = true,
                errorDescription = description,
            )
        }
    }

    fun retryConnection() {
        val online = networkMonitor.refreshNow()
        _uiState.update {
            it.copy(
                isOnline = online,
                hasLoadError = false,
                errorDescription = null,
                isPageLoading = true,
                webLoadProgress = 12,
            )
        }
        _webCommands.tryEmit(WebCommand.Reload)
    }

    fun webGoBack() {
        _webCommands.tryEmit(WebCommand.GoBack)
    }

    fun webGoForward() {
        _webCommands.tryEmit(WebCommand.GoForward)
    }

    fun webReload() {
        _uiState.update { it.copy(hasLoadError = false, errorDescription = null) }
        _webCommands.tryEmit(WebCommand.Reload)
    }

    fun webGoHome() {
        _uiState.update { it.copy(hasLoadError = false, errorDescription = null) }
        _webCommands.tryEmit(WebCommand.GoHome)
    }

    fun clearWebCache() {
        _webCommands.tryEmit(WebCommand.ClearCache)
    }

    // --- Toolbar & Preferences ---

    fun toggleToolbar() {
        _uiState.update { it.copy(isToolbarExpanded = !it.isToolbarExpanded) }
    }

    fun collapseToolbar() {
        _uiState.update { it.copy(isToolbarExpanded = false) }
    }

    fun updateToolbarHandleBias(bias: Float) {
        val clamped = bias.coerceIn(0.12f, 0.88f)
        _uiState.update { current ->
            current.copy(preferences = current.preferences.copy(toolbarHandleBias = clamped))
        }
    }

    fun persistToolbarHandleBias(bias: Float) {
        viewModelScope.launch {
            preferencesRepository.setToolbarHandleBias(bias)
        }
    }

    fun openSettingsSheet() {
        _uiState.update { it.copy(showSettingsSheet = true, isToolbarExpanded = false) }
    }

    fun closeSettingsSheet() {
        _uiState.update { it.copy(showSettingsSheet = false) }
    }

    fun toggleKeepScreenAwake() {
        val next = !_uiState.value.preferences.keepScreenAwake
        viewModelScope.launch {
            preferencesRepository.setKeepScreenAwake(next)
        }
    }

    fun toggleDesktopMode() {
        val next = !_uiState.value.preferences.desktopModeEnabled
        viewModelScope.launch {
            preferencesRepository.setDesktopMode(next)
            _webCommands.tryEmit(WebCommand.ApplyDesktopMode(next))
        }
    }

    fun toggleBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBiometricEnabled(enabled)
        }
    }

    fun setAutoLockGraceSeconds(seconds: Int) {
        viewModelScope.launch {
            preferencesRepository.setAutoLockGraceSeconds(seconds)
        }
    }

    // --- App Lock & PIN Flow ---

    fun onToggleAppLockRequested(enable: Boolean) {
        if (enable) {
            pendingNewPin = ""
            _uiState.update {
                it.copy(
                    showSettingsSheet = false,
                    activePinFlow = PinFlowMode.CREATE_NEW,
                    enteredPin = "",
                    pinErrorMessageRes = null,
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    showSettingsSheet = false,
                    activePinFlow = PinFlowMode.VERIFY_DISABLE,
                    enteredPin = "",
                    pinErrorMessageRes = null,
                )
            }
        }
    }

    fun startChangePinFlow() {
        pendingNewPin = ""
        _uiState.update {
            it.copy(
                showSettingsSheet = false,
                activePinFlow = PinFlowMode.VERIFY_CURRENT_FOR_CHANGE,
                enteredPin = "",
                pinErrorMessageRes = null,
            )
        }
    }

    fun lockNow() {
        val prefs = _uiState.value.preferences
        if (!prefs.appLockEnabled || !prefs.hasPinConfigured) return
        _uiState.update { current ->
            current.copy(
                isLocked = true,
                activePinFlow = null,
                enteredPin = "",
                pinErrorMessageRes = null,
                showSettingsSheet = false,
                isToolbarExpanded = false,
            )
        }
    }

    fun cancelPinSetupFlow() {
        if (_uiState.value.isLocked) return
        pendingNewPin = ""
        _uiState.update {
            it.copy(
                activePinFlow = null,
                enteredPin = "",
                pinErrorMessageRes = null,
            )
        }
    }

    fun onBiometricUnlockSucceeded() {
        _uiState.update {
            it.copy(
                isLocked = false,
                activePinFlow = null,
                enteredPin = "",
                pinErrorMessageRes = null,
            )
        }
    }

    fun requestBiometricPrompt() {
        if (!_uiState.value.canUseBiometricUnlock) return
        _uiState.update { it.copy(biometricPromptTrigger = it.biometricPromptTrigger + 1) }
    }

    fun onPinDigitPressed(digit: Int) {
        val currentPin = _uiState.value.enteredPin
        if (currentPin.length >= 4) return
        val nextPin = currentPin + digit.toString()
        _uiState.update { it.copy(enteredPin = nextPin, pinErrorMessageRes = null) }

        if (nextPin.length == 4) {
            handleCompletedPin(nextPin)
        }
    }

    fun onPinBackspacePressed() {
        val currentPin = _uiState.value.enteredPin
        if (currentPin.isEmpty()) return
        _uiState.update {
            it.copy(
                enteredPin = currentPin.dropLast(1),
                pinErrorMessageRes = null,
            )
        }
    }

    private fun handleCompletedPin(pin: String) {
        val state = _uiState.value
        val mode = state.effectivePinMode
        val prefs = state.preferences

        when (mode) {
            PinFlowMode.UNLOCK -> {
                if (PinSecurityManager.verifyPin(pin, prefs.pinHash, prefs.pinSalt)) {
                    _uiState.update {
                        it.copy(
                            isLocked = false,
                            activePinFlow = null,
                            enteredPin = "",
                            pinErrorMessageRes = null,
                        )
                    }
                } else {
                    triggerPinError(R.string.lock_error_wrong_pin)
                }
            }

            PinFlowMode.CREATE_NEW -> {
                pendingNewPin = pin
                _uiState.update {
                    it.copy(
                        activePinFlow = PinFlowMode.CONFIRM_NEW,
                        enteredPin = "",
                        pinErrorMessageRes = null,
                    )
                }
            }

            PinFlowMode.CONFIRM_NEW -> {
                if (pin == pendingNewPin) {
                    val hashed = PinSecurityManager.createHash(pin)
                    pendingNewPin = ""
                    viewModelScope.launch {
                        preferencesRepository.savePinAndEnableLock(hashed.hash, hashed.salt)
                        _uiState.update {
                            it.copy(
                                activePinFlow = null,
                                isLocked = false,
                                enteredPin = "",
                                pinErrorMessageRes = null,
                            )
                        }
                    }
                } else {
                    pendingNewPin = ""
                    _uiState.update {
                        it.copy(
                            activePinFlow = PinFlowMode.CREATE_NEW,
                            enteredPin = "",
                            pinErrorMessageRes = R.string.lock_error_mismatch,
                            pinErrorShakeTrigger = it.pinErrorShakeTrigger + 1,
                        )
                    }
                }
            }

            PinFlowMode.VERIFY_DISABLE -> {
                if (PinSecurityManager.verifyPin(pin, prefs.pinHash, prefs.pinSalt)) {
                    viewModelScope.launch {
                        preferencesRepository.disableAppLock()
                        _uiState.update {
                            it.copy(
                                activePinFlow = null,
                                isLocked = false,
                                enteredPin = "",
                                pinErrorMessageRes = null,
                            )
                        }
                    }
                } else {
                    triggerPinError(R.string.lock_error_wrong_pin)
                }
            }

            PinFlowMode.VERIFY_CURRENT_FOR_CHANGE -> {
                if (PinSecurityManager.verifyPin(pin, prefs.pinHash, prefs.pinSalt)) {
                    pendingNewPin = ""
                    _uiState.update {
                        it.copy(
                            activePinFlow = PinFlowMode.CREATE_NEW,
                            enteredPin = "",
                            pinErrorMessageRes = null,
                        )
                    }
                } else {
                    triggerPinError(R.string.lock_error_wrong_pin)
                }
            }
        }
    }

    private fun triggerPinError(messageRes: Int) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    pinErrorMessageRes = messageRes,
                    pinErrorShakeTrigger = it.pinErrorShakeTrigger + 1,
                )
            }
            delay(260L)
            _uiState.update { it.copy(enteredPin = "") }
        }
    }

    override fun onCleared() {
        networkMonitor.stop()
        super.onCleared()
    }

    class Factory(
        private val preferencesRepository: PreferencesRepository,
        private val networkMonitor: NetworkMonitor,
        private val biometricAvailable: Boolean,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TradingViewModel(
                preferencesRepository = preferencesRepository,
                networkMonitor = networkMonitor,
                biometricAvailable = biometricAvailable,
            ) as T
        }
    }
}
