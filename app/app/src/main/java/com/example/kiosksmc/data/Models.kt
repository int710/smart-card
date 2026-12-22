package com.example.kiosksmc.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

data class UserProfile(
    val code: String, val fullName: String, val dateOfBirth: String,
    val hometown: String, val phone: String, val email: String, val username: String
)

data class LockerCard(
    val id: String, val profileCode: String, val holderName: String,
    val dateOfBirth: String, val hometown: String, val phone: String, val email: String,
    val lifecycle: String, val balance: Long?, val lastSyncedAt: String?, val deletedAt: String?
) {
    val usable: Boolean get() = lifecycle == "ACTIVE" && deletedAt == null
}

data class CardOperation(
    val id: String, val type: String, val status: String, val amount: Long?,
    val beforeBalance: Long?, val afterBalance: Long?, val createdAt: String?, val completedAt: String?
) {
    val financial: Boolean get() = type in setOf("TOPUP", "PAYMENT", "RENTAL_START", "RENTAL_END")
    /** Failed/pending/unknown operations never count as a confirmed balance movement. */
    val confirmedDelta: Long? get() {
        if (!financial || status != "SUCCEEDED") return null
        if (beforeBalance != null && afterBalance != null) return afterBalance - beforeBalance
        return amount?.let { if (type == "TOPUP") it else -it }
    }
}

data class OperationsPage(val content: List<CardOperation>, val page: Int, val totalPages: Int, val totalElements: Long)
data class TopupOrder(val id: String, val cardId: String, val amount: Long, val paymentStatus: String,
    val creditStatus: String, val orderUrl: String?) {
    val label: String get() = when {
        creditStatus == "CREDITED" -> "Đã nạp vào thẻ"
        creditStatus in setOf("PROCESSING", "REVIEW") -> "Đang xử lý / cần đối soát tại trạm"
        paymentStatus == "PAID" -> "Đã thanh toán · chờ nhận tại trạm"
        paymentStatus == "FAILED" -> "Không thành công / đã hết hạn"
        else -> "Chờ xác nhận thanh toán"
    }
}
data class AuthSession(val token: String, val expiresAt: Long, val serverUrl: String)
data class LoginResult(val session: AuthSession, val profile: UserProfile)
class ApiFailure(val status: Int, override val message: String) : Exception(message)

object ApiJson {
    fun topup(json: JSONObject) = TopupOrder(json.getString("id"), json.getString("cardId"), json.getLong("amount"),
        json.getString("paymentStatus"), json.getString("creditStatus"),
        if (json.isNull("orderUrl")) null else json.optString("orderUrl").takeIf { it.isNotBlank() })
    private fun JSONObject.text(key: String) = if (isNull(key)) "" else optString(key, "")
    private fun JSONObject.optionalText(key: String): String? = text(key).takeIf { it.isNotBlank() }
    private fun JSONObject.optionalLong(key: String): Long? = if (!has(key) || isNull(key)) null else getLong(key)
    fun profile(json: JSONObject) = UserProfile(
        json.getString("code"), json.getString("fullName"), json.text("dateOfBirth"),
        json.text("hometown"), json.text("phone"), json.text("email"), json.text("username")
    )
    fun cards(array: JSONArray) = List(array.length()) { index ->
        val c = array.getJSONObject(index)
        LockerCard(c.getString("cardId"), c.text("profileCode"), c.text("hoTen"), c.text("ngaySinh"),
            c.text("queQuan"), c.text("phone"), c.text("email"), c.getString("lifecycleStatus"),
            c.optionalLong("balance"), c.optionalText("lastSyncedAt"), c.optionalText("deletedAt"))
    }
    fun operations(json: JSONObject): OperationsPage {
        val array = json.getJSONArray("content")
        return OperationsPage(List(array.length()) { index ->
            val o = array.getJSONObject(index)
            CardOperation(o.getString("id"), o.getString("type"), o.getString("status"), o.optionalLong("amount"),
                o.optionalLong("beforeBalance"), o.optionalLong("afterBalance"), o.optionalText("createdAt"), o.optionalText("completedAt"))
        }, json.getInt("page"), json.getInt("totalPages"), json.getLong("totalElements"))
    }
    fun login(json: JSONObject, baseUrl: String): LoginResult {
        val token = json.getString("accessToken")
        if (token.isBlank() || token.length > 256 || json.optString("tokenType") != "Bearer") throw IllegalArgumentException("Invalid access token")
        return LoginResult(AuthSession(token, Instant.parse(json.getString("expiresAt")).toEpochMilli(), baseUrl), profile(json.getJSONObject("profile")))
    }
}
