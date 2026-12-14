package com.infinovus.gameds

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.infinovus.gameds.platform.AndroidAppContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        AndroidAppContext.initialize(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        setContent {
            App()
        }
    }
}

@Preview(name = "Portrait Start Menu", widthDp = 390, heightDp = 844)
@Composable
fun HandheldPortraitStartMenuAndroidPreview() {
    HandheldPortraitStartMenuPreview()
}

@Preview(name = "Landscape Gameplay (18x10 + L1/R1)", widthDp = 844, heightDp = 390)
@Composable
fun HandheldLandscapeGameplayAndroidPreview() {
    HandheldLandscapeGameplayPreview()
}

@Preview(name = "Pause Overlay", widthDp = 390, heightDp = 844)
@Composable
fun HandheldPauseOverlayAndroidPreview() {
    HandheldPauseOverlayPreview()
}

@Preview(name = "Start Menu (Light Mode)", widthDp = 390, heightDp = 844)
@Composable
fun HandheldLightModeAndroidPreview() {
    HandheldLightModeStartMenuPreview()
}

@Preview(name = "Wireless Virtual Controller", widthDp = 840, heightDp = 380)
@Composable
fun VirtualControllerAndroidPreview() {
    VirtualControllerConnectedPreview()
}
