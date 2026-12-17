package com.example.ui.account

import android.accounts.AccountManager
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.CookieManager
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.remote.EclipseRemoteManager
import com.example.ytmusic.YtWebSession
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException

/**
 * Outcome from launching Android Credential Manager 1-tap Google Sign-In.
 * Any non-cancellation credential error yields [FallbackRequired] so the UI
 * automatically launches the native system Google account chooser without
 * surfacing a "No Google account found on this device" error.
 */
sealed interface GoogleSignInOutcome {
    data class Success(
        val email: String,
        val displayName: String,
        val photoUrl: String,
    ) : GoogleSignInOutcome

    data object Cancelled : GoogleSignInOutcome

    data class FallbackRequired(val reason: String? = null) : GoogleSignInOutcome
}

object GoogleAccountSyncHelper {
    const val DEFAULT_WEB_CLIENT_ID =
        "45673965968-p1vor1hhjlvt3u1tvp1vjerod9an1l80.apps.googleusercontent.com"

    fun isGoogleSignInEnabled(): Boolean =
        EclipseRemoteManager.isFeatureEnabled("google_sign_in_enabled", default = true)

    fun resolveWebClientId(): String =
        EclipseRemoteManager.getVar("google_web_client_id", DEFAULT_WEB_CLIENT_ID)
            .trim()
            .ifBlank { DEFAULT_WEB_CLIENT_ID }

    suspend fun signInWithCredentialManager(context: Context): GoogleSignInOutcome {
        val activityContext = context.findActivity() ?: context
        val credentialManager = CredentialManager.create(activityContext)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(resolveWebClientId())
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val result = credentialManager.getCredential(
                context = activityContext,
                request = request,
            )
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val email = googleCredential.id.trim()
                if (email.isBlank()) {
                    GoogleSignInOutcome.FallbackRequired("missing_email")
                } else {
                    val displayName = googleCredential.displayName
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?: deriveDisplayNameFromEmail(email)
                    val photoUrl = googleCredential.profilePictureUri?.toString().orEmpty()
                    GoogleSignInOutcome.Success(
                        email = email,
                        displayName = displayName,
                        photoUrl = photoUrl,
                    )
                }
            } else {
                GoogleSignInOutcome.FallbackRequired("unsupported_credential_type")
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInOutcome.Cancelled
        } catch (e: NoCredentialException) {
            GoogleSignInOutcome.FallbackRequired(e.message)
        } catch (e: GetCredentialException) {
            GoogleSignInOutcome.FallbackRequired(e.message)
        } catch (e: GoogleIdTokenParsingException) {
            GoogleSignInOutcome.FallbackRequired(e.message)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            GoogleSignInOutcome.FallbackRequired(t.message)
        }
    }

    fun createNativeAccountPickerIntent(): Intent =
        AccountManager.newChooseAccountIntent(
            null,
            null,
            arrayOf("com.google"),
            null,
            null,
            null,
            null,
        )

    fun extractPickedAccountEmail(data: Intent?): String? =
        data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.trim()?.takeIf { it.isNotBlank() }

    fun deriveDisplayNameFromEmail(email: String): String {
        val local = email.substringBefore('@').trim()
        if (local.isBlank()) return "Alya Beat Listener"
        return local
            .split('.', '_', '-')
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase() else ch.toString()
                }
            }
            .ifBlank { local }
    }

    fun extractGreetingText(googleEmail: String?, googleDisplayName: String?): String {
        if (googleEmail.isNullOrBlank()) return "Hi, there"
        val firstName = googleDisplayName
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.split(Regex("\\s+"))
            ?.firstOrNull()
            ?.takeIf { it.isNotBlank() }
        return if (firstName != null) "Hi, $firstName" else "Hi, there"
    }

    suspend fun clearCredentialState(context: Context) {
        val credentialManager = CredentialManager.create(context.findActivity() ?: context)
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: ClearCredentialException) {
            // Best-effort clear; local account state is still removed cleanly.
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Ignore non-fatal OEM Credential Manager exceptions on sign-out.
        }
    }

    fun getRuntimeSigningSha1(context: Context): String = runCatching {
        val pm = context.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES,
            )
            info.signingInfo?.let { signingInfo ->
                if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNATURES,
            )
            @Suppress("DEPRECATION")
            info.signatures
        }

        val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return@runCatching "Unavailable"
        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString(":") { byte -> "%02X".format(byte) }
    }.getOrElse { "Unavailable" }

    fun formatSha1Preview(fullSha1: String): String {
        if (fullSha1 == "Unavailable" || fullSha1.length <= 17) return fullSha1
        return "${fullSha1.take(14)}…"
    }

    private const val YT_MUSIC_URL = "https://music.youtube.com"
    private const val EXTRA_CUSTOM_TABS_SESSION = "android.support.customtabs.extra.SESSION"
    private const val EXTRA_CUSTOM_TABS_TOOLBAR_COLOR = "android.support.customtabs.extra.TOOLBAR_COLOR"
    private const val EXTRA_CUSTOM_TABS_TITLE_VISIBILITY = "android.support.customtabs.extra.TITLE_VISIBILITY"

    fun readExistingYtCookies(): String? {
        return runCatching {
            val manager = CookieManager.getInstance()
            val raw = listOf(
                manager.getCookie(YT_MUSIC_URL),
                manager.getCookie("https://www.youtube.com"),
                manager.getCookie("https://accounts.google.com"),
            )
                .filterNotNull()
                .filter { it.isNotBlank() }
                .joinToString("; ")
                .trim()
            if (raw.isNotBlank() && YtWebSession.parse(raw) != null) raw else null
        }.getOrNull()
    }

    fun openYouTubeMusicCustomTab(context: Context): Boolean {
        return runCatching {
            val pm = context.packageManager
            val probeIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
            val externalPackages = pm.queryIntentActivities(probeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                .mapNotNull { it.activityInfo?.packageName }
                .filter { it != context.packageName }
                .distinct()
            val targetPackage = when {
                "com.android.chrome" in externalPackages -> "com.android.chrome"
                "com.chrome.beta" in externalPackages -> "com.chrome.beta"
                "com.chrome.dev" in externalPackages -> "com.chrome.dev"
                "org.mozilla.firefox" in externalPackages -> "org.mozilla.firefox"
                "com.sec.android.app.sbrowser" in externalPackages -> "com.sec.android.app.sbrowser"
                "com.brave.browser" in externalPackages -> "com.brave.browser"
                else -> externalPackages.firstOrNull()
            }

            val customTabIntent = Intent(Intent.ACTION_VIEW, Uri.parse(YT_MUSIC_URL)).apply {
                putExtras(
                    Bundle().apply {
                        putBinder(EXTRA_CUSTOM_TABS_SESSION, null)
                        putInt(EXTRA_CUSTOM_TABS_TOOLBAR_COLOR, 0xFF0B0C12.toInt())
                        putInt(EXTRA_CUSTOM_TABS_TITLE_VISIBILITY, 1)
                    },
                )
                if (!targetPackage.isNullOrBlank()) {
                    setPackage(targetPackage)
                }
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(customTabIntent)
            true
        }.getOrElse { false }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
