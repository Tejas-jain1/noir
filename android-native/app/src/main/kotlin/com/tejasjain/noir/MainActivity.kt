package com.tejasjain.noir

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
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
            NoirTheme(
                themeMode = prefs.themeMode,
                pureBlack = prefs.pureBlackBackground
            ) {
                NoirAppShell(libraryRepository = libraryRepository)
            }
        }
    }
}
