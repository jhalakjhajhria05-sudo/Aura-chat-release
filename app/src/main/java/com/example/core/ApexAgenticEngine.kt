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
// 1. NEGOTIATION DOJO — Adversarial Opponent & Counter-Script Simulator
// ---------------------------------------------------------------------------

data class ConcessionTrap(
    val trapPhrase: String,
    val whyItHurts: String,
    val sayInstead: String
)

data class NegotiationDojoReport(
    val scenario: String,
    val leverageScore: Int, // 0..100
    val opponentArchetype: String,
    val opponentHiddenBatna: String,
    val anchorAdvice: String,
    val expectedUpside: String,
    val traps: List<ConcessionTrap>,
    val scriptSoft: String,
    val scriptFirm: String,
    val scriptWalkAway: String,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## Negotiation Dojo & Deal Simulator")
        appendLine("**Leverage Score:** $leverageScore/100 · **Opponent:** $opponentArchetype")
        appendLine("**Opponent's Hidden BATNA:** $opponentHiddenBatna")
        appendLine("**Anchor Strategy:** $anchorAdvice")
        appendLine("**Estimated Upside:** $expectedUpside")
        if (traps.isNotEmpty()) {
            appendLine()
            appendLine("### Concession Traps (Never Say These First)")
            traps.forEach { t ->
                appendLine("- **Avoid:** \"${t.trapPhrase}\" — ${t.whyItHurts}")
                appendLine("  - **Say instead:** \"${t.sayInstead}\"")
            }
        }
        appendLine()
        appendLine("### 3 Ready Counter-Scripts")
        appendLine("- **Soft Win-Win:** $scriptSoft")
        appendLine("- **Firm Anchor:** $scriptFirm")
        appendLine("- **Walk-Away Move:** $scriptWalkAway")
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        appendLine("LEVERAGE: $leverageScore/100 | OPPONENT: $opponentArchetype | UPSIDE: $expectedUpside")
        appendLine("BATNA: ${opponentHiddenBatna.take(150)}")
        traps.take(3).forEach { appendLine("TRAP: \"${it.trapPhrase.take(60)}\" -> \"${it.sayInstead.take(80)}\"") }
        appendLine("FIRM_SCRIPT: ${scriptFirm.take(180)}")
    }.trim()
}

// ---------------------------------------------------------------------------
// 2. FIRST-PRINCIPLES DECOMPOSER — Strip Fake Assumptions & Rebuild 10x
// ---------------------------------------------------------------------------

data class FakeAssumption(
    val assumption: String,
    val fakePct: Int, // 0..100 likelihood it's just habit/dogma
    val action: String, // DELETE | INVERT | CHALLENGE
    val reason: String
)

data class BreakthroughRebuild(
    val id: String,
    val name: String,
    val coreMechanism: String,
    val feasibility: Int, // 0..100 (x-axis)
    val moat: Int, // 0..100 (y-axis)
    val costDropNote: String
)

data class FirstPrinciplesReport(
    val problem: String,
    val analogyTrap: String,
    val atomicFacts: List<String>,
    val assumptions: List<FakeAssumption>,
    val rebuilds: List<BreakthroughRebuild>,
    val bestFirstExperiment: String,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## First-Principles Decomposer")
        appendLine("**Problem:** $problem")
        appendLine("**Analogy Trap:** $analogyTrap")
        if (atomicFacts.isNotEmpty()) {
            appendLine()
            appendLine("### Irreducible Atomic Facts")
            atomicFacts.forEach { appendLine("- $it") }
        }
        if (assumptions.isNotEmpty()) {
            appendLine()
            appendLine("### Fake Assumptions Exposed")
            assumptions.forEach { a ->
                appendLine("- **[${a.action}] (${a.fakePct}% habit):** ${a.assumption} — ${a.reason}")
            }
        }
        if (rebuilds.isNotEmpty()) {
            appendLine()
            appendLine("### 3 First-Principles Rebuilds")
            rebuilds.forEach { r ->
                appendLine("- **${r.name}** (Feasibility ${r.feasibility} · Moat ${r.moat}): ${r.coreMechanism} _(${r.costDropNote})_")
            }
        }
        appendLine()
        appendLine("### Best First Experiment")
        appendLine(bestFirstExperiment)
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        appendLine("ANALOGY_TRAP: ${analogyTrap.take(160)}")
        assumptions.take(3).forEach { appendLine("[${it.action} ${it.fakePct}%] ${it.assumption.take(90)}") }
        rebuilds.take(3).forEach { appendLine("REBUILD ${it.name} (F:${it.feasibility} M:${it.moat}): ${it.coreMechanism.take(90)}") }
        appendLine("TEST_FIRST: ${bestFirstExperiment.take(160)}")
    }.trim()
}

// ---------------------------------------------------------------------------
// 3. BLIND-SPOT INTERROGATOR — Find the Questions You Forgot to Ask
// ---------------------------------------------------------------------------

data class MissingGap(
    val gap: String,
    val severity: String, // CRITICAL | HIGH | MEDIUM
    val costIfWrong: String
)

data class SocraticCheck(
    val question: String,
    val goodSign: String,
    val redFlag: String
)

data class BlindSpotReport(
    val plan: String,
    val dealBreakerScore: Int, // 0..100 risk of committing blindly
    val verdict: String, // SAFE_TO_GO | PAUSE_AND_CHECK | DO_NOT_COMMIT
    val wrongQuestionWarning: String,
    val gaps: List<MissingGap>,
    val checks: List<SocraticCheck>,
    val verifyIn15Min: String,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## Blind-Spot Interrogator")
        appendLine("**Deal-Breaker Risk:** $dealBreakerScore/100 · **Verdict:** `$verdict`")
        appendLine("**Wrong Question Warning:** $wrongQuestionWarning")
        if (gaps.isNotEmpty()) {
            appendLine()
            appendLine("### Missing Info Gaps")
            gaps.forEach { g -> appendLine("- **[${g.severity}]** ${g.gap} — _If wrong:_ ${g.costIfWrong}") }
        }
        if (checks.isNotEmpty()) {
            appendLine()
            appendLine("### Brutal Self-Check Questions")
            checks.forEach { c ->
                appendLine("- **Q:** ${c.question}")
                appendLine("  - ✅ Good: ${c.goodSign} · 🚩 Red Flag: ${c.redFlag}")
            }
        }
        appendLine()
        appendLine("### Do This in the Next 15 Minutes")
        appendLine(verifyIn15Min)
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        appendLine("RISK: $dealBreakerScore/100 | VERDICT: $verdict")
        appendLine("REFRAME: ${wrongQuestionWarning.take(150)}")
        gaps.take(3).forEach { appendLine("GAP [${it.severity}]: ${it.gap.take(90)}") }
        appendLine("15MIN_CHECK: ${verifyIn15Min.take(160)}")
    }.trim()
}

// ---------------------------------------------------------------------------
// Engine Implementation (Gemini 3.5 Flash-Lite via Firebase AI Logic)
// ---------------------------------------------------------------------------

class ApexAgenticEngine {
    companion object {
        private const val TAG = "ApexAgentic"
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
                temperature = 0.25f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "You are Aura's Apex Agentic Strategy Engine running on Google Gemini 3.5 Flash-Lite. " +
                        "Deliver hyper-practical, adversarial, zero-fluff JSON analyses. " +
                        "Match the user's language (English, Hindi, or Hinglish) for readable fields. " +
                        "Respond ONLY with valid strict JSON."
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
                primaryModel.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString().trim()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary LOW timed out; failing over to MINIMAL", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val sb = StringBuilder()
                fallbackModel.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString().trim()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(TAG, "Primary transient failure; failing over to MINIMAL", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val sb = StringBuilder()
                fallbackModel.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString().trim()
            }
        }
        val cleaned = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val s = cleaned.indexOf('{')
        val e = cleaned.lastIndexOf('}')
        val slice = if (s >= 0 && e > s) cleaned.substring(s, e + 1) else cleaned
        return JSONObject(slice)
    }

    suspend fun runNegotiationDojo(scenario: String): Result<NegotiationDojoReport> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Run an adversarial **Negotiation Dojo** simulation for this deal/situation:
            \"\"\"${scenario.take(4500)}\"\"\"

            Return STRICT JSON:
            {
              "leverage_score": 0-100 integer representing the user's real leverage,
              "opponent_archetype": "Short archetype (e.g. Budget-Capped Manager, Anchor-Heavy Vendor)",
              "opponent_hidden_batna": "What their real fallback option costs them if you walk away",
              "anchor_advice": "Exact opening number/range or framing strategy",
              "expected_upside": "Concrete realistic gain estimate (₹/%/scope)",
              "traps": [
                {"trap_phrase":"weak phrase people blurt out","why_it_hurts":"short loss","say_instead":"sharp replacement"}
              ],
              "script_soft": "Ready-to-send collaborative win-win message (2-3 sentences)",
              "script_firm": "Ready-to-send firm anchor counter message (2-3 sentences)",
              "script_walk_away": "Ready-to-send calm walk-away leverage message (1-2 sentences)"
            }
            Generate 3 concession traps.
        """.trimIndent()
        val j = callJson(prompt)
        val traps = buildList {
            val arr = j.optJSONArray("traps") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    ConcessionTrap(
                        trapPhrase = o.optString("trap_phrase", ""),
                        whyItHurts = o.optString("why_it_hurts", ""),
                        sayInstead = o.optString("say_instead", "")
                    )
                )
            }
        }
        Result.success(
            NegotiationDojoReport(
                scenario = scenario.trim(),
                leverageScore = j.optInt("leverage_score", 55).coerceIn(0, 100),
                opponentArchetype = j.optString("opponent_archetype", "Pragmatic Counterpart"),
                opponentHiddenBatna = j.optString("opponent_hidden_batna", ""),
                anchorAdvice = j.optString("anchor_advice", ""),
                expectedUpside = j.optString("expected_upside", "10–20% better terms"),
                traps = traps,
                scriptSoft = j.optString("script_soft", ""),
                scriptFirm = j.optString("script_firm", ""),
                scriptWalkAway = j.optString("script_walk_away", ""),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Negotiation Dojo failed", e)
        Result.failure(e)
    }

    suspend fun runFirstPrinciples(problem: String): Result<FirstPrinciplesReport> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Run a brutal **First-Principles Decomposer** on this problem/product/rule:
            \"\"\"${problem.take(4500)}\"\"\"

            Return STRICT JSON:
            {
              "analogy_trap": "What lazy copy-cat assumption people make by copying existing solutions",
              "atomic_facts": ["3-5 irreducible physical, math, or economic truths"],
              "assumptions": [
                {"assumption":"habit/rule everyone accepts","fake_pct":30-98,"action":"DELETE|INVERT|CHALLENGE","reason":"why it may be unnecessary"}
              ],
              "rebuilds": [
                {"id":"R1","name":"Short breakthrough name","core_mechanism":"How rebuilding from atoms works","feasibility":15-95,"moat":20-95,"cost_drop_note":"Time/cost/complexity advantage"}
              ],
              "best_first_experiment": "One cheap 24-hour test to prove the strongest rebuild"
            }
            Generate 3-4 fake assumptions and EXACTLY 3 breakthroughs (R1, R2, R3).
        """.trimIndent()
        val j = callJson(prompt)
        val facts = j.optJSONArray("atomic_facts").toStrings()
        val assumptions = buildList {
            val arr = j.optJSONArray("assumptions") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    FakeAssumption(
                        assumption = o.optString("assumption", ""),
                        fakePct = o.optInt("fake_pct", 70).coerceIn(0, 100),
                        action = o.optString("action", "CHALLENGE").uppercase(),
                        reason = o.optString("reason", "")
                    )
                )
            }
        }
        val rebuilds = buildList {
            val arr = j.optJSONArray("rebuilds") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    BreakthroughRebuild(
                        id = o.optString("id", "R${i + 1}"),
                        name = o.optString("name", "Rebuild ${i + 1}"),
                        coreMechanism = o.optString("core_mechanism", ""),
                        feasibility = o.optInt("feasibility", 60).coerceIn(0, 100),
                        moat = o.optInt("moat", 60).coerceIn(0, 100),
                        costDropNote = o.optString("cost_drop_note", "")
                    )
                )
            }
        }
        Result.success(
            FirstPrinciplesReport(
                problem = problem.trim(),
                analogyTrap = j.optString("analogy_trap", ""),
                atomicFacts = facts,
                assumptions = assumptions,
                rebuilds = rebuilds,
                bestFirstExperiment = j.optString("best_first_experiment", ""),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "First-Principles Decomposer failed", e)
        Result.failure(e)
    }

    suspend fun runBlindSpotInterrogator(plan: String): Result<BlindSpotReport> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Run a **Blind-Spot Interrogator** on this plan/decision/question.
            Do NOT flatter the user — uncover the UNKNOWN questions they forgot to ask!
            \"\"\"${plan.take(4500)}\"\"\"

            Return STRICT JSON:
            {
              "deal_breaker_score": 0-100 risk of committing without checking these blind spots,
              "verdict": "SAFE_TO_GO|PAUSE_AND_CHECK|DO_NOT_COMMIT",
              "wrong_question_warning": "The deeper question they should actually be asking instead",
              "gaps": [
                {"gap":"Exact missing information","severity":"CRITICAL|HIGH|MEDIUM","cost_if_wrong":"Concrete downside"}
              ],
              "checks": [
                {"question":"Sharp self-check question","good_sign":"Evidence it's solid","red_flag":"Evidence to stop/rethink"}
              ],
              "verify_in_15_min": "Single fastest concrete check to run in the next 15 minutes"
            }
            Generate 3-4 missing gaps and 3-4 Socratic checks.
        """.trimIndent()
        val j = callJson(prompt)
        val gaps = buildList {
            val arr = j.optJSONArray("gaps") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    MissingGap(
                        gap = o.optString("gap", ""),
                        severity = o.optString("severity", "HIGH").uppercase(),
                        costIfWrong = o.optString("cost_if_wrong", "")
                    )
                )
            }
        }
        val checks = buildList {
            val arr = j.optJSONArray("checks") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    SocraticCheck(
                        question = o.optString("question", ""),
                        goodSign = o.optString("good_sign", ""),
                        redFlag = o.optString("red_flag", "")
                    )
                )
            }
        }
        Result.success(
            BlindSpotReport(
                plan = plan.trim(),
                dealBreakerScore = j.optInt("deal_breaker_score", 62).coerceIn(0, 100),
                verdict = j.optString("verdict", "PAUSE_AND_CHECK").uppercase(),
                wrongQuestionWarning = j.optString("wrong_question_warning", ""),
                gaps = gaps,
                checks = checks,
                verifyIn15Min = j.optString("verify_in_15_min", ""),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Blind-Spot Interrogator failed", e)
        Result.failure(e)
    }

    private fun JSONArray?.toStrings(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val v = optString(i).trim()
                if (v.isNotEmpty()) add(v)
            }
        }
    }
}
