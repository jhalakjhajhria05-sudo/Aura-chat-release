package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.TerminalEntry
import com.example.core.TerminalLineKind
import com.example.core.TerminalProfile
import com.example.ui.components.SkyBackdrop
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun TerminalScreen(
    entries: List<TerminalEntry>,
    commandHistory: List<String>,
    promptPrefix: String,
    isRunning: Boolean,
    terminalProfile: TerminalProfile = TerminalProfile.AURA,
    onSelectProfile: (TerminalProfile) -> Unit = {},
    onOpenDrawer: () -> Unit,
    onBack: (() -> Unit)? = null,
    onRunCommand: (String) -> Unit,
    onClearTerminal: () -> Unit,
    onCopyLog: (String) -> Unit,
    onSaveLog: (fileName: String, content: String) -> Unit,
    onOpenPlainText: (title: String, content: String) -> Unit,
    onOpenAstraSolver: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val isKali = terminalProfile == TerminalProfile.KALI
    var commandInput by remember { mutableStateOf("") }
    var historyCursor by remember { mutableIntStateOf(-1) }
    val listState = rememberLazyListState()

    val quickCommands = remember(isKali) {
        if (isKali) {
            listOf(
                "kali-tools",
                "ls -la",
                "uname",
                "whoami",
                "ifconfig",
                "dig example.com",
                "headers https://example.com",
                "skills",
                "sysinfo",
                "cls"
            )
        } else {
            listOf(
                "help",
                "ls -l",
                "tree",
                "skills",
                "sysinfo",
                "connectors",
                "hf llama",
                "calc (25*4)+sqrt(144)",
                "date",
                "cls"
            )
        }
    }

    LaunchedEffect(entries.size) {
        if (entries.isNotEmpty()) {
            listState.animateScrollToItem(entries.lastIndex)
        }
    }

    val fullLogText = remember(entries) {
        entries.joinToString("\n") { it.text }
    }

    val submit: () -> Unit = {
        val cmd = commandInput.trim()
        if (cmd.isNotEmpty() && !isRunning) {
            commandInput = ""
            historyCursor = -1
            if (cmd.startsWith("solve ", ignoreCase = true)) {
                onOpenAstraSolver(cmd.removePrefix("solve ").removePrefix("SOLVE ").trim())
            } else {
                onRunCommand(cmd)
            }
        }
    }

    val consoleBg = if (isKali) Color(0xFF040D12) else Color(0xFF07111F)
    val consoleHeaderBg = if (isKali) Color(0xFF091B24) else Color(0xFF0D1B30)
    val consoleBorder = if (isKali) Color(0xFF0E7490) else Color(0xFF1F3B63)
    val promptCyan = if (isKali) Color(0xFF22D3EE) else Color(0xFF56D4FF)
    val outInk = Color(0xFFE3EFFC)
    val okGreen = if (isKali) Color(0xFF34D399) else Color(0xFF4ADE80)
    val errCoral = Color(0xFFFF7A59)
    val sysSlate = Color(0xFF8AA8CC)

    SkyBackdrop(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("terminal_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to Chat")
                    }
                } else {
                    IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("terminal_menu_button")) {
                        Icon(Icons.Outlined.Menu, contentDescription = "Open menu")
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isKali) "Kali Sandbox" else "Aura Terminal",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = if (isKali) "Defensive Linux shell • Forensics, DoH, Headers, JWT"
                        else "Sandboxed workspace shell • POSIX & CMD aliases",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { onOpenPlainText("Terminal Log", fullLogText) }) {
                    Icon(Icons.Outlined.Notes, contentDescription = "Open log in plain text window")
                }
                IconButton(onClick = { onCopyLog(fullLogText) }) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy terminal log")
                }
                IconButton(onClick = {
                    onSaveLog("terminal_${System.currentTimeMillis() % 100_000}.txt", fullLogText)
                }) {
                    Icon(Icons.Outlined.Save, contentDescription = "Save terminal log")
                }
                IconButton(onClick = onClearTerminal) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear terminal")
                }
            }

            // Shell Profile Switcher: Aura Shell | Kali Sandbox
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, if (isKali) Color(0xFF0E7490).copy(alpha = 0.65f) else sem.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TerminalProfile.entries.forEach { p ->
                        val active = terminalProfile == p
                        val isKaliTab = p == TerminalProfile.KALI
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectProfile(p) }
                                .heightIn(min = 48.dp)
                                .testTag("terminal_profile_${p.name.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                active && isKaliTab -> Color(0xFF083344)
                                active -> MaterialTheme.colorScheme.primaryContainer
                                else -> Color.Transparent
                            },
                            border = if (active) BorderStroke(1.dp, if (isKaliTab) Color(0xFF22D3EE) else sem.accentCyan) else null
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (isKaliTab) "Kali Sandbox · Safe" else "Aura Shell",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp
                                    ),
                                    color = when {
                                        active && isKaliTab -> Color(0xFF22D3EE)
                                        active -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Quick commands bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onOpenAstraSolver("") }
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, sem.accentCyan)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Outlined.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text("solve", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    }
                }
                quickCommands.forEach { cmd ->
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                if (!isRunning) onRunCommand(cmd)
                            }
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, sem.hairline)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text(
                                text = cmd,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Console Viewport
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = consoleBg,
                border = BorderStroke(1.dp, consoleBorder)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Window chrome header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(consoleHeaderBg)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFFF5F56)))
                            Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFFFBD2E)))
                            Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFF27C93F)))
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Outlined.Terminal, contentDescription = null, tint = promptCyan, modifier = Modifier.size(15.dp))
                            Text(
                                text = promptPrefix.trimEnd(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = promptCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = promptCyan
                            )
                        }
                    }

                    SelectionContainer(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(entries, key = { it.id }) { line ->
                                val ink = when (line.kind) {
                                    TerminalLineKind.PROMPT -> promptCyan
                                    TerminalLineKind.STDOUT -> outInk
                                    TerminalLineKind.STDERR -> errCoral
                                    TerminalLineKind.SYSTEM -> sysSlate
                                    TerminalLineKind.SUCCESS -> okGreen
                                }
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        fontWeight = if (line.kind == TerminalLineKind.PROMPT) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = ink
                                )
                            }
                        }
                    }

                    // Input bar inside console
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(consoleHeaderBg)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (commandHistory.isNotEmpty()) {
                                    val next = (historyCursor + 1).coerceAtMost(commandHistory.lastIndex)
                                    historyCursor = next
                                    commandInput = commandHistory[commandHistory.lastIndex - next]
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Previous command", tint = sysSlate)
                        }
                        IconButton(
                            onClick = {
                                if (historyCursor > 0) {
                                    historyCursor--
                                    commandInput = commandHistory[commandHistory.lastIndex - historyCursor]
                                } else {
                                    historyCursor = -1
                                    commandInput = ""
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Next command", tint = sysSlate)
                        }
                        OutlinedTextField(
                            value = commandInput,
                            onValueChange = { commandInput = it },
                            placeholder = {
                                Text(
                                    "Enter command (help, ls, calc, hf…) ",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    color = sysSlate
                                )
                            },
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 13.sp,
                                color = outInk
                            ),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submit() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = promptCyan,
                                unfocusedBorderColor = consoleBorder,
                                cursorColor = promptCyan,
                                focusedContainerColor = consoleBg,
                                unfocusedContainerColor = consoleBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("terminal_command_input")
                        )
                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = commandInput.isNotBlank() && !isRunning) { submit() }
                                .testTag("terminal_run_button"),
                            shape = CircleShape,
                            color = Color.Transparent
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            if (commandInput.isNotBlank() && !isRunning) listOf(MaterialTheme.colorScheme.primary, promptCyan)
                                            else listOf(consoleBorder, consoleBorder)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Run command",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}
