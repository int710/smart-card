@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.kiosksmc.features.card.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.kiosksmc.R
import com.example.kiosksmc.app.contract.LockerActions
import com.example.kiosksmc.app.contract.LockerUiState
import com.example.kiosksmc.core.designsystem.Glyph
import com.example.kiosksmc.core.designsystem.IosPill
import com.example.kiosksmc.core.ui.displayTime
import com.example.kiosksmc.features.card.domain.LockerCard

@Composable
internal fun WalletCard(
    card: LockerCard,
    visible: Boolean,
    toggle: () -> Unit,
    details: () -> Unit,
) {
    MemberCard(card, visible, toggleBalance = toggle, openDetails = details)
}

@Composable
internal fun CardSelector(state: LockerUiState, actions: LockerActions) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.cards.forEach { card ->
            IosPill(
                card.id,
                state.selectedCardId == card.id,
                { actions.selectCard(card.id) },
                R.drawable.ic_cards,
            )
        }
    }
}

@Composable
internal fun SyncNote(card: LockerCard) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Glyph(
            R.drawable.ic_cloud,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Đồng bộ từ thẻ: ${displayTime(card.lastSyncedAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
