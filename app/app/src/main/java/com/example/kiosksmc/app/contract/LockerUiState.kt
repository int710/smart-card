package com.example.kiosksmc.app.contract

import com.example.kiosksmc.features.card.domain.CardOperation
import com.example.kiosksmc.features.card.domain.LockerCard
import com.example.kiosksmc.features.payment.domain.TopupOrder
import com.example.kiosksmc.features.user.domain.UserProfile

data class LockerUiState(
    val booting: Boolean = true,
    val authenticated: Boolean = false,
    val profile: UserProfile? = null,
    val cards: List<LockerCard> = emptyList(),
    val topups: List<TopupOrder> = emptyList(),
    val paymentBusy: Boolean = false,
    val paymentError: String? = null,
    val checkoutOrderId: String? = null,
    val selectedCardId: String? = null,
    val operations: List<CardOperation> = emptyList(),
    val page: Int = 0,
    val totalPages: Int = 0,
    val totalOperations: Long = 0,
    val destination: Destination = Destination.HOME,
    val filter: HistoryFilter = HistoryFilter.MONEY,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val submitting: Boolean = false,
    val error: String? = null,
    val historyError: String? = null,
    val loginError: String? = null,
    val lastRefreshedAt: Long? = null,
    val serverUrl: String = "",
    val balanceVisible: Boolean = true,
) {
    val selectedCard: LockerCard?
        get() = cards.find { it.id == selectedCardId }

    val visibleOperations
        get() =
            operations.filter { operation ->
                when (filter) {
                    HistoryFilter.ALL -> true
                    HistoryFilter.MONEY -> operation.financial
                    HistoryFilter.TOPUP -> operation.type == "TOPUP"
                    HistoryFilter.PAYMENT -> operation.financial && operation.type != "TOPUP"
                }
            }
}
