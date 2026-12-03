package com.micon.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.micon.app.ui.prototype.PrototypeScreen
import com.micon.app.ui.theme.MicOnTheme

/** The app's single activity. Every screen is drawn inside it with Compose. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as MicOnApp).container
        setContent {
            MicOnTheme {
                PrototypeScreen(container)
            }
        }
    }
}
