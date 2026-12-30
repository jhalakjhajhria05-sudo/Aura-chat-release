package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ConnectorAuthType
import com.example.core.ConnectorCallResult
import com.example.core.ConnectorConnectionState
import com.example.core.ConnectorSpec
import com.example.core.ConnectorSuite
import com.example.core.GoogleWorkspaceAuthHelper
import com.example.ui.components.AuraIconBadge
import com.example.ui.components.AuraIcons
import com.example.ui.components.ConnectorBrandLogo
import com.example.ui.components.SkyBackdrop
import com.example.ui.components.SkyGlassCard
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectorsScreen(
    connectors: List<ConnectorSpec>,
    isTestingConnector: Boolean,
    lastConnectorResult: Pair<String, ConnectorCallResult>?,
    isAuthorizingGoogle: Boolean = false,
    onSetAuthorizingGoogle: (Boolean) -> Unit = {},
    onGoogleAuthSuccess: (connectorIds: List<String>, accessToken: String) -> Unit = { _, _ -> },
    onClearGoogleAuth: () -> Unit = {},
    onResetGoogleAuthBeforeRetry: ((onReady: () -> Unit) -> Unit) = { onReady -> onReady() },
    onGoogleAuthError: (String) -> Unit = {},
    onOpenDrawer: () -> Unit,
    onSaveToken: (id: String, token: String) -> Unit,
    onClearToken: (id: String) -> Unit,
    onSaveZohoDc: (id: String, dc: String) -> Unit,
    onTestConnector: (id: String) -> Unit,
    onRunConnectorAction: (id: String, action: String, payloadJson: String) -> Unit,
    onAskAgentWithConnector: (prompt: String) -> Unit,
    onOpenPlainText: (title: String, content: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val context = LocalContext.current
    var selectedSuite by remember { mutableStateOf<ConnectorSuite?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedConnectorId by remember { mutableStateOf<String?>(null) }
    var pendingAuthConnectorIds by remember { mutableStateOf<List<String>>(emptyList()) }

    val consentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        val targets = pendingAuthConnectorIds.ifEmpty { GoogleWorkspaceAuthHelper.ALL_WORKSPACE_CONNECTORS }
        pendingAuthConnectorIds = emptyList()
        onSetAuthorizingGoogle(false)
        if (activityResult.resultCode != Activity.RESULT_OK && activityResult.data == null) {
            onGoogleAuthError("Google sign-in was cancelled.")
            return@rememberLauncherForActivityResult
        }
        when (val outcome = GoogleWorkspaceAuthHelper.parseConsentResult(context, activityResult.data)) {
            is GoogleWorkspaceAuthHelper.AuthOutcome.Authorized -> {
                val missing = GoogleWorkspaceAuthHelper.missingPermissionsForConnectors(targets, outcome.grantedScopes)
                if (missing.isNotEmpty()) {
                    onGoogleAuthError("Missing permission for ${missing.joinToString(", ")}. Disconnect & reconnect, and tick ALL checkboxes!")
                } else {
                    onGoogleAuthSuccess(targets, outcome.accessToken)
                }
            }
            is GoogleWorkspaceAuthHelper.AuthOutcome.Error -> {
                val msg = if (activityResult.resultCode != Activity.RESULT_OK && !outcome.isDeveloperConfigError) {
                    "Google sign-in was cancelled."
                } else {
                    outcome.message
                }
                onGoogleAuthError(msg)
            }
            is GoogleWorkspaceAuthHelper.AuthOutcome.NeedsConsent -> {
                onGoogleAuthError("Additional Google consent is required. Please try again.")
            }
        }
    }

    fun launchGoogleAuth(
        connectorIds: List<String>,
        scopeUrls: List<String>,
        forceFreshConsent: Boolean = false
    ) {
        val activity = context.findActivity()
        if (activity == null) {
            onGoogleAuthError("Unable to open Google Sign-In from this screen.")
            return
        }
        val activeGoogleIds = connectors.filter { it.googleOAuthConnected }.map { it.id }
        val mergedIds = (activeGoogleIds + connectorIds).distinct()
        val mergedScopes = if (scopeUrls == GoogleWorkspaceAuthHelper.ALL_WORKSPACE_SCOPES) {
            GoogleWorkspaceAuthHelper.ALL_WORKSPACE_SCOPES
        } else {
            GoogleWorkspaceAuthHelper.scopesForConnectors(mergedIds).ifEmpty { scopeUrls }
        }
        pendingAuthConnectorIds = mergedIds
        onSetAuthorizingGoogle(true)
        val proceed = {
            GoogleWorkspaceAuthHelper.requestAuthorization(activity, mergedScopes) { outcome ->
                when (outcome) {
                    is GoogleWorkspaceAuthHelper.AuthOutcome.Authorized -> {
                        pendingAuthConnectorIds = emptyList()
                        onSetAuthorizingGoogle(false)
                        val missing = GoogleWorkspaceAuthHelper.missingPermissionsForConnectors(mergedIds, outcome.grantedScopes)
                        if (missing.isNotEmpty()) {
                            GoogleWorkspaceAuthHelper.clearCachedToken(context, outcome.accessToken)
                            onGoogleAuthError("Missing permission for ${missing.joinToString(", ")}. Please tick ALL checkboxes!")
                        } else {
                            onGoogleAuthSuccess(mergedIds, outcome.accessToken)
                        }
                    }
                    is GoogleWorkspaceAuthHelper.AuthOutcome.NeedsConsent -> {
                        runCatching {
                            consentLauncher.launch(IntentSenderRequest.Builder(outcome.intentSender).build())
                        }.onFailure { ex ->
                            pendingAuthConnectorIds = emptyList()
                            onSetAuthorizingGoogle(false)
                            onGoogleAuthError(ex.localizedMessage ?: "Failed to launch Google consent screen.")
                        }
                    }
                    is GoogleWorkspaceAuthHelper.AuthOutcome.Error -> {
                        pendingAuthConnectorIds = emptyList()
                        onSetAuthorizingGoogle(false)
                        onGoogleAuthError(outcome.message)
                    }
                }
            }
        }
        if (forceFreshConsent) {
            onResetGoogleAuthBeforeRetry { proceed() }
        } else {
            proceed()
        }
    }

    val filtered = remember(connectors, selectedSuite, searchQuery) {
        val q = searchQuery.trim().lowercase()
        connectors.filter { c ->
            val suiteOk = selectedSuite == null || c.suite == selectedSuite
            val qOk = q.isEmpty() ||
                c.name.lowercase().contains(q) ||
                c.description.lowercase().contains(q) ||
                c.id.contains(q)
            suiteOk && qOk
        }
    }

    val googleWorkspaceSpecs = remember(connectors) { connectors.filter { it.supportsGoogleOAuth } }
    val googleOAuthCount = remember(googleWorkspaceSpecs) { googleWorkspaceSpecs.count { it.googleOAuthConnected } }
    val readyCount = remember(connectors) { connectors.count { it.state != ConnectorConnectionState.NEEDS_TOKEN } }
    val activeConnector = remember(connectors, selectedConnectorId) {
        connectors.firstOrNull { it.id == selectedConnectorId }
    }

    SkyBackdrop(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier.testTag("connectors_menu_button")
                ) {
                    Icon(
                        imageVector = AuraIcons.Menu,
                        contentDescription = "Open menu",
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Connectors",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "Workspace, cloud & developer apps",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = sem.sageWash,
                    border = BorderStroke(1.dp, sem.sageBorder)
                ) {
                    Text(
                        text = "$readyCount ready",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = sem.sageInk,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            }

            // One-Tap Google Workspace OAuth Card
            SkyGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                borderColor = if (googleOAuthCount > 0) sem.sageBorder else sem.hairline
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AuraIconBadge(
                            icon = AuraIcons.Shield,
                            tint = if (googleOAuthCount > 0) sem.sageInk else MaterialTheme.colorScheme.primary,
                            size = 42.dp,
                            iconSize = 21.dp,
                            cornerRadius = 14.dp,
                            selected = googleOAuthCount > 0
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Google Workspace",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (googleOAuthCount > 0) sem.sageWash else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = "$googleOAuthCount/${googleWorkspaceSpecs.size}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (googleOAuthCount > 0) sem.sageInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (googleOAuthCount > 0) {
                                    "Connected via Google OAuth • tokens stay in memory only"
                                } else {
                                    "One-tap sign-in for Gmail, Calendar, Drive, Docs, Sheets, Tasks & Contacts"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                launchGoogleAuth(
                                    connectorIds = GoogleWorkspaceAuthHelper.ALL_WORKSPACE_CONNECTORS,
                                    scopeUrls = GoogleWorkspaceAuthHelper.ALL_WORKSPACE_SCOPES
                                )
                            },
                            enabled = !isAuthorizingGoogle,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onSurface,
                                contentColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("connect_google_apps_button")
                        ) {
                            if (isAuthorizingGoogle) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.surface
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Connecting…")
                            } else {
                                Icon(
                                    imageVector = if (googleOAuthCount > 0) AuraIcons.Refresh else AuraIcons.Connectors,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (googleOAuthCount > 0) "Refresh" else "Connect Google Apps",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (googleOAuthCount > 0) {
                            OutlinedButton(
                                onClick = onClearGoogleAuth,
                                enabled = !isAuthorizingGoogle,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, sem.hairline),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("disconnect_google_apps_button")
                            ) {
                                Text(
                                    text = "Disconnect",
                                    color = sem.terracottaInk,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Search
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = "Search Gmail, Zoho, GitHub, Hugging Face…",
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                    unfocusedBorderColor = sem.hairline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.76f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("connectors_search_input")
            )

            // Suite Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SuiteChip("All", selectedSuite == null) { selectedSuite = null }
                ConnectorSuite.entries.forEach { suite ->
                    SuiteChip(suite.label, selectedSuite == suite) { selectedSuite = suite }
                }
            }

            // Connector list
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { spec ->
                    val (badgeLabel, badgeBg, badgeInk) = when {
                        spec.googleOAuthConnected -> Triple("GOOGLE OAUTH", sem.sageWash, sem.sageInk)
                        spec.hasToken -> Triple("TOKEN ON", sem.sageWash, sem.sageInk)
                        spec.state == ConnectorConnectionState.PUBLIC_API -> Triple("LIVE API", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                        spec.state == ConnectorConnectionState.INTENT_READY -> Triple("INTENT", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                        else -> Triple("SETUP", sem.ochreWash, sem.ochreInk)
                    }
                    val (suiteIcon, suiteTint) = connectorIconAndTint(
                        spec = spec,
                        primary = MaterialTheme.colorScheme.primary,
                        secondary = MaterialTheme.colorScheme.secondary,
                        sageInk = sem.sageInk,
                        ochreInk = sem.ochreInk
                    )

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { selectedConnectorId = spec.id }
                            .testTag("connector_card_${spec.id}"),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (spec.googleOAuthConnected || spec.hasToken) sem.sageBorder else sem.hairline
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ConnectorBrandLogo(
                                connectorId = spec.id,
                                size = 42.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Text(
                                        text = spec.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = badgeBg
                                    ) {
                                        Text(
                                            text = badgeLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = badgeInk,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = spec.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = AuraIcons.ArrowUpRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (activeConnector != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var tokenInput by remember(activeConnector.id) { mutableStateOf("") }
        var actionQuery by remember(activeConnector.id) { mutableStateOf("") }
        var selectedDc by remember(activeConnector.id, activeConnector.zohoDc) { mutableStateOf(activeConnector.zohoDc) }
        var showManualToken by remember(activeConnector.id) {
            mutableStateOf(!activeConnector.supportsGoogleOAuth || activeConnector.hasToken)
        }
        val resultForThis = lastConnectorResult?.takeIf { it.first == activeConnector.id }?.second
        val (activeIcon, activeTint) = connectorIconAndTint(
            spec = activeConnector,
            primary = MaterialTheme.colorScheme.primary,
            secondary = MaterialTheme.colorScheme.secondary,
            sageInk = sem.sageInk,
            ochreInk = sem.ochreInk
        )

        ModalBottomSheet(
            onDismissRequest = { selectedConnectorId = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ConnectorBrandLogo(
                        connectorId = activeConnector.id,
                        size = 44.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeConnector.name,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "${activeConnector.suite.label} • ${activeConnector.authType.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { selectedConnectorId = null }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close connector sheet")
                    }
                }

                Text(
                    text = activeConnector.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Built-in Google OAuth card for supported Google Workspace apps
                if (activeConnector.supportsGoogleOAuth) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (activeConnector.googleOAuthConnected) sem.sageWash else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
                        border = BorderStroke(1.dp, if (activeConnector.googleOAuthConnected) sem.sageBorder else sem.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = AuraIcons.Shield,
                                    contentDescription = null,
                                    tint = if (activeConnector.googleOAuthConnected) sem.sageInk else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (activeConnector.googleOAuthConnected) {
                                        "Connected via Google OAuth"
                                    } else {
                                        "Built-in Google Sign-In"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (activeConnector.googleOAuthConnected) sem.sageInk else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = if (activeConnector.googleOAuthConnected) {
                                    "Ready for live API calls. Short-lived tokens remain in memory and refresh via Google Play Services."
                                } else {
                                    "Authorize ${activeConnector.name} in one tap—no manual API keys or token pasting needed."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val scopes = GoogleWorkspaceAuthHelper.scopesForConnector(activeConnector.id)
                                            .ifEmpty { GoogleWorkspaceAuthHelper.ALL_WORKSPACE_SCOPES }
                                        launchGoogleAuth(
                                            connectorIds = listOf(activeConnector.id),
                                            scopeUrls = scopes
                                        )
                                    },
                                    enabled = !isAuthorizingGoogle,
                                    shape = RoundedCornerShape(13.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.onSurface,
                                        contentColor = MaterialTheme.colorScheme.surface
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("sheet_google_auth_${activeConnector.id}")
                                ) {
                                    if (isAuthorizingGoogle) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.surface
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Authorizing…")
                                    } else {
                                        Icon(
                                            imageVector = if (activeConnector.googleOAuthConnected) AuraIcons.Refresh else AuraIcons.Connectors,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (activeConnector.googleOAuthConnected) "Refresh Google Sign-In" else "Connect with Google"
                                        )
                                    }
                                }
                                if (activeConnector.googleOAuthConnected) {
                                    OutlinedButton(
                                        onClick = onClearGoogleAuth,
                                        enabled = !isAuthorizingGoogle,
                                        shape = RoundedCornerShape(13.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Disconnect", color = sem.terracottaInk)
                                    }
                                }
                            }
                        }
                    }

                    // Collapsible manual fallback for Google Workspace connectors
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showManualToken = !showManualToken }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 4.dp)
                            .testTag("toggle_manual_token_${activeConnector.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Advanced: paste token manually",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = AuraIcons.ChevronDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(if (showManualToken) 180f else 0f)
                        )
                    }
                }

                // Zoho Data Center picker
                if (activeConnector.supportsZohoDc) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Zoho Data Center Region",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("in", "com", "eu", "com.au", "jp", "ca").forEach { dc ->
                                val active = selectedDc == dc
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            selectedDc = dc
                                            onSaveZohoDc(activeConnector.id, dc)
                                        }
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(50),
                                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else sem.hairline)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                        Text(".$dc", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }

                // Manual token / Webhook configuration
                if (activeConnector.authType != ConnectorAuthType.INTENT_ONLY) {
                    AnimatedVisibility(
                        visible = !activeConnector.supportsGoogleOAuth || showManualToken,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, sem.hairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = AuraIcons.Settings,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = if (activeConnector.hasToken) "Manual token saved on device" else "API / OAuth Token",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                    if (activeConnector.tokenHelpUrl.isNotBlank()) {
                                        TextButton(
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(activeConnector.tokenHelpUrl)))
                                                }
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Get Token")
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                imageVector = AuraIcons.ArrowUpRight,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = tokenInput,
                                    onValueChange = { tokenInput = it },
                                    placeholder = { Text(activeConnector.tokenHint) },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            if (tokenInput.isNotBlank()) {
                                                onSaveToken(activeConnector.id, tokenInput)
                                                tokenInput = ""
                                            }
                                        },
                                        enabled = tokenInput.isNotBlank(),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Save Token")
                                    }
                                    if (activeConnector.hasToken) {
                                        OutlinedButton(
                                            onClick = { onClearToken(activeConnector.id) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Remove", color = sem.terracottaInk)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick live runner
                if (activeConnector.id == "huggingface" || activeConnector.id == "github" ||
                    activeConnector.id == "google_maps" || activeConnector.id == "youtube" ||
                    activeConnector.id == "slack" || activeConnector.id == "notion"
                ) {
                    OutlinedTextField(
                        value = actionQuery,
                        onValueChange = { actionQuery = it },
                        label = {
                            Text(
                                when (activeConnector.id) {
                                    "slack" -> "Message text to post"
                                    "huggingface" -> "Search Hugging Face models"
                                    "github" -> "Search GitHub repos"
                                    "google_maps" -> "Place or destination"
                                    "youtube" -> "Search YouTube"
                                    else -> "Query text"
                                }
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val q = actionQuery.trim()
                            when {
                                activeConnector.id == "huggingface" && q.isNotEmpty() ->
                                    onRunConnectorAction("huggingface", "search_models", org.json.JSONObject().put("query", q).toString())
                                activeConnector.id == "github" && q.isNotEmpty() ->
                                    onRunConnectorAction("github", "search_repos", org.json.JSONObject().put("query", q).toString())
                                activeConnector.id == "google_maps" && q.isNotEmpty() ->
                                    onRunConnectorAction("google_maps", "search_place", org.json.JSONObject().put("query", q).toString())
                                activeConnector.id == "youtube" && q.isNotEmpty() ->
                                    onRunConnectorAction("youtube", "search", org.json.JSONObject().put("query", q).toString())
                                activeConnector.id == "slack" && q.isNotEmpty() ->
                                    onRunConnectorAction("slack", "post_message", org.json.JSONObject().put("text", q).toString())
                                activeConnector.id == "notion" && q.isNotEmpty() ->
                                    onRunConnectorAction("notion", "search", org.json.JSONObject().put("query", q).toString())
                                else -> onTestConnector(activeConnector.id)
                            }
                        },
                        enabled = !isTestingConnector,
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        if (isTestingConnector) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(if (actionQuery.isNotBlank()) "Run Action" else "Test / Sync")
                    }

                    OutlinedButton(
                        onClick = {
                            selectedConnectorId = null
                            onAskAgentWithConnector("Use ${activeConnector.name} connector (${activeConnector.id}) to help me: ")
                        },
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(AuraIcons.SparkTools, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Use in Agent")
                    }
                }

                if (activeConnector.webLaunchUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { onRunConnectorAction(activeConnector.id, "open", "{}") },
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(AuraIcons.ArrowUpRight, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open ${activeConnector.name}")
                    }
                }

                if (resultForThis != null) {
                    val isGoogleAuthFixable = !resultForThis.success &&
                        activeConnector.supportsGoogleOAuth &&
                        (resultForThis.httpCode == 401 ||
                            resultForThis.httpCode == 403 ||
                            resultForThis.summary.contains("permission", ignoreCase = true) ||
                            resultForThis.summary.contains("expired", ignoreCase = true))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (resultForThis.success) sem.sageWash else sem.terracottaWash,
                        border = BorderStroke(1.dp, if (resultForThis.success) sem.sageBorder else sem.terracottaBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = resultForThis.summary,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (resultForThis.success) sem.sageInk else sem.terracottaInk,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { onOpenPlainText("${activeConnector.name} Output", resultForThis.rawOutput) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(AuraIcons.Notes, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Plain")
                                }
                            }
                            Text(
                                text = resultForThis.rawOutput.take(1200),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isGoogleAuthFixable) {
                                Button(
                                    onClick = {
                                        val scopes = GoogleWorkspaceAuthHelper.scopesForConnector(activeConnector.id)
                                            .ifEmpty { GoogleWorkspaceAuthHelper.ALL_WORKSPACE_SCOPES }
                                        launchGoogleAuth(
                                            connectorIds = listOf(activeConnector.id),
                                            scopeUrls = scopes,
                                            forceFreshConsent = true
                                        )
                                    },
                                    enabled = !isAuthorizingGoogle,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = sem.terracottaInk,
                                        contentColor = MaterialTheme.colorScheme.surface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("fix_google_permissions_${activeConnector.id}")
                                ) {
                                    Text("Fix Permissions (Reconnect Google)", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun connectorIconAndTint(
    spec: ConnectorSpec,
    primary: Color,
    secondary: Color,
    sageInk: Color,
    ochreInk: Color
): Pair<ImageVector, Color> = when (spec.suite) {
    ConnectorSuite.GOOGLE -> AuraIcons.Shield to if (spec.googleOAuthConnected) sageInk else primary
    ConnectorSuite.ZOHO -> AuraIcons.Connectors to ochreInk
    ConnectorSuite.AI_DEV -> AuraIcons.SparkTools to sageInk
    ConnectorSuite.SOCIAL_WORK -> AuraIcons.Globe to secondary
}

@Composable
private fun SuiteChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val sem = AuraThemeTokens.semantic
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.onSurface else sem.hairline)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
