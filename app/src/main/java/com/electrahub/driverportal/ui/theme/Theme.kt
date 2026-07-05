package com.electrahub.driverportal.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ElectraBlue = Color(0xFF2837E5)
val ElectraInk = Color(0xFF111827)
val ElectraMint = Color(0xFF18A999)
val ElectraOrange = Color(0xFFF59E0B)
val ElectraSurface = Color(0xFFF7F8FC)

private val LightColors: ColorScheme = lightColorScheme(
    primary = ElectraBlue,
    secondary = ElectraMint,
    tertiary = ElectraOrange,
    background = ElectraSurface,
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = ElectraInk,
    onSurface = ElectraInk
)

private val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF8EA0FF),
    secondary = Color(0xFF4DD7C8),
    tertiary = Color(0xFFFFBE55),
    background = Color(0xFF0F172A),
    surface = Color(0xFF172033),
    onPrimary = Color(0xFF09111F),
    onSecondary = Color(0xFF061B18),
    onBackground = Color(0xFFE5E7EB),
    onSurface = Color(0xFFE5E7EB)
)

@Composable
fun ElectraHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}

