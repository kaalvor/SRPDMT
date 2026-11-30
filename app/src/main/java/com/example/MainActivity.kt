package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppThemeStyle
import com.example.ui.navigation.SrpdmtAppRoot
import com.example.ui.theme.SrpdmtTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val prefs = (application as SrpdmtApplication).container.preferencesRepository
        setContent {
            val themeStyle by prefs.themeStyle.collectAsStateWithLifecycle(
                initialValue = AppThemeStyle.ESPORTS_OBSIDIAN
            )
            SrpdmtTheme(themeStyle = themeStyle) {
                SrpdmtAppRoot()
            }
        }
    }
}
