package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.PsychologyAlt
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AuraReleaseManifest
import com.example.ui.screens.LabSection
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily

data class AuraSpotlightItem(
    val id: String,
    val tag: String,
    val title: String,
    val hook: String,
    val ctaLabel: String,
    val icon: ImageVector,
    val tint: Color,
    val wash: Color
)

/**
 * Horizontal swipeable hero carousel shown directly on the empty Chat home screen.
 * Immediately communicates what makes Aura different from ordinary chatbots in 2 seconds
 * with zero jargon and direct 1-tap deep-links.
 */
@Composable
fun AuraSignatureCarousel(
    onOpenLabSection: (LabSection) -> Unit,
    onTryPptx: () -> Unit,
    onTryUiControl: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val primary = MaterialTheme.colorScheme.primary

    val items = androidx.compose.runtime.remember(sem, primary) {
        listOf(
        AuraSpotlightItem(
            id = "pantheon",
            tag = "DEBATE",
            title = "4-Mind Debate",
            hook = "4 AI experts auto-chosen for your query debate & pick the best move.",
            ctaLabel = "Open Debate",
            icon = Icons.Outlined.Gavel,
            tint = sem.terracottaInk,
            wash = sem.terracottaWash
        ),
        AuraSpotlightItem(
            id = "time_machine",
            tag = "NEW · TIMELINE",
            title = "Time Machine",
            hook = "Forks 3 alternate timelines of a past choice & reveals hidden costs.",
            ctaLabel = "Fork Past",
            icon = Icons.Outlined.History,
            tint = sem.accentCyan,
            wash = sem.accentCyan.copy(alpha = 0.14f)
        ),
        AuraSpotlightItem(
            id = "manipulation_radar",
            tag = "NEW · RADAR",
            title = "Lie Radar",
            hook = "5-axis guilt, urgency & bluff scanner for DMs/emails + 3 smart replies.",
            ctaLabel = "Scan Text",
            icon = Icons.Outlined.Radar,
            tint = sem.coralGlow,
            wash = sem.coralGlow.copy(alpha = 0.14f)
        ),
        AuraSpotlightItem(
            id = "chaos_lab",
            tag = "NEW · CHAOS",
            title = "Chaos Lab",
            hook = "Inverts any goal backwards & stress-tests it against 4 brutal shocks.",
            ctaLabel = "Stress-Test",
            icon = Icons.Outlined.Bolt,
            tint = sem.ochreInk,
            wash = sem.ochreWash
        ),
        AuraSpotlightItem(
            id = "bias_mirror",
            tag = "TRUTH",
            title = "Bias Mirror",
            hook = "Flags mental traps, sets a confidence band & builds a steelman counter-view.",
            ctaLabel = "Audit Belief",
            icon = Icons.Outlined.PsychologyAlt,
            tint = sem.terracottaInk,
            wash = sem.terracottaWash
        ),
        AuraSpotlightItem(
            id = "butterfly",
            tag = "NEW · RIPPLES",
            title = "Butterfly Effect",
            hook = "Traces 1st, 2nd & 3rd-order ripples + Goodhart's Law traps across time.",
            ctaLabel = "Sim Ripples",
            icon = Icons.Outlined.BubbleChart,
            tint = sem.accentCyan,
            wash = sem.accentCyan.copy(alpha = 0.14f)
        ),
        AuraSpotlightItem(
            id = "game_theory",
            tag = "NEW · NASH",
            title = "Game-Theory Matrix",
            hook = "Decodes hidden incentives, bluffs & highlights the 2×2 Nash equilibrium.",
            ctaLabel = "Map Strategy",
            icon = Icons.Outlined.GridView,
            tint = sem.sageInk,
            wash = sem.sageWash
        ),
        AuraSpotlightItem(
            id = "red_team",
            tag = "ATTACK",
            title = "Red-Team Arena",
            hook = "AI attacks your idea/code, patches loopholes & scores before vs after.",
            ctaLabel = "Run Duel",
            icon = Icons.Outlined.Shield,
            tint = sem.coralGlow,
            wash = sem.coralGlow.copy(alpha = 0.14f)
        ),
        AuraSpotlightItem(
            id = "pre_mortem",
            tag = "NEW · AUTOPSY",
            title = "Pre-Mortem X-Ray",
            hook = "Assumes your plan failed & maps causal failure links + tripwires.",
            ctaLabel = "Trace Risks",
            icon = Icons.Outlined.WarningAmber,
            tint = sem.ochreInk,
            wash = sem.ochreWash
        ),
        AuraSpotlightItem(
            id = "backtrack",
            tag = "NEW · LOGIC",
            title = "Logic Backtrack",
            hook = "Scores each reasoning step, finds the exact break & rebuilds proof.",
            ctaLabel = "Audit Logic",
            icon = Icons.Outlined.Psychology,
            tint = sem.sageInk,
            wash = sem.sageWash
        ),
        AuraSpotlightItem(
            id = "chronos",
            tag = "FUTURE",
            title = "Future Simulator",
            hook = "See 4 possible futures of any choice & test surprises.",
            ctaLabel = "Try Simulator",
            icon = Icons.Outlined.AccountTree,
            tint = sem.accentCyan,
            wash = sem.accentCyan.copy(alpha = 0.14f)
        ),
        AuraSpotlightItem(
            id = "synapse",
            tag = "MIND MAP",
            title = "Idea Mind Map",
            hook = "Turns rough notes into a visual map & spots conflicts.",
            ctaLabel = "Open Map",
            icon = Icons.Outlined.Hub,
            tint = sem.sageInk,
            wash = sem.sageWash
        ),
        AuraSpotlightItem(
            id = "power_tools",
            tag = "POWER TOOLS",
            title = "17 Real-World Tools",
            hook = "Lie radar, time forks, chaos lab, contract traps, bias lint & tax math.",
            ctaLabel = "Open Tools",
            icon = Icons.Outlined.Security,
            tint = sem.coralGlow,
            wash = sem.coralGlow.copy(alpha = 0.14f)
        ),
        AuraSpotlightItem(
            id = "pptx",
            tag = "SLIDES & PDF",
            title = "10-Slide PPT & PDF",
            hook = "Clean slides with real photos, charts & tables.",
            ctaLabel = "Make a PPT",
            icon = Icons.Outlined.Slideshow,
            tint = sem.ochreInk,
            wash = sem.ochreWash
        ),
        AuraSpotlightItem(
            id = "ui_control",
            tag = "HANDS-FREE",
            title = "Phone Control",
            hook = "Opens apps, taps buttons & plays stuff for you.",
            ctaLabel = "Try Control",
            icon = Icons.Outlined.TouchApp,
            tint = primary,
            wash = primary.copy(alpha = 0.12f)
        )
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "WHY AURA IS DIFFERENT",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Tap to try →",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            itemsIndexed(
                items = items,
                key = { _, it -> it.id },
                contentType = { _, _ -> "spotlight_card" }
            ) { _, item ->
                SkyGlassCard(
                    cornerRadius = 22.dp,
                    modifier = Modifier
                        .width(236.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable {
                            when (item.id) {
                                "pantheon" -> onOpenLabSection(LabSection.PANTHEON)
                                "time_machine" -> onOpenLabSection(LabSection.TIME_MACHINE)
                                "manipulation_radar" -> onOpenLabSection(LabSection.MANIPULATION_RADAR)
                                "chaos_lab" -> onOpenLabSection(LabSection.CHAOS_LAB)
                                "bias_mirror" -> onOpenLabSection(LabSection.BIAS_MIRROR)
                                "butterfly" -> onOpenLabSection(LabSection.BUTTERFLY)
                                "game_theory" -> onOpenLabSection(LabSection.GAME_THEORY)
                                "red_team" -> onOpenLabSection(LabSection.RED_TEAM)
                                "pre_mortem" -> onOpenLabSection(LabSection.PRE_MORTEM)
                                "backtrack" -> onOpenLabSection(LabSection.BACKTRACK)
                                "chronos" -> onOpenLabSection(LabSection.CHRONOS)
                                "synapse" -> onOpenLabSection(LabSection.SYNAPSE)
                                "power_tools" -> onOpenLabSection(LabSection.POWER_TOOLS)
                                "pptx" -> onTryPptx()
                                "ui_control" -> onTryUiControl()
                            }
                        }
                        .testTag("spotlight_card_${item.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(item.wash),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = item.tint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = item.wash
                            ) {
                                Text(
                                    text = item.tag,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = item.tint,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.2).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = item.hook,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            minLines = 2,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = item.ctaLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = item.tint
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = null,
                                tint = item.tint,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean, single-glance First-Launch Guide shown once to brand-new users (and re-openable
 * anytime from the "What's Special" pill on the home screen).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuraFirstLaunchGuideSheet(
    onDismiss: () -> Unit,
    onOpenLabSection: (LabSection) -> Unit,
    onTryPptx: () -> Unit,
    onTryUiControl: () -> Unit
) {
    val sem = AuraThemeTokens.semantic
    val primary = MaterialTheme.colorScheme.primary
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Not just another chatbot",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.4).sp
                        )
                    )
                    Text(
                        text = "Smart engines & real-world tools inside Aura",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = sem.hairline)

            // Live "What's New" block synced directly with AuraReleaseManifest
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = primary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "WHAT'S NEW · v${AuraReleaseManifest.CURRENT_VERSION} (${AuraReleaseManifest.CURRENT_RELEASE_DATE})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp
                        ),
                        color = primary
                    )
                    Text(
                        text = AuraReleaseManifest.latest.headline,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    AuraReleaseManifest.latest.features.forEach { feat ->
                        PowerToolMiniLine(feat.title, feat.detail)
                    }
                }
            }

            HorizontalDivider(color = sem.hairline)

            GuideRow(
                icon = Icons.Outlined.Gavel,
                tint = sem.terracottaInk,
                wash = sem.terracottaWash,
                title = "4-Mind Debate & Future Sim",
                subtitle = "Let 4 experts debate your choice, or see 4 possible futures before you decide.",
                actionLabel = "Try",
                onAction = {
                    onDismiss()
                    onOpenLabSection(LabSection.PANTHEON)
                }
            )
            GuideRow(
                icon = Icons.Outlined.Hub,
                tint = sem.sageInk,
                wash = sem.sageWash,
                title = "Easy Idea Mind Map",
                subtitle = "Turn rough notes into a clear visual map that catches conflicting ideas.",
                actionLabel = "Open",
                onAction = {
                    onDismiss()
                    onOpenLabSection(LabSection.SYNAPSE)
                }
            )
            GuideRow(
                icon = Icons.Outlined.Slideshow,
                tint = sem.ochreInk,
                wash = sem.ochreWash,
                title = "Real 10-Slide PPT & PDF",
                subtitle = "Clean slides with real photos, tables & charts — no messy chat copy.",
                actionLabel = "Create",
                onAction = {
                    onDismiss()
                    onTryPptx()
                }
            )
            GuideRow(
                icon = Icons.Outlined.TouchApp,
                tint = primary,
                wash = primary.copy(alpha = 0.12f),
                title = "Uses Apps & Keeps You Safe",
                subtitle = "Taps inside Android apps, handles Gmail & hides personal info safely.",
                actionLabel = "Control",
                onAction = {
                    onDismiss()
                    onTryUiControl()
                }
            )

            HorizontalDivider(color = sem.hairline)

            // Exclusive Lab Power Tools showcase in simple everyday language
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "NEW IN LAB · POWER TOOLS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    ),
                    color = primary
                )
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenLabSection(LabSection.POWER_TOOLS)
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Open all →")
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, sem.hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        onDismiss()
                        onOpenLabSection(LabSection.POWER_TOOLS)
                    }
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PowerToolMiniLine("Salary & Deal Negotiator", "Helps you get higher salary, lower rent & ready replies.")
                    PowerToolMiniLine("Contract & Offer Checker", "Spots hidden traps, fees & unfair rules before you sign.")
                    PowerToolMiniLine("Fake Screenshot & Scam Check", "Checks if screenshots, receipts or PDFs are edited or fake.")
                    PowerToolMiniLine("Website Safety Check", "Checks if any website is safe before you pay or trust it.")
                    PowerToolMiniLine("Cancel Subscriptions & Refunds", "Finds hidden cancel buttons & writes strong refund emails.")
                    PowerToolMiniLine("Real In-Hand Salary & Tax", "Shows actual monthly cash from CTC, ESOPs & Old vs New tax.")
                    PowerToolMiniLine("Plan & Idea Reality Check", "Finds what could go wrong in your business or career plan.")
                    PowerToolMiniLine("Online Privacy & Data Cleaner", "Spots tracking links & writes emails to delete your data.")
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = sem.sageWash.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, sem.sageBorder.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Security,
                        contentDescription = null,
                        tint = sem.sageInk,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Tip: Tap \"What's Special\" on the home screen anytime to revisit this.",
                        style = MaterialTheme.typography.labelSmall,
                        color = sem.sageInk
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenLabSection(LabSection.POWER_TOOLS)
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Power Tools")
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onSurface,
                        contentColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("first_launch_got_it_button")
                ) {
                    Text("Got it, let's go")
                }
            }
        }
    }
}

@Composable
private fun PowerToolMiniLine(title: String, desc: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = "• $title",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "  $desc",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GuideRow(
    icon: ImageVector,
    tint: Color,
    wash: Color,
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val sem = AuraThemeTokens.semantic
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onAction)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(wash),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = Color.Transparent,
            border = BorderStroke(1.dp, sem.hairline),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onAction)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = tint
                )
            }
        }
    }
}
