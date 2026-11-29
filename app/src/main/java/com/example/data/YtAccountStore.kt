package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed AndroidKeyStore AES-256-GCM encrypted session store
 * for YouTube Music cookies. Never leaves the device and never logs secrets.
 */
class YtAccountStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "akari_yt_account",
        Context.MODE_PRIVATE,
    )
    private val _cookies = MutableStateFlow(open())
    val cookies: StateFlow<String?> = _cookies.asStateFlow()

    val isSignedIn: Boolean
        get() = !_cookies.value.isNullOrBlank()

    fun signIn(cookieHeader: String) {
        val sealed = seal(cookieHeader)
        prefs.edit().putString(SEALED, sealed).apply()
        _cookies.value = cookieHeader
    }

    fun signOut() {
        prefs.edit().remove(SEALED).apply()
        _cookies.value = null
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private fun seal(text: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val bytes = cipher.iv + cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun open(): String? = runCatching {
        val raw = Base64.decode(prefs.getString(SEALED, null) ?: return null, Base64.NO_WRAP)
        if (raw.size <= IV) return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
            .apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw, 0, IV)) }
        String(cipher.doFinal(raw, IV, raw.size - IV), Charsets.UTF_8)
    }.getOrNull()

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "akari.ytm.session"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV = 12
        const val SEALED = "sealed_session"
    }
}
