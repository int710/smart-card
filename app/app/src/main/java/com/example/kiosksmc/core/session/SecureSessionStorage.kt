package com.example.kiosksmc.core.session

import android.annotation.SuppressLint
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject

/** Only a bearer session is persisted, encrypted by a non-exportable Android Keystore AES key. */
// Repository calls mutations on IO. Commits finish token writes/erasure before navigation.
@SuppressLint("ApplySharedPref", "UseKtx")
class SecureSessionStorage(context: Context) : SessionStorage {
    private val prefs = context.getSharedPreferences("kos_session", Context.MODE_PRIVATE)
    private val alias = "kos.session.aes.v1"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let {
            return it
        }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply {
                init(
                    KeyGenParameterSpec.Builder(
                            alias,
                            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                        )
                        .setKeySize(256)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .build()
                )
            }
            .generateKey()
    }

    override fun read(): AuthSession? {
        val encrypted = prefs.getString("ciphertext", null) ?: return null
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                key(),
                GCMParameterSpec(128, Base64.decode(prefs.getString("iv", ""), Base64.NO_WRAP)),
            )
            val server = readServer() ?: return null
            cipher.updateAAD(server.toByteArray(Charsets.UTF_8))
            val json =
                JSONObject(
                    String(cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)), Charsets.UTF_8)
                )
            AuthSession(json.getString("token"), json.getLong("expiresAt"), server)
        } catch (_: Exception) {
            clear()
            null
        }
    }

    override fun write(session: AuthSession) {
        val cipher =
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, key())
                updateAAD(session.serverUrl.toByteArray(Charsets.UTF_8))
            }
        val json = JSONObject().put("token", session.token).put("expiresAt", session.expiresAt)
        val encrypted = cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        check(
            prefs
                .edit()
                .putString("server", session.serverUrl)
                .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .putString("ciphertext", Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .commit()
        ) {
            "Không lưu được phiên đăng nhập trên thiết bị."
        }
    }

    override fun clear() {
        prefs.edit().remove("iv").remove("ciphertext").commit()
    }

    override fun readServer(): String? = prefs.getString("server", null)

    override fun writeServer(server: String) {
        check(prefs.edit().putString("server", server).commit()) {
            "Không lưu được địa chỉ máy chủ."
        }
    }
}
