package com.example.retropad.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val RetroPadColorScheme = darkColorScheme(
    primary = Lime,
    onPrimary = Ink,
    primaryContainer = TileSolid,
    onPrimaryContainer = Color.White,
    secondary = Sage,
    onSecondary = Ink,
    background = Ink,
    onBackground = Color.White,
    surface = TileSolid,
    onSurface = Color.White,
    surfaceVariant = TileSolid,
    onSurfaceVariant = Sage,
    outline = TileBorder,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

@Composable
fun RetroPadTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
    }
    MaterialTheme(
        colorScheme = RetroPadColorScheme,
        typography = Typography,
        content = content,
    )
}
