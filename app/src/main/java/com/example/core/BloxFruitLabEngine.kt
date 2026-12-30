package com.example.core

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

enum class FruitRarity(val label: String) {
    MYTHICAL("MYTHICAL"),
    LEGENDARY("LEGENDARY"),
    RARE("RARE")
}

data class BloxFruitSpec(
    val id: String,
    val name: String,
    val rarity: FruitRarity,
    val element: String,
    val emoji: String,
    val roleSummary: String,
    val promptPower: String,
    val colorKey: String, // crimson | violet | cyan | amber | sage | orange
    val defaultPrompt: String
)

data class FruitMove(
    val key: String, // Z, X, C, V, F
    val name: String,
    val action: String,
    val impactPct: Int // 0..100
)

data class BloxFruitCastReport(
    val primaryFruit: BloxFruitSpec,
    val fusedFruit: BloxFruitSpec? = null,
    val userInput: String,
    val awakenedTitle: String,
    val masteryScore: Int, // 0..600 (classic Blox Fruits max mastery!)
    val synergyPct: Int, // 0..100
    val statPower: Int,
    val statSpeed: Int,
    val statPrecision: Int,
    val statClarity: Int,
    val moves: List<FruitMove>,
    val passiveBuff: String,
    val cooldownWarning: String,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        val header = if (fusedFruit != null) {
            "${primaryFruit.emoji} ${primaryFruit.name} × ${fusedFruit.emoji} ${fusedFruit.name} Fusion"
        } else {
            "${primaryFruit.emoji} ${primaryFruit.name} Fruit (${primaryFruit.rarity.label})"
        }
        appendLine("## $header — $awakenedTitle")
        appendLine("**Mastery:** $masteryScore/600 · **Synergy:** $synergyPct% · **Stats:** PWR $statPower · SPD $statSpeed · PRC $statPrecision · CLR $statClarity")
        appendLine()
        appendLine("### Awakened Moveset")
        moves.forEach { m ->
            appendLine("- **[${m.key}] ${m.name}** (${m.impactPct}% impact): ${m.action}")
        }
        appendLine()
        appendLine("- **Passive Buff:** $passiveBuff")
        appendLine("- **Cooldown / Watch Out:** $cooldownWarning")
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        val combo = fusedFruit?.let { "${primaryFruit.name}+${it.name}" } ?: primaryFruit.name
        appendLine("FRUIT: $combo | MASTERY: $masteryScore/600 | SYNERGY: $synergyPct%")
        appendLine("TITLE: $awakenedTitle")
        moves.take(4).forEach { appendLine("[${it.key}] ${it.name}: ${it.action.take(100)}") }
        appendLine("PASSIVE: ${passiveBuff.take(120)}")
    }.trim()
}

object BloxFruitCatalog {
    val fruits: List<BloxFruitSpec> = listOf(
        BloxFruitSpec(
            id = "kitsune",
            name = "Kitsune",
            rarity = FruitRarity.MYTHICAL,
            element = "Blue Fire · Speed",
            emoji = "🦊",
            roleSummary = "Rapid chained 3-step execution combos",
            promptPower = "Chain lightning-fast sequenced steps (Dash → Multi-Strike → Finisher) to finish tasks 3x faster with zero wasted friction.",
            colorKey = "cyan",
            defaultPrompt = "Finish my entire Android feature + test + launch checklist today"
        ),
        BloxFruitSpec(
            id = "dragon",
            name = "Dragon",
            rarity = FruitRarity.MYTHICAL,
            element = "Sovereign Flame",
            emoji = "🐉",
            roleSummary = "God-tier grand roadmap & full transformation",
            promptPower = "Zoom out to full aerial transformation: convert a small idea into a dominant long-term roadmap with milestones and defense layers.",
            colorKey = "crimson",
            defaultPrompt = "Turn my student AI app into a 100k-user product in 6 months"
        ),
        BloxFruitSpec(
            id = "leopard",
            name = "Leopard",
            rarity = FruitRarity.MYTHICAL,
            element = "Apex Blitz",
            emoji = "🐆",
            roleSummary = "Punchy hooks, sharp replies & viral copy",
            promptPower = "Deliver ultra-sharp, ruthless, zero-fluff copywriting, hooks, pitches, or comebacks built for instant attention.",
            colorKey = "amber",
            defaultPrompt = "Write a viral 45-second YouTube Shorts script showcasing my AI app"
        ),
        BloxFruitSpec(
            id = "dough",
            name = "Dough",
            rarity = FruitRarity.MYTHICAL,
            element = "Awakened Mold",
            emoji = "🍩",
            roleSummary = "Molds messy ideas into polished shippable specs",
            promptPower = "Take raw, messy requirements and shape them into clean, tightly interlocked UI/code/feature specs ready to build immediately.",
            colorKey = "violet",
            defaultPrompt = "Turn my rough notes into a clean app screen spec and data model"
        ),
        BloxFruitSpec(
            id = "control",
            name = "Control",
            rarity = FruitRarity.MYTHICAL,
            element = "Tactical Room",
            emoji = "🔵",
            roleSummary = "Architects clean boundaries, rules & structure",
            promptPower = "Define a strict tactical 'Room' — clear architecture, folder layout, rules, constraints, and separation of concerns so nothing breaks.",
            colorKey = "cyan",
            defaultPrompt = "Design the cleanest folder & architecture layout for a chat + AI app"
        ),
        BloxFruitSpec(
            id = "venom",
            name = "Venom",
            rarity = FruitRarity.MYTHICAL,
            element = "Deep Audit",
            emoji = "☠️",
            roleSummary = "Finds toxic bugs, leaks & hidden edge cases",
            promptPower = "Act like a relentless vulnerability & bug hunter: spread across the code/plan and expose hidden leaks, crashes, scams, or silent flaws.",
            colorKey = "violet",
            defaultPrompt = "Audit my app launch plan for hidden security or quota bugs"
        ),
        BloxFruitSpec(
            id = "portal",
            name = "Portal",
            rarity = FruitRarity.LEGENDARY,
            element = "Warp Shortcut",
            emoji = "🌀",
            roleSummary = "Finds hidden 80/20 shortcuts to skip grind",
            promptPower = "Open dimensional shortcuts: reveal the smartest legal 80/20 bypasses, tools, templates, or leverage points that save weeks of grind.",
            colorKey = "cyan",
            defaultPrompt = "Fastest zero-budget shortcut to get my first 500 real app users"
        ),
        BloxFruitSpec(
            id = "buddha",
            name = "Buddha",
            rarity = FruitRarity.LEGENDARY,
            element = "Giant Clarity",
            emoji = "🧘",
            roleSummary = "Shrinks huge scary topics into easy big blocks",
            promptPower = "Transform into giant mode and make massive intimidating topics (syllabus, codebases, books) feel ridiculously easy to hit and master.",
            colorKey = "amber",
            defaultPrompt = "Simplify Quantum Mechanics & Newton's Laws so I remember forever"
        ),
        BloxFruitSpec(
            id = "rumble",
            name = "Rumble",
            rarity = FruitRarity.LEGENDARY,
            element = "Storm Brainstorm",
            emoji = "⚡",
            roleSummary = "Electric unconventional ideas & angle storms",
            promptPower = "Strike a stuck problem with shocking, unconventional, high-leverage ideas nobody in the room thought of yet.",
            colorKey = "amber",
            defaultPrompt = "Give shocking features that big AI apps haven't built on Android yet"
        ),
        BloxFruitSpec(
            id = "phoenix",
            name = "Phoenix",
            rarity = FruitRarity.LEGENDARY,
            element = "Blue-Flame Reset",
            emoji = "🔥",
            roleSummary = "Recovery coach for comebacks after setbacks",
            promptPower = "Self-healing comeback strategy: diagnose what hurt, salvage every lesson, and rebuild stronger with calm blue-flame momentum.",
            colorKey = "sage",
            defaultPrompt = "I got stuck after an exam setback — build my 14-day comeback plan"
        ),
        BloxFruitSpec(
            id = "light",
            name = "Light",
            rarity = FruitRarity.RARE,
            element = "Flash Learning",
            emoji = "✨",
            roleSummary = "5-minute TL;DR + instant exam memory hooks",
            promptPower = "Operate at light speed: compress concepts into instant TL;DR bullets, vivid mnemonics, and rapid-fire recall questions.",
            colorKey = "sage",
            defaultPrompt = "Teach me Kotlin Coroutines & StateFlow in 5 minutes with hooks"
        ),
        BloxFruitSpec(
            id = "magma",
            name = "Magma",
            rarity = FruitRarity.RARE,
            element = "Deep-Work Burn",
            emoji = "🌋",
            roleSummary = "Max-damage 90-minute focus & execution sprint",
            promptPower = "Eliminate every distraction and forge an intense, high-output 90-minute deep-work session with ruthless priority order.",
            colorKey = "orange",
            defaultPrompt = "Plan one high-output 90-minute coding sprint to ship my next update"
        )
    )

    fun findById(id: String): BloxFruitSpec? =
        fruits.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) || it.name.equals(id.trim(), ignoreCase = true) }
}

class BloxFruitLabEngine {
    companion object {
        private const val TAG = "BloxFruitLab"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }

    private fun buildModel(level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.35f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "You are Aura's Blox Fruits–Inspired Power Lab Engine running on Google Gemini 3.5 Flash-Lite. " +
                        "Convert each fruit's combat archetype into genuinely practical, hyper-sharp real-world productivity, " +
                        "coding, learning, strategy, or creativity moves (never childish fluff — real usable plans with cool game flavor!). " +
                        "Match the user's language (English, Hindi, or Hinglish). Respond ONLY with valid strict JSON."
                )
            }
        )

    private val primaryModel by lazy { buildModel(ThinkingLevel.LOW) }
    private val fallbackModel by lazy { buildModel(ThinkingLevel.MINIMAL) }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val m = e.message.orEmpty().lowercase()
            if ("app check" in m || NON_TRANSIENT_REGEX.containsMatchIn(m)) return false
            return TRANSIENT_REGEX.containsMatchIn(m) || TRANSIENT_PHRASES.any { it in m }
        }
        return false
    }

    private suspend fun callJson(prompt: String): JSONObject {
        val raw = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val sb = StringBuilder()
                primaryModel.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                sb.toString().trim()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary LOW timed out; failing over to MINIMAL", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val sb = StringBuilder()
                fallbackModel.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                sb.toString().trim()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(TAG, "Primary transient failure; failing over to MINIMAL", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val sb = StringBuilder()
                fallbackModel.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                sb.toString().trim()
            }
        }
        val cleaned = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val s = cleaned.indexOf('{')
        val e = cleaned.lastIndexOf('}')
        val slice = if (s >= 0 && e > s) cleaned.substring(s, e + 1) else cleaned
        return JSONObject(slice)
    }

    suspend fun castFruit(
        primary: BloxFruitSpec,
        fused: BloxFruitSpec?,
        userInput: String
    ): Result<BloxFruitCastReport> = try {
        val t0 = System.currentTimeMillis()
        val fusionBlock = if (fused != null) {
            """
            FUSED SECOND FRUIT: ${fused.name} (${fused.rarity.label} · ${fused.element})
            Second Fruit Power: ${fused.promptPower}
            Combine BOTH fruits into one deadly synergistic combo moveset!
            """.trimIndent()
        } else {
            "Single Fruit Mode (Awakened Form)."
        }

        val prompt = """
            Cast this Blox Fruits–inspired real-world power on the user's goal/problem:
            PRIMARY FRUIT: ${primary.name} (${primary.rarity.label} · ${primary.element})
            Primary Fruit Power: ${primary.promptPower}
            $fusionBlock

            USER GOAL / INPUT:
            \"\"\"${userInput.take(4000)}\"\"\"

            Return STRICT JSON:
            {
              "awakened_title": "Epic short combo/awakened title (3-5 words)",
              "mastery_score": 320-600 integer (how well this fruit fits the user's goal),
              "synergy_pct": 55-99 integer,
              "stat_power": 50-100,
              "stat_speed": 50-100,
              "stat_precision": 50-100,
              "stat_clarity": 50-100,
              "moves": [
                {"key":"Z","name":"Cool move name (2-3 words)","action":"Concrete actionable step tailored specifically to the user's goal (1-2 sentences)","impact_pct":60-99},
                {"key":"X","name":"...","action":"...","impact_pct":60-99},
                {"key":"C","name":"...","action":"...","impact_pct":60-99},
                {"key":"V","name":"Finisher move","action":"...","impact_pct":70-100}
              ],
              "passive_buff": "One clever ongoing real-world cheat code / habit rule (1 sentence)",
              "cooldown_warning": "One trap or mistake that drains momentum (1 sentence)"
            }
            Keep moves genuinely useful and concrete — not pure roleplay!
        """.trimIndent()

        val j = callJson(prompt)
        val moves = buildList {
            val arr = j.optJSONArray("moves") ?: JSONArray()
            val fallbackKeys = listOf("Z", "X", "C", "V", "F")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    FruitMove(
                        key = o.optString("key", fallbackKeys.getOrElse(i) { "M" }).uppercase().take(2),
                        name = o.optString("name", "Move ${i + 1}"),
                        action = o.optString("action", ""),
                        impactPct = o.optInt("impact_pct", 80).coerceIn(0, 100)
                    )
                )
            }
        }
        Result.success(
            BloxFruitCastReport(
                primaryFruit = primary,
                fusedFruit = fused,
                userInput = userInput.trim(),
                awakenedTitle = j.optString("awakened_title", "Awakened ${primary.name}"),
                masteryScore = j.optInt("mastery_score", 480).coerceIn(0, 600),
                synergyPct = j.optInt("synergy_pct", 86).coerceIn(0, 100),
                statPower = j.optInt("stat_power", 82).coerceIn(0, 100),
                statSpeed = j.optInt("stat_speed", 78).coerceIn(0, 100),
                statPrecision = j.optInt("stat_precision", 80).coerceIn(0, 100),
                statClarity = j.optInt("stat_clarity", 84).coerceIn(0, 100),
                moves = moves,
                passiveBuff = j.optString("passive_buff", ""),
                cooldownWarning = j.optString("cooldown_warning", ""),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Blox Fruit cast failed", e)
        Result.failure(e)
    }
}
