package com.example.kiosksmc.app.data

import com.example.kiosksmc.features.card.domain.OperationsPage
import com.example.kiosksmc.features.payment.domain.TopupOrder
import com.example.kiosksmc.features.user.domain.UserProfile

interface AccountRepository {
    val serverUrl: String

    suspend fun restore(): Boolean

    suspend fun login(username: String, password: String, remember: Boolean): UserProfile

    suspend fun snapshot(): AccountSnapshot

    suspend fun changePassword(currentPassword: String, newPassword: String): UserProfile =
        throw UnsupportedOperationException()

    suspend fun operations(cardId: String, page: Int): OperationsPage

    suspend fun logout()

    suspend fun changeServer(address: String)

    suspend fun createTopup(cardId: String, amount: Long, requestKey: String): TopupOrder =
        throw UnsupportedOperationException()

    suspend fun refreshTopup(id: String): TopupOrder = throw UnsupportedOperationException()
}
