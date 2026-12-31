package com.example.kiosksmc.app.data.remote

import com.example.kiosksmc.core.session.AuthSession
import com.example.kiosksmc.features.auth.domain.LoginResult
import com.example.kiosksmc.features.card.domain.CardOperation
import com.example.kiosksmc.features.card.domain.LockerCard
import com.example.kiosksmc.features.card.domain.OperationsPage
import com.example.kiosksmc.features.payment.domain.TopupOrder
import com.example.kiosksmc.features.user.domain.UserProfile
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

object ApiJson {
    fun topup(json: JSONObject) =
        TopupOrder(
            json.getString("id"),
            json.getString("cardId"),
            json.getLong("amount"),
            json.getString("paymentStatus"),
            json.getString("creditStatus"),
            orderUrl = json.optionalText("orderUrl"),
            provider = json.optString("provider", "SEPAY"),
            expiresAtMs = json.optionalLong("paymentRemainingMs")?.let {
                System.currentTimeMillis() + it.coerceIn(0L, 900_000L)
            } ?: json.optionalText("createdAt")?.let {
                runCatching { java.time.Instant.parse(it).plusSeconds(900).toEpochMilli() }.getOrNull()
            },
        )

    private fun JSONObject.text(key: String) = if (isNull(key)) "" else optString(key, "")

    private fun JSONObject.optionalText(key: String): String? = text(key).takeIf { it.isNotBlank() }

    private fun JSONObject.optionalLong(key: String): Long? =
        if (!has(key) || isNull(key)) null else getLong(key)

    fun profile(json: JSONObject) =
        UserProfile(
            json.getString("code"),
            json.getString("fullName"),
            json.text("dateOfBirth"),
            json.text("hometown"),
            json.text("phone"),
            json.text("email"),
            json.text("username"),
            json.optBoolean("passwordChangeRequired", false),
        )

    fun cards(array: JSONArray) =
        List(array.length()) { index ->
            val c = array.getJSONObject(index)
            LockerCard(
                c.getString("cardId"),
                c.text("profileCode"),
                c.text("hoTen"),
                c.text("ngaySinh"),
                c.text("queQuan"),
                c.text("phone"),
                c.text("email"),
                c.getString("lifecycleStatus"),
                c.optionalLong("balance"),
                c.optionalText("lastSyncedAt"),
                c.optionalText("deletedAt"),
                c.optBoolean("pinChangeRequired", false),
                photoBase64 = c.optionalText("anh"),
            )
        }

    fun operations(json: JSONObject): OperationsPage {
        val array = json.getJSONArray("content")
        return OperationsPage(
            List(array.length()) { index ->
                val o = array.getJSONObject(index)
                CardOperation(
                    o.getString("id"),
                    o.getString("type"),
                    o.getString("status"),
                    o.optionalLong("amount"),
                    o.optionalLong("beforeBalance"),
                    o.optionalLong("afterBalance"),
                    o.optionalText("createdAt"),
                    o.optionalText("completedAt"),
                )
            },
            json.getInt("page"),
            json.getInt("totalPages"),
            json.getLong("totalElements"),
        )
    }

    fun login(json: JSONObject, baseUrl: String): LoginResult {
        val token = json.getString("accessToken")
        if (token.isBlank() || token.length > 256 || json.optString("tokenType") != "Bearer")
            throw IllegalArgumentException("Invalid access token")
        return LoginResult(
            AuthSession(token, Instant.parse(json.getString("expiresAt")).toEpochMilli(), baseUrl),
            profile(json.getJSONObject("profile")),
        )
    }
}
