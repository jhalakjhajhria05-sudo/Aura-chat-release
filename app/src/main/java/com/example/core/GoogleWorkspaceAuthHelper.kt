package com.example.core

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope

/**
 * Native Android Google Workspace OAuth 2.0 helper using Google Play Services
 * AuthorizationClient. Zero hardcoded secrets or refresh tokens stored on device:
 * Play Services manages encrypted caching & automatic silent token refresh.
 */
object GoogleWorkspaceAuthHelper {

    const val SCOPE_GMAIL_READ = "https://www.googleapis.com/auth/gmail.readonly"
    const val SCOPE_GMAIL_SEND = "https://www.googleapis.com/auth/gmail.send"
    const val SCOPE_GMAIL_MODIFY = "https://www.googleapis.com/auth/gmail.modify"
    const val SCOPE_CALENDAR_EVENTS = "https://www.googleapis.com/auth/calendar.events"
    const val SCOPE_DRIVE_READ = "https://www.googleapis.com/auth/drive.readonly"
    const val SCOPE_DRIVE = "https://www.googleapis.com/auth/drive"
    const val SCOPE_DOCS = "https://www.googleapis.com/auth/documents"
    const val SCOPE_SHEETS = "https://www.googleapis.com/auth/spreadsheets"
    const val SCOPE_TASKS = "https://www.googleapis.com/auth/tasks"
    const val SCOPE_CONTACTS_READ = "https://www.googleapis.com/auth/contacts.readonly"

    val ALL_WORKSPACE_CONNECTORS: List<String> = listOf(
        "gmail",
        "google_calendar",
        "google_drive",
        "google_docs",
        "google_sheets",
        "google_tasks",
        "google_contacts"
    )

    val ALL_WORKSPACE_SCOPES: List<String> = listOf(
        SCOPE_GMAIL_READ,
        SCOPE_GMAIL_SEND,
        SCOPE_GMAIL_MODIFY,
        SCOPE_CALENDAR_EVENTS,
        SCOPE_DRIVE,
        SCOPE_DOCS,
        SCOPE_SHEETS,
        SCOPE_TASKS,
        SCOPE_CONTACTS_READ
    )

    fun scopesForConnector(connectorId: String): List<String> = when (connectorId.lowercase()) {
        "gmail" -> listOf(SCOPE_GMAIL_READ, SCOPE_GMAIL_SEND, SCOPE_GMAIL_MODIFY)
        "google_calendar" -> listOf(SCOPE_CALENDAR_EVENTS)
        "google_drive" -> listOf(SCOPE_DRIVE)
        "google_docs" -> listOf(SCOPE_DOCS)
        "google_sheets" -> listOf(SCOPE_SHEETS)
        "google_tasks" -> listOf(SCOPE_TASKS)
        "google_contacts" -> listOf(SCOPE_CONTACTS_READ)
        else -> emptyList()
    }

    fun scopesForConnectors(connectorIds: Collection<String>): List<String> {
        val out = LinkedHashSet<String>()
        connectorIds.forEach { id -> out.addAll(scopesForConnector(id)) }
        return out.toList()
    }

    /**
     * Checks whether all required read+write scopes were actually granted for
     * every target Google Workspace connector. Returns friendly connector names
     * whose required write/read permissions were left unchecked.
     */
    fun missingPermissionsForConnectors(
        connectorIds: List<String>,
        grantedScopes: List<String>
    ): List<String> {
        if (grantedScopes.isEmpty()) return emptyList() // Avoid false positives if Play Services omits list
        val granted = grantedScopes.toSet()
        return connectorIds.mapNotNull { rawId ->
            when (rawId.lowercase()) {
                "gmail" -> {
                    val hasRead = granted.any { it == SCOPE_GMAIL_READ || it == SCOPE_GMAIL_MODIFY || it == "https://mail.google.com/" }
                    val hasWrite = granted.any { it == SCOPE_GMAIL_SEND || it == SCOPE_GMAIL_MODIFY || it == "https://mail.google.com/" }
                    if (hasRead && hasWrite) null else "Gmail (read/send/modify)"
                }
                "google_calendar" -> {
                    val ok = granted.any {
                        it == SCOPE_CALENDAR_EVENTS || it == "https://www.googleapis.com/auth/calendar"
                    }
                    if (ok) null else "Google Calendar"
                }
                "google_drive" -> {
                    val ok = granted.any {
                        it == SCOPE_DRIVE || it == "https://www.googleapis.com/auth/drive.file"
                    }
                    if (ok) null else "Google Drive (write/create folder)"
                }
                "google_docs" -> {
                    val ok = granted.any { it == SCOPE_DOCS || it == SCOPE_DRIVE }
                    if (ok) null else "Google Docs"
                }
                "google_sheets" -> {
                    val ok = granted.any { it == SCOPE_SHEETS || it == SCOPE_DRIVE }
                    if (ok) null else "Google Sheets"
                }
                "google_tasks" -> {
                    val ok = granted.any { it == SCOPE_TASKS }
                    if (ok) null else "Google Tasks"
                }
                "google_contacts" -> {
                    val ok = granted.any {
                        it == SCOPE_CONTACTS_READ || it == "https://www.googleapis.com/auth/contacts"
                    }
                    if (ok) null else "Google Contacts"
                }
                else -> null
            }
        }
    }

    sealed class AuthOutcome {
        data class Authorized(
            val accessToken: String,
            val grantedScopes: List<String>
        ) : AuthOutcome()

        data class NeedsConsent(
            val intentSender: IntentSender
        ) : AuthOutcome()

        data class Error(
            val message: String,
            val isDeveloperConfigError: Boolean = false
        ) : AuthOutcome()
    }

    fun requestAuthorization(
        activity: Activity,
        scopeUrls: List<String>,
        onOutcome: (AuthOutcome) -> Unit
    ) {
        if (scopeUrls.isEmpty()) {
            onOutcome(AuthOutcome.Error("No Google Workspace scopes requested."))
            return
        }
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(scopeUrls.map { Scope(it) })
            .build()

        Identity.getAuthorizationClient(activity)
            .authorize(request)
            .addOnSuccessListener { result ->
                val pending = result.pendingIntent
                if (result.hasResolution() && pending != null) {
                    onOutcome(AuthOutcome.NeedsConsent(pending.intentSender))
                } else {
                    val token = result.accessToken
                    if (!token.isNullOrBlank()) {
                        onOutcome(
                            AuthOutcome.Authorized(
                                accessToken = token,
                                grantedScopes = result.grantedScopes.orEmpty()
                            )
                        )
                    } else {
                        onOutcome(AuthOutcome.Error("Google did not return an access token."))
                    }
                }
            }
            .addOnFailureListener { ex ->
                onOutcome(mapException(ex))
            }
    }

    /**
     * Silently restores a previously granted Google OAuth access token via Play Services
     * without launching any consent UI. No-ops gracefully if consent/resolution is needed.
     */
    fun trySilentAuthorize(
        activity: Activity,
        scopeUrls: List<String>,
        onAuthorized: (accessToken: String, grantedScopes: List<String>) -> Unit,
        onComplete: () -> Unit = {}
    ) {
        if (scopeUrls.isEmpty()) {
            onComplete()
            return
        }
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(scopeUrls.map { Scope(it) })
            .build()
        Identity.getAuthorizationClient(activity)
            .authorize(request)
            .addOnSuccessListener { result ->
                val token = result.accessToken
                if (!result.hasResolution() && !token.isNullOrBlank()) {
                    onAuthorized(token, result.grantedScopes.orEmpty())
                }
                onComplete()
            }
            .addOnFailureListener {
                onComplete()
            }
    }

    fun parseConsentResult(context: Context, data: Intent?): AuthOutcome {
        if (data == null) {
            return AuthOutcome.Error("Google sign-in was cancelled.")
        }
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                AuthOutcome.Authorized(
                    accessToken = token,
                    grantedScopes = result.grantedScopes.orEmpty()
                )
            } else {
                AuthOutcome.Error("Authorization finished without an access token.")
            }
        } catch (ex: Exception) {
            mapException(ex)
        }
    }

    fun clearCachedToken(context: Context, accessToken: String, onDone: () -> Unit = {}) {
        if (accessToken.isBlank()) {
            onDone()
            return
        }
        val request = ClearTokenRequest.builder().setToken(accessToken).build()
        Identity.getAuthorizationClient(context)
            .clearToken(request)
            .addOnCompleteListener { onDone() }
    }

    fun clearCachedTokens(context: Context, accessTokens: Collection<String>, onDone: () -> Unit = {}) {
        val unique = accessTokens.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) {
            onDone()
            return
        }
        var remaining = unique.size
        unique.forEach { tok ->
            clearCachedToken(context, tok) {
                remaining -= 1
                if (remaining <= 0) onDone()
            }
        }
    }

    private fun mapException(ex: Exception): AuthOutcome {
        if (ex is ApiException) {
            return when (ex.statusCode) {
                CommonStatusCodes.DEVELOPER_ERROR -> AuthOutcome.Error(
                    message = "Add an Android OAuth client ID with package com.aistudio.auraagent.kvrpmz & SHA-1 in Google Cloud Console (project gen-lang-client-0581918949).",
                    isDeveloperConfigError = true
                )
                CommonStatusCodes.NETWORK_ERROR -> AuthOutcome.Error("Network error contacting Google Sign-In.")
                CommonStatusCodes.CANCELED -> AuthOutcome.Error("Google sign-in cancelled.")
                CommonStatusCodes.SIGN_IN_REQUIRED -> AuthOutcome.Error("Please add or select a Google account on this device.")
                else -> AuthOutcome.Error("Google authorization failed (code ${ex.statusCode}): ${ex.localizedMessage ?: "try again"}")
            }
        }
        return AuthOutcome.Error(ex.localizedMessage ?: "Google sign-in is unavailable on this device.")
    }
}
