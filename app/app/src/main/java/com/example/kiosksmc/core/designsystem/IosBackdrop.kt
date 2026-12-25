package com.example.kiosksmc.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@Composable
internal fun Modifier.iosBackdrop(): Modifier {
    val colors = MaterialTheme.colorScheme
    return drawWithCache {
        val glow =
            Brush.radialGradient(
                listOf(colors.primary.copy(alpha = .11f), Color.Transparent),
                center = Offset(size.width * .94f, size.height * .05f),
                radius = size.width * .95f,
            )
        val lowerGlow =
            Brush.radialGradient(
                listOf(colors.primary.copy(alpha = .045f), Color.Transparent),
                center = Offset(0f, size.height * .75f),
                radius = size.width * .8f,
            )
        onDrawBehind {
            drawRect(colors.background)
            drawRect(glow)
            drawRect(lowerGlow)
        }
    }
}
