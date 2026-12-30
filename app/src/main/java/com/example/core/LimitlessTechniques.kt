package com.example.core

import com.example.ui.AuraTab
import com.example.ui.screens.LabSection

/**
 * Navigation target for each Limitless technique's "Open Engine" action.
 * Every destination maps to a real, working Aura screen or Lab section.
 */
sealed class LimitlessDestination {
    data class Tab(val tab: AuraTab) : LimitlessDestination()
    data class Lab(val section: LabSection) : LimitlessDestination()
    data object OpenUiControl : LimitlessDestination()
}

/**
 * The 8 Gojo Satoru-inspired real Aura techniques.
 * Every technique orchestrates genuine existing Aura engines with zero mock behavior.
 */
enum class LimitlessTechnique(
    val skillId: String,
    val title: String,
    val shortTitle: String,
    val japaneseTag: String,
    val tagline: String,
    val engineSummary: String,
    val starterPrompt: String,
    val destination: LimitlessDestination,
    val destinationLabel: String
) {
    INFINITY(
        skillId = "aura-infinity",
        title = "Aura Infinity",
        shortTitle = "Infinity",
        japaneseTag = "MUGEN · BARRIER",
        tagline = "Stop sensitive data at the barrier before it ever leaves your phone.",
        engineSummary = "PII Shield · Egress Firewall · Air-Gap · Vault",
        starterPrompt = "Use the 'aura-infinity' skill to run a privacy barrier, egress audit, and PII protection check on: ",
        destination = LimitlessDestination.Lab(LabSection.FIREWALL),
        destinationLabel = "Open Firewall"
    ),
    SIX_EYES(
        skillId = "aura-six-eyes",
        title = "Aura Six Eyes",
        shortTitle = "Six Eyes",
        japaneseTag = "RIKUGAN · VISION",
        tagline = "Atomic inspection of files, live screens, hidden clauses, and number drift.",
        engineSummary = "Screen Vision · Forensics · X-Ray · Diff",
        starterPrompt = "Use the 'aura-six-eyes' skill to deeply inspect, verify metadata, and catch hidden issues or numeric drift in: ",
        destination = LimitlessDestination.Lab(LabSection.DIFF),
        destinationLabel = "Open Diff"
    ),
    DOMAIN(
        skillId = "aura-domain",
        title = "Aura Domain",
        shortTitle = "Domain",
        japaneseTag = "INFINITE VOID",
        tagline = "Full-spectrum deep research rendered into structured visual briefings.",
        engineSummary = "Multi-Agent Swarm · Unlimited Search · Charts",
        starterPrompt = "Use the 'aura-domain' skill for unlimited deep research with charts, UI tiles, and comparison tables on: ",
        destination = LimitlessDestination.Lab(LabSection.SWARM),
        destinationLabel = "Open Swarm"
    ),
    BLUE(
        skillId = "aura-blue",
        title = "Aura Blue",
        shortTitle = "Blue",
        japaneseTag = "AO · ATTRACT",
        tagline = "Pull real emails, docs, repos, calendar items, and live web facts into one context.",
        engineSummary = "Connectors · Deep Web · Personal Doc RAG",
        starterPrompt = "Use the 'aura-blue' skill to pull and consolidate real data from my connectors, workspace docs, and web for: ",
        destination = LimitlessDestination.Tab(AuraTab.CONNECTORS),
        destinationLabel = "Open Connectors"
    ),
    RED(
        skillId = "aura-red",
        title = "Aura Red",
        shortTitle = "Red",
        japaneseTag = "AKA · REPULSE",
        tagline = "Flag dark patterns, enforce zero-trust rules, block risky egress, and draft pushback.",
        engineSummary = "Guard Rules · Fine-Print X-Ray · Pushback",
        starterPrompt = "Use the 'aura-red' skill to flag risky clauses, dark patterns, or draft a sharp pushback response for: ",
        destination = LimitlessDestination.Tab(AuraTab.SHIELD),
        destinationLabel = "Open Shield"
    ),
    HOLLOW_PURPLE(
        skillId = "aura-hollow-purple",
        title = "Hollow Purple",
        shortTitle = "Purple",
        japaneseTag = "MURASAKI · FUSE",
        tagline = "Fuse Blue gathering + Red filtering into real PDF, PPTX, DOCX, or CSV exports.",
        engineSummary = "PDF/PPTX/DOCX Export · Thread Export · CLI",
        starterPrompt = "Use the 'aura-hollow-purple' skill to gather, critique, and export a real downloadable report/deck (PDF/PPTX/DOCX) for: ",
        destination = LimitlessDestination.Lab(LabSection.EXPORT),
        destinationLabel = "Open Export"
    ),
    RCT(
        skillId = "aura-rct",
        title = "Aura RCT",
        shortTitle = "RCT",
        japaneseTag = "SELF-HEAL",
        tagline = "Diagnose failures, repair offline rules, check regressions, and recover cleanly.",
        engineSummary = "Offline Optimizer · Undo Rollback · Diff",
        starterPrompt = "Use the 'aura-rct' skill to diagnose root cause, verify consistency, and repair: ",
        destination = LimitlessDestination.Lab(LabSection.OFFLINE),
        destinationLabel = "Open Offline AI"
    ),
    WARP(
        skillId = "aura-warp",
        title = "Aura Warp",
        shortTitle = "Warp",
        japaneseTag = "SHUNKAN · MOVE",
        tagline = "Unlimited dynamic UI control steps, instant shortcuts, app launches, and timers.",
        engineSummary = "Dynamic UI Control · App Launcher · Timers",
        starterPrompt = "Use the 'aura-warp' skill to navigate apps, control UI, or execute instant device actions for: ",
        destination = LimitlessDestination.OpenUiControl,
        destinationLabel = "Open UI Control"
    );

    companion object {
        val signatureTrio: List<LimitlessTechnique> = listOf(INFINITY, DOMAIN, HOLLOW_PURPLE)

        fun fromSkillId(id: String): LimitlessTechnique? {
            val clean = id.trim().lowercase()
            return entries.firstOrNull { it.skillId == clean }
        }

        /**
         * Detect explicit user intent to cast a Gojo technique from a chat prompt.
         */
        fun detectFromText(raw: String): LimitlessTechnique? {
            val text = raw.trim().lowercase()
            if (text.isBlank()) return null
            return when {
                text.contains("aura-hollow-purple") || text.contains("hollow purple") || text.contains("murasaki") -> HOLLOW_PURPLE
                text.contains("aura-domain") || text.contains("aura domain") || text.contains("domain expansion") || text.contains("infinite void") -> DOMAIN
                text.contains("aura-infinity") || text.contains("aura infinity") || text.contains("limitless barrier") || text.contains("mugen") -> INFINITY
                text.contains("aura-six-eyes") || text.contains("six eyes") || text.contains("rikugan") -> SIX_EYES
                text.contains("aura-rct") || text.contains("reverse cursed") -> RCT
                text.contains("aura-blue") || Regex("\\baura\\s+blue\\b").containsMatchIn(text) -> BLUE
                text.contains("aura-red") || Regex("\\baura\\s+red\\b").containsMatchIn(text) -> RED
                text.contains("aura-warp") || Regex("\\baura\\s+warp\\b").containsMatchIn(text) -> WARP
                else -> null
            }
        }
    }
}
