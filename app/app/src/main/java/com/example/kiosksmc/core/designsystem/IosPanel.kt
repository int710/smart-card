package com.example.kiosksmc.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun IosPanel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    val border = BorderStroke(1.dp, colors.outlineVariant)
    if (onClick == null)
        Surface(
            modifier,
            shape = shape,
            color = colors.surface,
            contentColor = colors.onSurface,
            border = border,
            content = content,
        )
    else
        Surface(
            onClick,
            modifier,
            shape = shape,
            color = colors.surface,
            contentColor = colors.onSurface,
            border = border,
            content = content,
        )
}
