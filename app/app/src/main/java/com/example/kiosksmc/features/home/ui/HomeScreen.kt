@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.kiosksmc.features.home.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.kiosksmc.core.designsystem.MoneyMetric
import com.example.kiosksmc.core.designsystem.Notice
import com.example.kiosksmc.core.designsystem.QuickAction
import com.example.kiosksmc.core.designsystem.SectionTitle
import com.example.kiosksmc.core.designsystem.SmallEmpty
import com.example.kiosksmc.features.card.domain.CardOperation
import com.example.kiosksmc.features.card.domain.LockerCard
import com.example.kiosksmc.features.card.ui.CardSelector
import com.example.kiosksmc.features.card.ui.OperationRow
import com.example.kiosksmc.features.card.ui.SyncNote
import com.example.kiosksmc.features.card.ui.WalletCard
import com.example.kiosksmc.features.payment.ui.TopupPanel

@Composable
internal fun HomeScreen(
    state: LockerUiState,
    actions: LockerActions,
    help: () -> Unit,
    details: (LockerCard) -> Unit,
    receipt: (CardOperation) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    "Xin chào, ${state.profile?.fullName?.trim()?.substringAfterLast(' ')}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Ví của bạn", style = MaterialTheme.typography.headlineLarge)
            }
        }
        if (state.cards.isNotEmpty()) {
            if (state.cards.size > 1) item { CardSelector(state, actions) }
            state.selectedCard?.let { card ->
                item {
                    WalletCard(
                        card,
                        state.balanceVisible,
                        actions::toggleBalance,
                        { details(card) },
                    )
                }
                item { SyncNote(card) }
                item { TopupPanel(state, actions) }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickAction("Thẻ của tôi", R.drawable.ic_cards, Modifier.weight(1f)) {
                        actions.navigate(Destination.CARDS)
                    }
                    QuickAction("Lịch sử", R.drawable.ic_history, Modifier.weight(1f)) {
                        actions.navigate(Destination.HISTORY)
                    }
                    QuickAction("Hướng dẫn", R.drawable.ic_shield, Modifier.weight(1f), help)
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle(
                        "Dòng tiền",
                        "${state.operations.size}/${state.totalOperations} hoạt động đã tải",
                    )
                    val deltas = state.operations.mapNotNull { it.confirmedDelta }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MoneyMetric(
                            "Tiền vào",
                            deltas.filter { it > 0 }.sum(),
                            true,
                            state.balanceVisible,
                            Modifier.weight(1f),
                        )
                        MoneyMetric(
                            "Tiền ra",
                            -deltas.filter { it < 0 }.sum(),
                            false,
                            state.balanceVisible,
                            Modifier.weight(1f),
                        )
                    }
                    Text(
                        "Chỉ tính giao dịch thành công trong các hoạt động đã tải của thẻ đang chọn.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Hoạt động gần đây",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { actions.navigate(Destination.HISTORY) }) {
                        Text("Xem tất cả")
                    }
                }
            }
            if (state.historyError != null)
                item {
                    Notice(
                        state.historyError,
                        error = true,
                        action = "Thử lại",
                        onAction = actions::refresh,
                    )
                }
            if (state.operations.isEmpty() && state.historyError == null)
                item {
                    SmallEmpty(
                        if (state.refreshing || state.loadingMore) "Đang tải hoạt động…"
                        else "Thẻ chưa có hoạt động được ghi nhận."
                    )
                }
            items(state.operations.take(4), key = { it.id }) { operation ->
                OperationRow(operation, state.balanceVisible) { receipt(operation) }
            }
        } else
            item {
                EmptyPanel(
                    R.drawable.ic_cards,
                    "Sẵn sàng cho chiếc thẻ đầu tiên",
                    "Hồ sơ của bạn đã được liên kết. Liên hệ quản trị viên để được cấp và kích hoạt thẻ.",
                )
            }
        item {
            Surface(
                onClick = help,
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Glyph(R.drawable.ic_shield, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            "An toàn từ chính chiếc thẻ",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            "Nạp tiền và thay đổi thông tin trên thẻ tại trạm với xác minh PIN.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Glyph(R.drawable.ic_chevron)
                }
            }
        }
    }
}
