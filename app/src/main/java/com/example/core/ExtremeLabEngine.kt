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
// 1. COUNTER-FACTUAL TIME MACHINE — Causal Branching & Anti-Hindsight Audit
// ---------------------------------------------------------------------------

data class AlternateTimeline(
    val id: String,
    val label: String,
    val divergenceMove: String,
    val outcomeSummary: String,
    val hiddenCost: String,
    val netScoreDelta: Int, // -100..+100 vs actual path
    val plausibilityPct: Int // 0..100
)

data class TimeMachineReport(
    val moment: String,
    val hindsightBiasPct: Int, // 0..100
    val actualHiddenWins: List<String>,
    val timelines: List<AlternateTimeline>,
    val zeroRegretLesson: String,
    val nextMoveToday: String,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## Counter-Factual Time Machine")
        appendLine("**Moment:** $moment")
        appendLine("**Hindsight Bias Risk:** $hindsightBiasPct/100")
        if (actualHiddenWins.isNotEmpty()) {
            appendLine()
            appendLine("### Hidden Wins You Actually Kept")
            actualHiddenWins.forEach { appendLine("- $it") }
        }
        appendLine()
        appendLine("### Alternate Timelines")
        timelines.forEach { t ->
            val sign = if (t.netScoreDelta > 0) "+${t.netScoreDelta}" else "${t.netScoreDelta}"
            appendLine("#### ${t.label} ($sign net · ${t.plausibilityPct}% plausible)")
            appendLine("- **Divergence:** ${t.divergenceMove}")
            appendLine("- **Outcome:** ${t.outcomeSummary}")
            appendLine("- **Hidden Cost You Avoided:** ${t.hiddenCost}")
        }
        appendLine()
        appendLine("### Zero-Regret Lesson")
        appendLine(zeroRegretLesson)
        if (nextMoveToday.isNotBlank()) {
            appendLine()
            appendLine("### Next Best Move Today")
            appendLine(nextMoveToday)
        }
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        appendLine("HINDSIGHT_BIAS: $hindsightBiasPct/100 | BRANCHES: ${timelines.size}")
        timelines.forEach { t ->
            val sign = if (t.netScoreDelta > 0) "+${t.netScoreDelta}" else "${t.netScoreDelta}"
            appendLine("BRANCH | ${t.label} ($sign, ${t.plausibilityPct}%) | Cost: ${t.hiddenCost.take(100)}")
        }
        appendLine("LESSON: ${zeroRegretLesson.take(220)}")
        if (nextMoveToday.isNotBlank()) appendLine("TODAY: ${nextMoveToday.take(180)}")
    }.trim()
}

// ---------------------------------------------------------------------------
// 2. LIE & MANIPULATION RADAR — 5-Axis Psychological Tactic Scanner
// ---------------------------------------------------------------------------

data class ManipulationFlag(
    val tactic: String,
    val quote: String,
    val severityPct: Int, // 0..100
    val decodedIntent: String
)

data class ManipulationRadarReport(
    val inputText: String,
    val manipulationIndex: Int, // 0..100
    val verdict: String, // CLEAN | CAUTION | HIGH_RISK | MANIPULATIVE
    val urgencyScore: Int,
    val guiltFearScore: Int,
    val emotionalBaitScore: Int,
    val vagueProofScore: Int,
    val hiddenAskScore: Int,
    val flags: List<ManipulationFlag>,
    val trueSummary: String,
    val replyCalmFirm: String,
    val replyPoliteBoundary: String,
    val replyExposeVerify: String,
    val latencyMs: Long = 0L
) {
    fun axisPairs(): List<Pair<String, Int>> = listOf(
        "Urgency" to urgencyScore,
        "Guilt/Fear" to guiltFearScore,
        "Bait" to emotionalBaitScore,
        "Vague Proof" to vagueProofScore,
        "Hidden Ask" to hiddenAskScore
    )

    fun toMarkdownReport(): String = buildString {
        appendLine("## Lie & Manipulation Radar")
        appendLine("**Manipulation Index:** $manipulationIndex/100 · **Verdict:** `$verdict`")
        appendLine("**Real Bottom Line:** $trueSummary")
        appendLine()
        appendLine("### Axis Breakdown")
        axisPairs().forEach { (label, score) ->
            appendLine("- **$label:** $score/100")
        }
        if (flags.isNotEmpty()) {
            appendLine()
            appendLine("### Red-Flag Phrases")
            flags.forEach { f ->
                appendLine("- **${f.tactic} (${f.severityPct}%)** — *\"${f.quote}\"* → ${f.decodedIntent}")
            }
        }
        appendLine()
        appendLine("### Ready Replies")
        appendLine("- **Calm & Firm:** $replyCalmFirm")
        appendLine("- **Polite Boundary:** $replyPoliteBoundary")
        appendLine("- **Expose & Verify:** $replyExposeVerify")
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        appendLine("MANIPULATION_INDEX: $manipulationIndex/100 | VERDICT: $verdict")
        appendLine("AXES: U=$urgencyScore G=$guiltFearScore B=$emotionalBaitScore V=$vagueProofScore H=$hiddenAskScore")
        flags.take(4).forEach { appendLine("FLAG | ${it.tactic} (${it.severityPct}%) | ${it.decodedIntent.take(100)}") }
        appendLine("BOTTOM_LINE: ${trueSummary.take(220)}")
    }.trim()
}

// ---------------------------------------------------------------------------
// 3. INVERSION & CHAOS ARCHITECT — Charlie Munger Anti-Plan + Shock Tests
// ---------------------------------------------------------------------------

data class SabotageStep(
    val rank: Int,
    val howToDestroy: String,
    val likelihoodPct: Int, // 0..100
    val hardGuardrail: String
)

data class ChaosShock(
    val shockName: String,
    val shockDescription: String,
    val survivalPct: Int, // 0..100
    val status: String, // BROKEN | BENT | ANTI_FRAGILE
    val emergencyPivot: String
)

data class ChaosLabReport(
    val goal: String,
    val fragilityScore: Int, // 0..100 (lower is stronger)
    val inversionHeadline: String,
    val sabotages: List<SabotageStep>,
    val shocks: List<ChaosShock>,
    val dailyNonNegotiable: String,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## Inversion & Chaos Architect")
        appendLine("**Goal:** $goal")
        appendLine("**Fragility Score:** $fragilityScore/100")
        appendLine("**Headline:** $inversionHeadline")
        if (sabotages.isNotEmpty()) {
            appendLine()
            appendLine("### Anti-Plan (Guaranteed Ways to Fail) → Guardrails")
            sabotages.forEach { s ->
                appendLine("${s.rank}. **Fail Move (${s.likelihoodPct}%):** ${s.howToDestroy}")
                appendLine("   - **Hard Rule:** ${s.hardGuardrail}")
            }
        }
        if (shocks.isNotEmpty()) {
            appendLine()
            appendLine("### Chaos Shock Stress Tests")
            shocks.forEach { sh ->
                appendLine("- **${sh.shockName}** [`${sh.status}` · ${sh.survivalPct}% survival]: ${sh.shockDescription} → *Pivot:* ${sh.emergencyPivot}")
            }
        }
        if (dailyNonNegotiable.isNotBlank()) {
            appendLine()
            appendLine("### One Daily Non-Negotiable")
            appendLine(dailyNonNegotiable)
        }
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        appendLine("FRAGILITY: $fragilityScore/100 | HEADLINE: ${inversionHeadline.take(180)}")
        sabotages.take(4).forEach { appendLine("SABOTAGE #${it.rank} (${it.likelihoodPct}%): ${it.howToDestroy.take(90)} -> ${it.hardGuardrail.take(90)}") }
        shocks.take(3).forEach { appendLine("SHOCK [${it.status} ${it.survivalPct}%]: ${it.shockName}") }
        if (dailyNonNegotiable.isNotBlank()) appendLine("RULE: ${dailyNonNegotiable.take(160)}")
    }.trim()
}

// ---------------------------------------------------------------------------
// Engine Implementation (Gemini 3.5 Flash-Lite via Firebase AI Logic)
// ---------------------------------------------------------------------------

class ExtremeLabEngine {
    companion object {
        private const val TAG = "ExtremeLab"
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
                    "You are Aura's Extreme Strategy & Psychology Engine running on Google Gemini 3.5 Flash-Lite. " +
                        "Zero sugarcoating, sharp causal realism, anti-hindsight-bias, exact psychological decoding, and Charlie Munger inversion. " +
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

    suspend fun runTimeMachine(moment: String): Result<TimeMachineReport> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Run a **Counter-Factual Time Machine** causal audit on a past decision, mistake, or missed chance.
            Fight hindsight bias: show realistic hidden costs that would ALSO have happened in alternate timelines.
            Match the user's language (English, Hindi, or Hinglish).
            Past moment:
            \"\"\"${moment.take(4500)}\"\"\"

            Return STRICT JSON:
            {
              "hindsight_bias_pct": 0-100 integer,
              "actual_hidden_wins": ["2-4 crisp things the user kept/learned on their real timeline"],
              "timelines": [
                {
                  "id": "A",
                  "label": "Short branch name (2-4 words)",
                  "divergence_move": "Exact alternative choice made then",
                  "outcome_summary": "Realistic 1-2 sentence outcome today",
                  "hidden_cost": "Painful trade-off or new risk in that alternate path",
                  "net_score_delta": -60 to +60 integer vs real path,
                  "plausibility_pct": 15-95 integer
                }
              ],
              "zero_regret_lesson": "Sharp 1-2 sentence mental model extracted",
              "next_move_today": "One concrete action they can execute today to capture the upside now"
            }
            Generate EXACTLY 3 alternate timelines (id: A, B, C — e.g. Aggressive, Safe/Inverted, Hybrid).
        """.trimIndent()
        val json = callJson(prompt)
        val wins = json.optJSONArray("actual_hidden_wins").toStringList()
        val timelinesArr = json.optJSONArray("timelines") ?: JSONArray()
        val timelines = buildList {
            for (i in 0 until timelinesArr.length()) {
                val o = timelinesArr.optJSONObject(i) ?: continue
                add(
                    AlternateTimeline(
                        id = o.optString("id", ('A' + i).toString()),
                        label = o.optString("label", "Branch ${i + 1}"),
                        divergenceMove = o.optString("divergence_move", ""),
                        outcomeSummary = o.optString("outcome_summary", ""),
                        hiddenCost = o.optString("hidden_cost", ""),
                        netScoreDelta = o.optInt("net_score_delta", 0).coerceIn(-100, 100),
                        plausibilityPct = o.optInt("plausibility_pct", 50).coerceIn(5, 100)
                    )
                )
            }
        }
        Result.success(
            TimeMachineReport(
                moment = moment.trim(),
                hindsightBiasPct = json.optInt("hindsight_bias_pct", 60).coerceIn(0, 100),
                actualHiddenWins = wins,
                timelines = timelines,
                zeroRegretLesson = json.optString("zero_regret_lesson", ""),
                nextMoveToday = json.optString("next_move_today", ""),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Log.e(TAG, "runTimeMachine failed", e)
        Result.failure(e)
    }

    suspend fun runManipulationRadar(text: String): Result<ManipulationRadarReport> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Run a **Lie & Manipulation Radar** scan on this message, email, sales pitch, DM, or post.
            Be fair and calibrated — if it's honest and normal, score low!
            Match the user's language (English, Hindi, or Hinglish) for explanations and replies.
            Text to scan:
            \"\"\"${text.take(5500)}\"\"\"

            Return STRICT JSON:
            {
              "manipulation_index": 0-100 integer,
              "verdict": "CLEAN|CAUTION|HIGH_RISK|MANIPULATIVE",
              "urgency_score": 0-100 integer,
              "guilt_fear_score": 0-100 integer,
              "emotional_bait_score": 0-100 integer,
              "vague_proof_score": 0-100 integer,
              "hidden_ask_score": 0-100 integer,
              "flags": [
                {
                  "tactic": "e.g. False Scarcity / Gaslighting / Authority Bluff / Guilt-Trip / Moving Goalposts",
                  "quote": "Short exact quote from text",
                  "severity_pct": 0-100 integer,
                  "decoded_intent": "Plain-language explanation of what this tries to do"
                }
              ],
              "true_summary": "1-2 sentence plain-English translation of what they actually want",
              "reply_calm_firm": "Short ready-to-send reply (Calm & Firm)",
              "reply_polite_boundary": "Short ready-to-send reply (Polite Boundary)",
              "reply_expose_verify": "Short ready-to-send reply (Expose & Ask for Proof)"
            }
        """.trimIndent()
        val json = callJson(prompt)
        val flagsArr = json.optJSONArray("flags") ?: JSONArray()
        val flags = buildList {
            for (i in 0 until flagsArr.length()) {
                val o = flagsArr.optJSONObject(i) ?: continue
                add(
                    ManipulationFlag(
                        tactic = o.optString("tactic", "Tactic"),
                        quote = o.optString("quote", ""),
                        severityPct = o.optInt("severity_pct", 50).coerceIn(0, 100),
                        decodedIntent = o.optString("decoded_intent", "")
                    )
                )
            }
        }
        val verdictRaw = json.optString("verdict", "CAUTION").uppercase()
        val verdict = if (verdictRaw in setOf("CLEAN", "CAUTION", "HIGH_RISK", "MANIPULATIVE")) verdictRaw else "CAUTION"
        Result.success(
            ManipulationRadarReport(
                inputText = text.trim(),
                manipulationIndex = json.optInt("manipulation_index", 0).coerceIn(0, 100),
                verdict = verdict,
                urgencyScore = json.optInt("urgency_score", 0).coerceIn(0, 100),
                guiltFearScore = json.optInt("guilt_fear_score", 0).coerceIn(0, 100),
                emotionalBaitScore = json.optInt("emotional_bait_score", 0).coerceIn(0, 100),
                vagueProofScore = json.optInt("vague_proof_score", 0).coerceIn(0, 100),
                hiddenAskScore = json.optInt("hidden_ask_score", 0).coerceIn(0, 100),
                flags = flags,
                trueSummary = json.optString("true_summary", ""),
                replyCalmFirm = json.optString("reply_calm_firm", ""),
                replyPoliteBoundary = json.optString("reply_polite_boundary", ""),
                replyExposeVerify = json.optString("reply_expose_verify", ""),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Log.e(TAG, "runManipulationRadar failed", e)
        Result.failure(e)
    }

    suspend fun runChaosLab(goal: String): Result<ChaosLabReport> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Run a **Charlie Munger Inversion & Chaos Stress-Test** on this goal.
            Instead of generic motivation, design the exact sabotage recipe that GUARANTEES failure, convert each into an ironclad guardrail, then hit the goal with 4 brutal real-world shocks.
            Match the user's language (English, Hindi, or Hinglish).
            Goal:
            \"\"\"${goal.take(4500)}\"\"\"

            Return STRICT JSON:
            {
              "fragility_score": 0-100 integer (higher = easier to break),
              "inversion_headline": "1 punchy line summarizing the real hidden threat",
              "sabotages": [
                {
                  "rank": 1,
                  "how_to_destroy": "Specific guaranteed failure behavior",
                  "likelihood_pct": 0-100 integer,
                  "hard_guardrail": "Concrete non-negotiable rule that blocks this"
                }
              ],
              "shocks": [
                {
                  "shock_name": "Short name (e.g. Zero Budget / -40% Time)",
                  "shock_description": "What breaks under this shock",
                  "survival_pct": 0-100 integer,
                  "status": "BROKEN|BENT|ANTI_FRAGILE",
                  "emergency_pivot": "Exact adaptation move if this shock hits"
                }
              ],
              "daily_non_negotiable": "One tiny daily metric/action that guarantees forward motion even on bad days"
            }
            Generate 5 sabotage steps and 4 chaos shocks.
        """.trimIndent()
        val json = callJson(prompt)
        val sabArr = json.optJSONArray("sabotages") ?: JSONArray()
        val sabotages = buildList {
            for (i in 0 until sabArr.length()) {
                val o = sabArr.optJSONObject(i) ?: continue
                add(
                    SabotageStep(
                        rank = o.optInt("rank", i + 1),
                        howToDestroy = o.optString("how_to_destroy", ""),
                        likelihoodPct = o.optInt("likelihood_pct", 50).coerceIn(0, 100),
                        hardGuardrail = o.optString("hard_guardrail", "")
                    )
                )
            }
        }
        val shockArr = json.optJSONArray("shocks") ?: JSONArray()
        val shocks = buildList {
            for (i in 0 until shockArr.length()) {
                val o = shockArr.optJSONObject(i) ?: continue
                val stRaw = o.optString("status", "BENT").uppercase()
                val st = if (stRaw in setOf("BROKEN", "BENT", "ANTI_FRAGILE")) stRaw else "BENT"
                add(
                    ChaosShock(
                        shockName = o.optString("shock_name", "Shock ${i + 1}"),
                        shockDescription = o.optString("shock_description", ""),
                        survivalPct = o.optInt("survival_pct", 50).coerceIn(0, 100),
                        status = st,
                        emergencyPivot = o.optString("emergency_pivot", "")
                    )
                )
            }
        }
        Result.success(
            ChaosLabReport(
                goal = goal.trim(),
                fragilityScore = json.optInt("fragility_score", 55).coerceIn(0, 100),
                inversionHeadline = json.optString("inversion_headline", ""),
                sabotages = sabotages,
                shocks = shocks,
                dailyNonNegotiable = json.optString("daily_non_negotiable", ""),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Log.e(TAG, "runChaosLab failed", e)
        Result.failure(e)
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val s = optString(i).trim()
                if (s.isNotEmpty()) add(s)
            }
        }
    }
}
