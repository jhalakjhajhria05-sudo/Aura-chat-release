package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

enum class ConnectorSuite(val label: String) {
    GOOGLE("Google Apps"),
    ZOHO("Zoho Suite"),
    AI_DEV("AI & Dev"),
    SOCIAL_WORK("Social & Work")
}

enum class ConnectorAuthType(val label: String) {
    OAUTH_BEARER("OAuth Bearer Token"),
    API_TOKEN("API Token"),
    WEBHOOK_URL("Webhook URL"),
    INTENT_ONLY("Android App / Web Link")
}

enum class ConnectorConnectionState {
    CONNECTED,
    PUBLIC_API,
    INTENT_READY,
    NEEDS_TOKEN
}

data class ConnectorSpec(
    val id: String,
    val name: String,
    val suite: ConnectorSuite,
    val description: String,
    val authType: ConnectorAuthType,
    val supportsPublicApi: Boolean = false,
    val supportsIntentFallback: Boolean = false,
    val supportsZohoDc: Boolean = false,
    val webLaunchUrl: String = "",
    val tokenHelpUrl: String = "",
    val tokenHint: String = "Paste OAuth / API token",
    val sampleActions: List<String> = emptyList(),
    val isConnected: Boolean = false,
    val hasToken: Boolean = false,
    val zohoDc: String = "in",
    val supportsGoogleOAuth: Boolean = false,
    val googleOAuthConnected: Boolean = false
) {
    val state: ConnectorConnectionState
        get() = when {
            googleOAuthConnected || hasToken -> ConnectorConnectionState.CONNECTED
            supportsPublicApi -> ConnectorConnectionState.PUBLIC_API
            supportsIntentFallback -> ConnectorConnectionState.INTENT_READY
            else -> ConnectorConnectionState.NEEDS_TOKEN
        }
}

data class ConnectorCallResult(
    val success: Boolean,
    val summary: String,
    val rawOutput: String,
    val httpCode: Int? = null
)

/**
 * Manages real external connectors for Google Workspace, Zoho Suite, Hugging Face, LinkedIn,
 * GitHub, Slack, Notion, and Custom HTTPS Webhooks.
 *
 * Security rules:
 * - Zero hardcoded secrets or client API keys.
 * - Tokens are stored only inside app-private SharedPreferences on the device.
 * - Zero-permission Android Intents provide instant fallback for Google apps & LinkedIn.
 */
class AuraConnectorsManager(private val context: Context) {

    private val prefs = context.getSharedPreferences("aura_connectors_prefs", Context.MODE_PRIVATE)
    // Short-lived Google OAuth access tokens are held strictly in memory (Play Services manages caching/refresh).
    private val googleAccessTokens = mutableMapOf<String, String>()
    var onGoogleTokenExpired: ((connectorId: String) -> Unit)? = null

    private val client: OkHttpClient = AuraRuntimePool.httpClientBuilder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val catalog: List<ConnectorSpec> = listOf(
        // --- Google Apps ---
        ConnectorSpec(
            id = "gmail",
            name = "Gmail",
            suite = ConnectorSuite.GOOGLE,
            description = "List, search, read & compose emails via Gmail API or Android email intent.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            supportsGoogleOAuth = true,
            webLaunchUrl = "https://mail.google.com",
            tokenHelpUrl = "https://developers.google.com/oauthplayground/",
            tokenHint = "Paste Google OAuth token (gmail.readonly, gmail.send, gmail.modify)",
            sampleActions = listOf("list_messages", "read_message", "send_email", "reply_email", "create_draft", "mark_read", "archive_message", "trash_message", "open")
        ),
        ConnectorSpec(
            id = "google_calendar",
            name = "Google Calendar",
            suite = ConnectorSuite.GOOGLE,
            description = "View upcoming events, create invites, or delete events via API.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            supportsGoogleOAuth = true,
            webLaunchUrl = "https://calendar.google.com",
            tokenHelpUrl = "https://developers.google.com/oauthplayground/",
            tokenHint = "Paste Google OAuth token (calendar.events)",
            sampleActions = listOf("list_events", "create_event", "delete_event", "open")
        ),
        ConnectorSpec(
            id = "google_drive",
            name = "Google Drive",
            suite = ConnectorSuite.GOOGLE,
            description = "Search, read text/docs & create folders with Drive v3 API.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            supportsGoogleOAuth = true,
            webLaunchUrl = "https://drive.google.com",
            tokenHelpUrl = "https://developers.google.com/oauthplayground/",
            tokenHint = "Paste Google OAuth token (drive)",
            sampleActions = listOf("list_files", "search_files", "read_file", "create_folder", "open")
        ),
        ConnectorSpec(
            id = "google_docs",
            name = "Google Docs",
            suite = ConnectorSuite.GOOGLE,
            description = "Create new docs or read doc text via Docs API, or open Google Docs.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            supportsGoogleOAuth = true,
            webLaunchUrl = "https://docs.google.com",
            tokenHelpUrl = "https://developers.google.com/oauthplayground/",
            tokenHint = "Paste Google OAuth token (documents)",
            sampleActions = listOf("create_doc", "get_doc", "open")
        ),
        ConnectorSpec(
            id = "google_sheets",
            name = "Google Sheets",
            suite = ConnectorSuite.GOOGLE,
            description = "Read ranges, create sheets, append rows, or update cells via Sheets v4 API.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            supportsGoogleOAuth = true,
            webLaunchUrl = "https://sheets.google.com",
            tokenHelpUrl = "https://developers.google.com/oauthplayground/",
            tokenHint = "Paste Google OAuth token (spreadsheets)",
            sampleActions = listOf("read_sheet", "create_sheet", "append_row", "update_range", "open")
        ),
        ConnectorSpec(
            id = "google_tasks",
            name = "Google Tasks",
            suite = ConnectorSuite.GOOGLE,
            description = "List tasks, create to-dos, mark complete, or delete via Tasks v1 API.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            supportsGoogleOAuth = true,
            webLaunchUrl = "https://tasks.google.com",
            tokenHelpUrl = "https://developers.google.com/oauthplayground/",
            tokenHint = "Paste Google OAuth token (tasks)",
            sampleActions = listOf("list_tasks", "create_task", "complete_task", "delete_task", "open")
        ),
        ConnectorSpec(
            id = "google_contacts",
            name = "Google Contacts",
            suite = ConnectorSuite.GOOGLE,
            description = "Search people & connections via People API or open Contacts.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            supportsGoogleOAuth = true,
            webLaunchUrl = "https://contacts.google.com",
            tokenHelpUrl = "https://developers.google.com/oauthplayground/",
            tokenHint = "Paste Google OAuth token (contacts.readonly)",
            sampleActions = listOf("search_contacts", "open")
        ),
        ConnectorSpec(
            id = "google_meet",
            name = "Google Meet",
            suite = ConnectorSuite.GOOGLE,
            description = "Start or open Google Meet calls instantly.",
            authType = ConnectorAuthType.INTENT_ONLY,
            supportsIntentFallback = true,
            webLaunchUrl = "https://meet.google.com/new",
            sampleActions = listOf("open", "new_meeting")
        ),
        ConnectorSpec(
            id = "google_keep",
            name = "Google Keep",
            suite = ConnectorSuite.GOOGLE,
            description = "Launch Google Keep notes or share text directly to Keep.",
            authType = ConnectorAuthType.INTENT_ONLY,
            supportsIntentFallback = true,
            webLaunchUrl = "https://keep.google.com",
            sampleActions = listOf("open", "save_note")
        ),
        ConnectorSpec(
            id = "google_maps",
            name = "Google Maps",
            suite = ConnectorSuite.GOOGLE,
            description = "Search places, routes, or directions directly in Google Maps.",
            authType = ConnectorAuthType.INTENT_ONLY,
            supportsIntentFallback = true,
            webLaunchUrl = "https://maps.google.com",
            sampleActions = listOf("search_place", "directions", "open")
        ),
        ConnectorSpec(
            id = "youtube",
            name = "YouTube",
            suite = ConnectorSuite.GOOGLE,
            description = "Search videos or open YouTube directly from Aura.",
            authType = ConnectorAuthType.INTENT_ONLY,
            supportsIntentFallback = true,
            webLaunchUrl = "https://www.youtube.com",
            sampleActions = listOf("search", "open")
        ),

        // --- Zoho Suite ---
        ConnectorSpec(
            id = "zoho_mail",
            name = "Zoho Mail",
            suite = ConnectorSuite.ZOHO,
            description = "Fetch Zoho Mail accounts/folders and send emails via Zoho Mail API.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            supportsZohoDc = true,
            webLaunchUrl = "https://mail.zoho.in",
            tokenHelpUrl = "https://api-console.zoho.in/",
            tokenHint = "Paste Zoho OAuth token (ZohoMail.accounts.READ, ZohoMail.messages.ALL)",
            sampleActions = listOf("list_accounts", "list_messages", "send_email", "request", "open")
        ),
        ConnectorSpec(
            id = "zoho_crm",
            name = "Zoho CRM",
            suite = ConnectorSuite.ZOHO,
            description = "List/search Leads, Contacts & Deals or create CRM records.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            supportsZohoDc = true,
            webLaunchUrl = "https://crm.zoho.in",
            tokenHelpUrl = "https://api-console.zoho.in/",
            tokenHint = "Paste Zoho OAuth token (ZohoCRM.modules.ALL)",
            sampleActions = listOf("list_leads", "search_leads", "create_lead", "list_contacts", "list_deals", "request", "open")
        ),
        ConnectorSpec(
            id = "zoho_calendar",
            name = "Zoho Calendar",
            suite = ConnectorSuite.ZOHO,
            description = "Check calendars or open Zoho Calendar schedule.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            supportsZohoDc = true,
            webLaunchUrl = "https://calendar.zoho.in",
            tokenHelpUrl = "https://api-console.zoho.in/",
            tokenHint = "Paste Zoho OAuth token (ZohoCalendar.calendar.ALL, ZohoCalendar.event.ALL)",
            sampleActions = listOf("list_calendars", "request", "open")
        ),
        ConnectorSpec(
            id = "zoho_workdrive",
            name = "Zoho WorkDrive",
            suite = ConnectorSuite.ZOHO,
            description = "Access Zoho WorkDrive teams & files or launch WorkDrive.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            supportsZohoDc = true,
            webLaunchUrl = "https://workdrive.zoho.in",
            tokenHelpUrl = "https://api-console.zoho.in/",
            tokenHint = "Paste Zoho OAuth token (WorkDrive.workspace.READ, WorkDrive.files.ALL)",
            sampleActions = listOf("list_teams", "request", "open")
        ),
        ConnectorSpec(
            id = "zoho_books",
            name = "Zoho Books",
            suite = ConnectorSuite.ZOHO,
            description = "Inspect organizations, invoices & expenses via Zoho Books API.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            supportsZohoDc = true,
            webLaunchUrl = "https://books.zoho.in",
            tokenHelpUrl = "https://api-console.zoho.in/",
            tokenHint = "Paste Zoho OAuth token (ZohoBooks.fullaccess.all)",
            sampleActions = listOf("list_orgs", "request", "open")
        ),
        ConnectorSpec(
            id = "zoho_projects",
            name = "Zoho Projects",
            suite = ConnectorSuite.ZOHO,
            description = "List portals & project tasks via Zoho Projects API.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            supportsZohoDc = true,
            webLaunchUrl = "https://projects.zoho.in",
            tokenHelpUrl = "https://api-console.zoho.in/",
            tokenHint = "Paste Zoho OAuth token (ZohoProjects.portals.READ, ZohoProjects.tasks.ALL)",
            sampleActions = listOf("list_portals", "request", "open")
        ),
        ConnectorSpec(
            id = "zoho_desk",
            name = "Zoho Desk",
            suite = ConnectorSuite.ZOHO,
            description = "Check support tickets & agents via Zoho Desk API.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            supportsZohoDc = true,
            webLaunchUrl = "https://desk.zoho.in",
            tokenHelpUrl = "https://api-console.zoho.in/",
            tokenHint = "Paste Zoho OAuth token (Desk.tickets.ALL)",
            sampleActions = listOf("list_tickets", "request", "open")
        ),

        // --- AI & Developer Platforms ---
        ConnectorSpec(
            id = "huggingface",
            name = "Hugging Face",
            suite = ConnectorSuite.AI_DEV,
            description = "Search live models, datasets & Spaces immediately. Add hf_ token for private repos & inference.",
            authType = ConnectorAuthType.API_TOKEN,
            supportsPublicApi = true,
            supportsIntentFallback = true,
            webLaunchUrl = "https://huggingface.co",
            tokenHelpUrl = "https://huggingface.co/settings/tokens",
            tokenHint = "Optional hf_... access token",
            sampleActions = listOf("search_models", "search_datasets", "search_spaces", "whoami", "inference", "open")
        ),
        ConnectorSpec(
            id = "github",
            name = "GitHub",
            suite = ConnectorSuite.AI_DEV,
            description = "Search public repos instantly. Add a PAT token for your private repos & profile.",
            authType = ConnectorAuthType.API_TOKEN,
            supportsPublicApi = true,
            supportsIntentFallback = true,
            webLaunchUrl = "https://github.com",
            tokenHelpUrl = "https://github.com/settings/tokens",
            tokenHint = "Optional ghp_... / github_pat_... token",
            sampleActions = listOf("search_repos", "list_my_repos", "list_issues", "create_issue", "whoami", "open")
        ),

        // --- Social & Work ---
        ConnectorSpec(
            id = "linkedin",
            name = "LinkedIn",
            suite = ConnectorSuite.SOCIAL_WORK,
            description = "Fetch profile or publish posts with LinkedIn OAuth token, or share via Android.",
            authType = ConnectorAuthType.OAUTH_BEARER,
            supportsIntentFallback = true,
            webLaunchUrl = "https://www.linkedin.com",
            tokenHelpUrl = "https://www.linkedin.com/developers/tools/oauth",
            tokenHint = "Paste LinkedIn OAuth token (openid profile w_member_social)",
            sampleActions = listOf("profile", "create_post", "share_intent", "open")
        ),
        ConnectorSpec(
            id = "slack",
            name = "Slack",
            suite = ConnectorSuite.SOCIAL_WORK,
            description = "Send real messages to channels via Incoming Webhook URL.",
            authType = ConnectorAuthType.WEBHOOK_URL,
            supportsIntentFallback = true,
            webLaunchUrl = "https://app.slack.com",
            tokenHelpUrl = "https://api.slack.com/messaging/webhooks",
            tokenHint = "Paste https://hooks.slack.com/services/...",
            sampleActions = listOf("post_message", "open")
        ),
        ConnectorSpec(
            id = "notion",
            name = "Notion",
            suite = ConnectorSuite.SOCIAL_WORK,
            description = "Search pages & databases across your Notion workspace via Integration Token.",
            authType = ConnectorAuthType.API_TOKEN,
            supportsIntentFallback = true,
            webLaunchUrl = "https://www.notion.so",
            tokenHelpUrl = "https://www.notion.so/profile/integrations",
            tokenHint = "Paste ntn_... / secret_... integration token",
            sampleActions = listOf("search", "create_page", "open")
        ),
        ConnectorSpec(
            id = "custom_webhook",
            name = "Custom Webhook",
            suite = ConnectorSuite.SOCIAL_WORK,
            description = "Call any personal HTTPS REST API or Zapier/Make/n8n webhook from Aura.",
            authType = ConnectorAuthType.WEBHOOK_URL,
            tokenHint = "Paste https://your-endpoint.example.com/...",
            sampleActions = listOf("get", "post")
        )
    )

    fun listConnectors(): List<ConnectorSpec> = catalog.map { spec ->
        val oauthToken = synchronized(googleAccessTokens) { googleAccessTokens[spec.id].orEmpty() }
        val manualToken = getManualToken(spec.id)
        val dc = getZohoDc(spec.id)
        val hasOAuth = oauthToken.isNotBlank()
        spec.copy(
            hasToken = hasOAuth || manualToken.isNotBlank(),
            googleOAuthConnected = hasOAuth,
            isConnected = hasOAuth || manualToken.isNotBlank() || spec.supportsPublicApi || spec.supportsIntentFallback,
            zohoDc = dc
        )
    }

    fun getSpec(id: String): ConnectorSpec? =
        listConnectors().firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }

    private fun sanitizeToken(raw: String): String = raw
        .trim()
        .removeSurrounding("\"")
        .removeSurrounding("'")
        .replace(Regex("""^(?:bearer|zoho-oauthtoken)\s+""", RegexOption.IGNORE_CASE), "")
        .replace("\n", "")
        .replace("\r", "")
        .trim()

    fun getToken(id: String): String {
        val key = id.lowercase()
        val oauth = synchronized(googleAccessTokens) { googleAccessTokens[key].orEmpty() }
        if (oauth.isNotBlank()) return sanitizeToken(oauth)
        return sanitizeToken(getManualToken(key))
    }

    private fun getManualToken(id: String): String =
        prefs.getString("tok_${id.lowercase()}", "").orEmpty().trim()

    fun setGoogleOAuthSession(connectorIds: Collection<String>, accessToken: String) {
        val clean = sanitizeToken(accessToken)
        if (clean.isBlank()) return
        val normalized = connectorIds.map { it.trim().lowercase() }.filter { it.isNotBlank() }
        synchronized(googleAccessTokens) {
            normalized.forEach { id ->
                googleAccessTokens[id] = clean
            }
        }
        val existing = getSavedGoogleOAuthConnectors().toMutableSet()
        existing.addAll(normalized)
        prefs.edit().putStringSet("google_oauth_connectors", existing).apply()
    }

    fun getSavedGoogleOAuthConnectors(): List<String> =
        prefs.getStringSet("google_oauth_connectors", emptySet()).orEmpty()
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }

    fun getConnectedGoogleConnectorIds(): List<String> =
        synchronized(googleAccessTokens) { googleAccessTokens.keys.toList() }

    fun hasSavedGoogleOAuthSession(): Boolean =
        getSavedGoogleOAuthConnectors().isNotEmpty()

    fun getGoogleOAuthToken(id: String): String =
        synchronized(googleAccessTokens) { googleAccessTokens[id.lowercase()].orEmpty() }

    fun getAnyGoogleOAuthToken(): String =
        synchronized(googleAccessTokens) { googleAccessTokens.values.firstOrNull().orEmpty() }

    fun getAllGoogleOAuthTokens(): List<String> =
        synchronized(googleAccessTokens) { googleAccessTokens.values.distinct() }

    fun clearGoogleOAuthSession(connectorId: String? = null, onDone: (() -> Unit)? = null) {
        val tokensToClear = synchronized(googleAccessTokens) {
            if (connectorId == null) {
                val all = googleAccessTokens.values.distinct()
                googleAccessTokens.clear()
                all
            } else {
                val tok = googleAccessTokens.remove(connectorId.lowercase())
                listOfNotNull(tok)
            }
        }
        if (connectorId == null) {
            prefs.edit().remove("google_oauth_connectors").apply()
        } else {
            val saved = getSavedGoogleOAuthConnectors().toMutableSet()
            saved.remove(connectorId.lowercase())
            prefs.edit().putStringSet("google_oauth_connectors", saved).apply()
        }
        if (tokensToClear.isNotEmpty()) {
            GoogleWorkspaceAuthHelper.clearCachedTokens(context, tokensToClear) {
                onDone?.invoke()
            }
        } else {
            onDone?.invoke()
        }
    }

    fun saveToken(id: String, token: String) {
        prefs.edit().putString("tok_${id.lowercase()}", sanitizeToken(token)).apply()
    }

    fun clearToken(id: String) {
        val key = id.lowercase()
        clearGoogleOAuthSession(key)
        prefs.edit().remove("tok_$key").apply()
    }

    fun getZohoDc(id: String): String =
        prefs.getString("dc_${id.lowercase()}", "in").orEmpty().ifBlank { "in" }

    fun saveZohoDc(id: String, dc: String) {
        val allowed = setOf("in", "com", "eu", "com.au", "jp", "ca")
        val clean = dc.trim().lowercase().removePrefix(".")
        prefs.edit().putString("dc_${id.lowercase()}", if (clean in allowed) clean else "in").apply()
    }

    fun isReadOnlyAction(action: String): Boolean {
        val act = action.trim().lowercase()
        return act in setOf(
            "list", "list_messages", "inbox", "unread", "read", "read_message", "search",
            "list_events", "list_files", "search_files", "read_file", "get_doc", "read_sheet",
            "list_tasks", "search_contacts", "list_accounts", "list_leads", "search_leads",
            "list_contacts", "list_deals", "list_calendars", "list_teams", "list_orgs",
            "list_portals", "list_tickets", "search_models", "search_datasets",
            "search_spaces", "whoami", "profile", "search_repos", "list_my_repos",
            "list_issues", "get"
        )
    }

    fun summaryForPrompt(): String {
        val list = listConnectors()
        val oauth = list.filter { it.googleOAuthConnected }
            .joinToString("; ") { "${it.id}[google-oauth: ${it.sampleActions.filter { a -> a != "open" }.joinToString("|")}]" }
        val connected = list.filter { it.hasToken && !it.googleOAuthConnected }
            .joinToString("; ") { "${it.id}[token: ${it.sampleActions.filter { a -> a != "open" }.joinToString("|")}]" }
        val pub = list.filter { !it.hasToken && it.supportsPublicApi }
            .joinToString(", ") { "${it.id}(public-api)" }
        val intent = list.filter { !it.hasToken && !it.supportsPublicApi && it.supportsIntentFallback }
            .joinToString(", ") { "${it.id}(intent)" }
        return buildString {
            if (oauth.isNotBlank()) appendLine("Google Sign-In OAuth APIs: $oauth")
            if (connected.isNotBlank()) appendLine("Token-connected APIs: $connected")
            if (pub.isNotBlank()) appendLine("Live Public APIs (no token needed): $pub")
            if (intent.isNotBlank()) appendLine("Intent-ready Android Apps: $intent")
        }.trim()
    }

    suspend fun testConnector(id: String): ConnectorCallResult = withContext(Dispatchers.IO) {
        val spec = getSpec(id) ?: return@withContext ConnectorCallResult(
            success = false,
            summary = "Unknown connector: $id",
            rawOutput = "No connector found with id '$id'."
        )
        when (spec.id) {
            "huggingface" -> executeAction("huggingface", if (spec.hasToken) "whoami" else "search_models", JSONObject().put("query", "gemini"))
            "github" -> executeAction("github", if (spec.hasToken) "whoami" else "search_repos", JSONObject().put("query", "android compose"))
            "gmail" -> if (spec.hasToken) executeAction("gmail", "list_messages", JSONObject().put("max", 5))
                else ConnectorCallResult(true, "Gmail ready in Intent Mode (no token added yet).", "Add a Google OAuth token to read inbox messages directly, or use send_email to open Gmail compose.")
            "google_calendar" -> if (spec.hasToken) executeAction("google_calendar", "list_events", JSONObject().put("max", 5))
                else ConnectorCallResult(true, "Google Calendar ready in Intent Mode.", "Add a Google OAuth token to list events directly, or use create_event to open the Calendar app.")
            "google_drive" -> if (spec.hasToken) executeAction("google_drive", "list_files", JSONObject().put("max", 8))
                else ConnectorCallResult(true, "Google Drive ready in Intent Mode.", "Add a Google OAuth token to search files via Drive API v3.")
            "google_docs" -> if (spec.hasToken) verifyGoogleScopes(spec.id, listOf(GoogleWorkspaceAuthHelper.SCOPE_DOCS, GoogleWorkspaceAuthHelper.SCOPE_DRIVE), "Google Docs")
                else ConnectorCallResult(true, "Google Docs ready in Intent Mode.", "Add a Google OAuth token with documents scope to create/read docs via API.")
            "google_sheets" -> if (spec.hasToken) verifyGoogleScopes(spec.id, listOf(GoogleWorkspaceAuthHelper.SCOPE_SHEETS, GoogleWorkspaceAuthHelper.SCOPE_DRIVE), "Google Sheets")
                else ConnectorCallResult(true, "Google Sheets ready in Intent Mode.", "Add a Google OAuth token with spreadsheets scope to read/append rows.")
            "google_tasks" -> if (spec.hasToken) executeAction("google_tasks", "list_tasks", JSONObject())
                else ConnectorCallResult(true, "Google Tasks ready in Intent Mode.", "Add a Google OAuth token with tasks scope.")
            "google_contacts" -> if (spec.hasToken) executeAction("google_contacts", "search_contacts", JSONObject().put("query", ""))
                else ConnectorCallResult(true, "Google Contacts ready in Intent Mode.", "Add a Google OAuth token with contacts.readonly scope.")
            "zoho_mail" -> executeAction("zoho_mail", "list_accounts", JSONObject())
            "zoho_crm" -> executeAction("zoho_crm", "list_leads", JSONObject().put("max", 5))
            "zoho_calendar" -> executeAction("zoho_calendar", "list_calendars", JSONObject())
            "zoho_workdrive" -> executeAction("zoho_workdrive", "list_teams", JSONObject())
            "zoho_books" -> executeAction("zoho_books", "list_orgs", JSONObject())
            "zoho_projects" -> executeAction("zoho_projects", "list_portals", JSONObject())
            "zoho_desk" -> executeAction("zoho_desk", "list_tickets", JSONObject())
            "linkedin" -> if (spec.hasToken) executeAction("linkedin", "profile", JSONObject())
                else ConnectorCallResult(true, "LinkedIn ready in Share Intent Mode.", "Add a LinkedIn OAuth token (openid profile w_member_social) for API profile & posting.")
            "slack" -> if (spec.hasToken) executeAction("slack", "post_message", JSONObject().put("text", "Aura Chat connected successfully!"))
                else ConnectorCallResult(false, "Webhook URL missing", "Paste your Slack Incoming Webhook URL first.")
            "notion" -> executeAction("notion", "search", JSONObject().put("query", ""))
            "custom_webhook" -> executeAction("custom_webhook", "get", JSONObject())
            else -> ConnectorCallResult(true, "${spec.name} is ready via Android Intent / Web Link.", spec.webLaunchUrl)
        }
    }

    suspend fun executeAction(
        connectorId: String,
        action: String,
        payloadJson: String
    ): ConnectorCallResult {
        val obj = parsePayloadJsonSafely(payloadJson)
        return executeAction(connectorId, action, obj)
    }

    internal fun parsePayloadJsonSafely(payloadJson: String): JSONObject {
        val trimmed = payloadJson.trim()
        if (trimmed.isBlank()) return JSONObject()
        runCatching { return JSONObject(trimmed) }
        // LLMs often emit literal newlines/tabs inside email "body" JSON strings; escape control chars inside quoted strings and retry.
        val normalized = buildString(trimmed.length + 16) {
            var inString = false
            var escaped = false
            for (ch in trimmed) {
                when {
                    escaped -> {
                        append(ch)
                        escaped = false
                    }
                    ch == '\\' && inString -> {
                        append(ch)
                        escaped = true
                    }
                    ch == '"' -> {
                        append(ch)
                        inString = !inString
                    }
                    inString && ch == '\n' -> append("\\n")
                    inString && ch == '\r' -> Unit
                    inString && ch == '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }
        return runCatching { JSONObject(normalized) }.getOrElse {
            JSONObject().put("text", payloadJson).put("query", payloadJson)
        }
    }

    suspend fun executeAction(
        connectorId: String,
        action: String,
        payload: JSONObject
    ): ConnectorCallResult = withContext(Dispatchers.IO) {
        val id = connectorId.trim().lowercase()
        val act = action.trim().lowercase()
        val token = getToken(id)
        val spec = getSpec(id)
        val dc = getZohoDc(id)

        if (act == "open") {
            val url = payload.optString("url").ifBlank { spec?.webLaunchUrl.orEmpty() }
            return@withContext openUrlIntent(url, spec?.name ?: id)
        }

        try {
            when (id) {
                // ---------------- GOOGLE SUITE ----------------
                "gmail" -> when (act) {
                    "list_messages", "list", "search", "inbox", "unread" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Gmail", act)
                        val max = payload.optInt("max", 8).coerceIn(1, 15)
                        val q = payload.optString("query").trim().ifBlank {
                            if (act == "unread") "is:unread" else ""
                        }
                        val url = buildString {
                            append("https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=$max")
                            if (q.isNotBlank()) append("&q=${enc(q)}")
                        }
                        val listRes = httpGet(url, id)
                        if (!listRes.success) return@withContext listRes
                        formatGmailInboxWithHeaders(listRes, id, max)
                    }
                    "read_message", "read" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Gmail", "read_message")
                        val msgId = resolveGmailMessageId(payload, id)
                        if (msgId.isBlank()) return@withContext ConnectorCallResult(false, "Missing message_id", "Provide {\"message_id\":\"...\"} or {\"query\":\"from:...\"}.")
                        val fullRes = httpGet("https://gmail.googleapis.com/gmail/v1/users/me/messages/${enc(msgId)}?format=full", id)
                        if (!fullRes.success) return@withContext fullRes
                        formatGmailFullMessage(fullRes)
                    }
                    "send_email", "send", "compose" -> {
                        val rawTo = extractEmailField(payload, "to", "recipient", "email", "to_email", "recipient_email")
                        val cc = extractEmailField(payload, "cc")
                        val bcc = extractEmailField(payload, "bcc")
                        val subject = payload.optString("subject").ifBlank { payload.optString("title", "Message from Aura") }.trim()
                        val body = payload.optString("body")
                            .ifBlank { payload.optString("text") }
                            .ifBlank { payload.optString("message") }
                            .ifBlank { payload.optString("content") }
                            .ifBlank { payload.optString("email_body") }
                        if (token.isBlank()) {
                            return@withContext launchEmailIntent(rawTo, subject, body)
                        }
                        val to = resolveGoogleRecipientEmail(rawTo, id)
                        if (!looksLikeEmailList(to)) {
                            return@withContext ConnectorCallResult(
                                success = false,
                                summary = "Missing valid recipient email address",
                                rawOutput = "Got to='$rawTo'. Please provide a valid email like name@company.com (or make sure '$rawTo' is saved in Google Contacts / recent Gmail)."
                            )
                        }
                        val rawMime = buildMimeEmail(to, subject, body, cc = cc, bcc = bcc)
                        val b64 = encodeBase64Url(rawMime)
                        val sendRes = httpPost(
                            "https://gmail.googleapis.com/gmail/v1/users/me/messages/send",
                            JSONObject().put("raw", b64).toString(),
                            id
                        )
                        if (sendRes.success) {
                            val sentId = runCatching { JSONObject(sendRes.rawOutput).optString("id") }.getOrDefault("")
                            sendRes.copy(
                                summary = "Email sent to $to · \"$subject\"${if (sentId.isNotBlank()) " (id=$sentId)" else ""}"
                            )
                        } else {
                            sendRes.copy(
                                rawOutput = "${sendRes.rawOutput}\n\nTip: If Gmail permission expired or lacks gmail.send scope, open Connectors -> Gmail -> Connect with Google."
                            )
                        }
                    }
                    "create_draft", "draft" -> {
                        val toRaw = extractEmailField(payload, "to", "recipient", "email", "to_email")
                        val subject = payload.optString("subject").ifBlank { payload.optString("title", "Draft from Aura") }.trim()
                        val body = payload.optString("body")
                            .ifBlank { payload.optString("text") }
                            .ifBlank { payload.optString("message") }
                            .ifBlank { payload.optString("content") }
                        if (token.isBlank()) {
                            return@withContext launchEmailIntent(toRaw, subject, body)
                        }
                        val to = if (toRaw.isNotBlank() && !looksLikeEmailList(toRaw)) resolveGoogleRecipientEmail(toRaw, id) else toRaw
                        val rawMime = buildMimeEmail(to, subject, body)
                        val b64 = encodeBase64Url(rawMime)
                        val msgObj = JSONObject().put("raw", b64)
                        payload.optString("thread_id").takeIf { it.isNotBlank() }?.let { msgObj.put("threadId", it) }
                        val draftRes = httpPost(
                            "https://gmail.googleapis.com/gmail/v1/users/me/drafts",
                            JSONObject().put("message", msgObj).toString(),
                            id
                        )
                        if (draftRes.success) draftRes.copy(summary = "Draft created · \"$subject\"") else draftRes
                    }
                    "reply_email", "reply" -> {
                        val rawTo = extractEmailField(payload, "to", "recipient", "email", "to_email")
                        val threadId = payload.optString("thread_id").trim()
                        val inReplyTo = payload.optString("in_reply_to").trim()
                        val subject = payload.optString("subject").ifBlank { "Re: Conversation" }.let {
                            if (it.startsWith("Re:", ignoreCase = true)) it else "Re: $it"
                        }
                        val body = payload.optString("body")
                            .ifBlank { payload.optString("text") }
                            .ifBlank { payload.optString("message") }
                            .ifBlank { payload.optString("content") }
                        if (token.isBlank()) {
                            return@withContext launchEmailIntent(rawTo, subject, body)
                        }
                        val to = resolveGoogleRecipientEmail(rawTo, id)
                        if (!looksLikeEmailList(to) || body.isBlank()) {
                            return@withContext ConnectorCallResult(false, "Missing valid to/body", "Provide {\"to\":\"email@example.com\",\"subject\":\"...\",\"body\":\"...\",\"thread_id\":\"optional\"}.")
                        }
                        val rawMime = buildMimeEmail(to, subject, body, inReplyTo = inReplyTo)
                        val postObj = JSONObject().put("raw", encodeBase64Url(rawMime))
                        if (threadId.isNotBlank()) postObj.put("threadId", threadId)
                        val replyRes = httpPost("https://gmail.googleapis.com/gmail/v1/users/me/messages/send", postObj.toString(), id)
                        if (replyRes.success) replyRes.copy(summary = "Reply sent to $to · \"$subject\"") else replyRes
                    }
                    "mark_read" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Gmail", "mark_read")
                        val msgId = resolveGmailMessageId(payload, id)
                        if (msgId.isBlank()) return@withContext ConnectorCallResult(false, "Missing message_id", "Provide {\"message_id\":\"...\"} or {\"query\":\"...\"}.")
                        httpPost(
                            "https://gmail.googleapis.com/gmail/v1/users/me/messages/${enc(msgId)}/modify",
                            JSONObject().put("removeLabelIds", JSONArray().put("UNREAD")).toString(),
                            id
                        )
                    }
                    "archive_message", "archive" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Gmail", "archive_message")
                        val msgId = resolveGmailMessageId(payload, id)
                        if (msgId.isBlank()) return@withContext ConnectorCallResult(false, "Missing message_id", "Provide {\"message_id\":\"...\"} or {\"query\":\"...\"}.")
                        httpPost(
                            "https://gmail.googleapis.com/gmail/v1/users/me/messages/${enc(msgId)}/modify",
                            JSONObject().put("removeLabelIds", JSONArray().put("INBOX")).toString(),
                            id
                        )
                    }
                    "trash_message", "delete_message", "delete", "trash" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Gmail", act)
                        val msgId = resolveGmailMessageId(payload, id)
                        if (msgId.isBlank()) return@withContext ConnectorCallResult(false, "Missing message_id", "Provide {\"message_id\":\"...\"} or {\"query\":\"...\"}.")
                        httpPost("https://gmail.googleapis.com/gmail/v1/users/me/messages/${enc(msgId)}/trash", "{}", id)
                    }
                    else -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Gmail", act)
                        val listRes = httpGet("https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=8", id)
                        if (!listRes.success) return@withContext listRes
                        formatGmailInboxWithHeaders(listRes, id, 8)
                    }
                }

                "google_calendar" -> when (act) {
                    "list_events", "list" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Calendar", "list_events")
                        val max = payload.optInt("max", 10).coerceIn(1, 25)
                        val includePast = payload.optBoolean("include_past", false)
                        val timeMin = payload.optString("time_min").trim().ifBlank {
                            if (includePast) "" else nowIsoTimestamp()
                        }
                        val url = buildString {
                            append("https://www.googleapis.com/calendar/v3/calendars/primary/events?maxResults=$max&singleEvents=true&orderBy=startTime")
                            if (timeMin.isNotBlank()) append("&timeMin=${enc(timeMin)}")
                        }
                        val res = httpGet(url, id)
                        if (res.success) formatCalendarEvents(res) else res
                    }
                    "create_event", "create" -> {
                        val title = payload.optString("title").ifBlank { payload.optString("summary", "Aura Event") }
                        val desc = payload.optString("description")
                        val location = payload.optString("location")
                        val startRaw = payload.optString("start").trim()
                        val endRaw = payload.optString("end").trim()
                        if (token.isBlank()) {
                            return@withContext launchCalendarIntent(title, desc, location)
                        }
                        if (startRaw.isBlank()) {
                            return@withContext ConnectorCallResult(false, "Missing start timestamp", "Provide start ISO-8601 dateTime (e.g. 2026-12-27T10:00:00) or date (YYYY-MM-DD).")
                        }
                        val isDateOnly = Regex("""^\d{4}-\d{2}-\d{2}$""").matches(startRaw)
                        val body = JSONObject()
                            .put("summary", title)
                            .put("description", desc)
                        if (isDateOnly) {
                            body.put("start", JSONObject().put("date", startRaw))
                            body.put("end", JSONObject().put("date", endRaw.ifBlank { addDaysToIsoDate(startRaw, 1) }))
                        } else {
                            val normalizedStart = ensureIsoWithOffset(startRaw)
                            val normalizedEnd = if (endRaw.isNotBlank()) ensureIsoWithOffset(endRaw) else addHoursToIsoTimestamp(normalizedStart, 1)
                            body.put("start", JSONObject().put("dateTime", normalizedStart))
                            body.put("end", JSONObject().put("dateTime", normalizedEnd))
                        }
                        if (location.isNotBlank()) body.put("location", location)
                        httpPost("https://www.googleapis.com/calendar/v3/calendars/primary/events", body.toString(), id)
                    }
                    "delete_event", "delete" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Calendar", "delete_event")
                        val eventId = payload.optString("event_id").ifBlank { payload.optString("id") }.trim()
                        if (eventId.isBlank()) return@withContext ConnectorCallResult(false, "Missing event_id", "Provide {\"event_id\":\"...\"}.")
                        httpDelete("https://www.googleapis.com/calendar/v3/calendars/primary/events/${enc(eventId)}", id)
                    }
                    else -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Calendar", act)
                        val timeMin = enc(nowIsoTimestamp())
                        val res = httpGet("https://www.googleapis.com/calendar/v3/calendars/primary/events?maxResults=10&singleEvents=true&orderBy=startTime&timeMin=$timeMin", id)
                        if (res.success) formatCalendarEvents(res) else res
                    }
                }

                "google_drive" -> when (act) {
                    "list_files", "list", "search_files", "search" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Drive", "list_files")
                        val max = payload.optInt("max", 12).coerceIn(1, 30)
                        val q = payload.optString("query").trim()
                        val driveQuery = if (q.isNotBlank()) {
                            val escaped = q.replace("'", "\\'")
                            "(name contains '$escaped' or fullText contains '$escaped') and trashed = false"
                        } else {
                            "trashed = false"
                        }
                        val url = "https://www.googleapis.com/drive/v3/files?pageSize=$max" +
                            "&q=${enc(driveQuery)}&orderBy=modifiedTime%20desc&fields=files(id,name,mimeType,modifiedTime)"
                        val res = httpGet(url, id)
                        if (res.success) formatDriveFiles(res) else res
                    }
                    "create_folder", "mkdir" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Drive", "create_folder")
                        val name = payload.optString("name").ifBlank { payload.optString("title", "Aura Folder") }
                        val body = JSONObject()
                            .put("name", name)
                            .put("mimeType", "application/vnd.google-apps.folder")
                        httpPost("https://www.googleapis.com/drive/v3/files", body.toString(), id)
                    }
                    "read_file", "read" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Drive", "read_file")
                        val fileId = payload.optString("file_id").ifBlank { payload.optString("id") }.trim()
                        if (fileId.isBlank()) return@withContext ConnectorCallResult(false, "Missing file_id", "Provide {\"file_id\":\"...\"}.")
                        val meta = httpGet("https://www.googleapis.com/drive/v3/files/${enc(fileId)}?fields=id,name,mimeType", id)
                        if (!meta.success) return@withContext meta
                        val mime = runCatching { JSONObject(meta.rawOutput).optString("mimeType") }.getOrDefault("")
                        when (mime) {
                            "application/vnd.google-apps.document" ->
                                httpGet("https://www.googleapis.com/drive/v3/files/${enc(fileId)}/export?mimeType=text/plain", id)
                            "application/vnd.google-apps.spreadsheet" ->
                                httpGet("https://www.googleapis.com/drive/v3/files/${enc(fileId)}/export?mimeType=text/csv", id)
                            else ->
                                httpGet("https://www.googleapis.com/drive/v3/files/${enc(fileId)}?alt=media", id)
                        }
                    }
                    else -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Drive", act)
                        val res = httpGet("https://www.googleapis.com/drive/v3/files?pageSize=12&q=${enc("trashed = false")}&orderBy=modifiedTime%20desc&fields=files(id,name,mimeType,modifiedTime)", id)
                        if (res.success) formatDriveFiles(res) else res
                    }
                }

                "google_docs" -> when (act) {
                    "create_doc", "create" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Docs", "create_doc")
                        val title = payload.optString("title").ifBlank { "Aura Document" }
                        val bodyText = payload.optString("body")
                            .ifBlank { payload.optString("text") }
                            .ifBlank { payload.optString("content") }
                        val created = httpPost("https://docs.googleapis.com/v1/documents", JSONObject().put("title", title).toString(), id)
                        if (!created.success || bodyText.isBlank()) return@withContext created
                        val docId = runCatching { JSONObject(created.rawOutput).optString("documentId") }.getOrDefault("")
                        if (docId.isBlank()) return@withContext created
                        val insertReq = JSONObject().put(
                            "requests",
                            JSONArray().put(
                                JSONObject().put(
                                    "insertText",
                                    JSONObject()
                                        .put("location", JSONObject().put("index", 1))
                                        .put("text", bodyText)
                                )
                            )
                        )
                        val batchRes = httpPost("https://docs.googleapis.com/v1/documents/${enc(docId)}:batchUpdate", insertReq.toString(), id)
                        if (batchRes.success) {
                            created.copy(
                                summary = "Created Google Doc \"$title\" with ${bodyText.length} chars (id=$docId)",
                                rawOutput = "Document created and populated.\ndocumentId: $docId\nurl: https://docs.google.com/document/d/$docId/edit"
                            )
                        } else {
                            created.copy(summary = "Created Google Doc \"$title\" (body insert issue: ${batchRes.summary})")
                        }
                    }
                    "get_doc", "read" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Docs", "get_doc")
                        val docId = payload.optString("document_id").ifBlank { payload.optString("id") }
                        if (docId.isBlank()) return@withContext ConnectorCallResult(false, "Missing document_id", "Provide {\"document_id\":\"...\"}.")
                        val res = httpGet("https://docs.googleapis.com/v1/documents/${enc(docId)}", id)
                        if (res.success) formatGoogleDoc(res) else res
                    }
                    else -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Docs", act)
                        val title = payload.optString("title", "Aura Document")
                        httpPost("https://docs.googleapis.com/v1/documents", JSONObject().put("title", title).toString(), id)
                    }
                }

                "google_sheets" -> when (act) {
                    "create_sheet", "create" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Sheets", "create_sheet")
                        val title = payload.optString("title").ifBlank { "Aura Spreadsheet" }
                        val body = JSONObject().put("properties", JSONObject().put("title", title))
                        val created = httpPost("https://sheets.googleapis.com/v4/spreadsheets", body.toString(), id)
                        if (!created.success) return@withContext created
                        val sheetId = runCatching { JSONObject(created.rawOutput).optString("spreadsheetId") }.getOrDefault("")
                        created.copy(summary = "Created Google Sheet \"$title\"${if (sheetId.isNotBlank()) " (id=$sheetId)" else ""}")
                    }
                    "read_sheet", "read" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Sheets", "read_sheet")
                        val sheetId = payload.optString("spreadsheet_id").ifBlank { payload.optString("id") }
                        val range = payload.optString("range", "Sheet1!A1:E20")
                        if (sheetId.isBlank()) return@withContext ConnectorCallResult(false, "Missing spreadsheet_id", "Provide {\"spreadsheet_id\":\"...\",\"range\":\"Sheet1!A1:E20\"}.")
                        httpGet("https://sheets.googleapis.com/v4/spreadsheets/${enc(sheetId)}/values/${enc(range)}", id)
                    }
                    "append_row", "append" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Sheets", "append_row")
                        val sheetId = payload.optString("spreadsheet_id").ifBlank { payload.optString("id") }
                        val range = payload.optString("range", "Sheet1!A1")
                        val values = parseSheetsValues(payload)
                        if (sheetId.isBlank()) return@withContext ConnectorCallResult(false, "Missing spreadsheet_id", "Provide spreadsheet_id and values array.")
                        httpPost(
                            "https://sheets.googleapis.com/v4/spreadsheets/${enc(sheetId)}/values/${enc(range)}:append?valueInputOption=USER_ENTERED",
                            JSONObject().put("values", values).toString(),
                            id
                        )
                    }
                    "update_range", "update" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Sheets", "update_range")
                        val sheetId = payload.optString("spreadsheet_id").ifBlank { payload.optString("id") }
                        val range = payload.optString("range", "Sheet1!A1:B1")
                        val values = parseSheetsValues(payload)
                        if (sheetId.isBlank()) return@withContext ConnectorCallResult(false, "Missing spreadsheet_id", "Provide spreadsheet_id, range, and values array.")
                        httpPut(
                            "https://sheets.googleapis.com/v4/spreadsheets/${enc(sheetId)}/values/${enc(range)}?valueInputOption=USER_ENTERED",
                            JSONObject().put("values", values).toString(),
                            id
                        )
                    }
                    else -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Sheets", act)
                        ConnectorCallResult(false, "Missing spreadsheet_id", "Provide {\"spreadsheet_id\":\"...\",\"range\":\"Sheet1!A1:E20\"} to read, append, or update rows, or use create_sheet.")
                    }
                }

                "google_tasks" -> when (act) {
                    "list_tasks", "list" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Tasks", "list_tasks")
                        val res = httpGet("https://tasks.googleapis.com/tasks/v1/lists/@default/tasks?showCompleted=true&maxResults=25", id)
                        if (res.success) formatGoogleTasks(res) else res
                    }
                    "create_task", "create" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Tasks", "create_task")
                        val title = payload.optString("title").ifBlank { payload.optString("text", "New Aura Task") }
                        val notes = payload.optString("notes")
                        val due = payload.optString("due")
                        val obj = JSONObject().put("title", title).put("notes", notes)
                        if (due.isNotBlank()) obj.put("due", due)
                        httpPost("https://tasks.googleapis.com/tasks/v1/lists/@default/tasks", obj.toString(), id)
                    }
                    "complete_task", "complete", "done" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Tasks", "complete_task")
                        val taskId = payload.optString("task_id").ifBlank { payload.optString("id") }.trim()
                        if (taskId.isBlank()) return@withContext ConnectorCallResult(false, "Missing task_id", "Provide {\"task_id\":\"...\"}.")
                        httpPatch(
                            "https://tasks.googleapis.com/tasks/v1/lists/@default/tasks/${enc(taskId)}",
                            JSONObject().put("status", "completed").toString(),
                            id
                        )
                    }
                    "delete_task", "delete" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Tasks", "delete_task")
                        val taskId = payload.optString("task_id").ifBlank { payload.optString("id") }.trim()
                        if (taskId.isBlank()) return@withContext ConnectorCallResult(false, "Missing task_id", "Provide {\"task_id\":\"...\"}.")
                        httpDelete("https://tasks.googleapis.com/tasks/v1/lists/@default/tasks/${enc(taskId)}", id)
                    }
                    else -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Tasks", act)
                        val res = httpGet("https://tasks.googleapis.com/tasks/v1/lists/@default/tasks?showCompleted=true&maxResults=25", id)
                        if (res.success) formatGoogleTasks(res) else res
                    }
                }

                "google_contacts" -> when (act) {
                    "search_contacts", "search", "list" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Contacts", "search_contacts")
                        val q = payload.optString("query")
                        val url = if (q.isNotBlank()) {
                            "https://people.googleapis.com/v1/people:searchContacts?query=${enc(q)}&readMask=names,emailAddresses,phoneNumbers"
                        } else {
                            "https://people.googleapis.com/v1/people/me/connections?pageSize=20&personFields=names,emailAddresses,phoneNumbers"
                        }
                        val res = httpGet(url, id)
                        if (res.success) formatContacts(res) else res
                    }
                    else -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Google Contacts", act)
                        val res = httpGet("https://people.googleapis.com/v1/people/me/connections?pageSize=20&personFields=names,emailAddresses,phoneNumbers", id)
                        if (res.success) formatContacts(res) else res
                    }
                }

                "google_meet" -> openUrlIntent("https://meet.google.com/new", "Google Meet")
                "google_keep" -> {
                    val text = payload.optString("text")
                    if (act == "save_note" && text.isNotBlank()) {
                        launchShareIntent(text, "Save to Google Keep")
                    } else {
                        openUrlIntent("https://keep.google.com", "Google Keep")
                    }
                }
                "google_maps" -> {
                    val q = payload.optString("query").ifBlank { payload.optString("place") }
                    val url = if (act == "directions" && q.isNotBlank()) {
                        "https://www.google.com/maps/dir/?api=1&destination=${enc(q)}"
                    } else if (q.isNotBlank()) {
                        "https://www.google.com/maps/search/?api=1&query=${enc(q)}"
                    } else {
                        "https://maps.google.com"
                    }
                    openUrlIntent(url, "Google Maps")
                }
                "youtube" -> {
                    val q = payload.optString("query")
                    val url = if (q.isNotBlank()) "https://www.youtube.com/results?search_query=${enc(q)}" else "https://www.youtube.com"
                    openUrlIntent(url, "YouTube")
                }

                // ---------------- ZOHO SUITE ----------------
                "zoho_mail" -> when (act) {
                    "list_accounts", "list" -> if (token.isBlank()) missingTokenResult("Zoho Mail", act)
                        else httpGet("https://mail.zoho.$dc/api/accounts", id, authScheme = "Zoho-oauthtoken")
                    "list_messages", "inbox", "search" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Zoho Mail", act)
                        var accountId = payload.optString("account_id").trim()
                        if (accountId.isBlank()) {
                            val accRes = httpGet("https://mail.zoho.$dc/api/accounts", id, authScheme = "Zoho-oauthtoken")
                            if (!accRes.success) return@withContext accRes
                            accountId = extractFirstZohoAccount(accRes.rawOutput).first
                        }
                        if (accountId.isBlank()) return@withContext ConnectorCallResult(false, "Missing Zoho accountId", "Could not resolve Zoho Mail accountId.")
                        val max = payload.optInt("max", 10).coerceIn(1, 25)
                        httpGet("https://mail.zoho.$dc/api/accounts/${enc(accountId)}/messages/view?limit=$max", id, authScheme = "Zoho-oauthtoken")
                    }
                    "send_email", "send" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Zoho Mail", act)
                        var accountId = payload.optString("account_id").trim()
                        var fromAddr = extractEmailField(payload, "from", "fromAddress")
                        if (accountId.isBlank() || fromAddr.isBlank()) {
                            val accRes = httpGet("https://mail.zoho.$dc/api/accounts", id, authScheme = "Zoho-oauthtoken")
                            if (!accRes.success) return@withContext accRes
                            val (resolvedId, resolvedEmail) = extractFirstZohoAccount(accRes.rawOutput)
                            if (accountId.isBlank()) accountId = resolvedId
                            if (fromAddr.isBlank()) fromAddr = resolvedEmail
                        }
                        val toAddr = extractEmailField(payload, "to", "toAddress", "recipient", "email")
                        if (accountId.isBlank() || toAddr.isBlank()) {
                            return@withContext ConnectorCallResult(false, "Missing Zoho account_id or to email", "Provide {\"to\":\"user@example.com\",\"subject\":\"...\",\"body\":\"...\"}.")
                        }
                        val subject = payload.optString("subject").ifBlank { "Message from Aura" }
                        val body = payload.optString("body")
                            .ifBlank { payload.optString("text") }
                            .ifBlank { payload.optString("content") }
                        val mailObj = JSONObject()
                            .put("toAddress", toAddr)
                            .put("subject", subject)
                            .put("content", body)
                            .put("mailFormat", "plaintext")
                        if (fromAddr.isNotBlank()) mailObj.put("fromAddress", fromAddr)
                        val sendRes = httpPost(
                            "https://mail.zoho.$dc/api/accounts/${enc(accountId)}/messages",
                            mailObj.toString(),
                            id,
                            authScheme = "Zoho-oauthtoken"
                        )
                        if (sendRes.success) sendRes.copy(summary = "Zoho email sent to $toAddr · \"$subject\"") else sendRes
                    }
                    "request" -> runGenericZohoRequest("https://mail.zoho.$dc", id, payload)
                    else -> if (token.isBlank()) missingTokenResult("Zoho Mail", act)
                        else httpGet("https://mail.zoho.$dc/api/accounts", id, authScheme = "Zoho-oauthtoken")
                }

                "zoho_crm" -> when (act) {
                    "list_leads", "list" -> if (token.isBlank()) missingTokenResult("Zoho CRM", act)
                        else httpGet("https://www.zohoapis.$dc/crm/v6/Leads?per_page=${payload.optInt("max", 10).coerceIn(1, 50)}", id, authScheme = "Zoho-oauthtoken")
                    "search_leads", "search" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Zoho CRM", act)
                        val q = payload.optString("query").trim()
                        val url = if (q.isNotBlank()) "https://www.zohoapis.$dc/crm/v6/Leads/search?word=${enc(q)}"
                            else "https://www.zohoapis.$dc/crm/v6/Leads?per_page=10"
                        httpGet(url, id, authScheme = "Zoho-oauthtoken")
                    }
                    "list_contacts" -> if (token.isBlank()) missingTokenResult("Zoho CRM", act)
                        else httpGet("https://www.zohoapis.$dc/crm/v6/Contacts?per_page=${payload.optInt("max", 10).coerceIn(1, 50)}", id, authScheme = "Zoho-oauthtoken")
                    "list_deals" -> if (token.isBlank()) missingTokenResult("Zoho CRM", act)
                        else httpGet("https://www.zohoapis.$dc/crm/v6/Deals?per_page=${payload.optInt("max", 10).coerceIn(1, 50)}", id, authScheme = "Zoho-oauthtoken")
                    "create_lead" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Zoho CRM", act)
                        val lead = JSONObject()
                            .put("Last_Name", payload.optString("last_name").ifBlank { payload.optString("name", "Aura Lead") })
                            .put("Company", payload.optString("company").ifBlank { "Unknown" })
                        payload.optString("first_name").takeIf { it.isNotBlank() }?.let { lead.put("First_Name", it) }
                        extractEmailField(payload, "email").takeIf { it.isNotBlank() }?.let { lead.put("Email", it) }
                        payload.optString("phone").takeIf { it.isNotBlank() }?.let { lead.put("Phone", it) }
                        httpPost(
                            "https://www.zohoapis.$dc/crm/v6/Leads",
                            JSONObject().put("data", JSONArray().put(lead)).toString(),
                            id,
                            authScheme = "Zoho-oauthtoken"
                        )
                    }
                    "request" -> runGenericZohoRequest("https://www.zohoapis.$dc", id, payload)
                    else -> if (token.isBlank()) missingTokenResult("Zoho CRM", act)
                        else httpGet("https://www.zohoapis.$dc/crm/v6/Leads?per_page=10", id, authScheme = "Zoho-oauthtoken")
                }

                "zoho_calendar" -> if (token.isBlank()) missingTokenResult("Zoho Calendar", act)
                    else if (act == "request") runGenericZohoRequest("https://calendar.zoho.$dc", id, payload)
                    else httpGet("https://calendar.zoho.$dc/api/v1/calendars", id, authScheme = "Zoho-oauthtoken")

                "zoho_workdrive" -> if (token.isBlank()) missingTokenResult("Zoho WorkDrive", act)
                    else if (act == "request") runGenericZohoRequest("https://www.zohoapis.$dc", id, payload)
                    else httpGet("https://www.zohoapis.$dc/workdrive/api/v1/users/me/teams", id, authScheme = "Zoho-oauthtoken")

                "zoho_books" -> if (token.isBlank()) missingTokenResult("Zoho Books", act)
                    else if (act == "request") runGenericZohoRequest("https://www.zohoapis.$dc", id, payload)
                    else httpGet("https://www.zohoapis.$dc/books/v3/organizations", id, authScheme = "Zoho-oauthtoken")

                "zoho_projects" -> if (token.isBlank()) missingTokenResult("Zoho Projects", act)
                    else if (act == "request") runGenericZohoRequest("https://projectsapi.zoho.$dc", id, payload)
                    else httpGet("https://projectsapi.zoho.$dc/restapi/portals/", id, authScheme = "Zoho-oauthtoken")

                "zoho_desk" -> if (token.isBlank()) missingTokenResult("Zoho Desk", act)
                    else if (act == "request") runGenericZohoRequest("https://desk.zoho.$dc", id, payload)
                    else httpGet("https://desk.zoho.$dc/api/v1/tickets?limit=10", id, authScheme = "Zoho-oauthtoken")

                // ---------------- HUGGING FACE ----------------
                "huggingface" -> when (act) {
                    "search_models", "search", "models" -> {
                        val q = payload.optString("query").ifBlank { "llama" }
                        val limit = payload.optInt("limit", 8).coerceIn(1, 20)
                        val res = httpGet("https://huggingface.co/api/models?search=${enc(q)}&sort=downloads&direction=-1&limit=$limit", id, optionalAuth = true)
                        formatHfList(res, "models", q)
                    }
                    "search_datasets", "datasets" -> {
                        val q = payload.optString("query").ifBlank { "reasoning" }
                        val limit = payload.optInt("limit", 8).coerceIn(1, 20)
                        val res = httpGet("https://huggingface.co/api/datasets?search=${enc(q)}&sort=downloads&direction=-1&limit=$limit", id, optionalAuth = true)
                        formatHfList(res, "datasets", q)
                    }
                    "search_spaces", "spaces" -> {
                        val q = payload.optString("query").ifBlank { "ai" }
                        val limit = payload.optInt("limit", 8).coerceIn(1, 20)
                        val res = httpGet("https://huggingface.co/api/spaces?search=${enc(q)}&sort=likes&direction=-1&limit=$limit", id, optionalAuth = true)
                        formatHfList(res, "spaces", q)
                    }
                    "whoami", "profile" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Hugging Face", "whoami")
                        httpGet("https://huggingface.co/api/whoami-v2", id)
                    }
                    "inference", "run_model" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Hugging Face", "inference")
                        val modelId = payload.optString("model").ifBlank { "meta-llama/Llama-3.2-3B-Instruct" }
                        val inputs = payload.optString("inputs").ifBlank { payload.optString("prompt", "Hello") }
                        val res = httpPost(
                            "https://router.huggingface.co/hf-inference/models/$modelId",
                            JSONObject().put("inputs", inputs).toString(),
                            id
                        )
                        if (!res.success && res.httpCode == 503) {
                            res.copy(summary = "Hugging Face model warming up (503) — retry in a few seconds")
                        } else res
                    }
                    else -> {
                        val q = payload.optString("query").ifBlank { "llama" }
                        val res = httpGet("https://huggingface.co/api/models?search=${enc(q)}&sort=downloads&direction=-1&limit=8", id, optionalAuth = true)
                        formatHfList(res, "models", q)
                    }
                }

                // ---------------- GITHUB ----------------
                "github" -> when (act) {
                    "search_repos", "search" -> {
                        val q = payload.optString("query").ifBlank { "kotlin compose" }
                        val res = httpGet("https://api.github.com/search/repositories?q=${enc(q)}&per_page=8", id, optionalAuth = true)
                        formatGithubRepos(res, q)
                    }
                    "whoami", "profile" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("GitHub", "whoami")
                        httpGet("https://api.github.com/user", id)
                    }
                    "list_my_repos", "my_repos" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("GitHub", "list_my_repos")
                        httpGet("https://api.github.com/user/repos?sort=updated&per_page=10", id)
                    }
                    "list_issues", "issues" -> {
                        val repo = payload.optString("repo").trim()
                        if (!repo.contains('/')) return@withContext ConnectorCallResult(false, "Missing repo (owner/name)", "Provide {\"repo\":\"owner/name\"}.")
                        val state = payload.optString("state", "open")
                        httpGet("https://api.github.com/repos/$repo/issues?state=${enc(state)}&per_page=10", id, optionalAuth = true)
                    }
                    "create_issue" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("GitHub", "create_issue")
                        val repo = payload.optString("repo").trim()
                        val title = payload.optString("title").trim()
                        val body = payload.optString("body")
                        if (!repo.contains('/') || title.isBlank()) {
                            return@withContext ConnectorCallResult(false, "Missing repo or title", "Provide {\"repo\":\"owner/name\",\"title\":\"...\",\"body\":\"...\"}.")
                        }
                        httpPost(
                            "https://api.github.com/repos/$repo/issues",
                            JSONObject().put("title", title).put("body", body).toString(),
                            id
                        )
                    }
                    else -> {
                        val q = payload.optString("query").ifBlank { "kotlin compose" }
                        val res = httpGet("https://api.github.com/search/repositories?q=${enc(q)}&per_page=8", id, optionalAuth = true)
                        formatGithubRepos(res, q)
                    }
                }

                // ---------------- LINKEDIN ----------------
                "linkedin" -> when (act) {
                    "profile", "whoami" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("LinkedIn", "profile")
                        httpGet("https://api.linkedin.com/v2/userinfo", id)
                    }
                    "create_post", "post" -> {
                        val text = payload.optString("text").ifBlank { payload.optString("commentary") }
                        if (token.isBlank()) {
                            return@withContext launchShareIntent(text.ifBlank { "Shared via Aura Chat" }, "Share on LinkedIn")
                        }
                        val authorUrn = payload.optString("author_urn")
                        if (authorUrn.isBlank()) {
                            val me = httpGet("https://api.linkedin.com/v2/userinfo", id)
                            if (!me.success) return@withContext me
                            val sub = runCatching { JSONObject(me.rawOutput).optString("sub") }.getOrDefault("")
                            if (sub.isBlank()) {
                                return@withContext ConnectorCallResult(false, "Could not resolve LinkedIn member URN", me.rawOutput, me.httpCode)
                            }
                            return@withContext postLinkedInUgc("urn:li:person:$sub", text, id)
                        }
                        postLinkedInUgc(authorUrn, text, id)
                    }
                    "share_intent", "share" -> launchShareIntent(payload.optString("text", "Shared via Aura Chat"), "Share on LinkedIn")
                    else -> if (token.isBlank()) missingTokenResult("LinkedIn", act)
                        else httpGet("https://api.linkedin.com/v2/userinfo", id)
                }

                // ---------------- SLACK ----------------
                "slack" -> {
                    val webhookUrl = token
                    if (!webhookUrl.startsWith("https://")) {
                        return@withContext ConnectorCallResult(false, "Missing Slack Webhook URL", "Add your https://hooks.slack.com/services/... URL in Connect.")
                    }
                    val text = payload.optString("text").ifBlank { "Hello from Aura Chat!" }
                    httpPostRaw(webhookUrl, JSONObject().put("text", text).toString(), emptyMap())
                }

                // ---------------- NOTION ----------------
                "notion" -> when (act) {
                    "create_page", "create" -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Notion", "create_page")
                        val parentPageId = payload.optString("parent_page_id").ifBlank { payload.optString("page_id") }.trim()
                        val databaseId = payload.optString("database_id").trim()
                        val title = payload.optString("title", "Aura Note").trim()
                        val bodyText = payload.optString("body").ifBlank { payload.optString("text") }
                        if (parentPageId.isBlank() && databaseId.isBlank()) {
                            return@withContext ConnectorCallResult(false, "Missing parent_page_id or database_id", "First call notion search to get a page/database ID.")
                        }
                        val parentObj = if (databaseId.isNotBlank()) JSONObject().put("database_id", databaseId)
                            else JSONObject().put("page_id", parentPageId)
                        val titleProp = JSONObject().put(
                            "title",
                            JSONArray().put(JSONObject().put("text", JSONObject().put("content", title)))
                        )
                        val reqObj = JSONObject()
                            .put("parent", parentObj)
                            .put("properties", JSONObject().put("title", titleProp))
                        if (bodyText.isNotBlank()) {
                            val block = JSONObject()
                                .put("object", "block")
                                .put("type", "paragraph")
                                .put(
                                    "paragraph",
                                    JSONObject().put(
                                        "rich_text",
                                        JSONArray().put(JSONObject().put("type", "text").put("text", JSONObject().put("content", bodyText.take(1900))))
                                    )
                                )
                            reqObj.put("children", JSONArray().put(block))
                        }
                        val res = httpPostRaw(
                            "https://api.notion.com/v1/pages",
                            reqObj.toString(),
                            mapOf(
                                "Authorization" to "Bearer $token",
                                "Notion-Version" to "2022-06-28"
                            )
                        )
                        handleConnectorHttpResult(id, res, "Bearer")
                    }
                    else -> {
                        if (token.isBlank()) return@withContext missingTokenResult("Notion", act)
                        val query = payload.optString("query")
                        val body = if (query.isNotBlank()) JSONObject().put("query", query) else JSONObject()
                        val res = httpPostRaw(
                            "https://api.notion.com/v1/search",
                            body.toString(),
                            mapOf(
                                "Authorization" to "Bearer $token",
                                "Notion-Version" to "2022-06-28"
                            )
                        )
                        handleConnectorHttpResult(id, res, "Bearer")
                    }
                }

                // ---------------- CUSTOM WEBHOOK ----------------
                "custom_webhook" -> {
                    val targetUrl = payload.optString("url").ifBlank { token }
                    if (!targetUrl.startsWith("https://")) {
                        return@withContext ConnectorCallResult(false, "HTTPS URL required", "Save an https:// webhook URL in Connect or pass {\"url\":\"https://...\"}.")
                    }
                    if (act == "post") {
                        val body = payload.opt("body")?.toString() ?: payload.toString()
                        httpPostRaw(targetUrl, body, emptyMap())
                    } else {
                        httpGetRaw(targetUrl, emptyMap())
                    }
                }

                else -> ConnectorCallResult(false, "Unknown connector: $id", "Available connectors: ${catalog.joinToString { it.id }}")
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ConnectorCallResult(false, "${spec?.name ?: id} error", e.localizedMessage ?: "Connector call failed.")
        }
    }

    private fun runGenericZohoRequest(baseHost: String, id: String, payload: JSONObject): ConnectorCallResult {
        val path = payload.optString("path").trim()
        if (path.isBlank() || !path.startsWith("/")) {
            return ConnectorCallResult(false, "Invalid Zoho API path", "Provide {\"path\":\"/api/...\",\"method\":\"GET\"}.")
        }
        val method = payload.optString("method", "GET").uppercase()
        val fullUrl = baseHost + path
        return if (method == "POST") {
            val body = payload.optJSONObject("body")?.toString() ?: "{}"
            httpPost(fullUrl, body, id, authScheme = "Zoho-oauthtoken")
        } else {
            httpGet(fullUrl, id, authScheme = "Zoho-oauthtoken")
        }
    }

    private fun postLinkedInUgc(authorUrn: String, commentary: String, id: String): ConnectorCallResult {
        val body = JSONObject()
            .put("author", authorUrn)
            .put("lifecycleState", "PUBLISHED")
            .put(
                "specificContent",
                JSONObject().put(
                    "com.linkedin.ugc.ShareContent",
                    JSONObject()
                        .put("shareCommentary", JSONObject().put("text", commentary))
                        .put("shareMediaCategory", "NONE")
                )
            )
            .put(
                "visibility",
                JSONObject().put("com.linkedin.ugc.MemberNetworkVisibility", "PUBLIC")
            )
        return httpPost("https://api.linkedin.com/v2/ugcPosts", body.toString(), id)
    }

    private fun formatHfList(res: ConnectorCallResult, kind: String, query: String): ConnectorCallResult {
        if (!res.success) return res
        return runCatching {
            val arr = JSONArray(res.rawOutput)
            val lines = buildString {
                appendLine("Hugging Face $kind matching \"$query\" (${arr.length()}):")
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", obj.optString("modelId", "?"))
                    val dl = obj.optInt("downloads", -1)
                    val likes = obj.optInt("likes", -1)
                    append("${i + 1}. $id")
                    val meta = mutableListOf<String>()
                    if (dl >= 0) meta += "${dl} dl"
                    if (likes >= 0) meta += "${likes} likes"
                    if (meta.isNotEmpty()) append(" (${meta.joinToString(", ")})")
                    appendLine()
                }
            }.trim()
            res.copy(summary = "Found ${arr.length()} Hugging Face $kind", rawOutput = lines)
        }.getOrDefault(res)
    }

    private fun formatGithubRepos(res: ConnectorCallResult, query: String): ConnectorCallResult {
        if (!res.success) return res
        return runCatching {
            val items = JSONObject(res.rawOutput).optJSONArray("items") ?: JSONArray()
            val lines = buildString {
                appendLine("GitHub repos matching \"$query\" (${items.length()}):")
                for (i in 0 until items.length()) {
                    val obj = items.optJSONObject(i) ?: continue
                    val name = obj.optString("full_name", "?")
                    val stars = obj.optInt("stargazers_count", 0)
                    val desc = obj.optString("description", "").take(90)
                    appendLine("${i + 1}. $name (★ $stars)")
                    if (desc.isNotBlank()) appendLine("   $desc")
                }
            }.trim()
            res.copy(summary = "Found ${items.length()} GitHub repos", rawOutput = lines)
        }.getOrDefault(res)
    }

    private fun httpGet(
        url: String,
        connectorId: String,
        authScheme: String = "Bearer",
        optionalAuth: Boolean = false
    ): ConnectorCallResult {
        val token = getToken(connectorId)
        val headers = mutableMapOf("Accept" to "application/json", "User-Agent" to "AuraChat-Android/1.0")
        if (token.isNotBlank()) {
            headers["Authorization"] = "$authScheme $token"
        } else if (!optionalAuth) {
            return missingTokenResult(connectorId, "GET")
        }
        val res = httpGetRaw(url, headers)
        return handleConnectorHttpResult(connectorId, res, authScheme)
    }

    private fun httpPost(
        url: String,
        jsonBody: String,
        connectorId: String,
        authScheme: String = "Bearer"
    ): ConnectorCallResult {
        val token = getToken(connectorId)
        if (token.isBlank()) return missingTokenResult(connectorId, "POST")
        val headers = mapOf(
            "Authorization" to "$authScheme $token",
            "Accept" to "application/json",
            "User-Agent" to "AuraChat-Android/1.0"
        )
        val res = httpPostRaw(url, jsonBody, headers)
        return handleConnectorHttpResult(connectorId, res, authScheme)
    }

    private fun handleConnectorHttpResult(
        connectorId: String,
        res: ConnectorCallResult,
        authScheme: String
    ): ConnectorCallResult {
        if (res.success) return res
        if (res.httpCode == 401 && getGoogleOAuthToken(connectorId).isNotBlank()) {
            clearGoogleOAuthSession(connectorId)
            onGoogleTokenExpired?.invoke(connectorId)
            return res.copy(summary = "Google session expired — tap Connect with Google to refresh")
        }
        if (isInsufficientScopeError(res)) {
            if (getGoogleOAuthToken(connectorId).isNotBlank()) {
                clearGoogleOAuthSession(connectorId)
                onGoogleTokenExpired?.invoke(connectorId)
            }
            return insufficientScopeResult(connectorId, res)
        }
        if (authScheme == "Zoho-oauthtoken" && (res.httpCode == 401 || res.httpCode == 403)) {
            val dc = getZohoDc(connectorId)
            val detail = extractApiErrorMessage(res.rawOutput, res.httpCode ?: 401)
            return res.copy(
                summary = "Zoho auth/DC error ($detail)",
                rawOutput = "${res.rawOutput}\n\nTip: Ensure Zoho Data Center (currently '.$dc') matches your Zoho account region (.in / .com / .eu) and that your OAuth token hasn't expired (Zoho tokens last 1 hour)."
            )
        }
        return res
    }

    private fun isInsufficientScopeError(res: ConnectorCallResult): Boolean {
        if (res.httpCode != 403 && res.httpCode != 401) return false
        val text = "${res.summary}\n${res.rawOutput}".lowercase()
        // Never treat normal 401 expiry as a scope error (401 is handled above for Google)
        if (res.httpCode == 401) {
            return text.contains("oauth_scope_mismatch") || text.contains("invalid_oauthscope")
        }
        return (text.contains("insufficient") && text.contains("scope")) ||
            text.contains("access_token_scope_insufficient") ||
            text.contains("insufficientpermissions") ||
            text.contains("oauth_scope_mismatch") ||
            text.contains("invalid_oauthscope") ||
            text.contains("resource not accessible by personal access token") ||
            text.contains("not enough permissions") ||
            text.contains("restricted_resource") ||
            text.contains("missing_scope")
    }

    private fun insufficientScopeResult(connectorId: String, original: ConnectorCallResult): ConnectorCallResult {
        val needed = when (connectorId.lowercase()) {
            "gmail" -> "gmail.readonly, gmail.send, gmail.modify"
            "google_calendar" -> "calendar.events"
            "google_drive" -> "drive (full access for read + create_folder)"
            "google_docs" -> "documents"
            "google_sheets" -> "spreadsheets"
            "google_tasks" -> "tasks"
            "google_contacts" -> "contacts.readonly"
            "zoho_mail" -> "ZohoMail.accounts.READ, ZohoMail.messages.ALL"
            "zoho_crm" -> "ZohoCRM.modules.ALL"
            "zoho_calendar" -> "ZohoCalendar.calendar.ALL, ZohoCalendar.event.ALL"
            "zoho_workdrive" -> "WorkDrive.workspace.READ, WorkDrive.files.ALL"
            "zoho_books" -> "ZohoBooks.fullaccess.all"
            "zoho_projects" -> "ZohoProjects.portals.READ, ZohoProjects.tasks.ALL"
            "zoho_desk" -> "Desk.tickets.ALL"
            "github" -> "repo (or fine-grained Issues & Contents read/write)"
            "linkedin" -> "openid, profile, w_member_social"
            "notion" -> "Read, Insert & Update content capabilities (share page with integration)"
            "slack" -> "valid Incoming Webhook URL with channel write access"
            "huggingface" -> "Read + Inference Providers permission"
            else -> "full read & write permissions"
        }
        val prettyName = connectorId.replace('_', ' ').split(" ").joinToString(" ") {
            it.replaceFirstChar { ch -> ch.uppercase() }
        }
        val isGoogle = connectorId.lowercase() in setOf(
            "gmail", "google_calendar", "google_drive", "google_docs",
            "google_sheets", "google_tasks", "google_contacts"
        )
        val fixSteps = if (isGoogle) {
            "1. Open Connectors → $prettyName\n2. Disconnect & tap Connect with Google again (tick ALL permission boxes), OR paste a new token with: $needed."
        } else {
            "1. Open Connectors → $prettyName\n2. Generate/paste a new token with required permissions: $needed."
        }
        return original.copy(
            summary = "Missing $prettyName permission — reconnect with full scopes",
            rawOutput = "HTTP ${original.httpCode}: Your current token is missing required scopes ($needed).\n\nFix:\n$fixSteps"
        )
    }

    private fun formatGmailInboxWithHeaders(listRes: ConnectorCallResult, connectorId: String, max: Int): ConnectorCallResult =
        runCatching {
            val msgs = JSONObject(listRes.rawOutput).optJSONArray("messages") ?: return@runCatching listRes.copy(
                summary = "Inbox empty (0 messages)",
                rawOutput = "No emails matched your query."
            )
            val limit = msgs.length().coerceAtMost(max.coerceAtMost(10))
            val out = StringBuilder("Gmail Messages ($limit):\n")
            for (i in 0 until limit) {
                val m = msgs.optJSONObject(i) ?: continue
                val msgId = m.optString("id")
                if (msgId.isBlank()) continue
                val meta = httpGet(
                    "https://gmail.googleapis.com/gmail/v1/users/me/messages/${enc(msgId)}?format=metadata" +
                        "&metadataHeaders=From&metadataHeaders=Subject&metadataHeaders=Date",
                    connectorId
                )
                if (!meta.success) {
                    out.appendLine("${i + 1}. [id=$msgId]")
                    continue
                }
                val obj = JSONObject(meta.rawOutput)
                val headers = obj.optJSONObject("payload")?.optJSONArray("headers") ?: JSONArray()
                var from = ""
                var subject = "(No subject)"
                var date = ""
                for (hi in 0 until headers.length()) {
                    val h = headers.optJSONObject(hi) ?: continue
                    when (h.optString("name").lowercase()) {
                        "from" -> from = h.optString("value")
                        "subject" -> subject = h.optString("value").ifBlank { "(No subject)" }
                        "date" -> date = h.optString("value").take(22)
                    }
                }
                val labels = obj.optJSONArray("labelIds")
                var unread = false
                if (labels != null) {
                    for (li in 0 until labels.length()) if (labels.optString(li) == "UNREAD") unread = true
                }
                val snippet = obj.optString("snippet").replace(Regex("\\s+"), " ").take(140)
                val tag = if (unread) "[UNREAD] " else ""
                val threadId = obj.optString("threadId")
                out.appendLine("${i + 1}. $tag$subject")
                out.appendLine("   From: $from · Date: $date · id=$msgId · thread=$threadId")
                if (snippet.isNotBlank()) out.appendLine("   Preview: $snippet")
            }
            ConnectorCallResult(true, "Loaded $limit Gmail message(s)", out.toString().trim(), listRes.httpCode)
        }.getOrDefault(listRes)

    private fun formatGmailFullMessage(fullRes: ConnectorCallResult): ConnectorCallResult = runCatching {
        val obj = JSONObject(fullRes.rawOutput)
        val payload = obj.optJSONObject("payload") ?: return@runCatching fullRes
        val headers = payload.optJSONArray("headers") ?: JSONArray()
        var from = ""
        var to = ""
        var subject = "(No subject)"
        var date = ""
        var messageIdHeader = ""
        for (i in 0 until headers.length()) {
            val h = headers.optJSONObject(i) ?: continue
            when (h.optString("name").lowercase()) {
                "from" -> from = h.optString("value")
                "to" -> to = h.optString("value")
                "subject" -> subject = h.optString("value")
                "date" -> date = h.optString("value")
                "message-id" -> messageIdHeader = h.optString("value")
            }
        }
        val body = extractMimeBody(payload).ifBlank { obj.optString("snippet") }.take(3600)
        val out = buildString {
            appendLine("Subject: $subject")
            appendLine("From: $from")
            if (to.isNotBlank()) appendLine("To: $to")
            if (date.isNotBlank()) appendLine("Date: $date")
            appendLine("message_id: ${obj.optString("id")} | thread_id: ${obj.optString("threadId")}")
            if (messageIdHeader.isNotBlank()) appendLine("Message-ID: $messageIdHeader")
            appendLine()
            append(body)
        }
        ConnectorCallResult(true, "Read email: $subject", out, fullRes.httpCode)
    }.getOrDefault(fullRes)

    private fun extractMimeBody(part: JSONObject): String {
        val mime = part.optString("mimeType").lowercase()
        val data = part.optJSONObject("body")?.optString("data").orEmpty()
        if (mime == "text/plain" && data.isNotBlank()) {
            return decodeBase64Url(data)
        }
        val parts = part.optJSONArray("parts")
        if (parts != null) {
            var htmlFallback = ""
            for (i in 0 until parts.length()) {
                val p = parts.optJSONObject(i) ?: continue
                val res = extractMimeBody(p)
                if (res.isNotBlank()) {
                    if (p.optString("mimeType").lowercase() == "text/plain" || p.optJSONArray("parts") != null) return res
                    if (htmlFallback.isBlank()) htmlFallback = res
                }
            }
            if (htmlFallback.isNotBlank()) return htmlFallback
        }
        if (mime == "text/html" && data.isNotBlank()) {
            val raw = decodeBase64Url(data)
            return raw.replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
        return ""
    }

    private fun extractEmailField(payload: JSONObject, vararg keys: String): String {
        for (k in keys) {
            if (!payload.has(k) || payload.isNull(k)) continue
            val arr = payload.optJSONArray(k)
            val raw = if (arr != null) {
                buildList {
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i).trim()
                        if (v.isNotBlank()) add(v)
                    }
                }.joinToString(", ")
            } else {
                payload.optString(k).trim()
            }
            if (raw.isNotBlank() && raw != "null") {
                return raw.split(",").mapNotNull { part ->
                    val trimmed = part.trim()
                    if (trimmed.isBlank()) null
                    else Regex("""<([^>]+@[^>]+)>""").find(trimmed)?.groupValues?.get(1)?.trim() ?: trimmed
                }.joinToString(", ")
            }
        }
        return ""
    }

    private fun looksLikeEmailList(raw: String): Boolean {
        if (raw.isBlank()) return false
        return raw.split(",").all { addr ->
            val a = addr.trim()
            val at = a.indexOf('@')
            at > 0 && a.indexOf('.', at + 1) > at + 1 && !a.contains(' ')
        }
    }

    private fun encodeRfc2047Subject(subject: String): String {
        val clean = subject.replace("\r", " ").replace("\n", " ").trim()
        return if (clean.any { it.code > 127 }) {
            val b64 = android.util.Base64.encodeToString(
                clean.toByteArray(Charsets.UTF_8),
                android.util.Base64.NO_WRAP
            )
            "=?UTF-8?B?$b64?="
        } else {
            clean
        }
    }

    private fun buildMimeEmail(
        to: String,
        subject: String,
        body: String,
        cc: String = "",
        bcc: String = "",
        inReplyTo: String = ""
    ): String = buildString {
        if (to.isNotBlank()) append("To: ${to.replace("\r", "").replace("\n", "")}\r\n")
        if (cc.isNotBlank()) append("Cc: ${cc.replace("\r", "").replace("\n", "")}\r\n")
        if (bcc.isNotBlank()) append("Bcc: ${bcc.replace("\r", "").replace("\n", "")}\r\n")
        append("Subject: ${encodeRfc2047Subject(subject)}\r\n")
        if (inReplyTo.isNotBlank()) {
            val cleanRef = inReplyTo.replace("\r", "").replace("\n", "").trim()
            append("In-Reply-To: $cleanRef\r\n")
            append("References: $cleanRef\r\n")
        }
        append("MIME-Version: 1.0\r\n")
        append("Content-Type: text/plain; charset=\"UTF-8\"\r\n")
        append("Content-Transfer-Encoding: base64\r\n\r\n")
        val normalizedBody = body.replace("\r\n", "\n").replace("\r", "\n").replace("\n", "\r\n")
        val bodyB64 = android.util.Base64.encodeToString(
            normalizedBody.toByteArray(Charsets.UTF_8),
            android.util.Base64.NO_WRAP
        )
        // Wrap base64 body lines to 76 chars per RFC 2045
        bodyB64.chunked(76).forEach { chunk -> append(chunk).append("\r\n") }
    }

    private fun encodeBase64Url(raw: String): String =
        android.util.Base64.encodeToString(
            raw.toByteArray(Charsets.UTF_8),
            android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
        )

    private fun decodeBase64Url(b64: String): String = runCatching {
        val norm = b64.replace('-', '+').replace('_', '/')
        val bytes = android.util.Base64.decode(norm, android.util.Base64.DEFAULT)
        String(bytes, Charsets.UTF_8)
    }.getOrDefault("")

    private fun formatCalendarEvents(res: ConnectorCallResult): ConnectorCallResult = runCatching {
        val items = JSONObject(res.rawOutput).optJSONArray("items") ?: return@runCatching res
        val lines = buildString {
            appendLine("Calendar Events (${items.length()}):")
            for (i in 0 until items.length()) {
                val e = items.optJSONObject(i) ?: continue
                val startObj = e.optJSONObject("start")
                val whenStr = startObj?.optString("dateTime").orEmpty().ifBlank { startObj?.optString("date").orEmpty() }
                val loc = e.optString("location")
                append("${i + 1}. ${e.optString("summary", "(Untitled)")} · $whenStr")
                if (loc.isNotBlank()) append(" @ $loc")
                appendLine(" [event_id=${e.optString("id")}]")
            }
        }.trim()
        res.copy(summary = "Found ${items.length()} event(s)", rawOutput = lines)
    }.getOrDefault(res)

    private fun formatDriveFiles(res: ConnectorCallResult): ConnectorCallResult = runCatching {
        val files = JSONObject(res.rawOutput).optJSONArray("files") ?: return@runCatching res
        val lines = buildString {
            appendLine("Google Drive Files (${files.length()}):")
            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                appendLine("${i + 1}. ${f.optString("name")} [file_id=${f.optString("id")}] · ${f.optString("modifiedTime").take(10)}")
            }
        }.trim()
        res.copy(summary = "Found ${files.length()} Drive file(s)", rawOutput = lines)
    }.getOrDefault(res)

    private fun formatGoogleTasks(res: ConnectorCallResult): ConnectorCallResult = runCatching {
        val items = JSONObject(res.rawOutput).optJSONArray("items") ?: return@runCatching res
        val lines = buildString {
            appendLine("Google Tasks (${items.length()}):")
            for (i in 0 until items.length()) {
                val t = items.optJSONObject(i) ?: continue
                val box = if (t.optString("status") == "completed") "[x]" else "[ ]"
                val due = t.optString("due").take(10)
                append("${i + 1}. $box ${t.optString("title", "(Untitled)")}")
                if (due.isNotBlank()) append(" (due $due)")
                appendLine(" [task_id=${t.optString("id")}]")
            }
        }.trim()
        res.copy(summary = "Loaded ${items.length()} task(s)", rawOutput = lines)
    }.getOrDefault(res)

    private fun formatContacts(res: ConnectorCallResult): ConnectorCallResult = runCatching {
        val obj = JSONObject(res.rawOutput)
        val arr = obj.optJSONArray("results") ?: obj.optJSONArray("connections") ?: return@runCatching res
        val lines = buildString {
            appendLine("Google Contacts (${arr.length()}):")
            for (i in 0 until arr.length()) {
                val entry = arr.optJSONObject(i) ?: continue
                val person = entry.optJSONObject("person") ?: entry
                val name = person.optJSONArray("names")?.optJSONObject(0)?.optString("displayName").orEmpty().ifBlank { "(Unnamed)" }
                val email = person.optJSONArray("emailAddresses")?.optJSONObject(0)?.optString("value").orEmpty()
                val phone = person.optJSONArray("phoneNumbers")?.optJSONObject(0)?.optString("value").orEmpty()
                append("${i + 1}. $name")
                if (email.isNotBlank()) append(" <$email>")
                if (phone.isNotBlank()) append(" · $phone")
                appendLine()
            }
        }.trim()
        res.copy(summary = "Found ${arr.length()} contact(s)", rawOutput = lines)
    }.getOrDefault(res)

    private fun verifyGoogleScopes(
        connectorId: String,
        acceptedScopes: List<String>,
        prettyName: String
    ): ConnectorCallResult {
        val tok = getToken(connectorId)
        if (tok.isBlank()) return missingTokenResult(prettyName, "verify")
        val res = httpGetRaw("https://oauth2.googleapis.com/tokeninfo?access_token=${enc(tok)}", mapOf("Accept" to "application/json"))
        if (!res.success) {
            if (res.httpCode == 400 || res.httpCode == 401) {
                if (getGoogleOAuthToken(connectorId).isNotBlank()) {
                    clearGoogleOAuthSession(connectorId)
                    onGoogleTokenExpired?.invoke(connectorId)
                }
                return res.copy(summary = "$prettyName token expired or invalid — tap Connect with Google to refresh")
            }
            return res
        }
        val obj = runCatching { JSONObject(res.rawOutput) }.getOrNull()
            ?: return res.copy(summary = "$prettyName token verified")
        val scopeList = obj.optString("scope").split(" ").filter { it.isNotBlank() }
        val hasRequired = acceptedScopes.isEmpty() || scopeList.any { it in acceptedScopes }
        val expSec = obj.optString("expires_in").ifBlank { "?" }
        return if (hasRequired) {
            ConnectorCallResult(
                success = true,
                summary = "$prettyName connected (token valid, ${expSec}s remaining)",
                rawOutput = "Active scopes:\n${scopeList.joinToString("\n")}",
                httpCode = 200
            )
        } else {
            val missing = ConnectorCallResult(
                success = false,
                summary = "Insufficient scope",
                rawOutput = "Granted scopes: ${scopeList.joinToString(", ")}. Missing one of: ${acceptedScopes.joinToString(", ")}",
                httpCode = 403
            )
            insufficientScopeResult(connectorId, missing)
        }
    }

    private fun resolveGmailMessageId(payload: JSONObject, connectorId: String): String {
        val direct = payload.optString("message_id").ifBlank { payload.optString("id") }.trim()
        if (direct.isNotBlank()) return direct
        val query = payload.optString("query").ifBlank { payload.optString("subject") }.trim()
        if (query.isBlank()) return ""
        val searchRes = httpGet(
            "https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=1&q=${enc(query)}",
            connectorId
        )
        if (!searchRes.success) return ""
        return runCatching {
            JSONObject(searchRes.rawOutput).optJSONArray("messages")?.optJSONObject(0)?.optString("id").orEmpty()
        }.getOrDefault("")
    }

    private fun resolveGoogleRecipientEmail(rawTo: String, connectorId: String): String {
        val clean = rawTo.trim()
        if (clean.isBlank() || looksLikeEmailList(clean)) return clean
        val contactsToken = getToken("google_contacts")
        val peopleUrl = "https://people.googleapis.com/v1/people:searchContacts?query=${enc(clean)}&readMask=names,emailAddresses"
        val cRes = when {
            contactsToken.isNotBlank() -> {
                val rawRes = httpGetRaw(
                    peopleUrl,
                    mapOf("Authorization" to "Bearer $contactsToken", "Accept" to "application/json")
                )
                // Only clear google_contacts on genuine 401 expiry; never wipe Gmail session for People API scope mismatch.
                if (rawRes.httpCode == 401 && getGoogleOAuthToken("google_contacts").isNotBlank()) {
                    handleConnectorHttpResult("google_contacts", rawRes, "Bearer")
                } else {
                    rawRes
                }
            }
            getToken(connectorId).isNotBlank() -> {
                // Best-effort lookup using Gmail token; NEVER call handleConnectorHttpResult(connectorId) here
                // because a 403 insufficient scope from People API would falsely wipe out a valid Gmail OAuth token!
                httpGetRaw(
                    peopleUrl,
                    mapOf("Authorization" to "Bearer ${getToken(connectorId)}", "Accept" to "application/json")
                )
            }
            else -> null
        }
        if (cRes?.success == true) {
            val found = runCatching {
                JSONObject(cRes.rawOutput)
                    .optJSONArray("results")
                    ?.optJSONObject(0)
                    ?.optJSONObject("person")
                    ?.optJSONArray("emailAddresses")
                    ?.optJSONObject(0)
                    ?.optString("value")
                    .orEmpty()
            }.getOrDefault("")
            if (looksLikeEmailList(found)) return found
        }
        val listRes = httpGet(
            "https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=3&q=${enc(clean)}",
            connectorId
        )
        if (listRes.success) {
            val msgId = runCatching {
                JSONObject(listRes.rawOutput).optJSONArray("messages")?.optJSONObject(0)?.optString("id").orEmpty()
            }.getOrDefault("")
            if (msgId.isNotBlank()) {
                val meta = httpGet(
                    "https://gmail.googleapis.com/gmail/v1/users/me/messages/${enc(msgId)}?format=metadata&metadataHeaders=From&metadataHeaders=To",
                    connectorId
                )
                if (meta.success) {
                    val headers = runCatching {
                        JSONObject(meta.rawOutput).optJSONObject("payload")?.optJSONArray("headers")
                    }.getOrNull()
                    if (headers != null) {
                        for (i in 0 until headers.length()) {
                            val h = headers.optJSONObject(i) ?: continue
                            val v = h.optString("value")
                            val extracted = Regex("""<([^>]+@[^>]+)>""").find(v)?.groupValues?.get(1)?.trim() ?: v.trim()
                            if (looksLikeEmailList(extracted) && extracted.contains(clean.lowercase().substringBefore(' '), ignoreCase = true)) {
                                return extracted
                            }
                        }
                    }
                }
            }
        }
        return clean
    }

    private fun extractFirstZohoAccount(rawJson: String): Pair<String, String> = runCatching {
        val data = JSONObject(rawJson).optJSONArray("data") ?: return@runCatching "" to ""
        val first = data.optJSONObject(0) ?: return@runCatching "" to ""
        val accId = first.optString("accountId")
        val email = first.optString("primaryEmailAddress")
            .ifBlank { first.optString("incomingUserName") }
        accId to email
    }.getOrDefault("" to "")

    private fun formatGoogleDoc(res: ConnectorCallResult): ConnectorCallResult = runCatching {
        val obj = JSONObject(res.rawOutput)
        val title = obj.optString("title", "Untitled Document")
        val docId = obj.optString("documentId")
        val contentArr = obj.optJSONObject("body")?.optJSONArray("content") ?: return@runCatching res
        val sb = StringBuilder()
        for (i in 0 until contentArr.length()) {
            val item = contentArr.optJSONObject(i) ?: continue
            val elements = item.optJSONObject("paragraph")?.optJSONArray("elements")
            if (elements != null) {
                for (j in 0 until elements.length()) {
                    val text = elements.optJSONObject(j)?.optJSONObject("textRun")?.optString("content").orEmpty()
                    if (text.isNotEmpty()) sb.append(text)
                }
            }
        }
        val plain = sb.toString().trim().take(6000)
        res.copy(
            summary = "Read Google Doc \"$title\"",
            rawOutput = "Title: $title\ndocumentId: $docId\n\n$plain"
        )
    }.getOrDefault(res)

    private fun parseSheetsValues(payload: JSONObject): JSONArray {
        val arr = payload.optJSONArray("values")
        if (arr != null && arr.length() > 0) {
            return if (arr.opt(0) is JSONArray) arr else JSONArray().put(arr)
        }
        val rows = payload.optJSONArray("rows")
        if (rows != null && rows.length() > 0) {
            return if (rows.opt(0) is JSONArray) rows else JSONArray().put(rows)
        }
        val singleRow = payload.optJSONArray("row")
        if (singleRow != null) return JSONArray().put(singleRow)
        val text = payload.optString("values").ifBlank { payload.optString("text") }.trim()
        if (text.isBlank()) return JSONArray().put(JSONArray().put(""))
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        return JSONArray().apply {
            lines.forEach { line ->
                val cells = line.split(",").map { it.trim() }
                put(JSONArray(cells))
            }
        }
    }

    private fun nowIsoTimestamp(): String {
        val tz = TimeZone.getDefault()
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = tz }
        return sdf.format(Date()) + formatUtcOffset(tz, System.currentTimeMillis())
    }

    private fun ensureIsoWithOffset(raw: String): String {
        val t = raw.trim().replace(" ", "T")
        if (t.endsWith("Z", ignoreCase = true) || Regex(""".*[+-]\d{2}:\d{2}$""").matches(t)) return t
        val normalized = if (t.length == 16) "$t:00" else t
        val tz = TimeZone.getDefault()
        return normalized + formatUtcOffset(tz, System.currentTimeMillis())
    }

    private fun addHoursToIsoTimestamp(iso: String, hours: Int): String {
        val tz = TimeZone.getDefault()
        val clean = iso.replace(Regex("""([+-]\d{2}:\d{2}|Z)$"""), "")
        val suffix = iso.removePrefix(clean).ifBlank { formatUtcOffset(tz, System.currentTimeMillis()) }
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = tz }
        val parsed = runCatching { fmt.parse(clean) }.getOrNull() ?: return iso
        val next = Date(parsed.time + hours * 3600_000L)
        return fmt.format(next) + suffix
    }

    private fun addDaysToIsoDate(dateStr: String, days: Int): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = runCatching { fmt.parse(dateStr) }.getOrNull() ?: return dateStr
        return fmt.format(Date(parsed.time + days * 86_400_000L))
    }

    private fun formatUtcOffset(tz: TimeZone, timeMs: Long): String {
        val offsetMs = tz.getOffset(timeMs)
        if (offsetMs == 0) return "Z"
        val sign = if (offsetMs >= 0) "+" else "-"
        val totalMin = kotlin.math.abs(offsetMs) / 60_000
        val hh = (totalMin / 60).toString().padStart(2, '0')
        val mm = (totalMin % 60).toString().padStart(2, '0')
        return "$sign$hh:$mm"
    }

    private fun extractApiErrorMessage(raw: String, httpCode: Int): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return "HTTP $httpCode Error"
        val parsed = runCatching {
            val obj = JSONObject(trimmed)
            val err = obj.optJSONObject("error")
            err?.optString("message")?.takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
                ?: obj.optString("error_description").takeIf { it.isNotBlank() }
                ?: obj.optString("data").takeIf { it.isNotBlank() && !it.startsWith("[") }
                ?: obj.optJSONObject("status")?.optString("description")?.takeIf { it.isNotBlank() }
                ?: obj.optString("error").takeIf { it.isNotBlank() && !it.startsWith("{") }
        }.getOrNull()
        return if (!parsed.isNullOrBlank()) "HTTP $httpCode: ${parsed.take(120)}" else "HTTP $httpCode Error"
    }

    private fun httpPatch(url: String, jsonBody: String, connectorId: String, authScheme: String = "Bearer"): ConnectorCallResult =
        httpMutate("PATCH", url, jsonBody, connectorId, authScheme)

    private fun httpPut(url: String, jsonBody: String, connectorId: String, authScheme: String = "Bearer"): ConnectorCallResult =
        httpMutate("PUT", url, jsonBody, connectorId, authScheme)

    private fun httpDelete(url: String, connectorId: String, authScheme: String = "Bearer"): ConnectorCallResult {
        val token = getToken(connectorId)
        if (token.isBlank()) return missingTokenResult(connectorId, "DELETE")
        val req = Request.Builder()
            .url(url)
            .delete()
            .addHeader("Authorization", "$authScheme $token")
            .addHeader("Accept", "application/json")
            .addHeader("User-Agent", "AuraChat-Android/1.0")
            .build()
        return client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty().take(4000)
            val result = ConnectorCallResult(
                success = resp.isSuccessful,
                summary = if (resp.isSuccessful) "HTTP ${resp.code} Deleted" else extractApiErrorMessage(raw, resp.code),
                rawOutput = prettyIfJson(raw).ifBlank { if (resp.isSuccessful) "Deleted successfully." else "Delete failed." },
                httpCode = resp.code
            )
            handleConnectorHttpResult(connectorId, result, authScheme)
        }
    }

    private fun httpMutate(method: String, url: String, jsonBody: String, connectorId: String, authScheme: String): ConnectorCallResult {
        val token = getToken(connectorId)
        if (token.isBlank()) return missingTokenResult(connectorId, method)
        val req = Request.Builder()
            .url(url)
            .method(method, jsonBody.toRequestBody(jsonMedia))
            .addHeader("Authorization", "$authScheme $token")
            .addHeader("Accept", "application/json")
            .addHeader("User-Agent", "AuraChat-Android/1.0")
            .build()
        return client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty().take(12_000)
            val result = ConnectorCallResult(
                success = resp.isSuccessful,
                summary = if (resp.isSuccessful) "HTTP ${resp.code} Updated" else extractApiErrorMessage(raw, resp.code),
                rawOutput = prettyIfJson(raw),
                httpCode = resp.code
            )
            handleConnectorHttpResult(connectorId, result, authScheme)
        }
    }

    private fun httpGetRaw(url: String, headers: Map<String, String>): ConnectorCallResult {
        val reqBuilder = Request.Builder().url(url).get()
        headers.forEach { (k, v) -> reqBuilder.addHeader(k, v) }
        return client.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty().take(18_000)
            ConnectorCallResult(
                success = resp.isSuccessful,
                summary = if (resp.isSuccessful) "HTTP ${resp.code} OK" else extractApiErrorMessage(raw, resp.code),
                rawOutput = prettyIfJson(raw),
                httpCode = resp.code
            )
        }
    }

    private fun httpPostRaw(url: String, jsonBody: String, headers: Map<String, String>): ConnectorCallResult {
        val reqBuilder = Request.Builder()
            .url(url)
            .post(jsonBody.toRequestBody(jsonMedia))
        headers.forEach { (k, v) -> reqBuilder.addHeader(k, v) }
        return client.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty().take(18_000)
            ConnectorCallResult(
                success = resp.isSuccessful,
                summary = if (resp.isSuccessful) "HTTP ${resp.code} Sent" else extractApiErrorMessage(raw, resp.code),
                rawOutput = prettyIfJson(raw),
                httpCode = resp.code
            )
        }
    }

    private fun prettyIfJson(raw: String): String {
        val t = raw.trim()
        return runCatching {
            when {
                t.startsWith("{") -> JSONObject(t).toString(2)
                t.startsWith("[") -> JSONArray(t).toString(2)
                else -> raw
            }
        }.getOrDefault(raw)
    }

    private fun missingTokenResult(name: String, action: String) = ConnectorCallResult(
        success = false,
        summary = "$name token needed for $action",
        rawOutput = "Open the Connect tab, tap $name, and paste your OAuth/API token to enable live API calls."
    )

    private fun openUrlIntent(url: String, label: String): ConnectorCallResult = try {
        val safeUrl = if (url.startsWith("http")) url else "https://$url"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        ConnectorCallResult(true, "Opened $label", safeUrl)
    } catch (e: Exception) {
        ConnectorCallResult(false, "Could not open $label", e.localizedMessage ?: "No browser available.")
    }

    private fun launchEmailIntent(to: String, subject: String, body: String): ConnectorCallResult = try {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            if (to.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        ConnectorCallResult(true, "Opened email composer", "To: $to\nSubject: $subject\n\n$body")
    } catch (e: Exception) {
        launchShareIntent("To: $to\nSubject: $subject\n\n$body", "Compose Email")
    }

    private fun launchCalendarIntent(title: String, desc: String, location: String): ConnectorCallResult = try {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            if (desc.isNotBlank()) putExtra(CalendarContract.Events.DESCRIPTION, desc)
            if (location.isNotBlank()) putExtra(CalendarContract.Events.EVENT_LOCATION, location)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        ConnectorCallResult(true, "Opened Calendar event creator", "Title: $title\n$desc")
    } catch (e: Exception) {
        openUrlIntent("https://calendar.google.com", "Google Calendar")
    }

    private fun launchShareIntent(text: String, title: String): ConnectorCallResult = try {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, title)
        }
        context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        ConnectorCallResult(true, "Opened Android share sheet ($title)", text)
    } catch (e: Exception) {
        ConnectorCallResult(false, "Share failed", e.localizedMessage ?: "No share handler.")
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
