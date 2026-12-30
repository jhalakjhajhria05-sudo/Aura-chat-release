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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------------------
// 1. THE PANTHEON — Multi-Persona Adversarial Debate War Room
// ---------------------------------------------------------------------------

data class PantheonPersona(
    val id: String,
    val name: String,
    val role: String,
    val lens: String,
    val monogram: String
)

data class PantheonTurn(
    val round: Int,
    val personaId: String,
    val personaName: String,
    val stance: String, // "FOR", "AGAINST", "CONDITIONAL", "PIVOT"
    val conviction: Int, // 0..100
    val targetPersonaId: String?, // whom they challenged or allied with
    val relation: String, // "CLASH" | "ALLY" | "NEUTRAL"
    val quote: String
)

data class PantheonVerdict(
    val consensusScore: Int, // 0..100 lean confidence
    val winnerLabel: String, // e.g. "Lean: Business (64%)" — never a blind command
    val executiveVerdict: String,
    val frictionPoints: List<String>,
    val blindSpotsCaught: List<String>,
    val decisionMatrix: List<Pair<String, String>>,
    val nextActions: List<String>,
    val flipCondition: String = "",
    val safeTest: String = ""
)

data class PantheonSession(
    val dilemma: String,
    val ruthless: Boolean,
    val personas: List<PantheonPersona>,
    val turns: List<PantheonTurn>,
    val verdict: PantheonVerdict,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## The Pantheon War Room Verdict")
        appendLine("**Dilemma:** $dilemma")
        appendLine("**Mode:** ${if (ruthless) "Ruthless Clash" else "Focused Council"} · **Consensus:** ${verdict.consensusScore}%")
        appendLine()
        appendLine("### Chief Justice Final Verdict")
        appendLine(verdict.executiveVerdict)
        appendLine()
        appendLine("### Final Verdict: ${verdict.winnerLabel} (${verdict.consensusScore}% confidence)")
        if (verdict.flipCondition.isNotBlank()) {
            appendLine("**What flips this:** ${verdict.flipCondition}")
        }
        if (verdict.safeTest.isNotBlank()) {
            appendLine("**Safe low-risk test first:** ${verdict.safeTest}")
        }
        if (verdict.frictionPoints.isNotEmpty()) {
            appendLine()
            appendLine("### Irreconcilable Friction Points")
            verdict.frictionPoints.forEach { appendLine("- $it") }
        }
        if (verdict.blindSpotsCaught.isNotEmpty()) {
            appendLine()
            appendLine("### Blind Spots Caught")
            verdict.blindSpotsCaught.forEach { appendLine("- $it") }
        }
        if (verdict.nextActions.isNotEmpty()) {
            appendLine()
            appendLine("### Next Moves")
            verdict.nextActions.forEachIndexed { i, a -> appendLine("${i + 1}. $a") }
        }
        appendLine()
        appendLine("### Debate Highlights")
        turns.forEach { t ->
            appendLine("- **R${t.round} · ${t.personaName}** (${t.stance}, ${t.conviction}%): \"${t.quote}\"")
        }
    }.trim()

    /**
     * Compact, structured summary for CoT drawers so the Chief Justice verdict
     * (winner, flip condition, safe test) and every mind's thoughts appear cleanly.
     */
    fun toCoTTraceSummary(): String = buildString {
        appendLine("WINNER: ${verdict.winnerLabel.replace("\n", " ").trim()}")
        appendLine("CONFIDENCE: ${verdict.consensusScore}%")
        appendLine("JUDGE: ${verdict.executiveVerdict.replace("\n", " ").trim()}")
        if (verdict.flipCondition.isNotBlank()) {
            appendLine("FLIP: ${verdict.flipCondition.replace("\n", " ").trim()}")
        }
        if (verdict.safeTest.isNotBlank()) {
            appendLine("SAFE_TEST: ${verdict.safeTest.replace("\n", " ").trim()}")
        }
        turns.forEach { t ->
            val cleanQuote = t.quote.replace("\n", " ").replace("|", "/").trim().take(195)
            appendLine("MIND | R${t.round} | ${t.personaName} | ${t.stance} | ${t.conviction}% | $cleanQuote")
        }
    }.trim()
}

// ---------------------------------------------------------------------------
// 2. CHRONOS — Parallel Multiverse Decision Simulator
// ---------------------------------------------------------------------------

enum class TimelineKind(val label: String) {
    BEST("Best Case"),
    BASE("Base Case"),
    WILDCARD("Wildcard"),
    WORST("Worst Case")
}

data class ChronosTimeline(
    val kind: TimelineKind,
    val title: String,
    val probabilityPct: Int,
    val headlineDispatch: String,
    val dayInLifeSnapshot: String,
    val butterflyTrigger: String,
    val secondOrderRipple: String,
    val regretScore: Int, // 0..100 (higher = more regret)
    val milestones: List<String>
)

data class ChronosSimulation(
    val decision: String,
    val horizon: String,
    val activeTwist: String? = null,
    val strategicRecommendation: String,
    val reversibilityScore: Int, // 0..100
    val timelines: List<ChronosTimeline>,
    val latencyMs: Long = 0L
) {
    fun toMarkdownReport(): String = buildString {
        appendLine("## Chronos Multiverse Simulation")
        appendLine("**Decision:** $decision · **Horizon:** $horizon")
        if (!activeTwist.isNullOrBlank()) appendLine("**Injected Twist:** $activeTwist")
        appendLine("**Reversibility:** $reversibilityScore/100")
        appendLine()
        appendLine("### Strategic Compass")
        appendLine(strategicRecommendation)
        appendLine()
        timelines.forEach { tl ->
            appendLine("### ${tl.kind.label} (${tl.probabilityPct}%) — ${tl.title}")
            appendLine("> *Dispatch:* ${tl.headlineDispatch}")
            appendLine("- **Butterfly Trigger:** ${tl.butterflyTrigger}")
            appendLine("- **Second-Order Ripple:** ${tl.secondOrderRipple}")
            appendLine("- **Regret Risk:** ${tl.regretScore}/100")
            tl.milestones.forEach { m -> appendLine("  - $m") }
            appendLine()
        }
    }.trim()
}

// ---------------------------------------------------------------------------
// 3. SYNAPSEWEAVE — Living Gravity Mind-Map & Contradiction Detector
// ---------------------------------------------------------------------------

enum class SynapseNodeType(val label: String) {
    CORE("Core"),
    IDEA("Idea"),
    EVIDENCE("Evidence"),
    RISK("Risk"),
    ACTION("Action")
}

enum class SynapseEdgeKind(val label: String) {
    SUPPORTS("supports"),
    CONTRADICTS("contradicts"),
    TRIGGERS("triggers")
}

data class SynapseNode(
    val id: String,
    val label: String,
    val type: SynapseNodeType,
    val summary: String,
    val weight: Float, // 0.4..1.0
    val x: Float, // normalized -1..1
    val y: Float, // normalized -1..1
    val parentId: String? = null
)

data class SynapseEdge(
    val fromId: String,
    val toId: String,
    val kind: SynapseEdgeKind,
    val reason: String
)

data class SynapseGraph(
    val topic: String,
    val rawInput: String,
    val nodes: List<SynapseNode>,
    val edges: List<SynapseEdge>,
    val keyInsight: String,
    val latencyMs: Long = 0L
) {
    val contradictionCount: Int get() = edges.count { it.kind == SynapseEdgeKind.CONTRADICTS }

    fun toMarkdownReport(): String = buildString {
        appendLine("## SynapseWeave Mind-Map: $topic")
        appendLine("**Nodes:** ${nodes.size} · **Links:** ${edges.size} · **Contradictions Caught:** $contradictionCount")
        appendLine()
        appendLine("### Key Insight")
        appendLine(keyInsight)
        appendLine()
        val contradictions = edges.filter { it.kind == SynapseEdgeKind.CONTRADICTS }
        if (contradictions.isNotEmpty()) {
            appendLine("### Logical Contradictions Detected")
            contradictions.forEach { e ->
                val a = nodes.firstOrNull { it.id == e.fromId }?.label ?: e.fromId
                val b = nodes.firstOrNull { it.id == e.toId }?.label ?: e.toId
                appendLine("- **$a** vs **$b**: ${e.reason}")
            }
            appendLine()
        }
        appendLine("### Concept Nodes")
        nodes.forEach { n ->
            appendLine("- **[${n.type.label}] ${n.label}:** ${n.summary}")
        }
    }.trim()
}

/**
 * Real Firebase AI Logic (`gemini-3.5-flash-lite`) engine powering Aura's 3
 * frontier cognitive instruments: The Pantheon, Chronos Multiverse, and SynapseWeave.
 */
class MindOSFrontierEngine {

    companion object {
        private const val TAG = "MindOSFrontier"
        private const val TIMEOUT_MS = 48_000L

        val PRESET_PERSONAS: List<PantheonPersona> = listOf(
            PantheonPersona("jobs", "Steve Jobs", "Product Visionary", "Obsessive simplicity, taste, brutal focus, kill mediocre features", "SJ"),
            PantheonPersona("marcus", "Marcus Aurelius", "Stoic Strategist", "Long-term resilience, ego control, moral clarity, antifragility", "MA"),
            PantheonPersona("vc", "Cynical VC", "Capital Allocator", "Unit economics, moats, distribution, harsh market reality", "VC"),
            PantheonPersona("redteam", "Red-Team Hacker", "Adversarial Skeptic", "Failure modes, hidden exploits, worst-case blind spots", "RT"),
            PantheonPersona("physicist", "First-Principles", "Systems Physicist", "Strip assumptions to laws of physics, math, and constraints", "FP"),
            PantheonPersona("architect", "Systems Architect", "Scale Engineer", "Reliability, latency, compounding complexity, clean interfaces", "SA"),
            PantheonPersona("economist", "Behavioral Econ", "Incentive Analyst", "Human biases, sunk cost, second-order incentives, game theory", "BE"),
            PantheonPersona("growth", "Growth Operator", "Viral Strategist", "Fast loops, retention hooks, sharp positioning, shipping speed", "GO")
        )
    }

    private val frontierJsonModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                maxOutputTokens = 6144
                temperature = 0.65f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content {
                text(
                    "You are Aura's MindOS Frontier Simulation Kernel. " +
                        "Return ONLY valid, strictly structured JSON matching the requested schema. " +
                        "Be razor-sharp, insightful, specific, zero generic corporate filler, zero markdown fences."
                )
            }
        )
    }

    private fun extractJsonObject(raw: String): JSONObject? {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val s = cleaned.indexOf('{')
        val e = cleaned.lastIndexOf('}')
        if (s < 0 || e <= s) return null
        return runCatching { JSONObject(cleaned.substring(s, e + 1)) }.getOrNull()
    }

    private suspend fun callJson(prompt: String): JSONObject {
        val raw = withTimeout(TIMEOUT_MS) {
            frontierJsonModel.generateContent(content { text(prompt) }).text.orEmpty()
        }
        return extractJsonObject(raw)
            ?: throw IllegalStateException("Frontier kernel returned non-JSON output.")
    }

    // -----------------------------------------------------------------------
    // 1. THE PANTHEON
    // -----------------------------------------------------------------------
    suspend fun runPantheonDebate(
        dilemma: String,
        selectedPersonas: List<PantheonPersona> = emptyList(),
        ruthless: Boolean = true,
        autoSelectExperts: Boolean = selectedPersonas.isEmpty()
    ): Result<PantheonSession> = try {
        val started = System.currentTimeMillis()
        val fallbackCouncil = selectedPersonas.ifEmpty { PRESET_PERSONAS.take(4) }.take(4)
        val panelistSection = if (autoSelectExperts) {
            """
            DYNAMIC EXPERT SELECTION (MANDATORY):
            Invent 4 DISTINCT, real-world domain experts specifically tailored to this exact DILEMMA — do NOT reuse generic startup/tech personas unless the dilemma is actually about startups!
            For example:
            - Health/fitness query -> Sports Physician, Nutritionist, Behavioral Coach, Skeptical Physiologist
            - Exam/study query (JEE/NEET/UPSC/boards) -> Top Rank Mentor, Subject Specialist, Career Economist, Student Psychologist
            - Coding/tech query -> Principal Architect, Security Engineer, Performance Specialist, Product Lead
            - Personal finance/buying query -> Tax CA, Risk-Averse Auditor, Behavioral Economist, Long-Term Investor
            - Gaming/lifestyle/everyday query -> Pro Domain Insider, Time/Productivity Coach, Budget Realist, Devil's Advocate
            Make all 4 genuinely disagree from different angles!
            """.trimIndent()
        } else {
            val personaList = fallbackCouncil.joinToString("\n") {
                "- id=\"${it.id}\", name=\"${it.name}\" (${it.role}): ${it.lens}"
            }
            "PANELISTS (use exact ids):\n$personaList"
        }
        val panelistsJsonBlock = if (autoSelectExperts) {
            """
              "panelists": [
                {
                  "id": "snake_case_id",
                  "name": "Short expert title or realistic specialist name (2-3 words)",
                  "role": "Exact specialty matching this dilemma (2-4 words)",
                  "lens": "What angle/priority drives this expert's argument",
                  "monogram": "2-letter uppercase initials"
                }
              ],
            """.trimIndent() + "\n"
        } else {
            ""
        }
        val prompt = """
            Stage a high-stakes ${if (ruthless) "RUTHLESS, sharp-tongued, zero-mercy" else "intense, incisive"} 2-round intellectual roundtable debate on:
            DILEMMA: "$dilemma"

            $panelistSection

            Return strict JSON with this EXACT structure:
            {
            $panelistsJsonBlock              "turns": [
                {
                  "round": 1,
                  "persona_id": "exact id from panelists",
                  "stance": "FOR|AGAINST|CONDITIONAL|PIVOT",
                  "conviction": 82,
                  "target_persona_id": "exact id or null",
                  "relation": "CLASH|ALLY|NEUTRAL",
                  "quote": "Sharp, distinct voice, 1-2 punchy sentences referencing the exact dilemma"
                }
              ],
              "verdict": {
                "consensus_score": 72,
                "winner_label": "EXACTLY ONE winning choice name (1-4 words, e.g. 'Free Fire' or 'Business' — NEVER 'Both' or 'Depends')",
                "executive_verdict": "2 crisp sentences from Chief Justice: briefly explain WHY this ONE option wins overall over the other, and end with the natural language-matched disclaimer 'at your own risk' (e.g. English: 'According to me, you should choose <option> — but at your own risk.' / Hinglish: 'Mere hisaab se tumhe <option> choose karna chahiye — par apne risk pe.').",
                "flip_condition": "1 crisp sentence naming the exact real-world fact that would flip this verdict to the other option.",
                "safe_test": "1 tiny, low-risk test the user can try before going all in.",
                "friction_points": ["specific clash 1", "specific clash 2", "specific clash 3"],
                "blind_spots_caught": ["hidden risk/blind spot 1", "hidden risk/blind spot 2"],
                "decision_matrix": [{"option": "label", "score": "8/10 · real cost if wrong"}],
                "next_actions": ["safe low-risk step 1", "validation step 2", "decision checkpoint 3"]
              }
            }

            Rules:
            ${if (autoSelectExperts) "- `panelists` MUST contain EXACTLY 4 distinct domain-specific experts matching the dilemma.\n" else ""}- Produce EXACTLY 8 turns: 4 turns in round 1 (every panelist once) + 4 turns in round 2 (direct rebuttals/alliances attacking another panelist's round 1 claim via target_persona_id).
            - Make panelists genuinely disagree — avoid polite echoing!
            - ONE-SIDED FINAL VERDICT + OWN-RISK RULE (MANDATORY):
              * `winner_label` MUST name EXACTLY ONE winning option (NEVER "both", "hybrid", "depends", "tie", "either", or "if X choose A else B").
              * `executive_verdict` gives a brief, sharp explanation for WHY that one choice wins, and closes naturally with "at your own risk" in the user's exact language (English / Hinglish / Hindi / any other language).
            - Match the user's language naturally if dilemma is in Hinglish/Hindi.
        """.trimIndent()

        val obj = callJson(prompt)
        val council = if (autoSelectExperts) {
            val pArr = obj.optJSONArray("panelists")
            val parsed = buildList {
                if (pArr != null) {
                    for (i in 0 until pArr.length()) {
                        val p = pArr.optJSONObject(i) ?: continue
                        val name = p.optString("name").trim()
                        if (name.isBlank()) continue
                        val id = p.optString("id").trim().ifBlank {
                            name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "expert_$i" }
                        }
                        val role = p.optString("role").trim().ifBlank { "Domain Expert" }
                        val lens = p.optString("lens").trim().ifBlank { role }
                        val rawMono = p.optString("monogram").trim().uppercase()
                        val mono = if (rawMono.length in 1..2) rawMono else {
                            name.split(Regex("\\s+")).filter { it.isNotBlank() }.take(2)
                                .joinToString("") { it.first().uppercaseChar().toString() }.ifBlank { "EX" }
                        }
                        add(PantheonPersona(id = id, name = name, role = role, lens = lens, monogram = mono))
                    }
                }
            }.distinctBy { it.id }.take(4)
            if (parsed.size >= 2) parsed else fallbackCouncil
        } else {
            fallbackCouncil
        }
        val turnsArr = obj.optJSONArray("turns") ?: JSONArray()
        val turns = buildList {
            for (i in 0 until turnsArr.length()) {
                val t = turnsArr.optJSONObject(i) ?: continue
                val pid = t.optString("persona_id").trim()
                val persona = council.firstOrNull { it.id.equals(pid, ignoreCase = true) }
                    ?: council.firstOrNull { it.name.equals(pid, ignoreCase = true) }
                    ?: council[i % council.size]
                val targetRaw = t.optString("target_persona_id").trim()
                val targetId = targetRaw.takeIf { it.isNotBlank() && it != "null" && it != persona.id && council.any { p -> p.id == it } }
                val rel = t.optString("relation", "CLASH").uppercase().let {
                    if (it in setOf("CLASH", "ALLY", "NEUTRAL")) it else "NEUTRAL"
                }
                val stance = t.optString("stance", "CONDITIONAL").uppercase().let {
                    if (it in setOf("FOR", "AGAINST", "CONDITIONAL", "PIVOT")) it else "CONDITIONAL"
                }
                val quote = t.optString("quote").trim()
                if (quote.isNotBlank()) {
                    add(
                        PantheonTurn(
                            round = t.optInt("round", if (i < 4) 1 else 2).coerceIn(1, 2),
                            personaId = persona.id,
                            personaName = persona.name,
                            stance = stance,
                            conviction = t.optInt("conviction", 72).coerceIn(10, 100),
                            targetPersonaId = targetId,
                            relation = if (targetId == null) "NEUTRAL" else rel,
                            quote = quote
                        )
                    )
                }
            }
        }
        val vObj = obj.optJSONObject("verdict") ?: JSONObject()
        val matrixArr = vObj.optJSONArray("decision_matrix") ?: JSONArray()
        val matrix = buildList {
            for (i in 0 until matrixArr.length()) {
                val m = matrixArr.optJSONObject(i) ?: continue
                val opt = m.optString("option").trim()
                val sc = m.optString("score").trim()
                if (opt.isNotBlank() && sc.isNotBlank()) add(opt to sc)
            }
        }
        val verdict = PantheonVerdict(
            consensusScore = vObj.optInt("consensus_score", 62).coerceIn(50, 90),
            winnerLabel = vObj.optString("winner_label", "Weighted Lean").trim().ifBlank { "Weighted Lean" },
            executiveVerdict = vObj.optString("executive_verdict", "Weigh the downside risk against your real situation before committing — final call is yours.").trim(),
            frictionPoints = jsonStringList(vObj.optJSONArray("friction_points"), 4),
            blindSpotsCaught = jsonStringList(vObj.optJSONArray("blind_spots_caught"), 4),
            decisionMatrix = matrix.take(4),
            nextActions = jsonStringList(vObj.optJSONArray("next_actions"), 4),
            flipCondition = vObj.optString("flip_condition").trim(),
            safeTest = vObj.optString("safe_test").trim()
        )
        Result.success(
            PantheonSession(
                dilemma = dilemma.trim(),
                ruthless = ruthless,
                personas = council,
                turns = turns,
                verdict = verdict,
                latencyMs = System.currentTimeMillis() - started
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Pantheon debate failed", e)
        Result.failure(e)
    }

    // -----------------------------------------------------------------------
    // 2. CHRONOS MULTIVERSE
    // -----------------------------------------------------------------------
    suspend fun simulateChronos(
        decision: String,
        horizon: String,
        twist: String? = null
    ): Result<ChronosSimulation> = try {
        val started = System.currentTimeMillis()
        val twistBlock = if (!twist.isNullOrBlank()) {
            """INJECTED REALITY TWIST (MUST dramatically ripple across all 4 timelines & shift probabilities): "$twist""""
        } else {
            "No external twist yet."
        }
        val prompt = """
            Run a counterfactual parallel-multiverse decision simulation.
            FORK-IN-THE-ROAD DECISION: "$decision"
            TIME HORIZON: "$horizon"
            $twistBlock

            Return strict JSON with EXACTLY 4 parallel timelines (probabilities MUST sum to 100):
            {
              "strategic_recommendation": "2 sharp sentences telling the user how to tilt the odds",
              "reversibility_score": 65,
              "timelines": [
                {
                  "kind": "BEST|BASE|WILDCARD|WORST",
                  "title": "short dramatic timeline title (3-5 words)",
                  "probability_pct": 25,
                  "headline_dispatch": "A realistic news/journal headline from this alternate future",
                  "day_in_life_snapshot": "2 vivid sentences describing what life/project feels like at the end of $horizon",
                  "butterfly_trigger": "The tiny early event that flips reality onto this branch",
                  "second_order_ripple": "Unexpected downstream consequence most people miss",
                  "regret_score": 20,
                  "milestones": ["milestone 1", "milestone 2", "milestone 3"]
                }
              ]
            }
            Rules:
            - Include ALL 4 kinds exactly once: BEST, BASE, WILDCARD, WORST.
            - Probabilities must be realistic integers summing to 100.
            - Zero vague fluff — make every timeline brutally concrete to the exact decision.
            - Match the user's language naturally if the decision is in Hinglish/Hindi.
        """.trimIndent()

        val obj = callJson(prompt)
        val rawArr = obj.optJSONArray("timelines") ?: JSONArray()
        val parsed = mutableListOf<ChronosTimeline>()
        for (i in 0 until rawArr.length()) {
            val item = rawArr.optJSONObject(i) ?: continue
            val kind = when (item.optString("kind").uppercase().trim()) {
                "BEST" -> TimelineKind.BEST
                "BASE" -> TimelineKind.BASE
                "WILDCARD" -> TimelineKind.WILDCARD
                "WORST" -> TimelineKind.WORST
                else -> TimelineKind.entries[i % 4]
            }
            parsed += ChronosTimeline(
                kind = kind,
                title = item.optString("title", kind.label).trim(),
                probabilityPct = item.optInt("probability_pct", 25).coerceIn(1, 97),
                headlineDispatch = item.optString("headline_dispatch", "").trim(),
                dayInLifeSnapshot = item.optString("day_in_life_snapshot", "").trim(),
                butterflyTrigger = item.optString("butterfly_trigger", "").trim(),
                secondOrderRipple = item.optString("second_order_ripple", "").trim(),
                regretScore = item.optInt("regret_score", 40).coerceIn(0, 100),
                milestones = jsonStringList(item.optJSONArray("milestones"), 4)
            )
        }
        val ordered = TimelineKind.entries.mapNotNull { k -> parsed.firstOrNull { it.kind == k } }
        val sum = ordered.sumOf { it.probabilityPct }.coerceAtLeast(1)
        val normalized = if (sum != 100 && ordered.isNotEmpty()) {
            val scaled = ordered.map { it.copy(probabilityPct = ((it.probabilityPct * 100f) / sum).toInt().coerceAtLeast(1)) }.toMutableList()
            val diff = 100 - scaled.sumOf { it.probabilityPct }
            val maxIdx = scaled.indices.maxByOrNull { scaled[it].probabilityPct } ?: 0
            scaled[maxIdx] = scaled[maxIdx].copy(probabilityPct = (scaled[maxIdx].probabilityPct + diff).coerceAtLeast(1))
            scaled
        } else ordered

        Result.success(
            ChronosSimulation(
                decision = decision.trim(),
                horizon = horizon,
                activeTwist = twist?.trim()?.takeIf { it.isNotBlank() },
                strategicRecommendation = obj.optString("strategic_recommendation", "Protect downside first while keeping optionality alive.").trim(),
                reversibilityScore = obj.optInt("reversibility_score", 60).coerceIn(0, 100),
                timelines = normalized,
                latencyMs = System.currentTimeMillis() - started
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Chronos simulation failed", e)
        Result.failure(e)
    }

    // -----------------------------------------------------------------------
    // 3. SYNAPSEWEAVE — Living Mind-Map & Contradiction Detector
    // -----------------------------------------------------------------------
    suspend fun crystallizeSynapse(rawInput: String): Result<SynapseGraph> = try {
        val started = System.currentTimeMillis()
        val prompt = """
            Decompose the user's messy thoughts/topic into a living cognitive knowledge graph.
            INPUT:
            "$rawInput"

            Return strict JSON:
            {
              "topic": "short 2-4 word graph title",
              "key_insight": "1 sharp synthesis insight revealing the hidden pattern or tension",
              "nodes": [
                {
                  "id": "n1",
                  "label": "short 2-4 word label",
                  "type": "CORE|IDEA|EVIDENCE|RISK|ACTION",
                  "summary": "1 crisp sentence explaining this node",
                  "weight": 0.9
                }
              ],
              "edges": [
                {
                  "from": "n1",
                  "to": "n2",
                  "kind": "SUPPORTS|CONTRADICTS|TRIGGERS",
                  "reason": "short 5-10 word causal or tension reason"
                }
              ]
            }
            Rules:
            - Produce 8 to 11 nodes (EXACTLY 1 CORE node as the anchor, plus mix of IDEA, EVIDENCE, RISK, ACTION).
            - Produce 9 to 14 edges.
            - CRITICALLY: Actively hunt for and include at least 1-2 CONTRADICTS edges showing genuine tensions, trade-offs, or logical contradictions in the user's thinking!
            - Match the user's language naturally if input is in Hinglish/Hindi.
        """.trimIndent()

        val obj = callJson(prompt)
        val rawNodes = obj.optJSONArray("nodes") ?: JSONArray()
        val nodes = mutableListOf<SynapseNode>()
        val total = rawNodes.length().coerceAtLeast(1)
        var coreAssigned = false
        for (i in 0 until rawNodes.length()) {
            val n = rawNodes.optJSONObject(i) ?: continue
            val id = n.optString("id", "n${i + 1}").trim().ifBlank { "n${i + 1}" }
            val type = parseNodeType(n.optString("type"))
            val isCore = type == SynapseNodeType.CORE && !coreAssigned
            if (isCore) coreAssigned = true
            val resolvedType = if (isCore) SynapseNodeType.CORE else if (type == SynapseNodeType.CORE) SynapseNodeType.IDEA else type
            val (nx, ny) = if (isCore) 0f to 0f else {
                val ringIndex = nodes.count { it.type != SynapseNodeType.CORE }
                val ringCount = (total - 1).coerceAtLeast(1)
                val angle = (2.0 * PI * ringIndex) / ringCount - PI / 2.0
                val radius = when (resolvedType) {
                    SynapseNodeType.IDEA -> 0.56f
                    SynapseNodeType.EVIDENCE -> 0.72f
                    SynapseNodeType.RISK -> 0.80f
                    SynapseNodeType.ACTION -> 0.68f
                    SynapseNodeType.CORE -> 0f
                }
                (cos(angle) * radius).toFloat() to (sin(angle) * radius).toFloat()
            }
            nodes += SynapseNode(
                id = id,
                label = n.optString("label", "Concept ${i + 1}").trim().take(28),
                type = resolvedType,
                summary = n.optString("summary", "").trim(),
                weight = n.optDouble("weight", 0.7).toFloat().coerceIn(0.45f, 1.0f),
                x = nx,
                y = ny
            )
        }
        if (nodes.isNotEmpty() && nodes.none { it.type == SynapseNodeType.CORE }) {
            nodes[0] = nodes[0].copy(type = SynapseNodeType.CORE, x = 0f, y = 0f, weight = 1f)
        }
        val validIds = nodes.map { it.id }.toSet()
        val rawEdges = obj.optJSONArray("edges") ?: JSONArray()
        val edges = buildList {
            for (i in 0 until rawEdges.length()) {
                val e = rawEdges.optJSONObject(i) ?: continue
                val from = e.optString("from").trim()
                val to = e.optString("to").trim()
                if (from in validIds && to in validIds && from != to) {
                    add(
                        SynapseEdge(
                            fromId = from,
                            toId = to,
                            kind = parseEdgeKind(e.optString("kind")),
                            reason = e.optString("reason", "").trim()
                        )
                    )
                }
            }
        }
        Result.success(
            SynapseGraph(
                topic = obj.optString("topic", "Synapse Graph").trim(),
                rawInput = rawInput.trim(),
                nodes = nodes,
                edges = edges,
                keyInsight = obj.optString("key_insight", "").trim(),
                latencyMs = System.currentTimeMillis() - started
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "SynapseWeave crystallize failed", e)
        Result.failure(e)
    }

    /**
     * Expands a single node on a living SynapseWeave graph with fresh AI-generated sub-nodes & tension links.
     */
    suspend fun drillSynapseNode(
        graph: SynapseGraph,
        targetNodeId: String
    ): Result<SynapseGraph> = try {
        val target = graph.nodes.firstOrNull { it.id == targetNodeId }
            ?: return Result.failure(IllegalArgumentException("Node not found."))
        val existingLabels = graph.nodes.joinToString(", ") { it.label }
        val prompt = """
            Drill deeper into ONE node of an existing mind-map.
            GRAPH TOPIC: "${graph.topic}"
            EXISTING NODES: $existingLabels
            SELECTED NODE: "${target.label}" [${target.type.label}] — ${target.summary}

            Spawn EXACTLY 3 brand-new deeper child nodes (do NOT repeat existing labels):
            {
              "new_nodes": [
                {
                  "label": "2-4 word label",
                  "type": "IDEA|EVIDENCE|RISK|ACTION",
                  "summary": "1 crisp sentence",
                  "edge_kind": "SUPPORTS|CONTRADICTS|TRIGGERS",
                  "reason": "short 4-9 word link reason"
                }
              ],
              "insight": "1 crisp sentence deepening the graph insight"
            }
        """.trimIndent()

        val obj = callJson(prompt)
        val arr = obj.optJSONArray("new_nodes") ?: JSONArray()
        val addedNodes = mutableListOf<SynapseNode>()
        val addedEdges = mutableListOf<SynapseEdge>()
        val baseAngle = kotlin.math.atan2(target.y.toDouble(), target.x.toDouble())
        val existingCount = graph.nodes.size

        for (i in 0 until arr.length().coerceAtMost(3)) {
            val item = arr.optJSONObject(i) ?: continue
            val newId = "d${existingCount + i + 1}_${System.currentTimeMillis() % 997}"
            val spread = (i - 1) * 0.52
            val angle = baseAngle + spread
            val radius = 0.42f
            val nx = (target.x + cos(angle).toFloat() * radius).coerceIn(-0.92f, 0.92f)
            val ny = (target.y + sin(angle).toFloat() * radius).coerceIn(-0.92f, 0.92f)
            val type = parseNodeType(item.optString("type")).let {
                if (it == SynapseNodeType.CORE) SynapseNodeType.IDEA else it
            }
            addedNodes += SynapseNode(
                id = newId,
                label = item.optString("label", "Sub-node").trim().take(28),
                type = type,
                summary = item.optString("summary", "").trim(),
                weight = 0.62f,
                x = nx,
                y = ny,
                parentId = target.id
            )
            addedEdges += SynapseEdge(
                fromId = target.id,
                toId = newId,
                kind = parseEdgeKind(item.optString("edge_kind")),
                reason = item.optString("reason", "drilled deeper").trim()
            )
        }
        val newInsight = obj.optString("insight").trim().ifBlank { graph.keyInsight }
        Result.success(
            graph.copy(
                nodes = graph.nodes + addedNodes,
                edges = graph.edges + addedEdges,
                keyInsight = newInsight
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "SynapseWeave drill failed", e)
        Result.failure(e)
    }

    private fun parseNodeType(raw: String): SynapseNodeType = when (raw.uppercase().trim()) {
        "CORE" -> SynapseNodeType.CORE
        "EVIDENCE", "FACT", "DATA" -> SynapseNodeType.EVIDENCE
        "RISK", "FEAR", "BLOCKER", "CONFLICT" -> SynapseNodeType.RISK
        "ACTION", "STEP", "EXPERIMENT" -> SynapseNodeType.ACTION
        else -> SynapseNodeType.IDEA
    }

    private fun parseEdgeKind(raw: String): SynapseEdgeKind = when (raw.uppercase().trim()) {
        "CONTRADICTS", "CLASH", "CONFLICTS", "OPPOSES" -> SynapseEdgeKind.CONTRADICTS
        "TRIGGERS", "CAUSES", "LEADS_TO", "SPAWNS" -> SynapseEdgeKind.TRIGGERS
        else -> SynapseEdgeKind.SUPPORTS
    }

    private fun jsonStringList(arr: JSONArray?, limit: Int): List<String> {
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
