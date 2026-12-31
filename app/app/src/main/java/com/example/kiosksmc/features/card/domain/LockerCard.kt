package com.example.kiosksmc.features.card.domain

data class LockerCard(
    val id: String,
    val profileCode: String,
    val holderName: String,
    val dateOfBirth: String,
    val hometown: String,
    val phone: String,
    val email: String,
    val lifecycle: String,
    val balance: Long?,
    val lastSyncedAt: String?,
    val deletedAt: String?,
    val pinChangeRequired: Boolean = false,
    val photoBase64: String? = null,
) {
    val usable: Boolean
        get() = lifecycle == "ACTIVE" && deletedAt == null && !pinChangeRequired
}
