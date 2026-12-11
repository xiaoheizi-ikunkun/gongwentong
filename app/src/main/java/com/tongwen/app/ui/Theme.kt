package com.tongwen.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Blue = Color(0xFF1F4E79)
private val BlueLight = Color(0xFF2E6DA4)

private val Light = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE9F7),
    onPrimaryContainer = Color(0xFF0B2A45),
    secondary = Color(0xFF54687D),
    background = Color(0xFFF6F7F9),
    surface = Color.White,
    onSurface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFFEDF1F6),
    onSurfaceVariant = Color(0xFF5A6068),
    outline = Color(0xFFC9CFD6),
    outlineVariant = Color(0xFFE3E7EC),
    error = Color(0xFFB3261E),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF9DC3E8),
    onPrimary = Color(0xFF0B2A45),
    primaryContainer = Color(0xFF1B3B57),
    onPrimaryContainer = Color(0xFFD6E6F6),
    secondary = Color(0xFFB6C6D6),
    background = Color(0xFF121417),
    surface = Color(0xFF1A1D21),
    onSurface = Color(0xFFE6E8EB),
    surfaceVariant = Color(0xFF242830),
    onSurfaceVariant = Color(0xFFB0B6BE),
    outline = Color(0xFF3C4249),
    outlineVariant = Color(0xFF2A2F35),
    error = Color(0xFFF2B8B5),
)

@Composable
fun TongwenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        content = content,
    )
}

/** 品牌色，供少数需要硬编码的地方用 */
val Brand = Blue
val BrandLight = BlueLight
