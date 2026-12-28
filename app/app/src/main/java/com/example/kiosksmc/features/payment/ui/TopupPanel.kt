package com.example.kiosksmc.features.payment.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.kiosksmc.app.contract.LockerActions
import com.example.kiosksmc.app.contract.LockerUiState
import com.example.kiosksmc.core.designsystem.IosPanel
import com.example.kiosksmc.features.payment.domain.TopupOrder
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.delay

@Composable
fun TopupPanel(state: LockerUiState, actions: LockerActions) {
    val card = state.selectedCard ?: return
    var amount by
        rememberSaveable(card.id, state.profile?.code, state.serverUrl) { mutableStateOf("100000") }
    // Giữ mã yêu cầu khi thử lại hoặc dựng lại màn hình để tránh tạo đơn trùng.
    var requestKey by
        rememberSaveable(card.id, state.profile?.code, state.serverUrl, amount) {
            mutableStateOf(UUID.randomUUID().toString())
        }
    val context = LocalContext.current
    fun openPayment(order: TopupOrder) {
        if (!order.canOpenCheckout) return
        val url = order.paymentUrl ?: return
        runCatching {
            val intent =
                Intent(context, SePayCheckoutActivity::class.java).putExtra("url",url).putExtra("server",state.serverUrl)
            context.startActivity(intent)
        }
            .onFailure {
                Toast.makeText(context, "Không mở được trang thanh toán.", Toast.LENGTH_LONG).show()
            }
    }
    val money = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")) }
    val orders =
        remember(state.topups, card.id) { state.topups.filter { it.cardId == card.id }.take(10) }
    val requestAmount = amount.toLongOrNull()
    val now by produceState(System.currentTimeMillis(), orders) {
        while (true) {
            value = System.currentTimeMillis()
            val next = orders.mapNotNull { it.expiresAtMs }.filter { it > value }.minOrNull() ?: break
            delay(next - value)
        }
    }
    val colors = MaterialTheme.colorScheme
    IosPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Nạp tiền qua SePay", style = MaterialTheme.typography.titleLarge)
            if (card.pinChangeRequired || card.lifecycle == "ISSUED_INACTIVE") {
                Text(
                    "Mang thẻ đến trạm để đổi PIN mặc định trước khi nạp tiền.",
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                "Sau khi thanh toán, mang đúng thẻ đến trạm và nhập PIN để nhận tiền.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            OutlinedTextField(
                value = amount,
                onValueChange = { value ->
                    if (value.length <= 7 && value.all { it.isDigit() }) amount = value
                },
                label = { Text("Số tiền (đ)") },
                singleLine = true,
                enabled = !state.paymentBusy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { requestAmount?.let { actions.createTopup(it, requestKey) } },
                enabled =
                    card.usable &&
                        !state.paymentBusy &&
                        requestAmount != null &&
                        requestAmount in 1_000L..5_000_000L,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(if (state.paymentBusy) "Đang xử lý…" else "Tạo đơn SePay")
            }
            state.paymentError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (orders.isNotEmpty())
                Text("Đơn nạp gần đây", style = MaterialTheme.typography.titleSmall)
            orders.forEach { order ->
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (state.balanceVisible) "${money.format(order.amount)}đ" else "••••••",
                        style = MaterialTheme.typography.titleMedium)
                    Text(order.labelAt(now), style = MaterialTheme.typography.bodyMedium,
                        color = when {
                            order.paymentStatus == "PAID" -> colors.tertiary
                            order.paymentStatus == "FAILED" -> colors.error
                            else -> colors.onSurfaceVariant
                        })
                    Text(order.id, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (order.payableAt(now)) {
                        TextButton(onClick = { actions.showCheckout(order.id) }, enabled = !state.paymentBusy) { Text("Xem thanh toán") }
                        TextButton(onClick = { openPayment(order) }, enabled = !state.paymentBusy) {
                            Text("Mở trang thanh toán")
                        }
                    }
                    if (order.creditStatus != "CREDITED")
                        TextButton(
                            onClick = { actions.refreshTopup(order.id) },
                            enabled = !state.paymentBusy,
                        ) {
                            Text("Kiểm tra đơn")
                        }
                }
            }
            if (orders.isNotEmpty()) TextButton(
                onClick = {
                    requestKey = UUID.randomUUID().toString()
                    Toast.makeText(context, "Sẵn sàng tạo đơn mới.", Toast.LENGTH_SHORT).show()
                },
                enabled = !state.paymentBusy,
            ) {
                Text("Bắt đầu đơn khác")
            }
        }
    }
    state.topups.firstOrNull {
        it.id == state.checkoutOrderId && it.cardId == card.id
    }?.let { order ->
        key(order.id) {
            CheckoutDialog(
                order = order,
                busy = state.paymentBusy,
                error = state.paymentError,
                onDismiss = {
                    // Đơn đã bị từ chối không thể thanh toán lại. Giữ nguyên khóa nếu chỉ lỗi mạng.
                    if (order.paymentStatus == "FAILED") requestKey = UUID.randomUUID().toString()
                    actions.dismissCheckout()
                },
                onOpenPayment = { openPayment(order) },
                onRefresh = { actions.refreshTopup(order.id) },
            )
        }
    }

}
