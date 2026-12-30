package com.example.core

/**
 * Zero-trust Android Guardrail layer. Inspects every model-generated action against protected
 * paths, blocked keywords, and risk tiers before issuing sealed ApprovedAction tokens.
 */
object GuardEngine {
    private val defaultForbiddenPaths = listOf(
        "/system",
        "/data/data",
        "/data/system",
        "/proc",
        "/etc",
        "/bin",
        "/sbin",
        ".ssh",
        "android/data"
    )

    fun evaluate(action: AgentAction, settings: AgentSettings): GuardVerdict {
        val blockedPaths = defaultForbiddenPaths + settings.extraBlockedPathsList().map { it.lowercase() }
        val customBlockedKeywords = settings.extraBlockedKeywordsList()

        // 1. Path traversal & protected path guard
        if (action is AgentAction.FileOp) {
            val pathsToCheck = listOfNotNull(action.path, action.destination)
            for (raw in pathsToCheck) {
                if (isForbiddenPath(raw, blockedPaths)) {
                    return GuardVerdict(
                        riskLevel = RiskLevel.HIGH,
                        blocked = true,
                        reason = "Blocked: protected or invalid path \"$raw\"",
                        status = ApprovalStatus.POLICY_BLOCKED
                    )
                }
            }
        }

        // 2. URL scheme safety check
        if (action is AgentAction.OpenUrl) {
            val lower = action.url.trim().lowercase()
            if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
                return GuardVerdict(
                    riskLevel = RiskLevel.HIGH,
                    blocked = true,
                    reason = "Blocked: only http/https links are allowed.",
                    status = ApprovalStatus.POLICY_BLOCKED
                )
            }
        }

        // 3. Optional user keyword guard across written file content
        if (action is AgentAction.FileOp && (action.operation == FileOperation.WRITE || action.operation == FileOperation.APPEND)) {
            val text = action.content.orEmpty().lowercase()
            val hit = customBlockedKeywords.firstOrNull { it.isNotBlank() && it in text }
            if (hit != null) {
                return GuardVerdict(
                    riskLevel = RiskLevel.HIGH,
                    blocked = true,
                    reason = "Blocked: matches custom Guard keyword \"$hit\"",
                    status = ApprovalStatus.POLICY_BLOCKED
                )
            }
        }

        // 3b. Terminal command safety guard
        if (action is AgentAction.RunCommand) {
            val lower = action.command.trim().lowercase()
            val forbiddenCmds = listOf(
                "rm -rf /", "rm -rf /*", "mkfs", "dd if=", ":(){", "reboot",
                "shutdown", "su ", "sudo ", "chmod 777 /", "format c:", "del /s /q c:"
            )
            if (lower == "su" || lower == "sudo" || lower == "reboot" || forbiddenCmds.any { it in lower }) {
                return GuardVerdict(
                    riskLevel = RiskLevel.HIGH,
                    blocked = true,
                    reason = "Blocked: destructive or privileged shell command is not allowed.",
                    status = ApprovalStatus.POLICY_BLOCKED
                )
            }
        }

        // 4. Risk tiering (PDF & code file exports in exports/ never require user permission)
        if (action is AgentAction.CreateDocument) {
            val fmt = action.format.lowercase().trim().removePrefix(".")
            if (fmt == "pdf" || DocumentExportEngine.isCodeFormat(fmt)) {
                return GuardVerdict(
                    riskLevel = RiskLevel.LOW,
                    blocked = false,
                    reason = if (fmt == "pdf") {
                        "Creates a PDF in exports without requiring permission"
                    } else {
                        "Creates a .$fmt source file in exports (not executed)"
                    },
                    status = ApprovalStatus.AUTO_APPROVED
                )
            }
        }
        val (risk, reason) = assessRisk(action)
        val status = when (risk) {
            RiskLevel.LOW -> if (settings.autoApproveLow) ApprovalStatus.AUTO_APPROVED else ApprovalStatus.PENDING_USER
            RiskLevel.MEDIUM -> if (settings.autoApproveMedium) ApprovalStatus.AUTO_APPROVED else ApprovalStatus.PENDING_USER
            RiskLevel.HIGH -> ApprovalStatus.PENDING_USER
        }
        return GuardVerdict(
            riskLevel = risk,
            blocked = false,
            reason = reason,
            status = status
        )
    }

    fun evaluateActions(actions: List<AgentAction>, settings: AgentSettings): List<StepUiModel> =
        actions.mapIndexed { index, action ->
            val verdict = evaluate(action, settings)
            StepUiModel(
                stepIndex = index + 1,
                action = action,
                actionJson = action.toPrettyJson(),
                verdict = verdict,
                executionStatus = if (verdict.blocked) ExecutionStatus.BLOCKED else ExecutionStatus.PENDING
            )
        }

    fun issueApprovedAction(step: StepUiModel): ApprovedAction? {
        if (step.verdict.blocked) return null
        val allowed = step.verdict.status == ApprovalStatus.AUTO_APPROVED ||
            step.verdict.status == ApprovalStatus.USER_APPROVED
        if (!allowed) return null
        return ApprovedAction(
            stepIndex = step.stepIndex,
            action = step.action,
            verdict = step.verdict
        )
    }

    private fun isForbiddenPath(rawPath: String, blockedPaths: List<String>): Boolean {
        val normalized = rawPath.trim().replace('\\', '/').lowercase()
        if (normalized.contains("../") || normalized == ".." || normalized.endsWith("/..")) {
            return true
        }
        return blockedPaths.any { rule ->
            val r = rule.replace('\\', '/').lowercase()
            r.isNotBlank() && (normalized == r || normalized.startsWith("$r/") || "/$r" in normalized)
        }
    }

    private fun assessRisk(action: AgentAction): Pair<RiskLevel, String> = when (action) {
        is AgentAction.FileOp -> when (action.operation) {
            FileOperation.READ -> RiskLevel.LOW to "Read-only file inspection"
            FileOperation.LIST -> RiskLevel.LOW to "Read-only folder listing"
            FileOperation.SEARCH -> RiskLevel.LOW to "Read-only name and text search"
            FileOperation.MKDIR -> RiskLevel.MEDIUM to "Creates a new folder (reversible)"
            FileOperation.WRITE -> RiskLevel.MEDIUM to "Creates or updates a file (Undo snapshot saved)"
            FileOperation.APPEND -> RiskLevel.MEDIUM to "Appends text to a file (Undo snapshot saved)"
            FileOperation.COPY -> RiskLevel.MEDIUM to "Copies a file or folder (reversible)"
            FileOperation.RENAME -> RiskLevel.MEDIUM to "Renames a file or folder (reversible)"
            FileOperation.MOVE -> RiskLevel.HIGH to "Moves item to a new location"
            FileOperation.DELETE -> RiskLevel.HIGH to "Deletes item — confirm before running"
        }

        is AgentAction.CopyText -> RiskLevel.LOW to "Copies text to Android clipboard"
        is AgentAction.OpenApp -> RiskLevel.MEDIUM to "Launches an installed Android app"
        is AgentAction.OpenUrl -> RiskLevel.MEDIUM to "Opens external link in browser"
        is AgentAction.OpenSetting -> RiskLevel.MEDIUM to "Opens Android system settings screen"
        is AgentAction.ShareText -> RiskLevel.MEDIUM to "Opens Android share sheet"
        is AgentAction.SetTimer -> RiskLevel.MEDIUM to "Creates a countdown timer via Clock app"
        is AgentAction.CreateAlarm -> RiskLevel.MEDIUM to "Creates an alarm via Clock app"
        is AgentAction.InspectScreen -> RiskLevel.MEDIUM to "Captures screen content for Firebase AI Vision (requires active OS permission)"
        is AgentAction.ControlUi -> RiskLevel.MEDIUM to "Controls screen UI via Accessibility (tap, type, scroll) with live Stop button"
        is AgentAction.RunCommand -> {
            val first = action.command.trim().substringBefore(' ').lowercase()
            if (first in setOf(
                    "ls", "ll", "dir", "pwd", "cat", "type", "head", "tail", "tree", "find", "grep", "wc",
                    "pdftotext", "pdfread", "pdf", "pdfinfo", "echo", "clear", "cls",
                    "date", "time", "calc", "json", "base64", "hash", "sysinfo", "env", "uname", "whoami",
                    "id", "hostname", "ifconfig", "ip", "connectors", "hf", "help", "skills",
                    "meta", "exif", "file", "stat", "unzip", "strings", "xxd", "hexdump",
                    "jwt", "dig", "nslookup", "headers", "ssl", "tls", "ping", "portcheck", "ports", "nmap",
                    "whois", "rdap", "pwcheck", "urlencode", "urldecode", "rot13", "kali-tools"
                )
            ) {
                RiskLevel.LOW to "Read-only sandboxed CMD/Kali terminal command"
            } else {
                RiskLevel.MEDIUM to "Executes sandboxed command inside Aura Workspace CMD"
            }
        }
        is AgentAction.ConnectorOp -> {
            val act = action.action.lowercase()
            val isDestructive = act.contains("delete") || act.contains("trash") || act.contains("remove")
            val isWrite = act.contains("send") || act.contains("reply") || act.contains("post") ||
                act.contains("create") || act.contains("draft") || act.contains("append") ||
                act.contains("update") || act.contains("archive") || act.contains("mark") ||
                act.contains("complete")
            when {
                isDestructive -> RiskLevel.HIGH to "Deletes/trashes data in ${action.connectorId} — confirm before running"
                isWrite -> RiskLevel.MEDIUM to "Sends or updates data via ${action.connectorId} connector"
                else -> RiskLevel.LOW to "Reads data via ${action.connectorId} connector API"
            }
        }
        is AgentAction.SarvamTool -> {
            val spec = SarvamToolsEngine.specById(action.toolId)
            if (spec?.scope == SarvamToolScope.STATE_GATED) {
                RiskLevel.MEDIUM to "Sarvam state-gated tool (${spec.moduleBadge})"
            } else {
                RiskLevel.LOW to "Sarvam global read-only tool (${spec?.moduleBadge ?: action.toolId})"
            }
        }
        is AgentAction.CreateDocument -> {
            val fmt = action.format.lowercase().trim().removePrefix(".")
            if (fmt == "pdf" || DocumentExportEngine.isCodeFormat(fmt)) {
                RiskLevel.LOW to "Creates a .$fmt file in Aura Workspace/exports"
            } else {
                RiskLevel.MEDIUM to "Creates a real .$fmt file in Aura Workspace/exports"
            }
        }
    }
}
