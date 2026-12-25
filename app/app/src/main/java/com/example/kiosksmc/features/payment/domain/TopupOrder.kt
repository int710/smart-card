package com.example.kiosksmc.features.payment.domain

data class TopupOrder(
    val id: String,
    val cardId: String,
    val amount: Long,
    val paymentStatus: String,
    val creditStatus: String,
    val orderUrl: String?,
) {
    val label: String
        get() =
            when {
                creditStatus == "CREDITED" -> "Đã nạp vào thẻ"
                creditStatus in setOf("PROCESSING", "REVIEW") ->
                    "Đang xử lý / cần đối soát tại trạm"
                paymentStatus == "PAID" -> "Đã thanh toán · chờ nhận tại trạm"
                paymentStatus == "FAILED" -> "Không thành công / đã hết hạn"
                else -> "Chờ xác nhận thanh toán"
            }
}
