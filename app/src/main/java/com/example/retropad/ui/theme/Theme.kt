package com.example.retropad.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val RetroPadColorScheme = lightColorScheme(
    primary = Coral,
    onPrimary = ButtonLabel,
    primaryContainer = TileSolid,
    onPrimaryContainer = Ink,
    secondary = Sage,
    onSecondary = Ink,
    background = Page,
    onBackground = Ink,
    surface = TileSolid,
    onSurface = Ink,
    surfaceVariant = TileSolid,
    onSurfaceVariant = Sage,
    outline = TileBorder,
    error = Color(0xFFB23A3A),
    onError = ButtonLabel,
)

@Composable
fun RetroPadTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = true
            controller.isAppearanceLightNavigationBars = true
        }
    }
    MaterialTheme(
        colorScheme = RetroPadColorScheme,
        typography = Typography,
        content = content,
    )
}
