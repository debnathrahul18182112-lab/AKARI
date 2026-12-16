package com.example.remote

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

object EclipseRemoteManager {
    private const val APP_ID = "akari"

    private const val PRIMARY_API_URL =
        "https://api.github.com/repos/eclipse-lab-dev/Hikari-Deck/contents/remote-control/apps-config.json"
    private const val FALLBACK_RAW_BASE_URL =
        "https://raw.githubusercontent.com/eclipse-lab-dev/Hikari-Deck/main/remote-control/apps-config.json"

    private const val TIMEOUT_MS = 6000
    private const val MIN_REFRESH_INTERVAL_MS = 15_000L

    private const val PREFS_NAME = "eclipse_remote_cache"
    private const val KEY_CACHED_JSON = "cached_apps_config_json"
    private const val KEY_CACHED_TS = "cached_apps_config_ts"
    private const val KEY_DISMISSED_BANNER_ID = "dismissed_banner_id"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isInitialized = AtomicBoolean(false)
    private val isRefreshing = AtomicBoolean(false)
    private val lastRefreshAttemptMs = AtomicLong(0L)

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _config = MutableStateFlow(EclipseRemoteConfig())
    val config: StateFlow<EclipseRemoteConfig> = _config.asStateFlow()

    private val _dismissedBannerId = MutableStateFlow("")
    val dismissedBannerId: StateFlow<String> = _dismissedBannerId.asStateFlow()

    fun init(context: Context) {
        if (!isInitialized.compareAndSet(false, true)) return
        val appPrefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = appPrefs

        _dismissedBannerId.value = appPrefs.getString(KEY_DISMISSED_BANNER_ID, "").orEmpty()

        val cachedJson = appPrefs.getString(KEY_CACHED_JSON, null)
        val cachedTs = appPrefs.getLong(KEY_CACHED_TS, 0L)
        if (!cachedJson.isNullOrBlank()) {
            EclipseRemoteConfig.parseAppConfig(cachedJson, APP_ID, cachedTs)?.let { parsed ->
                _config.value = parsed
            }
        }
    }

    fun refresh(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && (now - lastRefreshAttemptMs.get() < MIN_REFRESH_INTERVAL_MS)) {
            return
        }
        if (!isRefreshing.compareAndSet(false, true)) return
        lastRefreshAttemptMs.set(now)

        scope.launch {
            try {
                val rawJson = fetchLiveConfigJson()
                if (!rawJson.isNullOrBlank()) {
                    val fetchedAt = System.currentTimeMillis()
                    val parsed = EclipseRemoteConfig.parseAppConfig(rawJson, APP_ID, fetchedAt)
                    if (parsed != null) {
                        _config.value = parsed
                        prefs?.edit()
                            ?.putString(KEY_CACHED_JSON, rawJson)
                            ?.putLong(KEY_CACHED_TS, fetchedAt)
                            ?.apply()
                    }
                }
            } finally {
                isRefreshing.set(false)
            }
        }
    }

    fun dismissBanner(bannerId: String) {
        _dismissedBannerId.value = bannerId
        prefs?.edit()?.putString(KEY_DISMISSED_BANNER_ID, bannerId)?.apply()
    }

    fun isFeatureEnabled(key: String, default: Boolean = false): Boolean =
        _config.value.isFeatureEnabled(key, default)

    fun getRemoteVar(key: String, default: String = ""): String =
        _config.value.getRemoteVar(key, default)

    fun getVar(key: String, default: String = ""): String =
        getRemoteVar(key, default)

    private suspend fun fetchLiveConfigJson(): String? = withContext(Dispatchers.IO) {
        val primary = httpGet(
            urlString = PRIMARY_API_URL,
            headers = mapOf(
                "Accept" to "application/vnd.github.raw+json",
                "Cache-Control" to "no-cache",
                "User-Agent" to "EclipseCore-Android"
            )
        )
        if (primary != null) return@withContext primary

        val fallbackUrl = "$FALLBACK_RAW_BASE_URL?t=${System.currentTimeMillis()}"
        httpGet(
            urlString = fallbackUrl,
            headers = mapOf(
                "Cache-Control" to "no-cache",
                "User-Agent" to "EclipseCore-Android"
            )
        )
    }

    private fun httpGet(urlString: String, headers: Map<String, String>): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                useCaches = false
                instanceFollowRedirects = true
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_OK) {
                BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                    reader.readText()
                }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
