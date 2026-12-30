package com.example.core

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

// ---------------------------------------------------------------------------
// 1. STEELMAN & BIAS MIRROR — Epistemic Humility + Bias Linter + Steelmanning
// ---------------------------------------------------------------------------

data class DetectedBias(
    val name: String,
    val severityPct: Int, // 0..100
    val triggerPhrase: String,
    val whyItWarps: String
)

data class BiasMirrorReport(
    val statement: String,
    val confidenceLow: Int,
    val confidenceHigh: Int,
    val biasLoadPct: Int,
    val biases: List<DetectedBias>,
    val steelmanTitle: String,
    val steelmanArgument: String,
    val steelmanPoints: List<String>,
    val activeUnknowns: List<String>,
    val falsificationTest: String,
    val calibratedTake: String,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## Steelman & Bias Mirror")
        appendLine("**Calibrated Confidence Band:** $confidenceLow% – $confidenceHigh% · **Bias Load:** $biasLoadPct/100")
        if (biases.isNotEmpty()) {
            appendLine()
            appendLine("### Cognitive Biases Detected")
            biases.forEach { b ->
                appendLine("- **${b.name} (${b.severityPct}%):** ${b.whyItWarps} (*\"${b.triggerPhrase}\"*)")
            }
        }
        appendLine()
        appendLine("### Bulletproof Steelman Against You: $steelmanTitle")
        appendLine(steelmanArgument)
        steelmanPoints.forEach { appendLine("- $it") }
        if (activeUnknowns.isNotEmpty()) {
            appendLine()
            appendLine("### What You Don't Know Yet (Active Ignorance)")
            activeUnknowns.forEach { appendLine("- $it") }
        }
        if (falsificationTest.isNotBlank()) {
            appendLine()
            appendLine("### What Would Prove You Wrong")
            appendLine(falsificationTest)
        }
        if (calibratedTake.isNotBlank()) {
            appendLine()
            appendLine("### Calibrated Take")
            appendLine(calibratedTake)
        }
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        appendLine("CONFIDENCE_BAND: $confidenceLow-$confidenceHigh% | BIAS_LOAD: $biasLoadPct/100")
        biases.forEach { appendLine("BIAS | ${it.name} (${it.severityPct}%) | ${it.whyItWarps.take(120)}") }
        appendLine("STEELMAN: $steelmanTitle — ${steelmanArgument.take(260)}")
        if (falsificationTest.isNotBlank()) appendLine("FALSIFY: ${falsificationTest.take(200)}")
        if (calibratedTake.isNotBlank()) appendLine("CALIBRATED: ${calibratedTake.take(200)}")
    }.trim()
}

// ---------------------------------------------------------------------------
// 2. BUTTERFLY EFFECT SIMULATOR — Multi-Horizon Second/Third-Order Ripples
// ---------------------------------------------------------------------------

data class ButterflyWave(
    val order: Int, // 1, 2, 3
    val horizon: String,
    val title: String,
    val effect: String,
    val sentiment: String, // POSITIVE | MIXED | RISK
    val magnitudePct: Int // 0..100
)

data class ButterflyReport(
    val action: String,
    val domain: String,
    val resilienceScore: Int, // 0..100
    val headline: String,
    val waves: List<ButterflyWave>,
    val unintendedEffects: List<String>,
    val goodhartTrap: String,
    val antiFragilePivot: String,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## Butterfly Effect Simulator ($domain)")
        appendLine("**Resilience Score:** $resilienceScore/100")
        appendLine("**Headline:** $headline")
        appendLine()
        waves.forEach { w ->
            appendLine("### Order ${w.order} · ${w.horizon} — ${w.title} [${w.sentiment} · ${w.magnitudePct}%]")
            appendLine(w.effect)
            appendLine()
        }
        if (unintendedEffects.isNotEmpty()) {
            appendLine("### Unintended Ripple Surprises")
            unintendedEffects.forEach { appendLine("- $it") }
        }
        if (goodhartTrap.isNotBlank()) {
            appendLine()
            appendLine("### Goodhart's Law Trap")
            appendLine(goodhartTrap)
        }
        if (antiFragilePivot.isNotBlank()) {
            appendLine()
            appendLine("### Anti-Fragile Pivot")
            appendLine(antiFragilePivot)
        }
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        appendLine("RESILIENCE: $resilienceScore/100 ($domain) | ${headline.take(160)}")
        waves.forEach { appendLine("ORDER ${it.order} (${it.horizon}) | ${it.sentiment} ${it.magnitudePct}% | ${it.title}: ${it.effect.take(150)}") }
        if (goodhartTrap.isNotBlank()) appendLine("GOODHART: ${goodhartTrap.take(180)}")
        if (antiFragilePivot.isNotBlank()) appendLine("PIVOT: ${antiFragilePivot.take(180)}")
    }.trim()
}

// ---------------------------------------------------------------------------
// 3. GAME-THEORY & INCENTIVE MATRIX — Hidden Motives + Nash Equilibrium
// ---------------------------------------------------------------------------

data class GamePlayer(
    val name: String,
    val publicClaim: String,
    val hiddenIncentive: String,
    val leverageScore: Int, // 0..100
    val bluffWarning: String
)

data class PayoffCell(
    val label: String, // e.g. "You Cooperate / They Cooperate"
    val youScore: Int, // -10..+10
    val themScore: Int, // -10..+10
    val note: String,
    val isNash: Boolean
)

data class GameTheoryReport(
    val scenario: String,
    val equilibriumLabel: String,
    val leverageOwner: String,
    val players: List<GamePlayer>,
    val matrixCells: List<PayoffCell>,
    val dominantStrategy: String,
    val avoidTrap: String,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## Game-Theory & Incentive Matrix")
        appendLine("**Likely Nash Equilibrium:** $equilibriumLabel · **Leverage:** $leverageOwner")
        appendLine()
        appendLine("### Players: What They Say vs Actually Want")
        players.forEach { p ->
            appendLine("- **${p.name}** (leverage ${p.leverageScore}%)")
            appendLine("  - *Says:* ${p.publicClaim}")
            appendLine("  - *Real incentive:* ${p.hiddenIncentive}")
            if (p.bluffWarning.isNotBlank()) appendLine("  - *Bluff/risk:* ${p.bluffWarning}")
        }
        if (matrixCells.isNotEmpty()) {
            appendLine()
            appendLine("### 2×2 Payoff Matrix")
            matrixCells.forEach { c ->
                val tag = if (c.isNash) " **[NASH]**" else ""
                appendLine("- **${c.label}**$tag — You: ${signed(c.youScore)}, Them: ${signed(c.themScore)} · ${c.note}")
            }
        }
        appendLine()
        appendLine("### Dominant Strategy Move")
        appendLine(dominantStrategy)
        if (avoidTrap.isNotBlank()) {
            appendLine()
            appendLine("### Trap to Avoid")
            appendLine(avoidTrap)
        }
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        appendLine("NASH: $equilibriumLabel | LEVERAGE: $leverageOwner")
        players.forEach { appendLine("PLAYER | ${it.name} (${it.leverageScore}%) | Wants: ${it.hiddenIncentive.take(120)}") }
        appendLine("DOMINANT: ${dominantStrategy.take(240)}")
        if (avoidTrap.isNotBlank()) appendLine("AVOID: ${avoidTrap.take(160)}")
    }.trim()

    private fun signed(n: Int): String = if (n > 0) "+$n" else "$n"
}

// ---------------------------------------------------------------------------
// Engine Implementation (Gemini 3.5 Flash-Lite via Firebase AI Logic)
// ---------------------------------------------------------------------------

class RadicalCognitionEngine {
    companion object {
        private const val TAG = "RadicalCognition"
        private const val TIMEOUT_MS = 45_000L
    }

    private val model: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.28f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            },
            systemInstruction = content {
                text(
                    "You are Aura's Radical Cognition Engine on Google Gemini 3.5 Flash-Lite. " +
                        "Anti-sycophancy mandate: NEVER flatter the user. Expose hidden incentives, cognitive biases, " +
                        "strongest counter-arguments, second/third-order ripple effects, and epistemic uncertainty. " +
                        "Respond ONLY with valid strict JSON matching the requested schema."
                )
            }
        )
    }

    private suspend fun callJson(prompt: String): JSONObject {
        val raw = withTimeout(TIMEOUT_MS) {
            model.generateContent(prompt).text.orEmpty().trim()
        }
        val cleaned = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val s = cleaned.indexOf('{')
        val e = cleaned.lastIndexOf('}')
        val slice = if (s >= 0 && e > s) cleaned.substring(s, e + 1) else cleaned
        return JSONObject(slice)
    }

    suspend fun runBiasMirror(statement: String): Result<BiasMirrorReport> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Run an **Epistemic Humility + Cognitive Bias Linter + Automated Steelman** audit.
            Match the user's language (English, Hindi, or Hinglish).
            User's belief, plan, or argument:
            \"\"\"${statement.take(5000)}\"\"\"

            Return STRICT JSON:
            {
              "confidence_low": 35,
              "confidence_high": 65,
              "bias_load_pct": 62,
              "biases": [
                {
                  "name": "e.g. Confirmation Bias",
                  "severity_pct": 74,
                  "trigger_phrase": "short phrase from or describing user's claim",
                  "why_it_warps": "crisp 1-sentence explanation"
                }
              ],
              "steelman_title": "Short sharp title for the strongest opposing thesis",
              "steelman_argument": "2-3 sentences presenting the absolute smartest, fairest argument AGAINST the user",
              "steelman_points": ["3 concrete evidence-backed opposing points"],
              "active_unknowns": ["2-4 crucial facts the user DOES NOT know yet"],
              "falsification_test": "One concrete observation/test that would prove the user wrong",
              "calibrated_take": "Balanced 2-sentence epistemic verdict respecting uncertainty"
            }
        """.trimIndent()

        val obj = callJson(prompt)
        val bArr = obj.optJSONArray("biases") ?: JSONArray()
        val biases = buildList {
            for (i in 0 until bArr.length().coerceAtMost(5)) {
                val b = bArr.optJSONObject(i) ?: continue
                add(
                    DetectedBias(
                        name = b.optString("name", "Heuristic Bias").trim(),
                        severityPct = b.optInt("severity_pct", 55).coerceIn(5, 100),
                        triggerPhrase = b.optString("trigger_phrase").trim().take(80),
                        whyItWarps = b.optString("why_it_warps").trim()
                    )
                )
            }
        }
        val low = obj.optInt("confidence_low", 35).coerceIn(1, 95)
        val high = obj.optInt("confidence_high", 68).coerceIn(low + 2, 99)
        Result.success(
            BiasMirrorReport(
                statement = statement.trim(),
                confidenceLow = low,
                confidenceHigh = high,
                biasLoadPct = obj.optInt("bias_load_pct", 55).coerceIn(0, 100),
                biases = biases,
                steelmanTitle = obj.optString("steelman_title", "Strongest Counter-Case").trim(),
                steelmanArgument = obj.optString("steelman_argument").trim(),
                steelmanPoints = strList(obj.optJSONArray("steelman_points"), 4),
                activeUnknowns = strList(obj.optJSONArray("active_unknowns"), 4),
                falsificationTest = obj.optString("falsification_test").trim(),
                calibratedTake = obj.optString("calibrated_take").trim(),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "BiasMirror failed", e)
        Result.failure(e)
    }

    suspend fun runButterflySim(action: String, domain: String = "Personal"): Result<ButterflyReport> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Run a **3-Order Multi-Horizon Butterfly Effect Simulation** + Goodhart's Law check.
            Match the user's language (English, Hindi, or Hinglish).
            Domain: $domain
            Proposed action/decision:
            \"\"\"${action.take(5000)}\"\"\"

            Return STRICT JSON with EXACTLY 3 waves (order 1, 2, 3):
            {
              "resilience_score": 58,
              "headline": "1 punchy sentence describing the biggest long-term ripple",
              "waves": [
                {
                  "order": 1,
                  "horizon": "Day 1–30",
                  "title": "Immediate 1st-order effect",
                  "effect": "Concrete immediate reaction & friction (2 sentences max)",
                  "sentiment": "POSITIVE|MIXED|RISK",
                  "magnitude_pct": 55
                },
                {
                  "order": 2,
                  "horizon": "Month 2–6",
                  "title": "2nd-order feedback loop",
                  "effect": "How other people, systems, or habits adapt in response (2 sentences max)",
                  "sentiment": "POSITIVE|MIXED|RISK",
                  "magnitude_pct": 72
                },
                {
                  "order": 3,
                  "horizon": "Year 1–3",
                  "title": "3rd-order butterfly effect",
                  "effect": "Non-obvious macro or identity consequence far downstream (2 sentences max)",
                  "sentiment": "POSITIVE|MIXED|RISK",
                  "magnitude_pct": 85
                }
              ],
              "unintended_effects": ["2-3 surprising ripple side-effects most people miss"],
              "goodhart_trap": "How optimizing the obvious metric here could secretly ruin the real goal",
              "anti_fragile_pivot": "Smart small tweak so volatility/chaos actually works FOR the user"
            }
        """.trimIndent()

        val obj = callJson(prompt)
        val wArr = obj.optJSONArray("waves") ?: JSONArray()
        val waves = buildList {
            for (i in 0 until wArr.length().coerceAtMost(3)) {
                val w = wArr.optJSONObject(i) ?: continue
                val sent = w.optString("sentiment", "MIXED").uppercase().trim()
                add(
                    ButterflyWave(
                        order = w.optInt("order", i + 1).coerceIn(1, 3),
                        horizon = w.optString("horizon", "Horizon ${i + 1}").trim(),
                        title = w.optString("title", "Order ${i + 1} Ripple").trim(),
                        effect = w.optString("effect").trim(),
                        sentiment = if (sent in setOf("POSITIVE", "MIXED", "RISK")) sent else "MIXED",
                        magnitudePct = w.optInt("magnitude_pct", 60).coerceIn(10, 100)
                    )
                )
            }
        }
        Result.success(
            ButterflyReport(
                action = action.trim(),
                domain = domain,
                resilienceScore = obj.optInt("resilience_score", 58).coerceIn(0, 100),
                headline = obj.optString("headline").trim(),
                waves = waves.sortedBy { it.order },
                unintendedEffects = strList(obj.optJSONArray("unintended_effects"), 4),
                goodhartTrap = obj.optString("goodhart_trap").trim(),
                antiFragilePivot = obj.optString("anti_fragile_pivot").trim(),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "ButterflySim failed", e)
        Result.failure(e)
    }

    suspend fun runGameTheoryMatrix(scenario: String): Result<GameTheoryReport> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Run a **Game-Theory & Hidden Incentive Matrix** analysis (Nash Equilibrium, leverage, bluffs).
            Match the user's language (English, Hindi, or Hinglish).
            Real-world scenario (deal, negotiation, conflict, pricing war, office/school/life politics):
            \"\"\"${scenario.take(5000)}\"\"\"

            Return STRICT JSON with 2-4 players and a 4-cell 2x2 payoff matrix:
            {
              "equilibrium_label": "Short name of likely stable outcome",
              "leverage_owner": "Who actually holds stronger walk-away power & why",
              "players": [
                {
                  "name": "Player name / role",
                  "public_claim": "What they say publicly",
                  "hidden_incentive": "What metric/fear/reward they ACTUALLY optimize for",
                  "leverage_score": 68,
                  "bluff_warning": "Likely bluff or hidden constraint"
                }
              ],
              "matrix_cells": [
                {
                  "label": "Cooperate / Cooperate",
                  "you_score": 6,
                  "them_score": 6,
                  "note": "Brief outcome note",
                  "is_nash": false
                }
              ],
              "dominant_strategy": "The single highest-EV move right now regardless of what they bluff",
              "avoid_trap": "The worst naïve move people make in this exact game"
            }
        """.trimIndent()

        val obj = callJson(prompt)
        val pArr = obj.optJSONArray("players") ?: JSONArray()
        val players = buildList {
            for (i in 0 until pArr.length().coerceAtMost(4)) {
                val p = pArr.optJSONObject(i) ?: continue
                add(
                    GamePlayer(
                        name = p.optString("name", "Player ${i + 1}").trim(),
                        publicClaim = p.optString("public_claim").trim(),
                        hiddenIncentive = p.optString("hidden_incentive").trim(),
                        leverageScore = p.optInt("leverage_score", 50).coerceIn(0, 100),
                        bluffWarning = p.optString("bluff_warning").trim()
                    )
                )
            }
        }
        val mArr = obj.optJSONArray("matrix_cells") ?: JSONArray()
        val cells = buildList {
            for (i in 0 until mArr.length().coerceAtMost(4)) {
                val c = mArr.optJSONObject(i) ?: continue
                add(
                    PayoffCell(
                        label = c.optString("label", "Cell ${i + 1}").trim(),
                        youScore = c.optInt("you_score", 0).coerceIn(-10, 10),
                        themScore = c.optInt("them_score", 0).coerceIn(-10, 10),
                        note = c.optString("note").trim(),
                        isNash = c.optBoolean("is_nash", false)
                    )
                )
            }
        }
        Result.success(
            GameTheoryReport(
                scenario = scenario.trim(),
                equilibriumLabel = obj.optString("equilibrium_label", "Mixed Equilibrium").trim(),
                leverageOwner = obj.optString("leverage_owner").trim(),
                players = players,
                matrixCells = cells,
                dominantStrategy = obj.optString("dominant_strategy").trim(),
                avoidTrap = obj.optString("avoid_trap").trim(),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "GameTheoryMatrix failed", e)
        Result.failure(e)
    }

    private fun strList(arr: JSONArray?, limit: Int): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i).trim()
                if (s.isNotBlank()) add(s)
                if (size >= limit) break
            }
        }
    }
}
