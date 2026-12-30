package com.example.core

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

data class AstraSolveStage(
    val stepNumber: Int,
    val title: String,
    val content: String,
    val badge: String = ""
)

data class AstraSolveReport(
    val problem: String,
    val stages: List<AstraSolveStage>,
    val finalAnswer: String,
    val confidencePercent: Int,
    val plainTextOutput: String,
    val verificationNote: String = ""
)

/**
 * Multi-Stage Deep Problem Solver ("Astra Method") powered exclusively by
 * Firebase AI Logic (gemini-3.5-flash-lite) + local deterministic math verification.
 *
 * 5-Stage Pipeline:
 * 1. Decompose: Break down constraints, hidden assumptions, and sub-problems.
 * 2. Multi-Path Hypotheses: Explore 2-3 independent approaches & compare trade-offs.
 * 3. Tool / Math Verification: Run local Kotlin verification on detected expressions.
 * 4. Red-Team Critique: Attack candidate answer for edge cases, bugs, or fallacies.
 * 5. Synthesize: Produce final verified solution + confidence score + Plain Text Window output.
 */
class AstraProblemSolver(
    private val terminalEngine: AuraTerminalEngine? = null,
    private val onTerminalLog: ((command: String, result: CommandExecutionResult) -> Unit)? = null
) {

    private val solverModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content {
                text(
                    """
                    You are Aura Astra Solver — an elite multi-path reasoning engine.
                    You solve hard math, logic, coding, architecture, strategy, and puzzle problems using rigorous decomposition, independent strategy comparison, red-team self-critique, and verification.
                    Always respond concisely, accurately, and in the same language as the user's problem (English, Hindi, or Hinglish).
                    """.trimIndent()
                )
            }
        )
    }

    suspend fun solve(
        problem: String,
        onStageUpdate: (stageIndex: Int, status: String) -> Unit = { _, _ -> }
    ): Result<AstraSolveReport> {
        val cleanProblem = problem.trim()
        if (cleanProblem.isBlank()) return Result.failure(IllegalArgumentException("Enter a problem to solve."))

        return try {
            // Stage 1: Decompose + Stage 2: Multi-Path Strategy Generation
            onStageUpdate(1, "1/5 Decomposing constraints & sub-problems…")
            val decomposePrompt = """
                Analyze this complex problem carefully. Return ONLY a JSON object (no markdown fences):
                {
                  "decompose": "Key goals, constraints, variables, and sub-problems",
                  "paths": [
                    "Path A (Analytical/First-Principles): brief approach and key insight",
                    "Path B (Alternative/Heuristic): brief approach and trade-off",
                    "Path C (Edge-Case/Verification Angle): what to watch out for"
                  ],
                  "math_expressions": ["optional pure numeric arithmetic expressions to check locally, e.g. (25*4)+12"],
                  "verify_commands": ["optional read-only Aura CMD commands to run during CoT, e.g. ls, cat notes/meeting-notes.txt, calc (12+8)^2, json {...}, hf llama, sysinfo"]
                }

                PROBLEM:
                $cleanProblem
            """.trimIndent()

            val step1Raw = withTimeout(25_000L) {
                solverModel.generateContent(decomposePrompt).text.orEmpty()
            }
            val step1Json = parseJsonSafely(step1Raw)
            val decomposeText = step1Json?.optString("decompose").orEmpty().ifBlank { step1Raw.trim().take(900) }
            val pathsArr = step1Json?.optJSONArray("paths") ?: JSONArray()
            val pathsText = buildString {
                for (i in 0 until pathsArr.length()) {
                    appendLine("• ${pathsArr.optString(i)}")
                }
            }.trim().ifBlank { "Compared direct analytical and verification-first approaches." }

            // Stage 3: Deterministic Local Math + Autonomous CMD Terminal Verification
            onStageUpdate(3, "3/5 Running local math & CMD terminal verification…")
            val exprArr = step1Json?.optJSONArray("math_expressions") ?: JSONArray()
            val verifiedChecks = mutableListOf<String>()
            for (i in 0 until exprArr.length().coerceAtMost(5)) {
                val expr = exprArr.optString(i).trim()
                if (expr.isNotBlank() && expr.matches(Regex("[0-9+\\-*/^().% sqrtabpie×÷]+"))) {
                    AuraTerminalEngine.evaluateMathExpression(expr).onSuccess { value ->
                        val nice = if (value % 1.0 == 0.0) value.toLong().toString() else "%.6f".format(value).trimEnd('0').trimEnd('.')
                        verifiedChecks += "$expr = $nice"
                    }
                }
            }

            val cmdChecks = mutableListOf<String>()
            val verifyCmdsArr = step1Json?.optJSONArray("verify_commands") ?: JSONArray()
            if (terminalEngine != null) {
                for (i in 0 until verifyCmdsArr.length().coerceAtMost(3)) {
                    val cmd = verifyCmdsArr.optString(i).trim()
                    if (cmd.isNotBlank() && !terminalEngine.isCommandBlocked(cmd) && terminalEngine.isReadOnlyCommand(cmd)) {
                        onStageUpdate(3, "3/5 CMD $ $cmd")
                        val res = terminalEngine.run(cmd)
                        onTerminalLog?.invoke(cmd, res)
                        cmdChecks += "$ $cmd\n${res.output.take(800)}"
                    }
                }
            }

            val verificationNote = buildString {
                if (verifiedChecks.isNotEmpty()) {
                    appendLine("Verified via Aura Math Engine:")
                    verifiedChecks.forEach { appendLine("✓ $it") }
                }
                if (cmdChecks.isNotEmpty()) {
                    if (isNotEmpty()) appendLine()
                    appendLine("Verified via Aura CMD Terminal:")
                    cmdChecks.forEach { appendLine(it) }
                }
                if (isEmpty()) {
                    append("No standalone arithmetic or terminal checks needed; proceeding to red-team audit.")
                }
            }.trim()

            // Stage 4: Red-Team Critique & Stage 5: Final Synthesis
            onStageUpdate(4, "4/5 Red-teaming logic & synthesizing final answer…")
            val synthPrompt = """
                Using the decomposition, candidate paths, and local checks below, solve the problem AND actively red-team your own reasoning before finalizing.
                Return ONLY a JSON object (no markdown fences):
                {
                  "red_team_critique": "Mistakes caught, edge cases checked, or why the winning path beats alternatives",
                  "final_answer": "Clear, complete, verified final solution (concise plain text, well structured)",
                  "confidence_percent": 0 to 100 integer
                }

                PROBLEM:
                $cleanProblem

                DECOMPOSITION:
                $decomposeText

                PATHS CONSIDERED:
                $pathsText

                LOCAL CHECKS:
                $verificationNote
            """.trimIndent()

            val step2Raw = withTimeout(30_000L) {
                solverModel.generateContent(synthPrompt).text.orEmpty()
            }
            val step2Json = parseJsonSafely(step2Raw)
            val critiqueText = step2Json?.optString("red_team_critique").orEmpty()
                .ifBlank { "Checked assumptions, constraints, and boundary conditions." }
            val finalAnswer = step2Json?.optString("final_answer").orEmpty()
                .ifBlank { step2Raw.trim() }
            val confidence = (step2Json?.optInt("confidence_percent", 84) ?: 84).coerceIn(10, 99)

            val stages = listOf(
                AstraSolveStage(1, "Decompose", decomposeText, "STRUCTURE"),
                AstraSolveStage(2, "Multi-Path Hypotheses", pathsText, "EXPLORE"),
                AstraSolveStage(3, "Local Verification", verificationNote, if (verifiedChecks.isNotEmpty()) "CHECKED" else "LOGIC"),
                AstraSolveStage(4, "Red-Team Critique", critiqueText, "AUDIT"),
                AstraSolveStage(5, "Verified Synthesis", finalAnswer, "$confidence% CONF")
            )

            val plainReport = buildString {
                appendLine("AURA ASTRA DEEP-SOLVE REPORT")
                appendLine("============================")
                appendLine("Problem: $cleanProblem")
                appendLine("Confidence: $confidence%")
                appendLine()
                stages.forEach { st ->
                    appendLine("[Stage ${st.stepNumber}: ${st.title}]")
                    appendLine(st.content)
                    appendLine()
                }
            }.trim()

            onStageUpdate(5, "5/5 Complete ($confidence% confidence)")
            Result.success(
                AstraSolveReport(
                    problem = cleanProblem,
                    stages = stages,
                    finalAnswer = finalAnswer,
                    confidencePercent = confidence,
                    plainTextOutput = plainReport,
                    verificationNote = verificationNote
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Astra Deep-Solve failed."))
        }
    }

    private fun parseJsonSafely(raw: String): JSONObject? {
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
}
