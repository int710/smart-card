package com.example.kiosksmc.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun IosPanel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    if (onClick == null)
        Surface(
            modifier,
            shape = RoundedCornerShape(26.dp),
            color = colors.surface.copy(alpha = .94f),
            contentColor = colors.onSurface,
            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = .6f)),
            content = content,
        )
    else
        Surface(
            onClick,
            modifier,
            shape = RoundedCornerShape(26.dp),
            color = colors.surface.copy(alpha = .94f),
            contentColor = colors.onSurface,
            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = .6f)),
            content = content,
        )
}
