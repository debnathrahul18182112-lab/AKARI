package com.example.ui.account

import android.accounts.AccountManager
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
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
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.AurisApp
import com.example.data.YtAccountStore
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisType
import com.example.ytmusic.YtWebSession
import java.net.URLEncoder

/**
 * Hardened in-app Google / YouTube Music sign-in activity with native Android
 * phone Google Account Picker integration (`AccountManager.newChooseAccountIntent`,
 * zero runtime permissions required).
 *
 * Security safeguards:
 * - FLAG_SECURE prevents screenshots and recents thumbnails during credential entry.
 * - Strict HTTPS host allowlist permits official regional Google & YouTube domains
 *   (including google.co.in, consent.google.*, accounts.youtube.com, g.co, etc.)
 *   while blocking all non-Google third-party domains.
 * - Cancels immediately on SSL certificate errors.
 * - Disables file, content, geolocation, multi-window, and mixed-content WebView access.
 * - Wipes WebView cookies and storage immediately after capturing the session into the
 *   hardware-backed AndroidKeyStore AES-256-GCM store.
 */
class YtSignInActivity : ComponentActivity() {
    private var captured = false
    private var notice by mutableStateOf<String?>(null)
    private var loading by mutableStateOf(true)
    private var selectedEmail by mutableStateOf<String?>(null)
    private var webReady by mutableStateOf(false)
    private var webViewRef: WebView? = null

    private val phoneAccountPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val picked = if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.trim()?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        if (picked != null) {
            selectedEmail = picked
        }
        val targetUrl = buildSignInUrl(selectedEmail)
        if (!webReady) {
            webReady = true
        } else {
            webViewRef?.loadUrl(targetUrl)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val wv = webViewRef
                    if (wv != null && wv.canGoBack()) {
                        wv.goBack()
                    } else {
                        finish()
                    }
                }
            },
        )

        if (savedInstanceState == null) {
            // If a valid YouTube Music session already exists in WebView, reuse it instantly
            val existingCookies = runCatching {
                CookieManager.getInstance().getCookie(YtWebSession.ORIGIN)
            }.getOrNull()
            if (YtWebSession.parse(existingCookies) != null && existingCookies != null) {
                finishWithCapturedCookies(existingCookies)
                return
            }
            // Open native Android phone Google Account chooser first (like other apps)
            launchPhoneGoogleAccountPicker(autoFallbackOnError = true)
        } else {
            webReady = true
        }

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
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ALYA BEAT · YOUTUBE MUSIC",
                                style = AurisType.MicroCaps,
                            )
                            Text(
                                text = selectedEmail ?: "Sign in with Google",
                                style = AurisType.TrackTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(AurisColors.Accent.copy(alpha = 0.16f))
                                .border(0.75.dp, AurisColors.Accent.copy(alpha = 0.55f), CircleShape)
                                .clickable { launchPhoneGoogleAccountPicker(autoFallbackOnError = false) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("yt_signin_phone_account_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = "Choose Google account on phone",
                                    tint = AurisColors.Accent,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Phone Account",
                                    style = AurisType.MicroCaps.copy(
                                        color = AurisColors.Accent,
                                        fontSize = 9.sp,
                                    ),
                                )
                            }
                        }
                        TextButton(
                            onClick = { finish() },
                            modifier = Modifier.testTag("yt_signin_cancel_button"),
                        ) {
                            Text(
                                text = "Cancel",
                                style = AurisType.CapsuleCaps.copy(color = AurisColors.InkSecondary),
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
                            style = AurisType.TrackSubtitle.copy(color = AurisColors.WarningAmber),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AurisColors.WarningContainer)
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                        )
                    }

                    if (webReady) {
                        AndroidView(
                            factory = ::buildWebView,
                            onRelease = { webView ->
                                if (webViewRef === webView) webViewRef = null
                                webView.stopLoading()
                                webView.destroy()
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("yt_signin_webview"),
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Select your phone's Google account…",
                                style = AurisType.EditorialSub,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun launchPhoneGoogleAccountPicker(autoFallbackOnError: Boolean) {
        val intent = runCatching {
            AccountManager.newChooseAccountIntent(
                null,
                null,
                arrayOf("com.google"),
                "Choose your Google account for YouTube Music",
                null,
                null,
                null,
            )
        }.getOrNull()

        if (intent != null) {
            runCatching {
                phoneAccountPickerLauncher.launch(intent)
            }.onFailure {
                if (autoFallbackOnError) webReady = true
            }
        } else if (autoFallbackOnError) {
            webReady = true
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun buildWebView(context: Context): WebView = WebView(context).apply {
        webViewRef = this
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            setGeolocationEnabled(false)
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_DEFAULT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }
            // Remove Android WebView "; wv" token so Google Sign-In allows full auth,
            // phone 2-Step prompts, Passkeys, and regional redirects cleanly.
            val cleanUa = userAgentString
                ?.replace("; wv)", ")")
                ?.replace("Version/4.0 ", "")
                ?.takeIf { it.isNotBlank() }
                ?: CHROME_MOBILE_UA
            userAgentString = cleanUa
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
                val uri = request.url
                if (isAllowedUri(uri)) {
                    notice = null
                    return false
                }
                if (request.isForMainFrame) {
                    notice = "Blocked non-Google navigation (${uri.host ?: uri.scheme ?: "unknown"})."
                }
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

            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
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
        loadUrl(buildSignInUrl(selectedEmail))
    }

    private fun inspect(url: String) {
        if (captured) return
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
        if (!uri.scheme.equals("https", ignoreCase = true)) return
        val host = uri.host?.lowercase() ?: return

        val isYtDestination = host == "music.youtube.com" ||
            host == "m.youtube.com" ||
            host == "www.youtube.com"
        if (!isYtDestination) return

        CookieManager.getInstance().flush()
        val cookieHeader = CookieManager.getInstance().getCookie(YtWebSession.ORIGIN) ?: return
        if (YtWebSession.parse(cookieHeader) == null) return

        finishWithCapturedCookies(cookieHeader)
    }

    private fun finishWithCapturedCookies(cookieHeader: String) {
        if (captured) return
        captured = true
        val store = (application as? AurisApp)?.ytAccountStore ?: YtAccountStore(applicationContext)
        store.signIn(cookieHeader, selectedEmail)

        wipeWebState {
            setResult(RESULT_OK)
            finish()
        }
    }

    private fun isAllowedUri(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme == "about") {
            return uri.schemeSpecificPart.equals("blank", ignoreCase = true)
        }
        if (scheme != "https") return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        return GOOGLE_DOMAIN_REGEX.matches(host) ||
            host == "youtube.com" ||
            host.endsWith(".youtube.com") ||
            host == "youtu.be" ||
            host == "g.co" ||
            host == "googleapis.com" ||
            host.endsWith(".googleapis.com") ||
            host == "gstatic.com" ||
            host.endsWith(".gstatic.com") ||
            host == "googleusercontent.com" ||
            host.endsWith(".googleusercontent.com") ||
            host == "ytimg.com" ||
            host.endsWith(".ytimg.com") ||
            host == "ggpht.com" ||
            host.endsWith(".ggpht.com")
    }

    private fun buildSignInUrl(email: String?): String {
        val base = "https://accounts.google.com/ServiceLogin" +
            "?service=youtube" +
            "&uilel=3" +
            "&passive=false" +
            "&continue=https%3A%2F%2Fmusic.youtube.com%2F"
        val clean = email?.trim()?.takeIf { it.isNotBlank() } ?: return base
        val encoded = URLEncoder.encode(clean, "UTF-8")
        return "$base&Email=$encoded&login_hint=$encoded"
    }

    private fun wipeWebState(after: () -> Unit) {
        WebStorage.getInstance().deleteAllData()
        CookieManager.getInstance().removeAllCookies {
            CookieManager.getInstance().flush()
            after()
        }
    }

    companion object {
        // Matches official Google domains across regional ccTLDs (e.g., accounts.google.com,
        // accounts.google.co.in, consent.google.co.in, google.com.bd, google.de) while
        // rejecting lookalike domains such as evilgoogle.com or google.evil.com.
        private val GOOGLE_DOMAIN_REGEX =
            Regex("^([a-z0-9-]+\\.)*google\\.(com|co\\.[a-z]{2}|com\\.[a-z]{2}|[a-z]{2})$")

        private const val CHROME_MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Mobile Safari/537.36"

        fun intent(context: Context): Intent = Intent(context, YtSignInActivity::class.java)
    }
}
