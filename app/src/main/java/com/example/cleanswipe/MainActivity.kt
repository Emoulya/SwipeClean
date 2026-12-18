package com.example.cleanswipe

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cleanswipe.data.preferences.SettingsManager
import com.example.cleanswipe.ui.CleanSwipeApp
import com.example.cleanswipe.ui.theme.CleanSwipeTheme
import com.example.cleanswipe.ui.theme.isThemeDark
import com.example.cleanswipe.util.ThemeHelper

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val settingsManager = SettingsManager.getInstance(applicationContext)
        ThemeHelper.applySystemNightMode(this, settingsManager.settings.value.themeMode)
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by settingsManager.settings.collectAsStateWithLifecycle()
            val darkTheme = isThemeDark(settings.themeMode)

            LaunchedEffect(darkTheme) {
                val barStyle = SystemBarStyle.auto(
                    lightScrim = Color.TRANSPARENT,
                    darkScrim = Color.TRANSPARENT
                ) { darkTheme }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            CleanSwipeTheme(themeMode = settings.themeMode) {
                CleanSwipeApp()
            }
        }
    }
}
