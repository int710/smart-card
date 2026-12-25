package com.example.kiosksmc.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Light =
    lightColorScheme(
        primary = Color(0xFF0066E5),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE2EEFF),
        onPrimaryContainer = Color(0xFF0057C5),
        secondary = Color(0xFF007AFF),
        secondaryContainer = Color(0xFFE2EEFF),
        onSecondaryContainer = Color(0xFF0057C5),
        tertiary = Color(0xFF218260),
        background = Color(0xFFF2F6FC),
        surface = Color.White,
        onSurface = Color(0xFF14263F),
        onSurfaceVariant = Color(0xFF5E718A),
        surfaceVariant = Color(0xFFEAF0F8),
        outline = Color(0xFFD2DEED),
        outlineVariant = Color(0xFFE4ECF6),
        error = Color(0xFFC23949),
        errorContainer = Color(0xFFFFEBEF),
    )
private val Dark =
    darkColorScheme(
        primary = Color(0xFF78B9FF),
        onPrimary = Color(0xFF002E65),
        primaryContainer = Color(0xFF16385F),
        onPrimaryContainer = Color(0xFFCCE5FF),
        secondary = Color(0xFF78B9FF),
        secondaryContainer = Color(0xFF16385F),
        onSecondaryContainer = Color(0xFFCCE5FF),
        tertiary = Color(0xFF78DDB1),
        background = Color(0xFF091321),
        surface = Color(0xFF142338),
        onSurface = Color(0xFFEDF4FF),
        onSurfaceVariant = Color(0xFFA2B3C9),
        surfaceVariant = Color(0xFF1A2D44),
        outline = Color(0xFF354C68),
        outlineVariant = Color(0xFF243A54),
        error = Color(0xFFFFA9B6),
        errorContainer = Color(0xFF4D2532),
    )

@Composable
fun KioskSMCTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val palette = if (darkTheme) Dark else Light
    MaterialTheme(
        colorScheme = palette,
        typography = Typography,
        shapes =
            Shapes(
                small = RoundedCornerShape(16.dp),
                medium = RoundedCornerShape(22.dp),
                large = RoundedCornerShape(28.dp),
                extraLarge = RoundedCornerShape(34.dp),
            ),
    ) {
        // Translucent surfaces do not match Material's automatic contentColorFor lookup.
        CompositionLocalProvider(LocalContentColor provides palette.onSurface, content = content)
    }
}
