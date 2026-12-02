package com.mmwtl.atlascodecfix

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

@Composable
fun AtlasCodecFixTheme(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val scaledDensity = remember(density.density, density.fontScale) {
        Density(
            density = density.density * APP_UI_SCALE,
            fontScale = density.fontScale
        )
    }
    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = appColors,
            typography = appTypography,
            content = content
        )
    }
}

private const val APP_UI_SCALE = 1.5f

private val appColors = darkColorScheme(
    primary = Color(0xFF7893A0),
    onPrimary = Color(0xFF071014),
    secondaryContainer = Color(0xFF2B353B),
    onSecondaryContainer = Color(0xFFDCE6EC),
    background = Color(0xFF171717),
    onBackground = Color(0xFFF5F5F5),
    surface = Color(0xFF232323),
    onSurface = Color(0xFFF5F5F5),
    surfaceVariant = Color(0xFF303030),
    onSurfaceVariant = Color(0xFFB8B8B8),
    outline = Color(0xFF666666),
    outlineVariant = Color(0xFF383838),
    error = Color(0xFFD98282),
    onError = Color(0xFF171717)
)

private val appTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium
    ),
    labelMedium = TextStyle(
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium
    )
)
