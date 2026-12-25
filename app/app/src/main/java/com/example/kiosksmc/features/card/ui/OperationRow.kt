@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.kiosksmc.features.card.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.kiosksmc.R
import com.example.kiosksmc.core.designsystem.Glyph
import com.example.kiosksmc.core.ui.displayTime
import com.example.kiosksmc.features.card.domain.CardOperation

@Composable
internal fun OperationRow(operation: CardOperation, visible: Boolean, click: () -> Unit) {
    val incoming = (operation.confirmedDelta ?: 0) > 0
    val success = operation.status == "SUCCEEDED"
    val color =
        if (!success) MaterialTheme.colorScheme.onSurfaceVariant
        else if (incoming) MaterialTheme.colorScheme.tertiary
        else MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = click,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = .94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f)),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(17.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (incoming) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Glyph(
                    if (!operation.financial) R.drawable.ic_shield
                    else if (incoming) R.drawable.ic_arrow_down else R.drawable.ic_arrow_up,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(operationLabel(operation.type), style = MaterialTheme.typography.titleSmall)
                Text(
                    displayTime(operation.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!success)
                    Text(
                        operationStatus(operation.status),
                        style = MaterialTheme.typography.labelSmall,
                        color =
                            if (operation.status == "FAILED") MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                    )
            }
            if (operation.financial)
                Text(
                    operationAmount(operation, visible),
                    style = MaterialTheme.typography.labelLarge,
                    color = color,
                    maxLines = 1,
                )
            else
                Glyph(
                    R.drawable.ic_chevron,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
        }
    }
}
