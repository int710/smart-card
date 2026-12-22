package com.example.kiosksmc.ui

import com.example.kiosksmc.data.CardOperation
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val vi = Locale.forLanguageTag("vi-VN")
fun money(value: Long?): String = value?.let { NumberFormat.getIntegerInstance(vi).format(it) + "đ" } ?: "Chưa đồng bộ"
fun displayTime(value: String?): String = try {
    DateTimeFormatter.ofPattern("HH:mm · dd/MM/yyyy", vi).withZone(ZoneId.systemDefault()).format(Instant.parse(value))
} catch (_: Exception) { "Chưa có thời gian cập nhật" }
fun displayDate(value: String?): String = try {
    DateTimeFormatter.ofPattern("dd/MM/yyyy", vi).withZone(ZoneId.systemDefault()).format(Instant.parse(value))
} catch (_: Exception) { "Chưa xác định" }
fun birthDate(value: String): String = try { java.time.LocalDate.parse(value).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) } catch (_: Exception) { "Chưa có thông tin" }
fun initials(name: String): String = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.takeLast(2).map { it.first().uppercaseChar() }.joinToString("").ifEmpty { "K" }
fun lifecycleLabel(status: String) = when (status) {
    "ACTIVE" -> "Đang hoạt động"
    "ISSUED_INACTIVE" -> "Chờ kích hoạt"
    "PERSONALIZING" -> "Đang cấp phát"
    "LOCKED" -> "Đã khóa quản trị"
    "REVOKED" -> "Đã thu hồi"
    else -> "Chưa sẵn sàng"
}
fun operationLabel(type: String) = when (type) {
    "TOPUP" -> "Nạp tiền vào thẻ"
    "PAYMENT" -> "Thanh toán"
    "RENTAL_START" -> "Gửi đồ vào tủ"
    "RENTAL_END" -> "Lấy đồ khỏi tủ"
    "PHOTO_WRITE" -> "Cập nhật ảnh thẻ"
    "PROFILE_WRITE" -> "Cập nhật thông tin thẻ"
    "PIN_CREATE" -> "Kích hoạt PIN"
    "PIN_CHANGE" -> "Đổi PIN thẻ"
    "ADMIN_RESET_PIN" -> "Đặt lại PIN"
    "ADMIN_LOCK" -> "Khóa thẻ"
    "ADMIN_UNLOCK" -> "Mở khóa thẻ"
    "ADMIN_REVOKE" -> "Thu hồi thẻ"
    "ADMIN_RESTORE" -> "Khôi phục thẻ"
    else -> "Cập nhật thẻ"
}
fun operationStatus(status: String) = when (status) { "SUCCEEDED" -> "Thành công"; "PENDING" -> "Đang xử lý"; "FAILED" -> "Không thành công"; else -> "Chờ đối soát" }
fun operationAmount(operation: CardOperation, visible: Boolean): String {
    if (!operation.financial) return ""
    if (!visible) return "••••••"
    return operation.confirmedDelta?.let { (if (it > 0) "+" else if (it < 0) "−" else "") + money(kotlin.math.abs(it)) }
        ?: operation.amount?.let { money(it) } ?: "Chưa xác nhận"
}
