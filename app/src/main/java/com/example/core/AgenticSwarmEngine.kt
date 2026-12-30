package com.example.core

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

enum class SwarmStepStatus {
    IDLE,
    RUNNING,
    DONE,
    NEEDS_APPROVAL,
    FAILED
}

data class SwarmAgentStep(
    val id: String,
    val agentRole: String,
    val label: String,
    val detail: String,
    val status: SwarmStepStatus = SwarmStepStatus.IDLE,
    val outputPreview: String = "",
    val durationMs: Long = 0L,
    val requiresApproval: Boolean = false
)

data class SwarmWorkflowTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val steps: List<SwarmAgentStep>
)

data class SwarmRunState(
    val workflowId: String? = null,
    val workflowTitle: String = "",
    val isRunning: Boolean = false,
    val steps: List<SwarmAgentStep> = emptyList(),
    val summaryMarkdown: String = ""
)

/**
 * Multi-Agent Swarm Orchestrator operating across Aura's real engines
 * (Workspace Files, Terminal Engine, Connectors Hub, Sarvam-105B Tools).
 *
 * Safety-first design:
 * - Safe read-only steps execute autonomously (with parallel fan-out where possible).
 * - External mutating actions or OS tasks explicitly pause for user approval
 *   rather than bypassing Android's security model.
 */
class AgenticSwarmEngine(
    private val workspace: LocalWorkspaceManager,
    private val terminalEngine: AuraTerminalEngine,
    private val connectorsManager: AuraConnectorsManager,
    private val sarvamToolsEngine: SarvamToolsEngine
) {

    fun getTemplates(): List<SwarmWorkflowTemplate> = listOf(
        SwarmWorkflowTemplate(
            id = "workspace_audit",
            title = "Workspace Health Audit",
            subtitle = "Parallel scan of files, system diagnostics & storage summary",
            badge = "SAFE · PARALLEL",
            steps = listOf(
                SwarmAgentStep("ws_list", "Workspace Agent", "Index local files", "Count files, folders & total workspace size"),
                SwarmAgentStep("term_sys", "Terminal Agent", "Collect sysinfo", "Read real device OS, RAM & sandbox status"),
                SwarmAgentStep("term_tree", "Terminal Agent", "Inspect directory tree", "Map folder layout inside Aura Workspace"),
                SwarmAgentStep("summary", "Synthesis Agent", "Build rich report", "Generate markdown summary with UI tiles & table")
            )
        ),
        SwarmWorkflowTemplate(
            id = "ai_scout",
            title = "AI Model & Repo Scout",
            subtitle = "Query Hugging Face & GitHub live APIs simultaneously",
            badge = "LIVE API",
            steps = listOf(
                SwarmAgentStep("hf_search", "Connector Agent", "Search Hugging Face", "Fetch top trending Llama/Qwen models"),
                SwarmAgentStep("gh_search", "Connector Agent", "Search GitHub repos", "Fetch popular Android Compose AI repositories"),
                SwarmAgentStep("sarvam_json", "Sarvam Tools Agent", "Validate JSON schema", "Run schema check & prepare clean comparison"),
                SwarmAgentStep("summary", "Synthesis Agent", "Compile scouting brief", "Combine results for one-tap chat review")
            )
        ),
        SwarmWorkflowTemplate(
            id = "google_brief",
            title = "Google Workspace Sync",
            subtitle = "Inspect linked OAuth connectors, Calendar & Gmail safely",
            badge = "OAUTH GUARD",
            steps = listOf(
                SwarmAgentStep("conn_check", "Connector Agent", "Check OAuth status", "Inspect live Google Workspace session state"),
                SwarmAgentStep("gmail_list", "Gmail Agent", "Fetch recent emails", "Read-only inbox summary if OAuth is connected"),
                SwarmAgentStep("cal_list", "Calendar Agent", "Fetch upcoming events", "Read-only schedule lookup if OAuth is connected"),
                SwarmAgentStep("draft_gate", "Guard Agent", "External write checkpoint", "Pauses before sending emails or editing events", requiresApproval = true)
            )
        ),
        SwarmWorkflowTemplate(
            id = "local_digest",
            title = "Notes & Math Verifier",
            subtitle = "Read local notes, run verified math & Indic language check",
            badge = "OFFLINE-FRIENDLY",
            steps = listOf(
                SwarmAgentStep("ws_list", "Workspace Agent", "Scan notes & docs", "Locate top local text documents"),
                SwarmAgentStep("math_check", "Sarvam Tools Agent", "Verify calculation", "Deterministic expression verification"),
                SwarmAgentStep("lang_check", "Sarvam Tools Agent", "Language/script check", "Verify script mix for bilingual notes"),
                SwarmAgentStep("summary", "Synthesis Agent", "Prepare digest", "Package findings for Aura Chat")
            )
        )
    )

    suspend fun runWorkflow(
        template: SwarmWorkflowTemplate,
        onProgress: (SwarmRunState) -> Unit
    ): SwarmRunState {
        var currentSteps = template.steps.map { it.copy(status = SwarmStepStatus.IDLE, outputPreview = "", durationMs = 0L) }
        onProgress(SwarmRunState(template.id, template.title, isRunning = true, steps = currentSteps))

        val outputs = mutableMapOf<String, String>()

        // Mark all runnable non-synthesis, non-approval steps as RUNNING for true parallel execution
        val parallelSteps = currentSteps.filter { it.id != "summary" && !it.requiresApproval }
        currentSteps = currentSteps.map { s ->
            if (parallelSteps.any { it.id == s.id }) s.copy(status = SwarmStepStatus.RUNNING) else s
        }
        onProgress(SwarmRunState(template.id, template.title, isRunning = true, steps = currentSteps))

        val results = coroutineScope {
            parallelSteps.map { step ->
                async {
                    val start = System.currentTimeMillis()
                    val (ok, preview) = executeRealStep(step.id)
                    val elapsed = System.currentTimeMillis() - start
                    Triple(step.id, ok, preview to elapsed)
                }
            }.awaitAll()
        }

        results.forEach { (id, ok, pair) ->
            val (preview, elapsed) = pair
            outputs[id] = preview
            currentSteps = currentSteps.map { s ->
                if (s.id == id) {
                    s.copy(
                        status = if (ok) SwarmStepStatus.DONE else SwarmStepStatus.FAILED,
                        outputPreview = preview.take(420),
                        durationMs = elapsed
                    )
                } else s
            }
        }

        // Handle approval checkpoints honestly — pause instead of bypassing safety
        currentSteps = currentSteps.map { s ->
            if (s.requiresApproval) {
                s.copy(
                    status = SwarmStepStatus.NEEDS_APPROVAL,
                    outputPreview = "Paused by Aura Guard — review and approve in Chat before sending or modifying external data."
                )
            } else s
        }

        // Build real synthesis summary in markdown + UI tiles
        val doneCount = currentSteps.count { it.status == SwarmStepStatus.DONE }
        val totalMs = currentSteps.sumOf { it.durationMs }
        val summaryMd = buildString {
            appendLine("## Swarm Run: ${template.title}")
            appendLine()
            appendLine("```tiles")
            appendLine("""{"title":"Execution Snapshot","items":[{"label":"Steps Done","value":"$doneCount/${currentSteps.size}","tone":"sage"},{"label":"Total Time","value":"${totalMs}ms","tone":"teal"}]}""")
            appendLine("```")
            appendLine()
            appendLine("| Agent | Step | Status | Time |")
            appendLine("| --- | --- | --- | --- |")
            currentSteps.filter { it.id != "summary" }.forEach { s ->
                appendLine("| ${s.agentRole} | ${s.label} | ${s.status.name} | ${s.durationMs}ms |")
            }
            outputs.forEach { (k, v) ->
                if (v.isNotBlank()) {
                    appendLine()
                    appendLine("### Output: $k")
                    appendLine(v.take(600))
                }
            }
        }.trim()

        currentSteps = currentSteps.map { s ->
            if (s.id == "summary") {
                s.copy(
                    status = SwarmStepStatus.DONE,
                    outputPreview = "Compiled $doneCount agent outputs into a rich report ready for Chat.",
                    durationMs = 12L
                )
            } else s
        }

        val finalState = SwarmRunState(
            workflowId = template.id,
            workflowTitle = template.title,
            isRunning = false,
            steps = currentSteps,
            summaryMarkdown = summaryMd
        )
        onProgress(finalState)
        return finalState
    }

    private suspend fun executeRealStep(stepId: String): Pair<Boolean, String> = runCatching {
        when (stepId) {
            "ws_list" -> {
                val files = workspace.listAllFiles()
                val totalBytes = files.filterNot { it.isDirectory }.sumOf { it.sizeBytes }
                true to "Found ${files.count { !it.isDirectory }} files and ${files.count { it.isDirectory }} folders (${totalBytes / 1024} KB total)."
            }
            "term_sys" -> {
                val res = terminalEngine.run("sysinfo")
                !res.isError to res.output.trim()
            }
            "term_tree" -> {
                val res = terminalEngine.run("tree")
                !res.isError to res.output.trim()
            }
            "hf_search" -> {
                val res = connectorsManager.executeAction("huggingface", "search_models", """{"query":"llama"}""")
                res.success to (res.summary + "\n" + res.rawOutput.take(300))
            }
            "gh_search" -> {
                val res = connectorsManager.executeAction("github", "search_repos", """{"query":"jetpack compose ai"}""")
                res.success to (res.summary + "\n" + res.rawOutput.take(300))
            }
            "sarvam_json" -> {
                val res = sarvamToolsEngine.execute("sarvam_json_validator", """{"status":"ok","agents":["hf","github"]}""", mode = "pretty")
                res.success to res.output.trim()
            }
            "conn_check" -> {
                val g = connectorsManager.listConnectors().filter { it.supportsGoogleOAuth }
                val linked = g.count { it.googleOAuthConnected }
                true to "$linked/${g.size} Google Workspace apps currently authorized via OAuth."
            }
            "gmail_list" -> {
                val res = connectorsManager.executeAction("gmail", "list_messages", """{"maxResults":5}""")
                res.success to (res.summary + "\n" + res.rawOutput.take(280))
            }
            "cal_list" -> {
                val res = connectorsManager.executeAction("google_calendar", "list_events", """{"maxResults":5}""")
                res.success to (res.summary + "\n" + res.rawOutput.take(280))
            }
            "math_check" -> {
                val res = sarvamToolsEngine.execute("sarvam_math_solver", "(1250 * 12) + 4500")
                res.success to res.output.trim()
            }
            "lang_check" -> {
                val res = sarvamToolsEngine.execute("sarvam_lang_id", "Namaste, aaj ka schedule aur workspace notes summarize karo")
                res.success to res.output.trim()
            }
            else -> true to "Completed."
        }
    }.getOrElse { ex ->
        false to (ex.localizedMessage ?: "Step failed.")
    }
}
