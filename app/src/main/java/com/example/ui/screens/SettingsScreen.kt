package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AgentSettings
import com.example.core.EngineMode
import com.example.core.ReasoningEffort
import com.example.ui.AuraTab
import com.example.ui.components.AuraIconBadge
import com.example.ui.components.AuraLogoMark
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.ThemePreference

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    savedSettings: AgentSettings,
    uiControlConnected: Boolean,
    zeroKnowledgeEnabled: Boolean,
    plainTextMode: Boolean,
    webSearchEnabled: Boolean,
    forceOffline: Boolean,
    autoSarvamToolsEnabled: Boolean = true,
    onToggleZeroKnowledge: () -> Unit,
    onTogglePlainTextMode: () -> Unit,
    onToggleWebSearch: () -> Unit,
    onToggleOffline: () -> Unit,
    onToggleAutoSarvamTools: () -> Unit = {},
    limitlessAnimationsEnabled: Boolean = true,
    onToggleLimitlessAnimations: () -> Unit = {},
    onOpenTab: (AuraTab) -> Unit,
    onOpenAstraSolver: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onDisableUiControl: () -> Unit,
    onSaveSettings: (AgentSettings) -> Unit,
    onThemePreferenceChange: (ThemePreference) -> Unit,
    onShowAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    var draft by remember { mutableStateOf(savedSettings) }

    LaunchedEffect(savedSettings) {
        draft = savedSettings
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 740.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Built-in tools, modes, appearance, AI logic & guard rules",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Built-In Tools & Workspace Hub
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, sem.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AuraIconBadge(
                                icon = Icons.Rounded.AutoAwesome,
                                tint = sem.accentCyan,
                                size = 34.dp,
                                iconSize = 18.dp
                            )
                            Column {
                                Text("Built-In Tools & Workspace", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "All tools kept neatly here & inside the Chat + menu",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        HorizontalDivider(color = sem.hairline)

                        SettingsNavRow(
                            icon = Icons.Rounded.Psychology,
                            tint = sem.accentCyan,
                            title = "Astra Deep-Solve",
                            subtitle = "5-stage structured reasoning with CMD verification",
                            onClick = onOpenAstraSolver,
                            testTag = "settings_open_astra"
                        )
                        SettingsNavRow(
                            icon = Icons.Rounded.AutoAwesome,
                            tint = sem.accentCyan,
                            title = "105B-Inspired Tools",
                            subtitle = "10 Sarvam-105B-inspired tools (powered by Gemini 3.5 Flash-Lite)",
                            onClick = { onOpenTab(AuraTab.SARVAM_TOOLS) },
                            testTag = "settings_open_sarvam_tools"
                        )
                        SettingsNavRow(
                            icon = Icons.Rounded.Hub,
                            tint = MaterialTheme.colorScheme.primary,
                            title = "Connectors Hub",
                            subtitle = "Google Suite, Zoho, Hugging Face, GitHub, LinkedIn & more",
                            onClick = { onOpenTab(AuraTab.CONNECTORS) },
                            testTag = "settings_open_connectors"
                        )
                        SettingsNavRow(
                            icon = Icons.Rounded.Terminal,
                            tint = sem.ochreInk,
                            title = "On-Demand Terminal",
                            subtitle = "Integrated shell & autonomous CoT command logs (opens when needed)",
                            onClick = { onOpenTab(AuraTab.TERMINAL) },
                            testTag = "settings_open_terminal"
                        )
                        SettingsNavRow(
                            icon = Icons.Rounded.Shield,
                            tint = sem.sageInk,
                            title = "Aura Shield X-Ray",
                            subtitle = "Local PII redaction & dark-pattern contract scanner",
                            onClick = { onOpenTab(AuraTab.SHIELD) },
                            testTag = "settings_open_shield"
                        )
                        SettingsNavRow(
                            icon = Icons.Rounded.History,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            title = "Action History",
                            subtitle = "Review diffs, approvals & one-tap rollbacks",
                            onClick = { onOpenTab(AuraTab.HISTORY) },
                            testTag = "settings_open_history"
                        )
                    }
                }
            }

            // Quick Chat Modes Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, sem.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Quick Chat Modes", style = MaterialTheme.typography.titleLarge)
                        SettingsToggleRow(
                            icon = Icons.Rounded.Shield,
                            tint = sem.sageInk,
                            title = "Zero-Knowledge Shield",
                            subtitle = "Mask sensitive details locally before sending prompts",
                            checked = zeroKnowledgeEnabled,
                            onCheckedChange = { onToggleZeroKnowledge() }
                        )
                        HorizontalDivider(color = sem.hairline)
                        SettingsToggleRow(
                            icon = Icons.Rounded.Notes,
                            tint = sem.accentCyan,
                            title = "Plain Text Window Mode",
                            subtitle = "Render responses inside clean copy-ready plain text cards",
                            checked = plainTextMode,
                            onCheckedChange = { onTogglePlainTextMode() }
                        )
                        HorizontalDivider(color = sem.hairline)
                        SettingsToggleRow(
                            icon = Icons.Rounded.Language,
                            tint = MaterialTheme.colorScheme.primary,
                            title = "Live Web Search",
                            subtitle = "Ground replies with DuckDuckGo source citations",
                            checked = webSearchEnabled,
                            onCheckedChange = { onToggleWebSearch() }
                        )
                        HorizontalDivider(color = sem.hairline)
                        SettingsToggleRow(
                            icon = Icons.Rounded.WifiOff,
                            tint = sem.ochreInk,
                            title = "Offline Shortcuts Mode",
                            subtitle = "Run instant local rules without using network",
                            checked = forceOffline,
                            onCheckedChange = { onToggleOffline() }
                        )
                        HorizontalDivider(color = sem.hairline)
                        SettingsToggleRow(
                            icon = Icons.Rounded.AutoAwesome,
                            tint = sem.accentCyan,
                            title = "Auto-Use 105B-Inspired Tools",
                            subtitle = "Let Gemini 3.5 Flash-Lite call math, Indic, doc, JSON & web tools automatically",
                            checked = autoSarvamToolsEnabled,
                            onCheckedChange = { onToggleAutoSarvamTools() }
                        )
                        HorizontalDivider(color = sem.hairline)
                        SettingsToggleRow(
                            icon = Icons.Rounded.AutoAwesome,
                            tint = MaterialTheme.colorScheme.primary,
                            title = "Limitless Animations",
                            subtitle = "Show Gojo-inspired Domain, Infinity & Hollow Purple cast effects",
                            checked = limitlessAnimationsEnabled,
                            onCheckedChange = { onToggleLimitlessAnimations() }
                        )
                    }
                }
            }

            // Appearance Selector
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, sem.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AuraIconBadge(
                                icon = Icons.Rounded.Palette,
                                tint = MaterialTheme.colorScheme.primary,
                                size = 34.dp,
                                iconSize = 18.dp
                            )
                            Text("Appearance", style = MaterialTheme.typography.titleLarge)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemePreference.entries.forEach { pref ->
                                FilterChip(
                                    selected = draft.themePreference == pref,
                                    onClick = {
                                        draft = draft.copy(themePreference = pref)
                                        onThemePreferenceChange(pref)
                                    },
                                    label = { Text(pref.label) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Firebase AI Logic Status Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, sem.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                AuraIconBadge(
                                    icon = Icons.Rounded.CloudDone,
                                    tint = sem.sageInk,
                                    size = 34.dp,
                                    iconSize = 18.dp
                                )
                                Text("Firebase AI Logic", style = MaterialTheme.typography.titleLarge)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = sem.sageWash,
                                border = BorderStroke(1.dp, sem.sageBorder)
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sem.sageInk,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "Aura Chat runs exclusively on Firebase AI Logic with App Check protection — zero API keys or model downloads required. Requests stream through Gemini Flash-Lite for fast responses and high rate-limit efficiency.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        HorizontalDivider(
                            color = sem.hairline,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )

                        Text("Mode", style = MaterialTheme.typography.titleMedium)
                        EngineMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { draft = draft.copy(engineMode = mode) }
                                    .heightIn(min = 52.dp)
                                    .padding(vertical = 4.dp)
                                    .testTag("engine_mode_${mode.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = draft.engineMode == mode,
                                    onClick = { draft = draft.copy(engineMode = mode) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mode.label, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        mode.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        HorizontalDivider(
                            color = sem.hairline,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )

                        Text("Default Reasoning Mode", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReasoningEffort.entries.forEach { effort ->
                                FilterChip(
                                    selected = draft.reasoningEffort == effort,
                                    onClick = { draft = draft.copy(reasoningEffort = effort) },
                                    label = {
                                        Text(
                                            if (effort == ReasoningEffort.FAST) "Fast (Low latency)"
                                            else "Reason (Step-by-step)"
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        HorizontalDivider(
                            color = sem.hairline,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Enable DuckDuckGo Web Search by default", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Grounds Firebase answers with live source citations",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = draft.webSearchDefault,
                                onCheckedChange = { draft = draft.copy(webSearchDefault = it) }
                            )
                        }
                    }
                }
            }

            // Autonomous UI Control (Accessibility) Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, sem.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                AuraIconBadge(
                                    icon = Icons.Rounded.TouchApp,
                                    tint = if (uiControlConnected) sem.sageInk else MaterialTheme.colorScheme.primary,
                                    size = 34.dp,
                                    iconSize = 18.dp
                                )
                                Text("On-Screen UI Control", style = MaterialTheme.typography.titleLarge)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (uiControlConnected) sem.sageWash else sem.ochreWash,
                                border = BorderStroke(1.dp, if (uiControlConnected) sem.sageBorder else sem.ochreBorder)
                            ) {
                                Text(
                                    text = if (uiControlConnected) "CONNECTED" else "SETUP NEEDED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (uiControlConnected) sem.sageInk else sem.ochreInk,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "Uses Android's Accessibility Service to read UI elements and tap, scroll, or type inside apps only during tasks you start. Includes a live Stop button.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (uiControlConnected) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onDisableUiControl,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_disable_accessibility_button"),
                                    border = BorderStroke(1.dp, sem.terracottaBorder),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text("Stop UI Control", color = sem.terracottaInk)
                                }
                                OutlinedButton(
                                    onClick = onOpenAccessibilitySettings,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_accessibility_button"),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text("Android Settings")
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = onOpenAccessibilitySettings,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_accessibility_button"),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Enable Aura UI Control")
                            }
                        }
                    }
                }
            }

            // Guard Policy
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, sem.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AuraIconBadge(
                                icon = Icons.Rounded.Security,
                                tint = sem.terracottaInk,
                                size = 34.dp,
                                iconSize = 18.dp
                            )
                            Text("Android Guard Policy", style = MaterialTheme.typography.titleLarge)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-run LOW risk", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "File reads, lists, searches, and clipboard copy",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = draft.autoApproveLow,
                                onCheckedChange = { draft = draft.copy(autoApproveLow = it) }
                            )
                        }
                        HorizontalDivider(color = sem.hairline)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-run MEDIUM risk", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Reversible writes, folders, app launches, links, and timers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = draft.autoApproveMedium,
                                onCheckedChange = { draft = draft.copy(autoApproveMedium = it) }
                            )
                        }
                        Text(
                            text = "HIGH risk actions (move and delete) always pause for explicit approval.",
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.terracottaInk
                        )
                        OutlinedTextField(
                            value = draft.customBlockedPaths,
                            onValueChange = { draft = draft.copy(customBlockedPaths = it) },
                            label = { Text("Extra blocked paths (comma-separated)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.customBlockedKeywords,
                            onValueChange = { draft = draft.copy(customBlockedKeywords = it) },
                            label = { Text("Extra blocked keywords (comma-separated)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // About Aura card
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, sem.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AuraLogoMark(size = 46.dp, cornerRadius = 13.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Aura Chat", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Android-only • Powered by Firebase AI Logic",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onShowAbout,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("open_about_from_settings"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("About Aura & Architecture")
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = { onSaveSettings(draft) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("save_settings_button"),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text("Save Settings", style = MaterialTheme.typography.labelLarge)
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 54.dp)
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AuraIconBadge(
            icon = icon,
            tint = tint,
            size = 38.dp,
            iconSize = 19.dp,
            cornerRadius = 11.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AuraIconBadge(
            icon = icon,
            tint = tint,
            size = 36.dp,
            iconSize = 18.dp,
            cornerRadius = 10.dp,
            selected = checked
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
