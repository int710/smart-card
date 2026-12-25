@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.kiosksmc.features.card.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.kiosksmc.R
import com.example.kiosksmc.app.contract.HistoryFilter
import com.example.kiosksmc.app.contract.LockerActions
import com.example.kiosksmc.app.contract.LockerUiState
import com.example.kiosksmc.core.designsystem.EmptyPanel
import com.example.kiosksmc.core.designsystem.Glyph
import com.example.kiosksmc.core.designsystem.IosPill
import com.example.kiosksmc.core.designsystem.Notice
import com.example.kiosksmc.core.designsystem.SectionTitle
import com.example.kiosksmc.core.designsystem.SmallEmpty
import com.example.kiosksmc.core.ui.displayDate
import com.example.kiosksmc.features.card.domain.CardOperation

@Composable
internal fun HistoryScreen(
    state: LockerUiState,
    actions: LockerActions,
    receipt: (CardOperation) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { SectionTitle("Lịch sử hoạt động", "Theo dõi từng giao dịch của thẻ", large = true) }
        if (state.cards.isEmpty())
            item {
                EmptyPanel(
                    R.drawable.ic_history,
                    "Chưa có lịch sử",
                    "Bạn cần có thẻ được liên kết với hồ sơ trước.",
                )
            }
        else {
            item { CardSelector(state, actions) }
            item {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HistoryFilter.entries.forEach { filter ->
                        IosPill(filter.title, state.filter == filter, { actions.setFilter(filter) })
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Đã tải ${state.operations.size}/${state.totalOperations} hoạt động",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = actions::toggleBalance) {
                        Glyph(
                            if (state.balanceVisible) R.drawable.ic_eye else R.drawable.ic_eye_off,
                            if (state.balanceVisible) "Ẩn số tiền" else "Hiện số tiền",
                        )
                    }
                }
            }
            state.historyError?.let {
                item { Notice(it, error = true, action = "Thử lại", onAction = actions::refresh) }
            }
            val groups = state.visibleOperations.groupBy { displayDate(it.createdAt) }
            if (groups.isEmpty())
                item {
                    SmallEmpty(
                        if (state.loadingMore || state.refreshing) "Đang tải lịch sử…"
                        else "Chưa có hoạt động phù hợp trong dữ liệu đã tải."
                    )
                }
            groups.forEach { (date, operations) ->
                item(key = "date-$date") {
                    Text(
                        date,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(operations, key = { it.id }) { operation ->
                    OperationRow(operation, state.balanceVisible) { receipt(operation) }
                }
            }
            if (state.page + 1 < state.totalPages)
                item {
                    OutlinedButton(
                        onClick = actions::loadMore,
                        enabled = !state.loadingMore && !state.refreshing,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (state.loadingMore) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Tải thêm hoạt động")
                    }
                }
            item {
                Text(
                    "Bộ lọc áp dụng cho các hoạt động đã tải. Giao dịch đang xử lý hoặc chờ đối soát chưa được tính vào biến động số dư thành công.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
