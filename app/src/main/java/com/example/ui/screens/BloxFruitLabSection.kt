package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.BloxFruitCastReport
import com.example.core.BloxFruitCatalog
import com.example.core.BloxFruitSpec
import com.example.core.FruitRarity
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily

@Composable
private fun fruitAccent(colorKey: String): Color {
    val sem = AuraThemeTokens.semantic
    return when (colorKey) {
        "crimson" -> sem.terracottaInk
        "violet" -> MaterialTheme.colorScheme.primary
        "cyan" -> sem.accentCyan
        "amber" -> sem.ochreInk
        "sage" -> sem.sageInk
        "orange" -> sem.terracottaInk
        else -> MaterialTheme.colorScheme.primary
    }
}

@Composable
internal fun BloxFruitLabSection(
    report: BloxFruitCastReport?,
    isRunning: Boolean,
    error: String?,
    onCast: (primary: BloxFruitSpec, fused: BloxFruitSpec?, input: String) -> Unit,
    onSendToChat: (String) -> Unit
) {
    val sem = AuraThemeTokens.semantic
    val fruits = remember { BloxFruitCatalog.fruits }
    var primaryId by rememberSaveable { mutableStateOf(fruits.first().id) }
    var fusionMode by rememberSaveable { mutableStateOf(false) }
    var fusedId by rememberSaveable { mutableStateOf("buddha") }
    var rarityFilter by rememberSaveable { mutableStateOf("ALL") }
    var userInput by rememberSaveable { mutableStateOf(fruits.first().defaultPrompt) }

    val primary = fruits.firstOrNull { it.id == primaryId } ?: fruits.first()
    val fused = if (fusionMode) fruits.firstOrNull { it.id == fusedId && it.id != primary.id } else null
    val visibleFruits = remember(rarityFilter) {
        if (rarityFilter == "ALL") fruits else fruits.filter { it.rarity.name == rarityFilter }
    }
    val primaryColor = fruitAccent(primary.colorKey)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + rarity filter
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = primaryColor.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.30f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("🍎", fontSize = 18.sp)
                                Text(
                                    "Blox Fruits Power Lab",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = primaryColor
                                )
                            }
                            Text(
                                "12 iconic fruit-inspired AI engines (Z/X/C/V real-life moves + 2-Fruit Fusion!)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Rarity filter pills
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("ALL", "MYTHICAL", "LEGENDARY", "RARE").forEach { tag ->
                            val selected = rarityFilter == tag
                            val c = when (tag) {
                                "MYTHICAL" -> sem.terracottaInk
                                "LEGENDARY" -> sem.ochreInk
                                "RARE" -> sem.accentCyan
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) c else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, if (selected) c else sem.hairline),
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { rarityFilter = tag }
                                    .testTag("fruit_filter_${tag.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                    Text(
                                        tag,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fruit selector deck
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visibleFruits, key = { it.id }) { f ->
                    val selected = f.id == primary.id
                    val accent = fruitAccent(f.colorKey)
                    val rarityTint = when (f.rarity) {
                        FruitRarity.MYTHICAL -> sem.terracottaInk
                        FruitRarity.LEGENDARY -> sem.ochreInk
                        FruitRarity.RARE -> sem.accentCyan
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else sem.hairline),
                        modifier = Modifier
                            .width(148.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                primaryId = f.id
                                userInput = f.defaultPrompt
                            }
                            .testTag("fruit_card_${f.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(f.emoji, fontSize = 24.sp)
                                Surface(shape = RoundedCornerShape(50), color = rarityTint.copy(alpha = 0.14f)) {
                                    Text(
                                        f.rarity.label.take(4),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                        color = rarityTint,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(f.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(f.element, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(f.roleSummary, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Fusion toggle + second fruit picker + prompt + cast CTA
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, sem.hairline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("2-Fruit Awakening Fusion", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                            Text(
                                if (fusionMode && fused != null) "Active: ${primary.emoji} ${primary.name} × ${fused.emoji} ${fused.name}"
                                else "Combine two fruits into one hybrid combo moveset",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = fusionMode,
                            onCheckedChange = { fusionMode = it },
                            modifier = Modifier.testTag("fruit_fusion_switch")
                        )
                    }

                    if (fusionMode) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            fruits.filter { it.id != primary.id }.forEach { f ->
                                val picked = f.id == fusedId
                                val ac = fruitAccent(f.colorKey)
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (picked) ac.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    border = BorderStroke(1.dp, if (picked) ac else sem.hairline),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .clip(RoundedCornerShape(50))
                                        .clickable { fusedId = f.id }
                                        .testTag("fruit_fuse_${f.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(f.emoji, fontSize = 14.sp)
                                        Text(f.name, style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium))
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = userInput,
                        onValueChange = { userInput = it },
                        placeholder = { Text("Enter your goal, code problem, exam chapter, or idea…") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("fruit_input")
                    )

                    Button(
                        onClick = { onCast(primary, fused, userInput) },
                        enabled = !isRunning && userInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("fruit_cast_btn")
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.size(8.dp))
                            Text("Awakening ${primary.name}…", color = Color.White)
                        } else {
                            Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                            Spacer(Modifier.size(6.dp))
                            Text(
                                if (fused != null) "Fuse ${primary.name} × ${fused.name}" else "Awaken ${primary.name} Power",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (!error.isNullOrBlank()) {
                        Text(error, style = MaterialTheme.typography.bodySmall, color = sem.terracottaInk)
                    }
                }
            }
        }

        // Result report card
        if (report != null) {
            item {
                val resColor = fruitAccent(report.primaryFruit.colorKey)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, resColor.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("fruit_report_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (report.fusedFruit != null) "${report.primaryFruit.emoji} ${report.primaryFruit.name} × ${report.fusedFruit.emoji} ${report.fusedFruit.name}"
                                    else "${report.primaryFruit.emoji} ${report.primaryFruit.name} Awakened",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = resColor
                                )
                                Text(report.awakenedTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            }
                            Surface(shape = RoundedCornerShape(12.dp), color = resColor.copy(alpha = 0.14f)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    Text("${report.masteryScore}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = resColor)
                                    Text("MASTERY", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontFamily = MonoFontFamily), color = resColor)
                                }
                            }
                        }

                        // 4 Animated stat bars
                        val stats = listOf(
                            Triple("Power", report.statPower, sem.terracottaInk),
                            Triple("Speed", report.statSpeed, sem.accentCyan),
                            Triple("Precision", report.statPrecision, sem.ochreInk),
                            Triple("Clarity", report.statClarity, sem.sageInk)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            stats.forEach { (label, score, col) ->
                                val frac by animateFloatAsState(score / 100f, tween(650, easing = FastOutSlowInEasing), label = "st_$label")
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(62.dp))
                                    Box(modifier = Modifier.weight(1f).height(7.dp).clip(CircleShape).background(col.copy(alpha = 0.14f))) {
                                        Box(modifier = Modifier.fillMaxWidth(frac.coerceIn(0.05f, 1f)).height(7.dp).clip(CircleShape).background(col))
                                    }
                                    Text("$score", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = col)
                                }
                            }
                        }

                        HorizontalDivider(color = sem.hairline)

                        // Z / X / C / V Awakened moveset
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            report.moves.forEach { m ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = resColor.copy(alpha = 0.06f),
                                    border = BorderStroke(1.dp, resColor.copy(alpha = 0.18f))
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                        Surface(shape = RoundedCornerShape(8.dp), color = resColor) {
                                            Text(
                                                "[${m.key}]",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(m.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                                                Text("${m.impactPct}%", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold), color = resColor)
                                            }
                                            Text(m.action, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }

                        // Passive buff & Cooldown
                        Surface(shape = RoundedCornerShape(12.dp), color = sem.sageWash.copy(alpha = 0.55f)) {
                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = sem.sageInk, modifier = Modifier.size(16.dp))
                                Text("Passive Buff: ${report.passiveBuff}", style = MaterialTheme.typography.bodySmall, color = sem.sageInk)
                            }
                        }
                        Surface(shape = RoundedCornerShape(12.dp), color = sem.terracottaWash.copy(alpha = 0.55f)) {
                            Text("Cooldown Warning: ${report.cooldownWarning}", style = MaterialTheme.typography.bodySmall, color = sem.terracottaInk, modifier = Modifier.padding(10.dp))
                        }

                        OutlinedButton(
                            onClick = { onSendToChat(report.toMarkdownReport()) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("fruit_send_chat")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Send Moveset to Chat")
                        }
                    }
                }
            }
        }
    }
}
