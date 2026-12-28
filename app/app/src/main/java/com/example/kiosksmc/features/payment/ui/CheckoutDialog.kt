package com.example.kiosksmc.features.payment.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.kiosksmc.core.ui.money
import com.example.kiosksmc.features.payment.domain.TopupOrder
import kotlinx.coroutines.delay

@Composable
internal fun CheckoutDialog(
    order: TopupOrder,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onOpenPayment: () -> Unit,
    onRefresh: () -> Unit,
) {
    val now by produceState(System.currentTimeMillis(), order.expiresAtMs, order.paymentStatus) {
        while (order.expiresAtMs != null && order.payableAt(value)) {
            delay(1000)
            value = System.currentTimeMillis()
        }
    }
    val payable = order.payableAt(now)
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        containerColor = colors.surface,
        shape = MaterialTheme.shapes.medium,
        onDismissRequest = onDismiss,
        title = {
            Text("SePay Sandbox",
                style = MaterialTheme.typography.titleLarge, color = colors.primary)
        },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(money(order.amount), style = MaterialTheme.typography.headlineSmall)
                Text(order.id, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                if (payable) {
                    Text("Mở trang SePay để xem QR và mô phỏng thanh toán Sandbox.")
                    order.expiresAtMs?.let {
                        val seconds = (it - now + 999) / 1000
                        Text("Đơn còn ${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
                            style = MaterialTheme.typography.labelLarge, color = colors.primary)
                    }
                    Text(
                        "Giao dịch thử nghiệm. QR hiển thị trên trang SePay.",
                        textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    Text(order.labelAt(now), textAlign = TextAlign.Center)
                    if (order.paymentStatus == "PAID" && order.creditStatus == "WAITING")
                        Text("Mang đúng thẻ đến trạm, nhập PIN để nhận tiền vào chip.")
                    else if (order.paymentStatus == "FAILED")
                        Text("Chưa cộng tiền vào thẻ. Kiểm tra lịch sử ví. Nếu chưa bị trừ tiền, đóng cửa sổ và tạo đơn mới.")
                    else if (order.paymentStatus == "PENDING")
                        Text("Kiểm tra đơn và lịch sử ví trước khi tạo đơn mới. Nếu đã bị trừ tiền, không thanh toán lại.")
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (order.creditStatus != "CREDITED")
                    TextButton(onClick = onRefresh, enabled = !busy) {
                        Text(if (busy) "Đang kiểm tra…" else "Kiểm tra đơn")
                    }
            }
        },
        confirmButton = {
            if (payable)
                Button(onClick = onOpenPayment, enabled = !busy) { Text("Mở trang thanh toán") }
            else TextButton(onClick = onDismiss) { Text("Đóng") }
        },
        dismissButton = {
            if (payable) TextButton(onClick = onDismiss) { Text("Đóng") }
        },
    )
}
