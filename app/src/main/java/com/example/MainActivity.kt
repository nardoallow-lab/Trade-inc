package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import com.example.ui.TradeIncApp
import com.example.ui.theme.Obsidian
import com.example.ui.theme.TradeIncTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Obsidian.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Obsidian.toArgb()),
        )
        setContent {
            TradeIncTheme {
                TradeIncApp()
            }
        }
    }
}
