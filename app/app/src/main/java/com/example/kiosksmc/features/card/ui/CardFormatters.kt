package com.example.kiosksmc.features.card.ui

import com.example.kiosksmc.core.ui.money
import com.example.kiosksmc.features.card.domain.CardOperation

fun displayCardId(value: String): String =
    if (value.length == 20 && value.startsWith("KIOSK"))
        "${value.take(5)} ${value.substring(5,13)} ${value.substring(13)}"
    else value.chunked(4).joinToString(" ")

fun lifecycleLabel(status: String) =
    when (status) {
        "ACTIVE" -> "Đang hoạt động"
        "ISSUED_INACTIVE" -> "Cần đổi PIN mặc định"
        "PERSONALIZING" -> "Đang cấp phát"
        "LOCKED" -> "Đã khóa quản trị"
        "REVOKED" -> "Đã thu hồi"
        else -> "Chưa sẵn sàng"
    }

fun operationLabel(type: String) =
    when (type) {
        "TOPUP" -> "Nạp tiền vào thẻ"
        "PAYMENT" -> "Thanh toán"
        "RENTAL_START" -> "Gửi đồ vào tủ"
        "RENTAL_END" -> "Lấy đồ khỏi tủ"
        "PHOTO_WRITE" -> "Cập nhật ảnh thẻ"
        "PROFILE_WRITE" -> "Cập nhật thông tin thẻ"
        "PIN_CREATE" -> "Đổi PIN lần đầu"
        "PIN_CHANGE" -> "Đổi PIN thẻ"
        "ADMIN_RESET_PIN" -> "Đặt lại PIN"
        "ADMIN_LOCK" -> "Khóa thẻ"
        "ADMIN_UNLOCK" -> "Mở khóa thẻ"
        "ADMIN_REVOKE" -> "Thu hồi thẻ"
        "ADMIN_RESTORE" -> "Khôi phục thẻ"
        else -> "Cập nhật thẻ"
    }

fun operationStatus(status: String) =
    when (status) {
        "SUCCEEDED" -> "Thành công"
        "PENDING" -> "Đang xử lý"
        "FAILED" -> "Không thành công"
        else -> "Chờ đối soát"
    }

fun operationAmount(operation: CardOperation, visible: Boolean): String {
    if (!operation.financial) return ""
    if (!visible) return "••••••"
    return operation.confirmedDelta?.let {
        (if (it > 0) "+" else if (it < 0) "−" else "") + money(kotlin.math.abs(it))
    } ?: operation.amount?.let { money(it) } ?: "Chưa xác nhận"
}
