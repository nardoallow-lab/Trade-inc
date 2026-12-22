package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import com.example.ui.TradeIncApp
import com.example.ui.theme.LightSurface
import com.example.ui.theme.Obsidian
import com.example.ui.theme.TradeIncTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initialDark = prefs.getBoolean(KEY_DARK_MODE, true)

        enableEdgeToEdge(
            statusBarStyle = if (initialDark) SystemBarStyle.dark(Obsidian.toArgb()) else SystemBarStyle.light(LightSurface.toArgb(), LightSurface.toArgb()),
            navigationBarStyle = if (initialDark) SystemBarStyle.dark(Obsidian.toArgb()) else SystemBarStyle.light(LightSurface.toArgb(), LightSurface.toArgb()),
        )

        setContent {
            var isDarkMode by remember { mutableStateOf(initialDark) }

            DisposableEffect(isDarkMode) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkMode) {
                        SystemBarStyle.dark(Obsidian.toArgb())
                    } else {
                        SystemBarStyle.light(LightSurface.toArgb(), LightSurface.toArgb())
                    },
                    navigationBarStyle = if (isDarkMode) {
                        SystemBarStyle.dark(Obsidian.toArgb())
                    } else {
                        SystemBarStyle.light(LightSurface.toArgb(), LightSurface.toArgb())
                    },
                )
                onDispose {}
            }

            TradeIncTheme(darkTheme = isDarkMode) {
                TradeIncApp(
                    isDarkMode = isDarkMode,
                    onToggleTheme = {
                        val next = !isDarkMode
                        isDarkMode = next
                        prefs.edit().putBoolean(KEY_DARK_MODE, next).apply()
                    },
                )
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "trade_inc_prefs"
        private const val KEY_DARK_MODE = "dark_mode"
    }
}
