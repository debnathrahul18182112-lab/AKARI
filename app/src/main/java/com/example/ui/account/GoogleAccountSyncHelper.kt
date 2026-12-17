package com.example.ui.account

import android.accounts.AccountManager
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.remote.EclipseRemoteManager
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

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
