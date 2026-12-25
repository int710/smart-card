@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.kiosksmc.features.card.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.kiosksmc.R
import com.example.kiosksmc.app.contract.Destination
import com.example.kiosksmc.app.contract.LockerActions
import com.example.kiosksmc.app.contract.LockerUiState
import com.example.kiosksmc.core.designsystem.EmptyPanel
import com.example.kiosksmc.core.designsystem.Glyph
import com.example.kiosksmc.core.designsystem.Notice
import com.example.kiosksmc.core.designsystem.SectionTitle
import com.example.kiosksmc.features.card.domain.LockerCard

@Composable
internal fun CardsScreen(
    state: LockerUiState,
    actions: LockerActions,
    details: (LockerCard) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            SectionTitle(
                "Thẻ của tôi",
                "${state.cards.size} thẻ liên kết với hồ sơ của bạn",
                large = true,
            )
        }
        if (state.cards.isEmpty())
            item {
                EmptyPanel(
                    R.drawable.ic_cards,
                    "Chưa có thẻ",
                    "Quản trị viên sẽ cấp thẻ cho hồ sơ của bạn tại trạm.",
                )
            }
        items(state.cards, key = { it.id }) { card ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WalletCard(
                    card,
                    state.balanceVisible,
                    actions::toggleBalance,
                    {
                        actions.selectCard(card.id)
                        details(card)
                    },
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (state.selectedCardId == card.id) "Thẻ đang xem" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            actions.selectCard(card.id)
                            actions.navigate(Destination.HISTORY)
                        }
                    ) {
                        Text("Xem lịch sử")
                        Glyph(R.drawable.ic_chevron, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        item {
            Notice(
                "Trạng thái và số dư phản ánh lần đồng bộ gần nhất. PIN bị khóa trên chip cần được kiểm tra bằng thẻ tại trạm."
            )
        }
    }
}
