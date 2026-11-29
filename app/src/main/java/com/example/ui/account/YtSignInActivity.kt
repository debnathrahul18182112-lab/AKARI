package com.example.ui.account

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Bundle
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.AurisApp
import com.example.data.YtAccountStore
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisType
import com.example.ytmusic.YtWebSession

/**
 * Hardened in-app Google / YouTube Music sign-in activity.
 *
 * Security safeguards:
 * - FLAG_SECURE prevents screenshots and recents thumbnails during credential entry.
 * - Strict HTTPS host allowlist blocks non-Google/non-YouTube navigation.
 * - Cancels immediately on SSL certificate errors.
 * - Disables file, content, geolocation, multi-window, and mixed-content WebView access.
 * - Wipes WebView cookies and storage both before sign-in and immediately after capturing
 *   the session into the hardware-backed AndroidKeyStore AES-GCM store.
 */
class YtSignInActivity : ComponentActivity() {
    private var captured = false
    private var notice by mutableStateOf<String?>(null)
    private var loading by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )
        var ready by mutableStateOf(false)
        if (savedInstanceState == null) wipeWebState { ready = true } else ready = true

        setContent {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = AurisColors.Void,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AurisColors.Void)
                        .safeDrawingPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AKARI · YOUTUBE MUSIC",
                                style = AurisType.MicroCaps,
                            )
                            Text(
                                text = "Sign in to YouTube Music",
                                style = AurisType.TrackTitle,
                            )
                        }
                        TextButton(
                            onClick = {
                                wipeWebState { finish() }
                            },
                            modifier = Modifier.testTag("yt_signin_cancel_button"),
                        ) {
                            Text(
                                text = "Cancel",
                                style = AurisType.CapsuleCaps.copy(color = AurisColors.Accent),
                            )
                        }
                    }

                    if (loading) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            color = AurisColors.Accent,
                            trackColor = AurisColors.Hairline,
                        )
                    } else {
                        HorizontalDivider(color = AurisColors.Hairline)
                    }

                    notice?.let { msg ->
                        Text(
                            text = msg,
                            style = AurisType.TrackSubtitle.copy(color = Color(0xFFFF6B6B)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0x22FF453A))
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                        )
                    }

                    if (ready) {
                        AndroidView(
                            factory = ::buildWebView,
                            onRelease = { webView ->
                                webView.stopLoading()
                                webView.destroy()
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("yt_signin_webview"),
                        )
                    }
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun buildWebView(context: Context): WebView = WebView(context).apply {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            setGeolocationEnabled(false)
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_NO_CACHE
            safeBrowsingEnabled = true
        }
        val webView = this
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean {
                if (isAllowedHost(request.url)) return false
                if (request.isForMainFrame) notice = "Blocked non-Google navigation."
                return true
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                loading = true
                inspect(url)
            }

            override fun onPageFinished(view: WebView, url: String) {
                loading = false
                inspect(url)
            }

            @SuppressLint("WebViewClientOnReceivedSslError")
            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: SslError,
            ) {
                handler.cancel()
                loading = false
                notice = "SSL certificate check failed."
            }
        }
        loadUrl(START_URL)
    }

    private fun inspect(url: String) {
        if (captured) return
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
        if (!uri.scheme.equals("https", ignoreCase = true)) return
        if (!uri.host.equals("music.youtube.com", ignoreCase = true)) return

        val cookieHeader = CookieManager.getInstance().getCookie(YtWebSession.ORIGIN) ?: return
        if (YtWebSession.parse(cookieHeader) == null) return

        captured = true
        val store = (application as? AurisApp)?.ytAccountStore ?: YtAccountStore(applicationContext)
        store.signIn(cookieHeader)

        wipeWebState {
            setResult(RESULT_OK)
            finish()
        }
    }

    private fun isAllowedHost(uri: Uri): Boolean {
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return host == "music.youtube.com" ||
            host == "accounts.google.com" ||
            host == "myaccount.google.com" ||
            host == "google.com" ||
            host == "youtube.com" ||
            host.endsWith(".google.com") ||
            host.endsWith(".youtube.com") ||
            host.endsWith(".googleapis.com") ||
            host.endsWith(".gstatic.com")
    }

    private fun wipeWebState(after: () -> Unit) {
        WebStorage.getInstance().deleteAllData()
        CookieManager.getInstance().removeAllCookies {
            CookieManager.getInstance().flush()
            after()
        }
    }

    companion object {
        private const val START_URL =
            "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"

        fun intent(context: Context): Intent = Intent(context, YtSignInActivity::class.java)
    }
}
