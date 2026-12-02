package com.example.data

data class UserPreferences(
    val keepScreenAwake: Boolean = true,
    val desktopModeEnabled: Boolean = false,
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = true,
    val pinHash: String = "",
    val pinSalt: String = "",
    val autoLockGraceSeconds: Int = 30,
    val toolbarHandleBias: Float = 0.78f,
) {
    val hasPinConfigured: Boolean
        get() = pinHash.isNotEmpty() && pinSalt.isNotEmpty()
}
