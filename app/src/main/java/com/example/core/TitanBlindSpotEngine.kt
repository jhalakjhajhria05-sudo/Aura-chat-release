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

// ---------------------------------------------------------------------------
// 1. MENTAL MODEL SWITCHBOARD — 4 Genius Lenses + Clash + Golden Move
// ---------------------------------------------------------------------------

data class LensVerdict(
    val thinker: String,
    val lensName: String,
    val take: String,
    val keyAction: String,
    val convictionPct: Int // 0..100
)

data class MentalModelsReport(
    val dilemma: String,
    val lenses: List<LensVerdict>,
    val biggestClash: String,
    val goldenIntersection: String,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## Mental Model Switchboard")
        appendLine("**Dilemma:** $dilemma")
        appendLine()
        lenses.forEach { l ->
            appendLine("### ${l.thinker} · ${l.lensName} (${l.convictionPct}% conviction)")
            appendLine(l.take)
            appendLine("- **Action:** ${l.keyAction}")
        }
        appendLine()
        appendLine("### Where the Lenses Clash")
        appendLine(biggestClash)
        appendLine()
        appendLine("### Golden Intersection Move")
        appendLine(goldenIntersection)
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        lenses.take(4).forEach { appendLine("${it.thinker} (${it.convictionPct}%): ${it.keyAction.take(90)}") }
        appendLine("CLASH: ${biggestClash.take(120)}")
        appendLine("GOLDEN: ${goldenIntersection.take(160)}")
    }.trim()
}

// ---------------------------------------------------------------------------
// 2. SUNK-COST BREAKER — Quit vs Double-Down + Regret-Minimization
// ---------------------------------------------------------------------------

data class SunkCostReport(
    val situation: String,
    val verdict: String, // DOUBLE_DOWN | PIVOT | CUT_LOSS
    val quitScore: Int, // 0..100 (tug-of-war against 100-quitScore)
    val deadSunkCost: String,
    val freshCostAhead: String,
    val opportunityCost: String,
    val regretAt80Test: String,
    val cleanNextScript: String,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## Sunk-Cost Breaker & Regret Test")
        appendLine("**Verdict:** `$verdict` · **Quit Signal:** $quitScore/100")
        appendLine("- **Dead Sunk Cost (ignore this!):** $deadSunkCost")
        appendLine("- **Fresh Cost Ahead:** $freshCostAhead")
        appendLine("- **Opportunity Cost:** $opportunityCost")
        appendLine()
        appendLine("### 80-Year Regret Test")
        appendLine(regretAt80Test)
        appendLine()
        appendLine("### Clean Next Move / Exit Script")
        appendLine(cleanNextScript)
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        appendLine("VERDICT: $verdict | QUIT_SIGNAL: $quitScore/100")
        appendLine("DEAD_COST: ${deadSunkCost.take(100)} | FRESH: ${freshCostAhead.take(100)}")
        appendLine("REGRET_80: ${regretAt80Test.take(140)}")
    }.trim()
}

// ---------------------------------------------------------------------------
// 3. PITCH & IDEA ROASTER — Tough 3-Seat Panel + Line-by-Line Rewrite
// ---------------------------------------------------------------------------

data class PanelRoast(
    val seat: String,
    val verdictTag: String, // PASS | MAYBE | HARD_NO
    val critique: String
)

data class RoastMetric(
    val label: String,
    val score: Int // 0..100
)

data class PitchRoastReport(
    val pitch: String,
    val overallScore: Int,
    val panel: List<PanelRoast>,
    val metrics: List<RoastMetric>,
    val weakestLine: String,
    val strongerRewrite: String,
    val killShotQuestions: List<String>,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## Tough Panel Pitch Roaster")
        appendLine("**Readiness Score:** $overallScore/100")
        appendLine()
        metrics.forEach { appendLine("- **${it.label}:** ${it.score}/100") }
        appendLine()
        appendLine("### 3-Seat Panel Feedback")
        panel.forEach { appendLine("- **${it.seat} [`${it.verdictTag}`]:** ${it.critique}") }
        appendLine()
        appendLine("### Weakest Line → Stronger Rewrite")
        appendLine("- **Weak:** $weakestLine")
        appendLine("- **Upgrade:** $strongerRewrite")
        if (killShotQuestions.isNotEmpty()) {
            appendLine()
            appendLine("### 3 Kill-Shot Questions to Prepare")
            killShotQuestions.forEachIndexed { idx, q -> appendLine("${idx + 1}. $q") }
        }
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        appendLine("SCORE: $overallScore/100")
        panel.take(3).forEach { appendLine("${it.seat} [${it.verdictTag}]: ${it.critique.take(80)}") }
        appendLine("REWRITE: ${strongerRewrite.take(140)}")
    }.trim()
}

// ---------------------------------------------------------------------------
// Engine Implementation (Gemini 3.5 Flash-Lite, LOW -> MINIMAL streaming failover)
// ---------------------------------------------------------------------------

class TitanBlindSpotEngine {
    companion object {
        private const val TAG = "TitanBlindSpot"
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
                temperature = 0.3f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content {
                text(
                    "You are Aura's High-Signal Decision & Roast Engine running on Google Gemini 3.5 Flash-Lite. " +
                        "Never give bland diplomatic filler. Deliver crisp, brutally honest, practical JSON tailored to the user's language " +
                        "(English, Hindi, or Hinglish). Respond ONLY with valid strict JSON."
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

    suspend fun runMentalModels(dilemma: String): Result<MentalModelsReport> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Analyze this dilemma through 4 radically different genius lenses:
            1) Richard Feynman (First Principles & Simplicity)
            2) Chanakya (Asymmetric Strategy, Timing & Leverage)
            3) Nassim Taleb (Fragility, Optionality & Tail Risk)
            4) Steve Jobs (Ruthless Subtraction & Product Taste)

            DILEMMA:
            \"\"\"${dilemma.take(4000)}\"\"\"

            Return STRICT JSON:
            {
              "lenses": [
                {"thinker":"Feynman","lens_name":"First Principles","take":"2 sharp sentences","key_action":"1 concrete move","conviction_pct":50-98},
                {"thinker":"Chanakya","lens_name":"Power & Timing","take":"...","key_action":"...","conviction_pct":50-98},
                {"thinker":"Taleb","lens_name":"Antifragility","take":"...","key_action":"...","conviction_pct":50-98},
                {"thinker":"Jobs","lens_name":"Subtraction","take":"...","key_action":"...","conviction_pct":50-98}
              ],
              "biggest_clash": "Where two lenses directly disagree and why",
              "golden_intersection": "One crisp action that satisfies the smartest parts of all 4 lenses"
            }
        """.trimIndent()
        val j = callJson(prompt)
        val lenses = buildList {
            val arr = j.optJSONArray("lenses") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    LensVerdict(
                        thinker = o.optString("thinker", "Lens ${i + 1}"),
                        lensName = o.optString("lens_name", ""),
                        take = o.optString("take", ""),
                        keyAction = o.optString("key_action", ""),
                        convictionPct = o.optInt("conviction_pct", 75).coerceIn(0, 100)
                    )
                )
            }
        }
        Result.success(
            MentalModelsReport(
                dilemma = dilemma.trim(),
                lenses = lenses,
                biggestClash = j.optString("biggest_clash", ""),
                goldenIntersection = j.optString("golden_intersection", ""),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Mental Models failed", e)
        Result.failure(e)
    }

    suspend fun runSunkCostBreaker(situation: String): Result<SunkCostReport> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Run a **Sunk-Cost Breaker & 80-Year Regret Test** on this continue-vs-quit situation.
            Ignore dead past costs when evaluating the future!

            SITUATION:
            \"\"\"${situation.take(4000)}\"\"\"

            Return STRICT JSON:
            {
              "verdict": "DOUBLE_DOWN|PIVOT|CUT_LOSS",
              "quit_score": 0-100 integer (higher = stronger reason to stop/pivot),
              "dead_sunk_cost": "Past time/money/ego already gone that must NOT bias the choice",
              "fresh_cost_ahead": "Real new cost/effort required from today onward",
              "opportunity_cost": "What better upside is being missed if they keep going",
              "regret_at_80_test": "What their 80-year-old self would regret more (2 crisp sentences)",
              "clean_next_script": "One concrete next action or polite message to execute today"
            }
        """.trimIndent()
        val j = callJson(prompt)
        Result.success(
            SunkCostReport(
                situation = situation.trim(),
                verdict = j.optString("verdict", "PIVOT").uppercase(),
                quitScore = j.optInt("quit_score", 55).coerceIn(0, 100),
                deadSunkCost = j.optString("dead_sunk_cost", ""),
                freshCostAhead = j.optString("fresh_cost_ahead", ""),
                opportunityCost = j.optString("opportunity_cost", ""),
                regretAt80Test = j.optString("regret_at_80_test", ""),
                cleanNextScript = j.optString("clean_next_script", ""),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Sunk-Cost Breaker failed", e)
        Result.failure(e)
    }

    suspend fun runPitchRoaster(pitch: String): Result<PitchRoastReport> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Put this app idea, startup pitch, YouTube script, or resume summary in front of a brutal 3-seat review panel!
            No fake politeness — give exact actionable rewrites.

            PITCH / DRAFT:
            \"\"\"${pitch.take(4500)}\"\"\"

            Return STRICT JSON:
            {
              "overall_score": 0-100 integer,
              "metrics": [
                {"label":"Hook","score":0-100},
                {"label":"Clarity","score":0-100},
                {"label":"Proof","score":0-100},
                {"label":"Edge / Moat","score":0-100}
              ],
              "panel": [
                {"seat":"Skeptical VC","verdict_tag":"PASS|MAYBE|HARD_NO","critique":"2 blunt sentences"},
                {"seat":"Bored User","verdict_tag":"PASS|MAYBE|HARD_NO","critique":"2 blunt sentences"},
                {"seat":"Strict Reviewer","verdict_tag":"PASS|MAYBE|HARD_NO","critique":"2 blunt sentences"}
              ],
              "weakest_line": "Weakest phrase or gap in their pitch",
              "stronger_rewrite": "Punchy, high-converting replacement line(s)",
              "kill_shot_questions": ["Question 1 they must answer","Question 2","Question 3"]
            }
        """.trimIndent()
        val j = callJson(prompt)
        val metrics = buildList {
            val arr = j.optJSONArray("metrics") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(RoastMetric(o.optString("label", "Metric"), o.optInt("score", 60).coerceIn(0, 100)))
            }
        }
        val panel = buildList {
            val arr = j.optJSONArray("panel") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    PanelRoast(
                        seat = o.optString("seat", "Reviewer ${i + 1}"),
                        verdictTag = o.optString("verdict_tag", "MAYBE").uppercase(),
                        critique = o.optString("critique", "")
                    )
                )
            }
        }
        val qArr = j.optJSONArray("kill_shot_questions") ?: JSONArray()
        val qs = buildList {
            for (i in 0 until qArr.length()) {
                val v = qArr.optString(i).trim()
                if (v.isNotEmpty()) add(v)
            }
        }
        Result.success(
            PitchRoastReport(
                pitch = pitch.trim(),
                overallScore = j.optInt("overall_score", 62).coerceIn(0, 100),
                panel = panel,
                metrics = metrics,
                weakestLine = j.optString("weakest_line", ""),
                strongerRewrite = j.optString("stronger_rewrite", ""),
                killShotQuestions = qs,
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Pitch Roaster failed", e)
        Result.failure(e)
    }
}
