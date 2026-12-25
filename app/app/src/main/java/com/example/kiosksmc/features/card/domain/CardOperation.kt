package com.example.kiosksmc.features.card.domain

data class CardOperation(
    val id: String,
    val type: String,
    val status: String,
    val amount: Long?,
    val beforeBalance: Long?,
    val afterBalance: Long?,
    val createdAt: String?,
    val completedAt: String?,
) {
    val financial: Boolean
        get() = type in setOf("TOPUP", "PAYMENT", "RENTAL_START", "RENTAL_END")

    /** Failed/pending/unknown operations never count as a confirmed balance movement. */
    val confirmedDelta: Long?
        get() {
            if (!financial || status != "SUCCEEDED") return null
            if (beforeBalance != null && afterBalance != null) return afterBalance - beforeBalance
            return amount?.let { if (type == "TOPUP") it else -it }
        }
}
