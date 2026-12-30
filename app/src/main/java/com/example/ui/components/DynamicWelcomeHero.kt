package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.LabSection
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily

data class WelcomeStarterSpec(
    val title: String,
    val prompt: String,
    val icon: ImageVector,
    val actionKey: String = "send" // send | vision | shield | lab:<name> | web | photo_hint
)

data class WelcomeScene(
    val id: String,
    val tag: String,
    val headline: String,
    val subline: String,
    val accent: Color,
    val starters: List<WelcomeStarterSpec>
)

@Composable
fun rememberWelcomeScenes(): List<WelcomeScene> {
    val sem = AuraThemeTokens.semantic
    val primary = MaterialTheme.colorScheme.primary
    return remember(sem, primary) {
        listOf(
            WelcomeScene(
                id = "deep_think",
                tag = "THINK",
                headline = "How can I help today?",
                subline = "Type @ for skills, # for files, or test a quick move below",
                accent = primary,
                starters = listOf(
                    WelcomeStarterSpec("Web Research", "Latest Android & Firebase AI updates", AuraIcons.Globe, "web"),
                    WelcomeStarterSpec("Hinglish Draft", "Write a friendly Hinglish leave message", AuraIcons.SparkTools),
                    WelcomeStarterSpec("UI Control", "Open apps, tap buttons & run tasks", AuraIcons.Control, "vision"),
                    WelcomeStarterSpec("Shield X-Ray", "Mask PII & spot dark patterns", AuraIcons.Shield, "shield")
                )
            ),
            WelcomeScene(
                id = "study_notes",
                tag = "STUDY",
                headline = "Snap notes, master it fast",
                subline = "Photo-first handwriting check, flip flashcards & instant quizzes",
                accent = sem.sageInk,
                starters = listOf(
                    WelcomeStarterSpec("Flashcard Deck", "Create a flip flashcard deck of 5 key Physics laws", AuraIcons.SparkTools),
                    WelcomeStarterSpec("Quick Quiz", "Give me a 3-question interactive MCQ quiz on Kotlin coroutines", AuraIcons.Globe),
                    WelcomeStarterSpec("Study Timeline", "Make a 4-week board exam revision timeline", AuraIcons.Control),
                    WelcomeStarterSpec("Checklist", "Make an interactive checklist to revise one chapter tonight", AuraIcons.Shield)
                )
            ),
            WelcomeScene(
                id = "interactive_canvas",
                tag = "WIDGETS",
                headline = "Beyond plain chat text",
                subline = "Live SIP calculators, Kanban boards, scorecards & flowcharts",
                accent = sem.accentCyan,
                starters = listOf(
                    WelcomeStarterSpec("SIP Calculator", "Give me a live interactive SIP calculator slider for ₹5000/month", AuraIcons.SparkTools),
                    WelcomeStarterSpec("Kanban Board", "Create a mini Kanban board for launching an Android app", AuraIcons.Control),
                    WelcomeStarterSpec("Flowchart", "Draw a flowchart of how HTTPS TLS handshake works", AuraIcons.Globe),
                    WelcomeStarterSpec("Scorecard", "Show a sample scorecard reviewing a student resume", AuraIcons.Shield)
                )
            ),
            WelcomeScene(
                id = "strategy_lab",
                tag = "STRATEGY",
                headline = "Play out 3 moves ahead",
                subline = "Fork timelines in Time Machine, invert plans or run 4-Mind Debate",
                accent = sem.ochreInk,
                starters = listOf(
                    WelcomeStarterSpec("4-Mind Debate", "Launch 4-Mind Debate on a big choice", AuraIcons.SparkTools, "lab:PANTHEON"),
                    WelcomeStarterSpec("Time Machine", "Fork 3 alternate timelines of a past move", AuraIcons.Control, "lab:TIME_MACHINE"),
                    WelcomeStarterSpec("Chaos Lab", "Invert your goal & shock-test weak points", AuraIcons.Shield, "lab:CHAOS_LAB"),
                    WelcomeStarterSpec("Compare Card", "Compare freelancing vs full-time job with a verdict card", AuraIcons.Globe)
                )
            ),
            WelcomeScene(
                id = "radar_safety",
                tag = "RADAR",
                headline = "Spot traps before replying",
                subline = "5-axis bluff & manipulation scanner for DMs, emails & contracts",
                accent = sem.terracottaInk,
                starters = listOf(
                    WelcomeStarterSpec("Lie Radar", "Scan a shady DM or pitch on 5 axes", AuraIcons.Shield, "lab:MANIPULATION_RADAR"),
                    WelcomeStarterSpec("Bias Mirror", "Audit my belief for hidden blind spots", AuraIcons.SparkTools, "lab:BIAS_MIRROR"),
                    WelcomeStarterSpec("Shield X-Ray", "Inspect permissions, PII & dark patterns", AuraIcons.Control, "shield"),
                    WelcomeStarterSpec("Contract Check", "Show a checklist of red flags before signing a freelance contract", AuraIcons.Globe)
                )
            ),
            WelcomeScene(
                id = "build_ship",
                tag = "BUILD",
                headline = "Let's build something sharp",
                subline = "Ship clean code files, slide decks & PDF reports up to 100 MB",
                accent = primary,
                starters = listOf(
                    WelcomeStarterSpec("Python Script", "Create a clean Python script that summarizes CSV stats and save it", AuraIcons.SparkTools),
                    WelcomeStarterSpec("10-Slide PPTX", "Create a 10-slide presentation on The Future of AI Agents with KPIs and a chart", AuraIcons.Globe),
                    WelcomeStarterSpec("UI Control", "Automate steps across apps safely", AuraIcons.Control, "vision"),
                    WelcomeStarterSpec("Progress Bars", "Show an animated progress tracker for learning Android + AI in 30 days", AuraIcons.Shield)
                )
            )
        )
    }
}

@Composable
fun DynamicWelcomeHeroHeader(
    scenes: List<WelcomeScene>,
    sceneIndex: Int,
    greetingText: String,
    zeroKnowledgeEnabled: Boolean,
    onNextScene: () -> Unit,
    onShowAbout: () -> Unit,
    onOpenShield: () -> Unit,
    onOpenWhatsSpecial: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val safeIndex = sceneIndex.coerceIn(0, scenes.lastIndex)
    val scene = scenes[safeIndex]

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SkyAuraOrb(
            size = 86.dp,
            accentOverride = scene.accent,
            onClick = onShowAbout,
            modifier = Modifier.testTag("hero_about_logo")
        )

        // Greeting + live rotating scene switcher pill
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = greetingText,
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onNextScene)
                    .testTag("welcome_scene_shuffle_chip"),
                shape = RoundedCornerShape(50),
                color = scene.accent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, scene.accent.copy(alpha = 0.28f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${scene.tag} · ${safeIndex + 1}/${scenes.size}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = scene.accent
                    )
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Next welcome screen",
                        tint = scene.accent,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        // Animated rotating headline & subline
        AnimatedContent(
            targetState = scene,
            transitionSpec = {
                (fadeIn(tween(360, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(360, easing = FastOutSlowInEasing)) { it / 4 }) togetherWith
                    (fadeOut(tween(240)) +
                        slideOutVertically(tween(240)) { -it / 5 }) using
                    SizeTransform(clip = false)
            },
            label = "welcome_hero_copy"
        ) { current ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 10.dp)
            ) {
                Text(
                    text = current.headline,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 27.sp,
                        lineHeight = 33.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.6).sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("welcome_scene_headline")
                )
                Text(
                    text = current.subline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Animated dot indicators
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            scenes.forEachIndexed { idx, s ->
                val active = idx == safeIndex
                val dotW by animateDpAsState(
                    targetValue = if (active) 18.dp else 5.dp,
                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                    label = "scene_dot_w"
                )
                Box(
                    modifier = Modifier
                        .height(5.dp)
                        .width(dotW)
                        .clip(CircleShape)
                        .background(if (active) s.accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                )
            }
        }

        Spacer(Modifier.height(2.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenShield)
                    .testTag("hero_shield_status_chip"),
                shape = RoundedCornerShape(50),
                color = if (zeroKnowledgeEnabled) sem.sageWash.copy(alpha = 0.72f) else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = AuraIcons.Shield,
                        contentDescription = null,
                        tint = if (zeroKnowledgeEnabled) sem.sageInk else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (zeroKnowledgeEnabled) "Shield active" else "Shield paused",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (zeroKnowledgeEnabled) sem.sageInk else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenWhatsSpecial)
                    .testTag("hero_whats_special_chip"),
                shape = RoundedCornerShape(50),
                color = scene.accent.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = scene.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "What's Special",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scene.accent
                    )
                }
            }
        }
    }
}

@Composable
fun DynamicWelcomeStarterGrid(
    scene: WelcomeScene,
    webSearchEnabled: Boolean,
    onToggleWebSearch: () -> Unit,
    onOpenVision: () -> Unit,
    onOpenShield: () -> Unit,
    onOpenLabSection: (LabSection) -> Unit,
    onSendPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    AnimatedContent(
        targetState = scene,
        transitionSpec = {
            fadeIn(tween(340, easing = FastOutSlowInEasing)) togetherWith
                fadeOut(tween(220))
        },
        label = "welcome_starter_grid",
        modifier = modifier.widthIn(max = 520.dp)
    ) { active ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            active.starters.chunked(2).forEachIndexed { rowIdx, pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEachIndexed { colIdx, item ->
                        val idx = rowIdx * 2 + colIdx
                        val badgeTint = when (idx) {
                            0 -> active.accent
                            1 -> sem.ochreInk
                            2 -> sem.accentCyan
                            else -> sem.sageInk
                        }
                        SkyGlassCard(
                            cornerRadius = 22.dp,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable {
                                    when {
                                        item.actionKey == "vision" -> onOpenVision()
                                        item.actionKey == "shield" -> onOpenShield()
                                        item.actionKey.startsWith("lab:") -> {
                                            val labName = item.actionKey.removePrefix("lab:")
                                            val section = LabSection.entries.firstOrNull { it.name == labName }
                                            if (section != null) onOpenLabSection(section)
                                            else onSendPrompt(item.prompt)
                                        }
                                        else -> {
                                            if (item.actionKey == "web" && !webSearchEnabled) {
                                                onToggleWebSearch()
                                            }
                                            onSendPrompt(item.prompt)
                                        }
                                    }
                                }
                                .heightIn(min = 114.dp)
                                .testTag("chat_starter_$idx")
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
                                    AuraIconBadge(
                                        icon = item.icon,
                                        tint = badgeTint,
                                        size = 36.dp,
                                        iconSize = 18.dp,
                                        cornerRadius = 11.dp
                                    )
                                    Icon(
                                        imageVector = AuraIcons.ArrowUpRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.prompt,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
