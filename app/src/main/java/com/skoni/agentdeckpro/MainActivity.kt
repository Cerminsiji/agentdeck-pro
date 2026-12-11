package com.skoni.agentdeckpro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val colorScheme = lightColorScheme(
                primary = Color(0xFF315C4D),
                onPrimary = Color.White,
                secondary = Color(0xFF8A5A2B),
                secondaryContainer = Color(0xFFE8DCC8),
                background = Color(0xFFF8F4EC),
                surface = Color(0xFFFFFCF7),
                onBackground = Color(0xFF1E2420),
                onSurface = Color(0xFF1E2420)
            )
            MaterialTheme(colorScheme = colorScheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val store = remember { AppStore(applicationContext) }
                    val webSlotManager = remember { WebSlotManager() }
                    AgentDeckApp(store = store, webSlotManager = webSlotManager)
                }
            }
        }
    }
}
