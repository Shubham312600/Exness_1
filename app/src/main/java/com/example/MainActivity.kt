package com.example

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import android.webkit.CookieManager
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.PreferencesRepository
import com.example.network.NetworkMonitor
import com.example.security.BiometricHelper
import com.example.ui.ExnessApp
import com.example.ui.TradingViewModel
import com.example.ui.theme.ExnessTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val viewModel: TradingViewModel by viewModels {
        TradingViewModel.Factory(
            preferencesRepository = PreferencesRepository(applicationContext),
            networkMonitor = NetworkMonitor(applicationContext),
            biometricAvailable = BiometricHelper.isBiometricAvailable(this),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        observeKeepScreenAwake()

        setContent {
            ExnessTheme {
                ExnessApp(
                    viewModel = viewModel,
                    onRequestBiometricAuth = {
                        BiometricHelper.authenticate(
                            activity = this@MainActivity,
                            onSuccess = { viewModel.onBiometricUnlockSucceeded() },
                            onFailure = { message ->
                                if (!message.isNullOrBlank()) {
                                    Toast.makeText(
                                        this@MainActivity,
                                        message,
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                        )
                    },
                    onExitApp = { finish() },
                )
            }
        }
    }

    private fun observeKeepScreenAwake() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState
                    .map { it.preferences.keepScreenAwake }
                    .distinctUntilChanged()
                    .collect { keepAwake ->
                        if (keepAwake) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.updateBiometricAvailability(BiometricHelper.isBiometricAvailable(this))
        viewModel.onAppForegrounded()
    }

    override fun onPause() {
        super.onPause()
        runCatching { CookieManager.getInstance().flush() }
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackgrounded()
    }
}
