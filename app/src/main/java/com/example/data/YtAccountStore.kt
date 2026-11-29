package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.WebStorage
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
 * for YouTube Music cookies and connected Google account label.
 * Never leaves the device and never logs secrets.
 */
class YtAccountStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "akari_yt_account",
        Context.MODE_PRIVATE,
    )
    private val _cookies = MutableStateFlow(open(SEALED))
    val cookies: StateFlow<String?> = _cookies.asStateFlow()

    private val _accountEmail = MutableStateFlow(open(SEALED_EMAIL))
    val accountEmail: StateFlow<String?> = _accountEmail.asStateFlow()

    val isSignedIn: Boolean
        get() = !_cookies.value.isNullOrBlank()

    fun signIn(cookieHeader: String, email: String? = null) {
        val editor = prefs.edit().putString(SEALED, seal(cookieHeader))
        val cleanEmail = email?.trim()?.takeIf { it.isNotBlank() }
        if (cleanEmail != null) {
            editor.putString(SEALED_EMAIL, seal(cleanEmail))
        } else {
            editor.remove(SEALED_EMAIL)
        }
        editor.apply()
        _cookies.value = cookieHeader
        _accountEmail.value = cleanEmail
    }

    fun signOut() {
        prefs.edit()
            .remove(SEALED)
            .remove(SEALED_EMAIL)
            .apply()
        _cookies.value = null
        _accountEmail.value = null
        runCatching {
            WebStorage.getInstance().deleteAllData()
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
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

    private fun open(prefKey: String): String? = runCatching {
        val raw = Base64.decode(prefs.getString(prefKey, null) ?: return null, Base64.NO_WRAP)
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
        const val SEALED_EMAIL = "sealed_email"
    }
}
