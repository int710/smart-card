package com.example.kiosksmc

import com.example.kiosksmc.features.payment.domain.TopupOrder
import org.junit.Assert.*
import org.junit.Test

class TopupOrderTest {
    private val pending = TopupOrder("id", "card", 1000, "PENDING", "WAITING",
        "http://localhost:7816/payments/sepay/checkout/token", expiresAtMs = 2000)
    @Test fun expiryClosesCheckoutWithoutClaimingPaymentFailure() {
        assertTrue(pending.payableAt(1999))
        assertFalse(pending.payableAt(2000))
        assertEquals("Đơn hết hạn · chờ xác nhận giao dịch", pending.labelAt(2000))
    }
    @Test fun confirmedOrReviewOrdersCannotBePaidAgain() {
        assertFalse(pending.copy(paymentStatus = "PAID").payableAt(1000))
        assertFalse(pending.copy(paymentStatus = "FAILED").payableAt(1000))
        assertFalse(pending.copy(creditStatus = "REVIEW").payableAt(1000))
        assertFalse(pending.copy(provider = "LEGACY").payableAt(1000))
        assertFalse(pending.copy(orderUrl = null).payableAt(1000))
    }
    @Test fun paidIsWaitingForChipUntilCredited() {
        assertEquals("Đã thanh toán · chờ nhận tại trạm", pending.copy(paymentStatus = "PAID").labelAt(1000))
        assertEquals("Đã nạp vào thẻ", pending.copy(paymentStatus = "PAID", creditStatus = "CREDITED").labelAt(1000))
    }
}
