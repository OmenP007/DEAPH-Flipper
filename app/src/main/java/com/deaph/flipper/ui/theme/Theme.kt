package com.deaph.flipper.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val CyberBlack = Color(0xFF07090D)
val CyberSurface = Color(0xFF10151F)
val CyberSurfaceAlt = Color(0xFF18202E)
val FlipperOrange = Color(0xFFFF8200)
val KaliGreen = Color(0xFF00E676)
val CyberCyan = Color(0xFF38BDF8)
val CyberWarn = Color(0xFFFBBF24)
val CyberText = Color(0xFFE5ECF4)
val CyberMuted = Color(0xFF8B9AB0)

private val DarkScheme = darkColorScheme(
    primary = FlipperOrange,
    onPrimary = Color.Black,
    secondary = KaliGreen,
    onSecondary = Color.Black,
    tertiary = CyberCyan,
    background = CyberBlack,
    onBackground = CyberText,
    surface = CyberSurface,
    onSurface = CyberText,
    surfaceVariant = CyberSurfaceAlt,
    onSurfaceVariant = CyberMuted
)

@Composable
fun DeaphFlipperTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkScheme, content = content)
}
