@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.kiosksmc.features.payment.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import com.example.kiosksmc.core.designsystem.Detail
import com.example.kiosksmc.core.designsystem.Notice
import com.example.kiosksmc.core.designsystem.SectionTitle
import com.example.kiosksmc.core.ui.displayTime
import com.example.kiosksmc.core.ui.money
import com.example.kiosksmc.features.card.domain.CardOperation
import com.example.kiosksmc.features.card.ui.operationAmount
import com.example.kiosksmc.features.card.ui.operationLabel
import com.example.kiosksmc.features.card.ui.operationStatus

@Composable
internal fun ReceiptDetails(operation: CardOperation, cardId: String, visible: Boolean) {
    LazyColumn(
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            SectionTitle(
                operationLabel(operation.type),
                operationStatus(operation.status),
                large = true,
            )
        }
        if (operation.financial)
            item {
                Text(
                    operationAmount(operation, visible),
                    style = MaterialTheme.typography.headlineLarge,
                    color =
                        if (operation.status == "SUCCEEDED" && (operation.confirmedDelta ?: 0) > 0)
                            MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurface,
                )
            }
        item { HorizontalDivider() }
        item { SelectionContainer { Detail("Mã giao dịch", operation.id) } }
        item { Detail("Mã thẻ", cardId) }
        item { Detail("Thời gian tạo", displayTime(operation.createdAt)) }
        operation.completedAt?.let { item { Detail("Thời gian hoàn tất", displayTime(it)) } }
        if (operation.financial) {
            item {
                Detail(
                    "Số dư trước giao dịch",
                    if (visible) money(operation.beforeBalance) else "••••••",
                )
            }
            item {
                Detail(
                    "Số dư sau giao dịch",
                    if (visible) money(operation.afterBalance) else "••••••",
                )
            }
        }
        if (operation.status != "SUCCEEDED")
            item {
                Notice(
                    "${operationStatus(operation.status)}. Số tiền hiển thị chưa được ghi nhận là biến động thành công của ví."
                )
            }
    }
}
