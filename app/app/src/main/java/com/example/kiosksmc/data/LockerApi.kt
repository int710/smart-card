package com.example.kiosksmc.data

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.io.IOException

object ServerAddress {
    fun normalize(input: String, allowHttp: Boolean): String {
        val uri = try { URI(input.trim()) } catch (_: Exception) { throw IllegalArgumentException("Địa chỉ máy chủ không hợp lệ.") }
        require(uri.scheme == "https" || allowHttp && uri.scheme == "http") {
            if (allowHttp) "Dùng địa chỉ http:// hoặc https:// đầy đủ." else "Bản phát hành yêu cầu máy chủ HTTPS."
        }
        require(!uri.host.isNullOrBlank() && uri.userInfo == null && uri.rawQuery == null && uri.fragment == null && (uri.port == -1 || uri.port in 1..65535)) {
            "Địa chỉ không được chứa tài khoản, tham số hoặc cổng không hợp lệ."
        }
        return uri.normalize().toASCIIString().trimEnd('/') + "/"
    }
}

/** No trust-all TLS, redirects, credential logging, global PC/SC endpoints or PIN APIs. */
class JsonHttpTransport(private val connectTimeout: Int = 12_000, private val readTimeout: Int = 20_000) {
    fun request(baseUrl: String, path: String, method: String = "GET", token: String? = null, body: JSONObject? = null): JSONObject {
        val url = URI(baseUrl).resolve(path.removePrefix("/")).toURL()
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = connectTimeout
            connection.readTimeout = readTimeout
            connection.instanceFollowRedirects = false // Never forward a bearer token to a different destination.
            connection.useCaches = false
            connection.setRequestProperty("Accept", "application/json")
            token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            body?.let {
                val bytes = it.toString().toByteArray(Charsets.UTF_8)
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { stream -> stream.write(bytes) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val output = ByteArrayOutputStream()
            stream?.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (output.size() + n > 1_048_576) throw ApiFailure(status, "Phản hồi máy chủ quá lớn.")
                    output.write(buffer, 0, n)
                }
            }
            val json = try { JSONObject(output.toString(Charsets.UTF_8.name())) } catch (_: Exception) { null }
            if (status !in 200..299 || json?.optBoolean("ok", false) != true) {
                val fallback = when (status) {
                    401 -> "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."
                    403 -> "Bạn không có quyền truy cập dữ liệu này."
                    in 300..399 -> "Máy chủ chuyển hướng. Hãy kiểm tra địa chỉ kết nối."
                    in 500..599 -> "Máy chủ đang gặp sự cố. Vui lòng thử lại sau."
                    else -> "Không thể hoàn tất yêu cầu ($status)."
                }
                throw ApiFailure(status, json?.optString("error")?.takeIf { it.isNotBlank() && it.length <= 500 } ?: fallback)
            }
            return json
        } catch (e: ApiFailure) { throw e }
        catch (_: SocketTimeoutException) { throw ApiFailure(0, "Máy chủ phản hồi quá lâu. Vui lòng thử lại.") }
        catch (_: UnknownHostException) { throw ApiFailure(0, "Không tìm thấy máy chủ. Kiểm tra địa chỉ kết nối.") }
        catch (_: IOException) { throw ApiFailure(0, "Không thể kết nối máy chủ. Kiểm tra mạng và địa chỉ kết nối.") }
        finally { connection.disconnect() }
    }
}

class LockerApi(private val transport: JsonHttpTransport = JsonHttpTransport()) {
    fun topups(session: AuthSession): List<TopupOrder> = decode {
        val array = transport.request(session.serverUrl, "api/user/topups", token = session.token).getJSONArray("orders")
        List(array.length()) { ApiJson.topup(array.getJSONObject(it)) }
    }
    fun createTopup(session: AuthSession, cardId: String, amount: Long, requestKey: String): TopupOrder = decode {
        ApiJson.topup(transport.request(session.serverUrl, "api/user/topups", "POST", session.token,
            JSONObject().put("cardId", cardId).put("amount", amount).put("requestKey", requestKey)).getJSONObject("order"))
    }
    fun refreshTopup(session: AuthSession, id: String): TopupOrder = decode {
        val encoded = URLEncoder.encode(id, Charsets.UTF_8.name())
        ApiJson.topup(transport.request(session.serverUrl, "api/user/topups/$encoded/refresh", "POST", session.token).getJSONObject("order"))
    }
    fun login(baseUrl: String, username: String, password: String): LoginResult = decode {
        ApiJson.login(transport.request(baseUrl, "api/user/auth/login", "POST", body = JSONObject().put("username", username.trim()).put("password", password)), baseUrl)
    }
    fun profile(session: AuthSession): UserProfile = decode {
        ApiJson.profile(transport.request(session.serverUrl, "api/user/me", token = session.token).getJSONObject("profile"))
    }
    fun cards(session: AuthSession): List<LockerCard> = decode {
        ApiJson.cards(transport.request(session.serverUrl, "api/user/cards", token = session.token).getJSONArray("cards"))
    }
    fun operations(session: AuthSession, cardId: String, page: Int): OperationsPage = decode {
        val encoded = URLEncoder.encode(cardId, Charsets.UTF_8.name())
        ApiJson.operations(transport.request(session.serverUrl, "api/user/cards/$encoded/operations?page=$page&size=20", token = session.token))
    }
    fun logout(session: AuthSession) { transport.request(session.serverUrl, "api/user/auth/logout", "POST", session.token) }
    private inline fun <T> decode(block: () -> T): T = try { block() } catch (e: ApiFailure) { throw e }
        catch (_: Exception) { throw ApiFailure(0, "Dữ liệu máy chủ chưa đúng định dạng. Vui lòng thử lại.") }
}
