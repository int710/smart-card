package com.example.kiosksmc.app.data

import com.example.kiosksmc.app.data.remote.LockerApi
import com.example.kiosksmc.core.network.ApiFailure
import com.example.kiosksmc.core.network.ServerAddress
import com.example.kiosksmc.core.session.AuthSession
import com.example.kiosksmc.core.session.SessionStorage
import com.example.kiosksmc.features.user.domain.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class LockerRepository(
    private val storage: SessionStorage,
    private val api: LockerApi = LockerApi(),
    private val defaultServer: String,
    private val allowHttp: Boolean,
    private val clock: () -> Long = System::currentTimeMillis,
) : AccountRepository {
    @Volatile private var session: AuthSession? = null
    private var rememberSession = false
    override var serverUrl: String =
        runCatching { ServerAddress.normalize(storage.readServer() ?: defaultServer, allowHttp) }
            .getOrDefault("")
        private set

    override suspend fun restore(): Boolean =
        withContext(Dispatchers.IO) {
            val stored = storage.read()
            if (stored == null || stored.expiresAt <= clock() || stored.serverUrl != serverUrl) {
                storage.clear()
                session = null
                false
            } else {
                session = stored
                rememberSession = true
                true
            }
        }

    override suspend fun login(username: String, password: String, remember: Boolean): UserProfile =
        withContext(Dispatchers.IO) {
            val address = ServerAddress.normalize(serverUrl, allowHttp)
            val result = api.login(address, username, password)
            currentCoroutineContext().ensureActive()
            if (remember) storage.write(result.session)
            else {
                storage.clear()
                storage.writeServer(address)
            }
            session = result.session
            rememberSession = remember
            result.profile
        }

    private fun current(): AuthSession {
        val value = session
        if (value == null || value.expiresAt <= clock() || value.serverUrl != serverUrl) {
            storage.clear()
            session = null
            throw ApiFailure(401, "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.")
        }
        return value
    }

    private suspend fun <T> authenticated(block: (AuthSession) -> T): T =
        withContext(Dispatchers.IO) {
            val captured = current()
            try {
                block(captured)
            } catch (error: ApiFailure) {
                if (error.status == 401 && session?.token == captured.token) {
                    storage.clear()
                    session = null
                }
                throw error
            }
        }

    override suspend fun snapshot(): AccountSnapshot = coroutineScope {
        val profile = authenticated(api::profile)
        if (profile.passwordChangeRequired)
            return@coroutineScope AccountSnapshot(profile, emptyList(), emptyList())
        val cards = async { authenticated(api::cards) }
        val topups = async { authenticated(api::topups) }
        AccountSnapshot(profile, cards.await(), topups.await())
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): UserProfile =
        withContext(Dispatchers.IO) {
            val result = authenticated { api.changePassword(it, currentPassword, newPassword) }
            session = result.session
            if (rememberSession) storage.write(result.session)
            result.profile
        }

    override suspend fun createTopup(cardId: String, amount: Long, requestKey: String) =
        authenticated {
            api.createTopup(it, cardId, amount, requestKey)
        }

    override suspend fun refreshTopup(id: String) = authenticated { api.refreshTopup(it, id) }

    override suspend fun operations(cardId: String, page: Int) = authenticated {
        api.operations(it, cardId, page)
    }

    override suspend fun logout() {
        val captured = session
        // Local secrets and UI are cleared even if the server is unavailable.
        session = null
        withContext(NonCancellable + Dispatchers.IO) { storage.clear() }
        withContext(Dispatchers.IO) {
            if (captured != null)
                try {
                    api.logout(captured)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    /* Server token expires after 12 hours; no local token is retained. */
                }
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
