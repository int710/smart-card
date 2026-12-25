package com.example.kiosksmc.features.payment.ui

import android.content.Intent
import android.net.Uri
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
import com.example.kiosksmc.core.ui.money
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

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
    val money = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")) }
    val orders =
        remember(state.topups, card.id) { state.topups.filter { it.cardId == card.id }.take(10) }
    val requestAmount = amount.toLongOrNull()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Nạp tiền qua ZaloPay", style = MaterialTheme.typography.titleMedium)
            Text(
                "Demo sandbox · thanh toán bằng tài khoản hoặc thẻ thử nghiệm ZaloPay.",
                style = MaterialTheme.typography.bodySmall,
            )
            if (card.pinChangeRequired || card.lifecycle == "ISSUED_INACTIVE") {
                Text(
                    "Mang thẻ đến trạm để đổi PIN mặc định trước khi nạp tiền.",
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                "Thanh toán trên app, sau đó mang đúng thẻ đến trạm và nhập PIN để nhận tiền. Số dư chip chỉ tăng sau khi nhận.",
                style = MaterialTheme.typography.bodySmall,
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
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.paymentBusy) "Đang xử lý…" else "Tạo đơn ZaloPay")
            }
            state.paymentError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (orders.isNotEmpty())
                Text("Đơn nạp gần đây", style = MaterialTheme.typography.titleSmall)
            orders.forEach { order ->
                HorizontalDivider()
                Text(
                    if (state.balanceVisible) "${money.format(order.amount)}đ · ${order.label}"
                    else "•••••• · ${order.label}"
                )
                Text(order.id, style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (order.paymentStatus == "PENDING" && order.orderUrl != null)
                        TextButton(
                            onClick = {
                                val uri = Uri.parse(order.orderUrl)
                                val host = uri.host.orEmpty()
                                if (
                                    uri.scheme == "https" &&
                                        (host == "zalopay.vn" || host.endsWith(".zalopay.vn"))
                                ) {
                                    runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                        }
                                        .onFailure {
                                            Toast.makeText(
                                                    context,
                                                    "Không mở được trình duyệt thanh toán.",
                                                    Toast.LENGTH_LONG,
                                                )
                                                .show()
                                        }
                                }
                            }
                        ) {
                            Text("Mở thanh toán")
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
            TextButton(
                onClick = { requestKey = UUID.randomUUID().toString() },
                enabled = !state.paymentBusy,
            ) {
                Text("Bắt đầu đơn khác")
            }
        }
    }
}
