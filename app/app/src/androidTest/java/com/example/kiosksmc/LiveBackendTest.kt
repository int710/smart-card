package com.example.kiosksmc

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.kiosksmc.app.data.remote.LockerApi
import com.example.kiosksmc.core.network.ApiFailure
import com.example.kiosksmc.core.network.ServerAddress
import com.example.kiosksmc.core.session.AuthSession
import com.example.kiosksmc.core.session.SecureSessionStorage
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in integration: credentials come from runner arguments, never source control or logs. */
@RunWith(AndroidJUnit4::class)
class LiveBackendTest {
    @Test
    fun ownerCanLoginReadWalletAndHistoryThenLogout() {
        val args = InstrumentationRegistry.getArguments()
        val username = args.getString("lockerUsername")
        val password = args.getString("lockerPassword")
        assumeTrue(
            "Pass test-account credentials through instrumentation arguments",
            !username.isNullOrEmpty() && !password.isNullOrEmpty(),
        )
        val address =
            ServerAddress.normalize(args.getString("lockerServer") ?: "http://10.0.2.2:7816/", true)
        val api = LockerApi()
        val result = api.login(address, username!!, password!!)
        try {
            assertTrue(result.session.expiresAt > System.currentTimeMillis())
            assertEquals(result.profile.code, api.profile(result.session).code)
            val cards = api.cards(result.session)
            assertTrue("Demo account should own its issued card", cards.isNotEmpty())
            for (card in cards) {
                assertTrue(card.id.startsWith("KOS"))
                assertEquals(result.profile.code, card.profileCode)
                val history = api.operations(result.session, card.id, 0)
                assertEquals(0, history.page)
                assertTrue(history.totalElements >= history.content.size)
            }
        } finally {
            api.logout(result.session)
        }
        try {
            api.profile(result.session)
            fail("Revoked session must be rejected")
        } catch (e: ApiFailure) {
            assertEquals(401, e.status)
        }
    }

    @Test
    fun savedSessionIsEncryptedAndBoundToItsServer() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val storage = SecureSessionStorage(context)
        val session =
            AuthSession(
                "test-token-not-a-real-credential",
                System.currentTimeMillis() + 60_000,
                "https://example.test/",
            )
        try {
            storage.write(session)
            assertEquals(session, storage.read())
            val values = context.getSharedPreferences("kos_session", 0).all.values.joinToString()
            assertFalse(values.contains(session.token))
            storage.writeServer("https://another.test/")
            assertNull("Changing origin must make old ciphertext unusable", storage.read())
        } finally {
            storage.clear()
            context.getSharedPreferences("kos_session", 0).edit().clear().commit()
        }
    }
}
