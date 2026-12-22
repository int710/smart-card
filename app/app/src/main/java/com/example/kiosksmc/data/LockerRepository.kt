package com.example.kiosksmc.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.NonCancellable

data class AccountSnapshot(val profile: UserProfile, val cards: List<LockerCard>, val topups: List<TopupOrder> = emptyList())

interface AccountRepository {
    val serverUrl: String
    suspend fun restore(): Boolean
    suspend fun login(username: String, password: String, remember: Boolean): UserProfile
    suspend fun snapshot(): AccountSnapshot
    suspend fun operations(cardId: String, page: Int): OperationsPage
    suspend fun logout()
    suspend fun changeServer(address: String)
    suspend fun createTopup(cardId: String, amount: Long, requestKey: String): TopupOrder = throw UnsupportedOperationException()
    suspend fun refreshTopup(id: String): TopupOrder = throw UnsupportedOperationException()
}

class LockerRepository(
    private val storage: SessionStorage,
    private val api: LockerApi = LockerApi(),
    private val defaultServer: String,
    private val allowHttp: Boolean,
    private val clock: () -> Long = System::currentTimeMillis
) : AccountRepository {
    @Volatile private var session: AuthSession? = null
    override var serverUrl: String = runCatching { ServerAddress.normalize(storage.readServer() ?: defaultServer, allowHttp) }.getOrDefault("")
        private set
    override suspend fun restore(): Boolean = withContext(Dispatchers.IO) {
        val stored = storage.read()
        if (stored == null || stored.expiresAt <= clock() || stored.serverUrl != serverUrl) {
            storage.clear(); session = null; false
        } else { session = stored; true }
    }
    override suspend fun login(username: String, password: String, remember: Boolean): UserProfile = withContext(Dispatchers.IO) {
        val address = ServerAddress.normalize(serverUrl, allowHttp)
        val result = api.login(address, username, password)
        currentCoroutineContext().ensureActive()
        if (remember) storage.write(result.session) else { storage.clear(); storage.writeServer(address) }
        session = result.session
        result.profile
    }
    private fun current(): AuthSession {
        val value = session
        if (value == null || value.expiresAt <= clock() || value.serverUrl != serverUrl) {
            storage.clear(); session = null
            throw ApiFailure(401, "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.")
        }
        return value
    }
    private suspend fun <T> authenticated(block: (AuthSession) -> T): T = withContext(Dispatchers.IO) {
        val captured = current()
        try { block(captured) } catch (error: ApiFailure) {
            if (error.status == 401 && session?.token == captured.token) { storage.clear(); session = null }
            throw error
        }
    }
    override suspend fun snapshot(): AccountSnapshot = coroutineScope {
        val profile = async { authenticated(api::profile) }
        val cards = async { authenticated(api::cards) }
        val topups = async { authenticated(api::topups) }
        AccountSnapshot(profile.await(), cards.await(), topups.await())
    }
    override suspend fun createTopup(cardId: String, amount: Long, requestKey: String) = authenticated { api.createTopup(it, cardId, amount, requestKey) }
    override suspend fun refreshTopup(id: String) = authenticated { api.refreshTopup(it, id) }
    override suspend fun operations(cardId: String, page: Int) = authenticated { api.operations(it, cardId, page) }
    override suspend fun logout() {
        val captured = session
        // Local secrets and UI are cleared even if the server is unavailable.
        session = null
        withContext(NonCancellable + Dispatchers.IO) { storage.clear() }
        withContext(Dispatchers.IO) {
            if (captured != null) try { api.logout(captured) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Server token expires after 12 hours; no local token is retained. */ }
        }
    }
    override suspend fun changeServer(address: String) {
        val normalized = ServerAddress.normalize(address, allowHttp)
        // Fail before logging out if the device cannot persist this setting.
        withContext(Dispatchers.IO) { storage.writeServer(normalized) }
        logout() // Revoke against the old origin before switching.
        serverUrl = normalized
    }
}
