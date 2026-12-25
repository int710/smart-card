package com.example.kiosksmc.app.data

import com.example.kiosksmc.features.card.domain.LockerCard
import com.example.kiosksmc.features.payment.domain.TopupOrder
import com.example.kiosksmc.features.user.domain.UserProfile

data class AccountSnapshot(
    val profile: UserProfile,
    val cards: List<LockerCard>,
    val topups: List<TopupOrder> = emptyList(),
)
