package com.example.core

/**
 * Lightweight zero-network offline engine for Android.
 * Handles basic conversational replies plus deterministic Android file, app, and device shortcuts.
 */
object OfflineCommandParser {

    fun parse(rawPrompt: String): AgentTurnResponse {
        val prompt = rawPrompt.trim()
        val lower = prompt.lowercase()
        val actions = mutableListOf<AgentAction>()

        // Creator & background intents when offline
        if (
            lower.contains("who created") || lower.contains("who made") || lower.contains("creator") ||
            lower.contains("kisne banaya") || lower.contains("banaya hai") || lower.contains("jhalak") ||
            lower.contains("hugging face") || lower.contains("huggingface") || lower.contains("linkedin")
        ) {
            return AgentTurnResponse(
                reply = "Aura was created by **Jhalak Jhajhria** (13 years old in 2026, an independent young AI developer from India, online handle `jhalakdev67dev`).\n\n" +
                    "• **LinkedIn:** https://www.linkedin.com/in/jhalak-jhajhria-26857b2a3\n" +
                    "• **Hugging Face:** https://huggingface.co/jhalakdev67dev (separate open-source repos: `aura-v1-lora` & `Aura-v1-lora-beta` — **not** running inside this app)\n" +
                    "• **AI Model in this app:** Runs on **Google Gemini 3.5 Flash-Lite** (cloud, via Firebase AI Logic) — **not** Sarvam-2B locally and **not** Sarvam-105B. The 10 Tools tab items are Sarvam-105B-inspired helper tools.",
                thought = "Shared creator identity, verified links, and Gemini 3.5 Flash-Lite runtime offline.",
                engineUsed = "Offline Mode",
                actions = emptyList()
            )
        }

        // Live release / "what's new" self-awareness from AuraReleaseManifest
        if (AuraReleaseManifest.matchesReleaseQuery(lower)) {
            return AgentTurnResponse(
                reply = AuraReleaseManifest.buildOfflineReply(),
                thought = "Answered directly from the live AuraReleaseManifest v${AuraReleaseManifest.CURRENT_VERSION}.",
                engineUsed = "Offline Mode",
                actions = emptyList()
            )
        }

        // Capabilities & friendly conversational intents when offline
        if (
            lower in setOf("hi", "hello", "hey", "namaste", "good morning", "good evening", "how are you", "help", "what can you do") ||
            lower.contains("capabilities") || lower.contains("capability") || lower.contains("kya kar sakta") ||
            lower.contains("kya kar sakte") || lower.contains("features") || lower.contains("who are you") ||
            lower.contains("which model") || lower.contains("konsa model") || lower.contains("sarvam") ||
            lower.contains("flash lite") || lower.contains("flash-lite") || lower.contains("locally") || lower.contains("local model")
        ) {
            return AgentTurnResponse(
                reply = "**Aura Chat v${AuraReleaseManifest.CURRENT_VERSION}** (by Jhalak Jhajhria) runs on **Google Gemini 3.5 Flash-Lite** in the cloud via Firebase AI Logic — it does **NOT** run Sarvam-2B locally on your phone and is **NOT** running Sarvam-105B. The 10 Tools tab items are **Sarvam-105B-inspired** helper tools powered by Gemini 3.5 Flash-Lite & local Kotlin utilities.\n\n" +
                    "• **Frontier Lab:** 4-Mind Debate, **4 Lenses (Feynman/Chanakya/Taleb/Jobs)**, **Sunk-Cost Breaker**, **Pitch Roaster**, **Fruit Lab (12 Blox Fruits–inspired powers + 2-Fruit Fusion)**, **Deal Dojo**, **First-Principles Decomposer**, **Blind-Spot Interrogator**, **Time Machine**, **Lie & Manipulation Radar**, **Chaos Lab**, Bias Mirror, Butterfly Effect, Game-Theory Matrix, Red-Team, Pre-Mortem, Logic Check, Vault & **17 Real-World Power Tools**.\n" +
                    "• **Chat & Files:** Native in-chat **timelines, flowcharts, progress bars, compare cards, quizzes, flashcards, checklists, kanban boards, live slider calculators & scorecards**, photo-first handwritten OCR, `@` skills, `#` files, 4-item `+` menu, 100 MB limit & coding/PPTX/PDF export.\n" +
                    "• **Phone Control & Connectors:** On-screen app control, OCR, Gmail, Drive, Calendar, Docs, Sheets, Zoho, GitHub & Hugging Face.\n\n" +
                    "_Right now you're in Offline Shortcuts mode (ask \"what's new\" anytime for release notes). Switch to Firebase AI Logic in Settings for full Gemini 3.5 Flash-Lite mode._",
                thought = "Shared live capabilities v${AuraReleaseManifest.CURRENT_VERSION} and clarified Gemini 3.5 Flash-Lite runtime offline.",
                engineUsed = "Offline Mode",
                actions = emptyList()
            )
        }

        // 1. Timer ("set a 10 minute timer", "timer 45 seconds")
        if (lower.contains("timer")) {
            val minMatch = Regex("""(\d+)\s*(?:min|minute|minutes|m)\b""", RegexOption.IGNORE_CASE).find(prompt)
            val secMatch = Regex("""(\d+)\s*(?:sec|second|seconds|s)\b""", RegexOption.IGNORE_CASE).find(prompt)
            val totalSeconds = (minMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0) * 60 +
                (secMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0)
            if (totalSeconds > 0) {
                actions += AgentAction.SetTimer(totalSeconds, null)
            }
        }

        // 2. Alarm ("set alarm for 7:30 am", "alarm 06:45")
        if (lower.contains("alarm")) {
            val timeMatch = Regex("""(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""", RegexOption.IGNORE_CASE)
                .find(prompt.substringAfter("alarm", prompt))
            if (timeMatch != null) {
                var hour = timeMatch.groupValues[1].toIntOrNull() ?: 7
                val minute = timeMatch.groupValues[2].toIntOrNull() ?: 0
                val ampm = timeMatch.groupValues[3].lowercase()
                if (ampm == "pm" && hour in 1..11) hour += 12
                if (ampm == "am" && hour == 12) hour = 0
                actions += AgentAction.CreateAlarm(hour.coerceIn(0, 23), minute.coerceIn(0, 59), null)
            }
        }

        // 3. Settings shortcuts ("open wifi settings", "bluetooth settings", "open battery")
        if (lower.contains("setting") || lower.contains("wi-fi") || lower.contains("wifi") || lower.contains("bluetooth")) {
            val setting = when {
                "wifi" in lower || "wi-fi" in lower -> DeviceSettingType.WIFI
                "bluetooth" in lower -> DeviceSettingType.BLUETOOTH
                "display" in lower || "brightness" in lower -> DeviceSettingType.DISPLAY
                "sound" in lower || "volume" in lower -> DeviceSettingType.SOUND
                "battery" in lower -> DeviceSettingType.BATTERY
                "storage" in lower -> DeviceSettingType.STORAGE
                "app" in lower -> DeviceSettingType.APPS
                else -> DeviceSettingType.GENERAL
            }
            actions += AgentAction.OpenSetting(setting)
        }

        // 4. Copy / Share text
        val copyMatch = Regex("""^copy\s+["'`]([^"'`]+)["'`]""", RegexOption.IGNORE_CASE).find(prompt)
        if (copyMatch != null) {
            actions += AgentAction.CopyText(copyMatch.groupValues[1])
        } else if (lower.startsWith("copy ")) {
            val text = prompt.substringAfter(" ").trim()
            if (text.isNotBlank()) actions += AgentAction.CopyText(text)
        }

        if (lower.startsWith("share ")) {
            val quoted = Regex("""["'`]([^"'`]+)["'`]""").find(prompt)?.groupValues?.getOrNull(1)
            val text = quoted ?: prompt.substringAfter(" ").trim()
            if (text.isNotBlank()) actions += AgentAction.ShareText(text, "Aura Note")
        }

        // 5. Open URL
        val urlMatch = Regex("""(https?://[^\s]+|www\.[^\s]+)""", RegexOption.IGNORE_CASE).find(prompt)
        if (urlMatch != null) {
            val raw = urlMatch.groupValues[1]
            actions += AgentAction.OpenUrl(if (raw.startsWith("http")) raw else "https://$raw")
        }

        // 6. Folder creation
        val mkdirMatch = Regex("""(?:create|make|new)\s+(?:a\s+)?(?:folder|directory|dir)\s+(?:called|named)?\s*["'`]?([a-zA-Z0-9._/\-]+)["'`]?""", RegexOption.IGNORE_CASE).find(prompt)
        val createdFolder = mkdirMatch?.groupValues?.getOrNull(1)?.trim()
        if (!createdFolder.isNullOrBlank()) {
            actions += AgentAction.FileOp(FileOperation.MKDIR, createdFolder)
        }

        // 7. Create/write file
        val writeFileMatch = Regex("""(?:create|make|write|add)\s+(?:a\s+)?(?:file|note)\s+(?:called|named)?\s*["'`]?([a-zA-Z0-9._/\-]+\.[a-zA-Z0-9]+|[a-zA-Z0-9._/\-]+)["'`]?""", RegexOption.IGNORE_CASE).find(prompt)
        if (writeFileMatch != null && !lower.contains("folder")) {
            var filePath = writeFileMatch.groupValues[1].trim()
            if (createdFolder != null && !filePath.contains("/")) {
                filePath = "$createdFolder/$filePath"
            }
            val quotedContent = Regex("""(?:saying|with|content|text|containing|:)\s*["'`]([^"'`]+)["'`]""", RegexOption.IGNORE_CASE)
                .find(prompt)?.groupValues?.getOrNull(1)
                ?: if (lower.contains("saying ")) prompt.substringAfter("saying ").trim() else ""
            actions += AgentAction.FileOp(
                operation = FileOperation.WRITE,
                path = filePath,
                content = quotedContent.ifBlank { "Created by Aura Agent." }
            )
        }

        // 8. Append text
        if (lower.startsWith("append") || lower.contains("append ") || lower.contains("add line")) {
            val pathMatch = Regex("""(?:to|into)\s+["'`]?([a-zA-Z0-9._/\-]+)["'`]?""", RegexOption.IGNORE_CASE).find(prompt)
            val contentMatch = Regex("""["'`]([^"'`]+)["'`]""").find(prompt)
            if (pathMatch != null) {
                val content = contentMatch?.groupValues?.getOrNull(1) ?: "Note added via Aura Agent."
                actions += AgentAction.FileOp(FileOperation.APPEND, pathMatch.groupValues[1], content = content)
            }
        }

        // 9. Search files by name or text inside
        if (lower.startsWith("find ") || lower.startsWith("search ") || lower.contains("search for") || (lower.contains("every ") && lower.contains("invoice"))) {
            val query = when {
                lower.contains("search for ") -> prompt.substringAfter("search for ").trim(' ', '"', '\'', '.')
                lower.startsWith("find ") -> prompt.drop(5).replace(Regex("""^(all|every|files?|notes?|mentioning|with)\s+""", RegexOption.IGNORE_CASE), "").trim(' ', '"', '\'', '.')
                lower.startsWith("search ") -> prompt.drop(7).replace(Regex("""^(all|for|files?)\s+""", RegexOption.IGNORE_CASE), "").trim(' ', '"', '\'', '.')
                else -> "invoice"
            }.substringBefore(" in ").substringBefore(" inside ").trim()
            val folder = if (lower.contains(" in ")) {
                prompt.substringAfter(" in ").trim(' ', '"', '\'', '.')
            } else ""
            if (query.isNotBlank()) {
                actions += AgentAction.FileOp(FileOperation.SEARCH, path = folder, query = query)
            }
        }

        // 10. Read file
        if (lower.startsWith("read ") || lower.startsWith("show file ") || lower.startsWith("open file ")) {
            val targetPath = Regex("""(?:read|show file|open file)\s+["'`]?([a-zA-Z0-9._/\-]+\.[a-zA-Z0-9]+)["'`]?""", RegexOption.IGNORE_CASE)
                .find(prompt)?.groupValues?.getOrNull(1)
            if (targetPath != null) {
                actions += AgentAction.FileOp(FileOperation.READ, path = targetPath)
            }
        }

        // 11. Rename / Move / Copy file
        val renameMatch = Regex("""(?:rename|move|copy)\s+["'`]?([a-zA-Z0-9._/\-]+)["'`]?\s+(?:to|as|into)\s+["'`]?([a-zA-Z0-9._/\-]+)["'`]?""", RegexOption.IGNORE_CASE).find(prompt)
        if (renameMatch != null && copyMatch == null) {
            val op = when {
                lower.startsWith("move") -> FileOperation.MOVE
                lower.startsWith("copy") -> FileOperation.COPY
                else -> FileOperation.RENAME
            }
            actions += AgentAction.FileOp(op, renameMatch.groupValues[1], destination = renameMatch.groupValues[2])
        }

        // 12. Delete
        val deleteMatch = Regex("""(?:delete|remove|trash)\s+(?:file|folder)?\s*["'`]?([a-zA-Z0-9._/\-]+)["'`]?""", RegexOption.IGNORE_CASE).find(prompt)
        if (deleteMatch != null) {
            actions += AgentAction.FileOp(FileOperation.DELETE, deleteMatch.groupValues[1])
        }

        // 13. List folder
        if (actions.isEmpty() && (lower.contains("list") || lower.contains("what files") || lower.contains("what is in") || lower.contains("show folder"))) {
            val inMatch = Regex("""(?:in|inside|of)\s+["'`]?([a-zA-Z0-9._/\-]+)["'`]?""", RegexOption.IGNORE_CASE).find(prompt)
            val folder = inMatch?.groupValues?.getOrNull(1)?.takeUnless { it.equals("my", true) || it.equals("the", true) }.orEmpty()
            actions += AgentAction.FileOp(FileOperation.LIST, path = folder)
        }

        // 14. Open app
        if (actions.isEmpty() && lower.startsWith("open ")) {
            val app = prompt.substringAfter(" ").trim(' ', '.', '"', '\'')
            if (app.isNotBlank()) actions += AgentAction.OpenApp(app)
        }

        val reply = if (actions.isEmpty()) {
            "I'm in offline shortcuts mode, so I can only run direct Android tasks like searching/creating workspace files, opening apps or settings, copying/sharing text, and setting timers/alarms. Switch back to Firebase AI Logic for freeform chat."
        } else if (actions.size == 1) {
            "Here's the step I prepared offline: ${actions.first().summary()}."
        } else {
            "I prepared ${actions.size} offline steps for you. Review them below before running any sensitive changes."
        }

        return AgentTurnResponse(
            reply = reply,
            thought = if (actions.isEmpty()) "" else "Parsed offline using deterministic Android rules.",
            engineUsed = "Offline Mode",
            actions = actions
        )
    }
}
