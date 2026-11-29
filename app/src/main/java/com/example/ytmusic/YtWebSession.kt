package com.example.ytmusic

import java.security.MessageDigest

/**
 * Parses a YouTube Music web session cookie header and generates the
 * SAPISIDHASH Authorization header required by YouTube Music InnerTube
 * authenticated endpoints (FEmusic_home, FEmusic_history, FEmusic_liked_videos).
 */
class YtWebSession private constructor(private val cookies: Map<String, String>) {
    val cookieHeader: String
        get() = cookies.entries.joinToString("; ") { entry ->
            entry.key + "=" + entry.value
        }

    private val apisid: String?
        get() = cookies["SAPISID"] ?: cookies["__Secure-3PAPISID"] ?: cookies["__Secure-1PAPISID"]

    val isUsable: Boolean get() = apisid != null

    fun authorization(
        nowSeconds: Long = System.currentTimeMillis() / 1000L,
        origin: String = ORIGIN,
    ): String? {
        val secret = apisid ?: return null
        val payload = "$nowSeconds $secret $origin"
        val digest = MessageDigest.getInstance("SHA-1").digest(payload.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${nowSeconds}_$hex"
    }

    companion object {
        const val ORIGIN = "https://music.youtube.com"

        fun parse(header: String?): YtWebSession? {
            if (header.isNullOrBlank()) return null
            val map = LinkedHashMap<String, String>()
            header.split(';').forEach { part ->
                val eq = part.indexOf('=')
                if (eq <= 0) return@forEach
                val name = part.substring(0, eq).trim()
                val value = part.substring(eq + 1).trim()
                if (name.isNotEmpty() && value.isNotEmpty() && name.none { it.isWhitespace() }) {
                    map[name] = value
                }
            }
            return YtWebSession(map).takeIf { it.isUsable }
        }
    }
}
