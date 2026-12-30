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
// 1. RED-TEAM ARENA — Adversarial Self-Play Attack, Patch & Judge
// ---------------------------------------------------------------------------

data class RedTeamClash(
    val round: Int,
    val severity: String, // CRITICAL | HIGH | MEDIUM
    val exploitTitle: String,
    val attack: String,
    val defensePatch: String,
    val status: String // PATCHED | MITIGATED | WATCH
)

data class RedTeamSession(
    val target: String,
    val focus: String,
    val robustnessBefore: Int,
    val robustnessAfter: Int,
    val judgeVerdict: String,
    val clashes: List<RedTeamClash>,
    val hardenedVersion: String,
    val remainingBlindSpots: List<String>,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## Red-Team Arena Report ($focus)")
        appendLine("**Robustness:** $robustnessBefore/100 → **$robustnessAfter/100**")
        appendLine("**Judge Verdict:** $judgeVerdict")
        appendLine()
        appendLine("### Adversarial Clashes")
        clashes.forEach { c ->
            appendLine("- **R${c.round} [${c.severity} · ${c.status}] ${c.exploitTitle}**")
            appendLine("  - *Attack:* ${c.attack}")
            appendLine("  - *Patch:* ${c.defensePatch}")
        }
        if (hardenedVersion.isNotBlank()) {
            appendLine()
            appendLine("### Hardened Version")
            appendLine(hardenedVersion)
        }
        if (remainingBlindSpots.isNotEmpty()) {
            appendLine()
            appendLine("### Remaining Blind Spots")
            remainingBlindSpots.forEach { appendLine("- $it") }
        }
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        appendLine("ROBUSTNESS: $robustnessBefore -> $robustnessAfter/100 ($focus)")
        appendLine("VERDICT: ${judgeVerdict.take(220)}")
        clashes.forEach { c ->
            appendLine("ATTACK | R${c.round} | ${c.severity} | ${c.exploitTitle} | ${c.attack.take(160)} -> ${c.defensePatch.take(160)}")
        }
        if (hardenedVersion.isNotBlank()) appendLine("HARDENED: ${hardenedVersion.take(400)}")
    }.trim()
}

// ---------------------------------------------------------------------------
// 2. PRE-MORTEM X-RAY — Reverse Causal Failure Graph & Tripwires
// ---------------------------------------------------------------------------

data class PreMortemNode(
    val id: String,
    val label: String,
    val category: String, // Root | Cascade | Fatal
    val probability: Int, // 0..100
    val impact: Int, // 0..100
    val symptom: String,
    val tripwire: String,
    val killSwitch: String
)

data class CausalFailureLink(
    val fromId: String,
    val toId: String,
    val mechanism: String
)

data class PreMortemReport(
    val plan: String,
    val horizon: String,
    val failureProbability: Int,
    val autopsyHeadline: String,
    val nodes: List<PreMortemNode>,
    val links: List<CausalFailureLink>,
    val immediateFix: String,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## Pre-Mortem X-Ray ($horizon)")
        appendLine("**Estimated Failure Risk:** $failureProbability%")
        appendLine("**Autopsy:** $autopsyHeadline")
        appendLine()
        appendLine("### Root Causes & Early-Warning Tripwires")
        nodes.forEach { n ->
            appendLine("- **${n.label}** (${n.category}, ${n.probability}% likely, impact ${n.impact}%)")
            appendLine("  - *Tripwire:* ${n.tripwire}")
            appendLine("  - *Kill-Switch:* ${n.killSwitch}")
        }
        if (links.isNotEmpty()) {
            appendLine()
            appendLine("### Failure Chain")
            links.forEach { l -> appendLine("- `${l.fromId}` → `${l.toId}`: ${l.mechanism}") }
        }
        if (immediateFix.isNotBlank()) {
            appendLine()
            appendLine("### Do This Today")
            appendLine(immediateFix)
        }
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        appendLine("FAILURE_RISK: $failureProbability% over $horizon")
        appendLine("AUTOPSY: ${autopsyHeadline.take(220)}")
        nodes.forEach { n ->
            appendLine("CAUSE | ${n.category} | ${n.label} (${n.probability}%) | Tripwire: ${n.tripwire.take(120)} | Fix: ${n.killSwitch.take(120)}")
        }
        if (immediateFix.isNotBlank()) appendLine("TODAY: ${immediateFix.take(220)}")
    }.trim()
}

// ---------------------------------------------------------------------------
// 3. LOGIC BACKTRACK LAB — Step-Level Process Reward & ASTRO Backtracking
// ---------------------------------------------------------------------------

data class BacktrackStep(
    val stepNumber: Int,
    val claim: String,
    val rewardScore: Int, // 0..100 PRM-style score
    val status: String, // SOLID | SHAKY | BROKEN
    val critique: String
)

data class BacktrackReport(
    val prompt: String,
    val overallConfidence: Int,
    val firstBreakStep: Int, // 0 = no break found
    val steps: List<BacktrackStep>,
    val hiddenAssumptions: List<String>,
    val backtrackCorrection: String,
    val verifiedPath: String,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## Logic Backtrack Lab")
        val breakLabel = if (firstBreakStep > 0) "Step #$firstBreakStep" else "None detected"
        appendLine("**Confidence:** $overallConfidence% · **First Break Point:** $breakLabel")
        appendLine()
        appendLine("### Step-by-Step Verification")
        steps.forEach { s ->
            appendLine("- **Step ${s.stepNumber} [${s.status} · ${s.rewardScore}/100]:** ${s.claim}")
            if (s.critique.isNotBlank()) appendLine("  - *Check:* ${s.critique}")
        }
        if (hiddenAssumptions.isNotEmpty()) {
            appendLine()
            appendLine("### Hidden Assumptions")
            hiddenAssumptions.forEach { appendLine("- $it") }
        }
        if (backtrackCorrection.isNotBlank()) {
            appendLine()
            appendLine("### Backtrack Fix")
            appendLine(backtrackCorrection)
        }
        if (verifiedPath.isNotBlank()) {
            appendLine()
            appendLine("### Verified Conclusion")
            appendLine(verifiedPath)
        }
    }.trim()

    fun toCoTTraceSummary(): String = buildString {
        appendLine("CONFIDENCE: $overallConfidence% | FIRST_BREAK: ${if (firstBreakStep > 0) "Step $firstBreakStep" else "None"}")
        steps.forEach { s ->
            appendLine("STEP ${s.stepNumber} | ${s.status} | ${s.rewardScore}% | ${s.claim.take(120)} | ${s.critique.take(100)}")
        }
        if (backtrackCorrection.isNotBlank()) appendLine("BACKTRACK: ${backtrackCorrection.take(260)}")
        if (verifiedPath.isNotBlank()) appendLine("VERIFIED: ${verifiedPath.take(260)}")
    }.trim()
}

// ---------------------------------------------------------------------------
// Engine Implementation (Gemini 3.5 Flash-Lite via Firebase AI Logic)
// ---------------------------------------------------------------------------

class FrontierResearchEngine {
    companion object {
        private const val TAG = "FrontierResearch"
        private const val TIMEOUT_MS = 45_000L
    }

    private val model: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.25f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            },
            systemInstruction = content {
                text(
                    "You are Aura's Frontier Research Reasoning Engine running on Google Gemini 3.5 Flash-Lite. " +
                        "Never flatter or agree politely. Hunt aggressively for flaws, edge cases, causal failure modes, " +
                        "and hidden assumptions. Respond ONLY with valid JSON matching the exact requested schema."
                )
            }
        )
    }

    private suspend fun callJson(prompt: String): JSONObject {
        val raw = withTimeout(TIMEOUT_MS) {
            model.generateContent(prompt).text.orEmpty().trim()
        }
        val cleaned = raw
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        val slice = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
        return JSONObject(slice)
    }

    suspend fun runRedTeamArena(
        target: String,
        focus: String = "General"
    ): Result<RedTeamSession> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Run a ruthless 3-round **Adversarial Red-Team Self-Play Duel** on this submission.
            Match the user's language (English, Hindi, or Hinglish) for readable text.
            Focus lens: $focus
            Submission to attack & harden:
            \"\"\"${target.take(6000)}\"\"\"

            Roles:
            - ATTACKER: Find concrete, real-world exploits, edge cases, loopholes, biases, or failure vectors (zero generic fluff).
            - DEFENDER: Write a sharp, actionable patch for each attack.
            - JUDGE: Score robustness honestly BEFORE (0-100) and AFTER patching (0-100), then output the hardened version.

            Return strict JSON:
            {
              "robustness_before": 42,
              "robustness_after": 84,
              "judge_verdict": "1-2 crisp sentences summarizing what broke and how much stronger it became",
              "clashes": [
                {
                  "round": 1,
                  "severity": "CRITICAL|HIGH|MEDIUM",
                  "exploit_title": "Short 3-5 word vulnerability title",
                  "attack": "Sharp concrete attack or edge case (max 2 sentences)",
                  "defense_patch": "Specific fix that neutralizes it (max 2 sentences)",
                  "status": "PATCHED|MITIGATED|WATCH"
                }
              ],
              "hardened_version": "Improved, battle-tested rewrite of the submission incorporating all patches",
              "remaining_blind_spots": ["1-2 residual risks still worth testing in the real world"]
            }
        """.trimIndent()

        val obj = callJson(prompt)
        val clashesArr = obj.optJSONArray("clashes") ?: JSONArray()
        val clashes = buildList {
            for (i in 0 until clashesArr.length().coerceAtMost(4)) {
                val item = clashesArr.optJSONObject(i) ?: continue
                add(
                    RedTeamClash(
                        round = item.optInt("round", i + 1),
                        severity = item.optString("severity", "MEDIUM").uppercase().trim()
                            .let { if (it in setOf("CRITICAL", "HIGH", "MEDIUM")) it else "MEDIUM" },
                        exploitTitle = item.optString("exploit_title", "Weakness ${i + 1}").trim(),
                        attack = item.optString("attack").trim(),
                        defensePatch = item.optString("defense_patch").trim(),
                        status = item.optString("status", "MITIGATED").uppercase().trim()
                            .let { if (it in setOf("PATCHED", "MITIGATED", "WATCH")) it else "MITIGATED" }
                    )
                )
            }
        }
        val before = obj.optInt("robustness_before", 45).coerceIn(0, 100)
        val after = obj.optInt("robustness_after", (before + 25).coerceAtMost(96)).coerceIn(0, 100)
        Result.success(
            RedTeamSession(
                target = target.trim(),
                focus = focus,
                robustnessBefore = before,
                robustnessAfter = after,
                judgeVerdict = obj.optString("judge_verdict", "Key vulnerabilities identified and patched.").trim(),
                clashes = clashes,
                hardenedVersion = obj.optString("hardened_version").trim(),
                remainingBlindSpots = parseStringList(obj.optJSONArray("remaining_blind_spots"), 4),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "RedTeamArena failed", e)
        Result.failure(e)
    }

    suspend fun runPreMortemXRay(
        plan: String,
        horizon: String = "6 Months"
    ): Result<PreMortemReport> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Run a **Counterfactual Pre-Mortem Simulation + Causal Failure Graph**.
            Assume it is $horizon from today and this plan has ALREADY CATASTROPHICALLY FAILED.
            Work backwards to diagnose the real causal chain of failure, early-warning tripwires, and kill-switches.
            Match the user's language (English, Hindi, or Hinglish).
            Plan:
            \"\"\"${plan.take(5000)}\"\"\"

            Return strict JSON with 4-5 nodes (mix of Root, Cascade, Fatal) and 3-5 causal links:
            {
              "failure_probability": 58,
              "autopsy_headline": "1 punchy sentence stating the exact cause of death",
              "nodes": [
                {
                  "id": "n1",
                  "label": "Short 2-4 word node title",
                  "category": "Root|Cascade|Fatal",
                  "probability": 65,
                  "impact": 80,
                  "symptom": "What goes wrong first",
                  "tripwire": "Measurable early warning signal to watch for",
                  "kill_switch": "Concrete action to stop or pivot before fatal damage"
                }
              ],
              "links": [
                {
                  "from_id": "n1",
                  "to_id": "n2",
                  "mechanism": "Short causal reason (max 10 words)"
                }
              ],
              "immediate_fix": "The single highest-leverage preventive action to take TODAY"
            }
        """.trimIndent()

        val obj = callJson(prompt)
        val nodesArr = obj.optJSONArray("nodes") ?: JSONArray()
        val nodes = buildList {
            for (i in 0 until nodesArr.length().coerceAtMost(5)) {
                val n = nodesArr.optJSONObject(i) ?: continue
                add(
                    PreMortemNode(
                        id = n.optString("id", "n${i + 1}").trim().ifBlank { "n${i + 1}" },
                        label = n.optString("label", "Risk ${i + 1}").trim().take(36),
                        category = n.optString("category", "Cascade").trim()
                            .let {
                                when {
                                    it.equals("Root", true) -> "Root"
                                    it.equals("Fatal", true) -> "Fatal"
                                    else -> "Cascade"
                                }
                            },
                        probability = n.optInt("probability", 50).coerceIn(1, 99),
                        impact = n.optInt("impact", 60).coerceIn(1, 100),
                        symptom = n.optString("symptom").trim(),
                        tripwire = n.optString("tripwire").trim(),
                        killSwitch = n.optString("kill_switch").trim()
                    )
                )
            }
        }
        val validIds = nodes.map { it.id }.toSet()
        val linksArr = obj.optJSONArray("links") ?: JSONArray()
        val links = buildList {
            for (i in 0 until linksArr.length().coerceAtMost(6)) {
                val l = linksArr.optJSONObject(i) ?: continue
                val from = l.optString("from_id").trim()
                val to = l.optString("to_id").trim()
                if (from in validIds && to in validIds && from != to) {
                    add(CausalFailureLink(from, to, l.optString("mechanism", "triggers").trim()))
                }
            }
        }
        Result.success(
            PreMortemReport(
                plan = plan.trim(),
                horizon = horizon,
                failureProbability = obj.optInt("failure_probability", 55).coerceIn(5, 99),
                autopsyHeadline = obj.optString("autopsy_headline", "Unchecked assumptions cascaded into failure.").trim(),
                nodes = nodes,
                links = links,
                immediateFix = obj.optString("immediate_fix").trim(),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "PreMortemXRay failed", e)
        Result.failure(e)
    }

    suspend fun runLogicBacktrack(argument: String): Result<BacktrackReport> = try {
        val t0 = System.currentTimeMillis()
        val prompt = """
            Run **ASTRO-Style Reasoning Verification & Backtracking** with step-level Process Reward scoring (0-100).
            Decompose the user's claim, math/logic reasoning, plan, or belief into 4-6 atomic sequential steps.
            Score EACH step independently (0-100). Identify the FIRST step where logic weakens, jumps, or relies on an unverified assumption.
            Then explicitly backtrack to that exact step, expose hidden assumptions, and produce the verified alternative path.
            Match the user's language (English, Hindi, or Hinglish).

            Input:
            \"\"\"${argument.take(5000)}\"\"\"

            Return strict JSON:
            {
              "overall_confidence": 68,
              "first_break_step": 3,
              "steps": [
                {
                  "step_number": 1,
                  "claim": "Atomic reasoning step or premise",
                  "reward_score": 92,
                  "status": "SOLID|SHAKY|BROKEN",
                  "critique": "Why this step holds or breaks"
                }
              ],
              "hidden_assumptions": ["Unstated assumption 1", "Unstated assumption 2"],
              "backtrack_correction": "Exactly what changes once we backtrack to the weak step",
              "verified_path": "Clear, corrected final conclusion or solution"
            }
        """.trimIndent()

        val obj = callJson(prompt)
        val stepsArr = obj.optJSONArray("steps") ?: JSONArray()
        val steps = buildList {
            for (i in 0 until stepsArr.length().coerceAtMost(7)) {
                val s = stepsArr.optJSONObject(i) ?: continue
                val score = s.optInt("reward_score", 70).coerceIn(0, 100)
                val statusRaw = s.optString("status").uppercase().trim()
                val status = when {
                    statusRaw in setOf("SOLID", "SHAKY", "BROKEN") -> statusRaw
                    score >= 78 -> "SOLID"
                    score >= 48 -> "SHAKY"
                    else -> "BROKEN"
                }
                add(
                    BacktrackStep(
                        stepNumber = s.optInt("step_number", i + 1),
                        claim = s.optString("claim").trim(),
                        rewardScore = score,
                        status = status,
                        critique = s.optString("critique").trim()
                    )
                )
            }
        }
        val detectedBreak = obj.optInt("first_break_step", 0).let { idx ->
            if (idx in 1..steps.size) idx
            else steps.firstOrNull { it.status != "SOLID" }?.stepNumber ?: 0
        }
        Result.success(
            BacktrackReport(
                prompt = argument.trim(),
                overallConfidence = obj.optInt("overall_confidence", 65).coerceIn(0, 100),
                firstBreakStep = detectedBreak,
                steps = steps,
                hiddenAssumptions = parseStringList(obj.optJSONArray("hidden_assumptions"), 5),
                backtrackCorrection = obj.optString("backtrack_correction").trim(),
                verifiedPath = obj.optString("verified_path").trim(),
                latencyMs = System.currentTimeMillis() - t0
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "LogicBacktrack failed", e)
        Result.failure(e)
    }

    private fun parseStringList(arr: JSONArray?, limit: Int): List<String> {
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
