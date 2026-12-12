package com.tejasjain.noir

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tejasjain.noir.core.designsystem.NoirTheme
import com.tejasjain.noir.domain.model.UserPreferences
import com.tejasjain.noir.domain.repository.LibraryRepository
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.ui.navigation.NoirAppShell
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    @Inject
    lateinit var libraryRepository: LibraryRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val prefs by preferencesRepository.preferences.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )

            LaunchedEffect(prefs.highRefreshRate) {
                applyPreferredRefreshRate(prefs.highRefreshRate)
            }

            val baseDensity = LocalDensity.current
            val scale = prefs.uiDensityScale.coerceIn(0.85f, 1.25f)
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = baseDensity.density * scale,
                    fontScale = baseDensity.fontScale
                )
            ) {
                NoirTheme(
                    themeMode = prefs.themeMode,
                    pureBlack = prefs.pureBlackBackground
                ) {
                    NoirAppShell(libraryRepository = libraryRepository)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun applyPreferredRefreshRate(highRefreshRate: Boolean) {
        val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            windowManager.defaultDisplay
        } ?: return

        val modes = currentDisplay.supportedModes
        if (modes.isEmpty()) return
        val targetMode = if (highRefreshRate) {
            modes.maxByOrNull { it.refreshRate }
        } else {
            modes.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
        } ?: return

        val lp = window.attributes
        if (lp.preferredDisplayModeId != targetMode.modeId) {
            lp.preferredDisplayModeId = targetMode.modeId
            window.attributes = lp
        }
    }
}
