package com.zaiki.trippawl

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.zaiki.trippawl.domain.repository.SettingsRepository
import com.zaiki.trippawl.tracking.DriveTrackingForegroundService
import com.zaiki.trippawl.tracking.DriveTrackingManager
import com.zaiki.trippawl.ui.glass.GlassAppearance
import com.zaiki.trippawl.ui.glass.LocalGlassAppearance
import com.zaiki.trippawl.ui.navigation.TripPawlNavHost
import com.zaiki.trippawl.ui.theme.ZaikiTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Single-Activity entry point for TripPawl.
 * Observes the theme preference from [SettingsRepository], handles incoming drive notification
 * intents ("Who is riding with you today?"), and renders [TripPawlNavHost] inside [ZaikiTheme].
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var driveTrackingManager: DriveTrackingManager

    private val glassAppearance = GlassAppearance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDrivePromptIntent(intent)

        setContent {
            val storedSettings by settingsRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = null
            )
            // Drawing before the saved theme is known would flash the wrong one.
            val settings = storedSettings ?: return@setContent

            LaunchedEffect(settings.glassFrost) {
                glassAppearance.frost = settings.glassFrost
            }

            ZaikiTheme(darkTheme = settings.isDarkTheme) {
                CompositionLocalProvider(LocalGlassAppearance provides glassAppearance) {
                    TripPawlNavHost()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        glassAppearance.reduceTransparency = isHighContrastTextEnabled()
        driveTrackingManager.ensureSpeedThresholdMonitorRunning()
        lifecycleScope.launch {
            driveTrackingManager.checkAndPostAutomaticDriverCollectionReminder()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDrivePromptIntent(intent)
    }

    /**
     * Android has no public "reduce transparency" switch, so high contrast text stands in for it.
     * The key is not part of the SDK and may be unreadable, in which case glass stays on.
     */
    private fun isHighContrastTextEnabled(): Boolean = runCatching {
        Settings.Secure.getInt(contentResolver, "high_text_contrast_enabled", 0) == 1
    }.getOrDefault(false)

    private fun handleDrivePromptIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(DriveTrackingForegroundService.EXTRA_OPEN_PASSENGER_PROMPT, false) == true) {
            driveTrackingManager.openPassengerPrompt()
        }
    }
}
