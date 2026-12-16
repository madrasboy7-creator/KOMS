package com.koms.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.koms.app.ui.navigation.KomsNavHost
import com.koms.app.ui.theme.KomsTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single launcher activity hosting role-based navigation for KOMS.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KomsTheme {
                KomsNavHost()
            }
        }
    }
}
