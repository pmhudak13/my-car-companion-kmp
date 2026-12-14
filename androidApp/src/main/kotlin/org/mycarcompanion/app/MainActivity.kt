package org.mycarcompanion.app

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.mycarcompanion.app.data.models.AuthState
import org.mycarcompanion.app.data.repository.AuthRepository
import org.mycarcompanion.app.data.repository.DeviceTokenRepository
import org.mycarcompanion.app.platform.PlatformBillingHandler
import org.mycarcompanion.app.platform.handleAuthDeepLinkIntent
import org.mycarcompanion.app.platform.initGeolocation
import org.mycarcompanion.app.platform.initThemeModeStore
import org.mycarcompanion.app.ui.theme.ThemeSettings

class MainActivity : ComponentActivity() {

    private val deviceTokenRepository: DeviceTokenRepository by inject()
    private val authRepository: AuthRepository by inject()
    private val billingHandler: PlatformBillingHandler by inject()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* result handled silently — user can re-enable in Settings */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MyApp.mainActivityCreated = true
        enableEdgeToEdge()
        initGeolocation(applicationContext)
        initThemeModeStore(applicationContext)
        requestNotificationPermissionIfNeeded()
        registerFcmTokenWhenAuthenticated()
        handleAuthIntent(intent)
        setContent {
            // Status/nav bar icons follow the in-app Light/Dark choice, not just the system setting
            val dark = ThemeSettings.isDark(
                (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_YES,
            )
            LaunchedEffect(dark) {
                val style = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            App()
        }
    }

    override fun onResume() {
        super.onResume()
        (billingHandler as? PlayBillingManager)?.setActivity(this)
    }

    override fun onPause() {
        super.onPause()
        (billingHandler as? PlayBillingManager)?.setActivity(null)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthIntent(intent)
    }

    private fun handleAuthIntent(intent: Intent) {
        if (intent.data?.scheme == "org.mycarcompanion.app") {
            handleAuthDeepLinkIntent(intent)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this, android.Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Waits for the user to be authenticated before uploading the FCM token so that
    // first-install users (no session yet) still get their token registered after login.
    private fun registerFcmTokenWhenAuthenticated() {
        lifecycleScope.launch {
            authRepository.authState.filterIsInstance<AuthState.Authenticated>().first()
            val prefs = getSharedPreferences(MyFirebaseMessagingService.PREFS_NAME, MODE_PRIVATE)
            val storedToken = prefs.getString(MyFirebaseMessagingService.KEY_TOKEN, null)
            if (storedToken != null) {
                deviceTokenRepository.upsertToken(storedToken, "android")
            } else {
                // Guard against the rare OEM case where Firebase was not fully
                // initialised even after MyApp.onCreate() ran (ANDROID-6/5/7).
                // The token will be picked up on the next launch via SharedPreferences.
                try {
                    FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                        lifecycleScope.launch { deviceTokenRepository.upsertToken(token, "android") }
                    }
                } catch (e: IllegalStateException) {
                    // Firebase unavailable — skip silently. MyApp re-initialises on
                    // every cold start so this is self-healing within one session.
                }
            }
        }
    }
}
