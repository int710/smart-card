package com.example.kiosksmc.features.payment.domain

data class TopupOrder(
    val id: String,
    val cardId: String,
    val amount: Long,
    val paymentStatus: String,
    val creditStatus: String,
    val orderUrl: String?,
    val expiresAtMs: Long? = null,
    val provider: String = "SEPAY",
) {
    val paymentUrl: String?
        get() = orderUrl.takeIf { provider == "SEPAY" }

    fun expired(nowMs: Long) = expiresAtMs != null && nowMs >= expiresAtMs

    fun payableAt(nowMs: Long) =
        paymentStatus == "PENDING" && creditStatus == "WAITING" && paymentUrl != null &&
            !expired(nowMs)

    val canOpenCheckout: Boolean
        get() = payableAt(System.currentTimeMillis())

    val label: String get() = labelAt(System.currentTimeMillis())

    fun labelAt(nowMs: Long): String =
            when {
                creditStatus == "CREDITED" -> "Đã nạp vào thẻ"
                creditStatus in setOf("PROCESSING", "REVIEW") ->
                    "Đang xử lý / cần đối soát tại trạm"
                paymentStatus == "PAID" -> "Đã thanh toán · chờ nhận tại trạm"
                paymentStatus == "FAILED" -> "Thanh toán đã hủy / thất bại"
                expired(nowMs) -> "Đơn hết hạn · chờ xác nhận giao dịch"
                else -> "Chờ xác nhận thanh toán"
            }
}
