package com.pribadi.teledrive

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFFC6613F), onPrimary = Color.White,
    primaryContainer = Color(0xFFF3E3DA), onPrimaryContainer = Color(0xFF5A2A18),
    background = Color(0xFFF5F4EE), onBackground = Color(0xFF1F1E1D),
    surface = Color(0xFFFBFAF7), onSurface = Color(0xFF1F1E1D),
    surfaceVariant = Color(0xFFEBE8DE), onSurfaceVariant = Color(0xFF6F6D66),
    outlineVariant = Color(0xFFDDD9CC),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFD97757), onPrimary = Color(0xFF2A1208),
    primaryContainer = Color(0xFF4A372E), onPrimaryContainer = Color(0xFFF3DDD2),
    background = Color(0xFF262624), onBackground = Color(0xFFF0EEE6),
    surface = Color(0xFF30302E), onSurface = Color(0xFFF0EEE6),
    surfaceVariant = Color(0xFF3A3A37), onSurfaceVariant = Color(0xFFA3A199),
    outlineVariant = Color(0xFF45443F),
)

private val Serif = FontFamily.Serif
private val Type = Typography(
    headlineMedium = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 30.sp, lineHeight = 36.sp),
    titleLarge = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp),
)

@Composable
fun TeleTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography = Type,
        content = content,
    )
}
