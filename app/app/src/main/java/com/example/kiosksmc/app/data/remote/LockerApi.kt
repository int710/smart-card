package com.example.kiosksmc.app.data.remote

import com.example.kiosksmc.core.network.ApiFailure
import com.example.kiosksmc.core.network.JsonHttpTransport
import com.example.kiosksmc.core.session.AuthSession
import com.example.kiosksmc.features.auth.domain.LoginResult
import com.example.kiosksmc.features.card.domain.LockerCard
import com.example.kiosksmc.features.card.domain.OperationsPage
import com.example.kiosksmc.features.payment.domain.TopupOrder
import com.example.kiosksmc.features.user.domain.UserProfile
import java.net.URLEncoder
import org.json.JSONObject

class LockerApi(private val transport: JsonHttpTransport = JsonHttpTransport()) {
    fun topups(session: AuthSession): List<TopupOrder> = decode {
        val array =
            transport
                .request(session.serverUrl, "api/user/topups", token = session.token)
                .getJSONArray("orders")
        List(array.length()) { ApiJson.topup(array.getJSONObject(it)) }
    }

    fun createTopup(
        session: AuthSession,
        cardId: String,
        amount: Long,
        requestKey: String,
    ): TopupOrder = decode {
        ApiJson.topup(
            transport
                .request(
                    session.serverUrl,
                    "api/user/topups",
                    "POST",
                    session.token,
                    JSONObject()
                        .put("cardId", cardId)
                        .put("amount", amount)
                        .put("requestKey", requestKey),
                )
                .getJSONObject("order")
        )
    }

    fun refreshTopup(session: AuthSession, id: String): TopupOrder = decode {
        val encoded = URLEncoder.encode(id, Charsets.UTF_8.name())
        ApiJson.topup(
            transport
                .request(
                    session.serverUrl,
                    "api/user/topups/$encoded/refresh",
                    "POST",
                    session.token,
                )
                .getJSONObject("order")
        )
    }

    fun login(baseUrl: String, username: String, password: String): LoginResult = decode {
        ApiJson.login(
            transport.request(
                baseUrl,
                "api/user/auth/login",
                "POST",
                body = JSONObject().put("username", username.trim()).put("password", password),
            ),
            baseUrl,
        )
    }

    fun changePassword(session: AuthSession, currentPassword: String, newPassword: String): LoginResult = decode {
        ApiJson.login(
            transport.request(
                session.serverUrl,
                "api/user/auth/change-password",
                "POST",
                session.token,
                JSONObject().put("currentPassword", currentPassword).put("newPassword", newPassword),
            ),
            session.serverUrl,
        )
    }

    fun profile(session: AuthSession): UserProfile = decode {
        ApiJson.profile(
            transport
                .request(session.serverUrl, "api/user/me", token = session.token)
                .getJSONObject("profile")
        )
    }

    fun cards(session: AuthSession): List<LockerCard> = decode {
        ApiJson.cards(
            transport
                .request(session.serverUrl, "api/user/cards", token = session.token)
                .getJSONArray("cards")
        )
    }

    fun operations(session: AuthSession, cardId: String, page: Int): OperationsPage = decode {
        val encoded = URLEncoder.encode(cardId, Charsets.UTF_8.name())
        ApiJson.operations(
            transport.request(
                session.serverUrl,
                "api/user/cards/$encoded/operations?page=$page&size=20",
                token = session.token,
            )
        )
    }

    fun logout(session: AuthSession) {
        transport.request(session.serverUrl, "api/user/auth/logout", "POST", session.token)
    }

    private inline fun <T> decode(block: () -> T): T =
        try {
            block()
        } catch (e: ApiFailure) {
            throw e
        } catch (_: Exception) {
            throw ApiFailure(0, "Dữ liệu máy chủ chưa đúng định dạng. Vui lòng thử lại.")
        }
}
