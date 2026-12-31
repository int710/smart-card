package com.example.kiosksmc

import com.example.kiosksmc.app.data.LockerRepository
import com.example.kiosksmc.app.data.remote.ApiJson
import com.example.kiosksmc.app.data.remote.LockerApi
import com.example.kiosksmc.core.network.ApiFailure
import com.example.kiosksmc.core.network.ServerAddress
import com.example.kiosksmc.core.session.AuthSession
import com.example.kiosksmc.core.session.SessionStorage
import com.example.kiosksmc.features.card.domain.CardOperation
import com.example.kiosksmc.features.card.ui.operationAmount
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ApiContractTest {
    private val profileJson =
        """{"code":"HS001","fullName":"Nguyễn An","username":"an","dateOfBirth":"2000-01-01","phone":null,"email":"an@example.test","hometown":"Hà Nội"}"""
    private val cardJson =
        """{"cardId":"KOS261211001","profileCode":"HS001","hoTen":"Nguyễn An","lifecycleStatus":"ACTIVE","balance":null,"lastSyncedAt":null}"""

    @Test
    fun cardPhotoAndContactsFollowTheCardAndCanBeCleared() {
        val json = JSONObject(cardJson).put("anh", "/9j/2Q==").put("queQuan", "Huế")
            .put("phone", "0912345678").put("email", "card@example.test")
        val cards = ApiJson.cards(JSONArray().put(json).put(JSONObject(cardJson).put("cardId", "B")))
        assertEquals("/9j/2Q==", cards.first().photoBase64)
        assertEquals("Huế", cards.first().hometown)
        assertEquals("0912345678", cards.first().phone)
        assertEquals("card@example.test", cards.first().email)
        assertNull(cards.last().photoBase64)
        assertNull(ApiJson.cards(JSONArray().put(json.put("anh", ""))).single().photoBase64)
    }

    @Test
    fun sepayCheckoutOnlyOpensTheConfiguredBackendOrigin() {
        withServer { server, base ->
            var checkoutPath: String? = null
            var url=base.trimEnd('/')+"/payments/sepay/checkout/11111111-1111-1111-1111-111111111111"
            server.createContext("/api/user/topups") { request ->
                val data=JSONObject().put("id","id").put("cardId","card").put("amount",1000)
                    .put("paymentStatus","PENDING").put("creditStatus","WAITING")
                    .put("provider","SEPAY").put("orderUrl",url).put("checkoutPath",checkoutPath)
                val bytes=JSONObject().put("ok",true).put("orders",org.json.JSONArray().put(data)).toString().toByteArray()
                request.sendResponseHeaders(200,bytes.size.toLong())
                request.responseBody.use { it.write(bytes) }
            }
            val api=LockerApi()
            val session=AuthSession("session",Long.MAX_VALUE,base)
            assertEquals(url,api.topups(session).single().paymentUrl)
            url="https://unsafe.example/payments/sepay/checkout/11111111-1111-1111-1111-111111111111"
            assertNull(api.topups(session).single().paymentUrl)
            checkoutPath="/payments/sepay/checkout/11111111-1111-1111-1111-111111111111"
            assertEquals(base.trimEnd('/')+checkoutPath,api.topups(session).single().paymentUrl)
            checkoutPath="//unsafe.example/payments/sepay/checkout/11111111-1111-1111-1111-111111111111"
            assertNull(api.topups(session).single().paymentUrl)
        }
    }

    @Test
    fun absentBalanceIsUnknownInsteadOfZeroAndProfileNullsAreEmpty() {
        val card = ApiJson.cards(JSONArray("[$cardJson]")).single()
        assertNull(card.balance)
        assertNull(card.lastSyncedAt)
        assertEquals("KOS261211001", card.id)
        assertEquals("", ApiJson.profile(JSONObject(profileJson)).phone)
    }

    @Test
    fun passwordGateSkipsBusinessRequestsAndPersistsRotatedSession() {
        withServer { server, base ->
            val old = AuthSession("temporary-token", Instant.parse("2099-01-01T00:00:00Z").toEpochMilli(), base)
            val storage = MemoryStorage(old, base)
            var changed = false
            var businessCalls = 0
            server.createContext("/") { request ->
                val profile = JSONObject(profileJson).put("passwordChangeRequired", !changed)
                val response = when (request.requestURI.path) {
                    "/api/user/me" -> """{"ok":true,"profile":$profile}"""
                    "/api/user/auth/change-password" -> {
                        assertEquals("Bearer temporary-token", request.requestHeaders.getFirst("Authorization"))
                        val body = JSONObject(request.requestBody.bufferedReader().readText())
                        assertEquals("temporary-pass", body.getString("currentPassword"))
                        assertEquals("New-Password-2026", body.getString("newPassword"))
                        changed = true
                        profile.put("passwordChangeRequired", false)
                        """{"ok":true,"accessToken":"new-token","tokenType":"Bearer","expiresAt":"2099-01-01T00:00:00Z","profile":$profile}"""
                    }
                    "/api/user/cards" -> {
                        businessCalls++
                        assertEquals("Bearer new-token", request.requestHeaders.getFirst("Authorization"))
                        """{"ok":true,"cards":[]}"""
                    }
                    "/api/user/topups" -> {
                        businessCalls++
                        """{"ok":true,"orders":[]}"""
                    }
                    else -> error("Unexpected API")
                }
                val bytes = response.toByteArray()
                request.sendResponseHeaders(200, bytes.size.toLong())
                request.responseBody.use { it.write(bytes) }
            }
            runBlocking {
                val repo = LockerRepository(storage, defaultServer = base, allowHttp = true)
                assertTrue(repo.restore())
                assertTrue(repo.snapshot().profile.passwordChangeRequired)
                assertEquals(0, businessCalls)
                assertFalse(repo.changePassword("temporary-pass", "New-Password-2026").passwordChangeRequired)
                assertEquals("new-token", storage.saved!!.token)
                repo.snapshot()
                assertEquals(2, businessCalls)
            }
        }
    }

    @Test
    fun financialSummaryCountsOnlySuccessfulMovements() {
        fun operation(status: String, before: Long? = null, after: Long? = null) =
            CardOperation("1", "TOPUP", status, 100_000, before, after, null, null)
        for (status in listOf("PENDING", "FAILED", "UNKNOWN")) {
            assertNull(operation(status, 0, 100_000).confirmedDelta)
            assertFalse(operationAmount(operation(status), true).startsWith("+"))
        }
        assertEquals(100_000L, operation("SUCCEEDED").confirmedDelta)
        assertEquals(95_000L, operation("SUCCEEDED", 5_000, 100_000).confirmedDelta)
        assertEquals("••••••", operationAmount(operation("SUCCEEDED"), false))
    }

    @Test
    fun addressRejectsCredentialAndQueryInjectionAndReleaseHttp() {
        assertEquals(
            "http://10.0.2.2:7816/",
            ServerAddress.normalize(" http://10.0.2.2:7816 ", true),
        )
        for (address in
            listOf(
                "http://host",
                "https://u:p@host/",
                "https://host/?token=x",
                "https://host/#x",
                "file:///etc/x",
                "https://host:99999/",
            )) {
            assertThrows(IllegalArgumentException::class.java) {
                ServerAddress.normalize(address, false)
            }
        }
    }

    @Test
    fun ownerApiUsesBearerAndPaginationAndRevokesOnLogout() {
        withServer { server, base ->
            val calls = mutableListOf<String>()
            server.createContext("/") { request ->
                calls += request.requestURI.toString()
                val path = request.requestURI.path
                val response =
                    when (path) {
                        "/api/user/auth/login" -> {
                            val body = JSONObject(request.requestBody.bufferedReader().readText())
                            assertEquals("an", body.getString("username"))
                            assertEquals("pass-not-pin", body.getString("password"))
                            """{"ok":true,"accessToken":"test-session","tokenType":"Bearer","expiresAt":"2099-01-01T00:00:00Z","profile":$profileJson}"""
                        }
                        else -> {
                            assertEquals(
                                "Bearer test-session",
                                request.requestHeaders.getFirst("Authorization"),
                            )
                            when (path) {
                                "/api/user/me" -> """{"ok":true,"profile":$profileJson}"""
                                "/api/user/cards" -> """{"ok":true,"cards":[$cardJson]}"""
                                "/api/user/cards/KOS261211001/operations" ->
                                    """{"ok":true,"content":[{"id":"op1","type":"TOPUP","status":"SUCCEEDED","amount":100000,"afterBalance":100000}],"page":2,"totalPages":3,"totalElements":41}"""
                                "/api/user/auth/logout" -> """{"ok":true}"""
                                else -> error("Unexpected endpoint: $path")
                            }
                        }
                    }
                val bytes = response.toByteArray()
                request.sendResponseHeaders(200, bytes.size.toLong())
                request.responseBody.use { it.write(bytes) }
            }
            val api = LockerApi()
            val login = api.login(base, " an ", "pass-not-pin")
            assertEquals("HS001", api.profile(login.session).code)
            assertNull(api.cards(login.session).single().balance)
            val page = api.operations(login.session, "KOS261211001", 2)
            assertEquals(2, page.page)
            assertEquals(41L, page.totalElements)
            assertEquals(100_000L, page.content.single().amount)
            api.logout(login.session)
            assertTrue(calls.contains("/api/user/cards/KOS261211001/operations?page=2&size=20"))
            assertEquals(5, calls.size)
        }
    }

    @Test
    fun redirectIsNotFollowedAnd401ClearsPersistedSession() {
        withServer { server, base ->
            var redirected = false
            server.createContext("/api/user/me") { request ->
                val bytes = """{"ok":false,"error":"Phiên đã hết hạn"}""".toByteArray()
                request.sendResponseHeaders(401, bytes.size.toLong())
                request.responseBody.use { it.write(bytes) }
            }
            server.createContext("/api/user/cards") { request ->
                request.responseHeaders.add("Location", base + "capture")
                request.sendResponseHeaders(302, -1)
                request.close()
            }
            server.createContext("/api/user/topups") { request ->
                val bytes = """{"ok":true,"orders":[]}""".toByteArray()
                request.sendResponseHeaders(200, bytes.size.toLong())
                request.responseBody.use { it.write(bytes) }
            }
            server.createContext("/capture") { request ->
                redirected = true
                request.sendResponseHeaders(200, -1)
                request.close()
            }
            val storage =
                MemoryStorage(
                    AuthSession(
                        "token",
                        Instant.parse("2099-01-01T00:00:00Z").toEpochMilli(),
                        base,
                    ),
                    base,
                )
            runBlocking {
                val repository = LockerRepository(storage, defaultServer = base, allowHttp = true)
                assertTrue(repository.restore())
                try {
                    repository.snapshot()
                    fail("Expected API failure")
                } catch (_: ApiFailure) {}
                // The requests run concurrently; /me always invalidates the expired token.
                assertNull(storage.saved)
            }
            assertFalse(redirected)
        }
    }

    @Test
    fun expiredLocalSessionIsRemovedWithoutNetworkRequest() = runBlocking {
        val storage =
            MemoryStorage(
                AuthSession("expired", 10, "https://example.test/"),
                "https://example.test/",
            )
        val repository =
            LockerRepository(storage, defaultServer = "", allowHttp = false, clock = { 11 })
        assertFalse(repository.restore())
        assertNull(storage.saved)
    }

    @Test
    fun paymentApisUseOwnerSessionAndReuseRequestKeyWithoutPretendingChipWasCredited() {
        withServer { server, base ->
            val requests = mutableListOf<String>()
            val order =
                """{"id":"261223_order","cardId":"KOS1","amount":100000,"paymentStatus":"PAID","creditStatus":"WAITING","orderUrl":null}"""
            server.createContext("/api/user/topups") { request ->
                assertEquals("Bearer session", request.requestHeaders.getFirst("Authorization"))
                requests += request.requestMethod + " " + request.requestURI.path
                val response =
                    if (request.requestMethod == "GET") """{"ok":true,"orders":[$order]}"""
                    else {
                        if (request.requestURI.path == "/api/user/topups") {
                            val body = JSONObject(request.requestBody.bufferedReader().readText())
                            assertEquals("KOS1", body.getString("cardId"))
                            assertEquals(100000L, body.getLong("amount"))
                            assertEquals("same-request-key", body.getString("requestKey"))
                            assertFalse(body.has("checkout"))
                            assertFalse(body.has("pin"))
                        }
                        """{"ok":true,"order":$order}"""
                    }
                val bytes = response.toByteArray()
                request.sendResponseHeaders(200, bytes.size.toLong())
                request.responseBody.use { it.write(bytes) }
            }
            val api = LockerApi()
            val session = AuthSession("session", Long.MAX_VALUE, base)
            val created = api.createTopup(session, "KOS1", 100000L, "same-request-key")
            assertEquals("Đã thanh toán · chờ nhận tại trạm", created.label)
            assertNull(created.orderUrl)
            assertEquals(created, api.topups(session).single())
            assertEquals(created, api.refreshTopup(session, created.id))
            assertEquals(
                listOf(
                    "POST /api/user/topups",
                    "GET /api/user/topups",
                    "POST /api/user/topups/261223_order/refresh",
                ),
                requests,
            )
        }
    }

    @Test
    fun fullKioskIdAndInitialPinStateArePreservedWithoutAllowingTopup() {
        val cards =
            ApiJson.cards(
                org.json.JSONArray(
                    """[{"cardId":"KIOSK202612240000001","lifecycleStatus":"ISSUED_INACTIVE","pinChangeRequired":true}]"""
                )
            )
        assertEquals("KIOSK202612240000001", cards.single().id)
        assertTrue(cards.single().pinChangeRequired)
        assertFalse(cards.single().usable)
        assertFalse(cards.single().copy(lifecycle = "ACTIVE").usable)
        assertTrue(cards.single().copy(lifecycle = "ACTIVE", pinChangeRequired = false).usable)
    }

    private fun withServer(block: (HttpServer, String) -> Unit) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.start()
        try {
            block(server, "http://127.0.0.1:${server.address.port}/")
        } finally {
            server.stop(0)
        }
    }

    private class MemoryStorage(var saved: AuthSession?, var address: String) : SessionStorage {
        override fun read() = saved

        override fun write(session: AuthSession) {
            saved = session
            address = session.serverUrl
        }

        override fun clear() {
            saved = null
        }

        override fun readServer() = address

        override fun writeServer(server: String) {
            address = server
        }
    }
}
