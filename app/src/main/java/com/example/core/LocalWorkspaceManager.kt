package com.example.core

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * Manages the app-scoped Aura Workspace on Android without requiring broad storage permissions.
 * Every mutating operation saves a backup snapshot so actions can be undone cleanly in one tap.
 */
class LocalWorkspaceManager(context: Context) {
    val workspaceDir: File = File(context.filesDir, "aura_workspace").apply { mkdirs() }
    private val snapshotDir: File = File(context.filesDir, "aura_snapshots").apply { mkdirs() }
    private val indexDir: File = File(context.filesDir, "aura_doc_index").apply { mkdirs() }

    init {
        seedStarterWorkspaceIfEmpty()
    }

    private fun seedStarterWorkspaceIfEmpty() {
        val agentJson = File(workspaceDir, "config/agent.json")
        if (agentJson.exists()) {
            runCatching {
                val raw = agentJson.readText(Charsets.UTF_8)
                if (raw.contains("sarvam-2b", ignoreCase = true)) {
                    agentJson.writeText(
                        raw.replace(
                            "\"preferred_local_model\": \"sarvam-2b\"",
                            "\"cloud_model\": \"gemini-3.5-flash-lite\""
                        )
                    )
                }
            }
        }
        val meetingNotes = File(workspaceDir, "notes/meeting-notes.txt")
        if (meetingNotes.exists()) {
            runCatching {
                val raw = meetingNotes.readText(Charsets.UTF_8)
                if (raw.contains("Sarvam 2B local endpoint", ignoreCase = true)) {
                    meetingNotes.writeText(
                        raw.replace(
                            "Test Sarvam 2B local endpoint latency on Wi-Fi",
                            "Verify Gemini 3.5 Flash-Lite (Firebase AI Logic) response speed on Wi-Fi"
                        )
                    )
                }
            }
        }
        if (workspaceDir.listFiles().orEmpty().isNotEmpty()) return

        File(workspaceDir, "README.md").writeText(
            """
            # Aura Workspace

            This folder is your local sandbox on this Android phone. Chat with Aura
            naturally or ask it to create, search, edit, and organize files here.
            Every change saves a before/after diff and backup snapshot for Undo.

            Try asking:
            - "Search for Harbor invoice"
            - "Create a folder called Study and add plan.txt"
            - "List everything inside notes"
            - "Open Wi-Fi settings"
            - "Set a 10 minute timer"
            """.trimIndent()
        )

        File(workspaceDir, "notes").mkdirs()
        File(workspaceDir, "notes/meeting-notes.txt").writeText(
            """
            Weekly Sync Notes
            -----------------
            - Verify Gemini 3.5 Flash-Lite (Firebase AI Logic) response speed on Wi-Fi
            - Verify Guardrail rules before enabling auto-run
            - Share Harbor invoice with accounting on Monday
            """.trimIndent()
        )

        File(workspaceDir, "invoices").mkdirs()
        File(workspaceDir, "invoices/harbor-invoice-2026-04.txt").writeText(
            """
            INVOICE #HB-2041
            Client: Harbor Logistics
            Date: 2026-04-12
            Items:
              - Android workspace automation setup
              - Local chat memory & Undo workflow
            Status: Ready for accountant
            """.trimIndent()
        )

        File(workspaceDir, "config").mkdirs()
        File(workspaceDir, "config/agent.json").writeText(
            """
            {
              "platform": "android",
              "mode": "hybrid",
              "vision_enabled": false,
              "undo_snapshots": true,
              "cloud_model": "gemini-3.5-flash-lite"
            }
            """.trimIndent()
        )
    }

    fun resolveSafe(relativePath: String): File? {
        val cleaned = relativePath.trim()
            .replace('\\', '/')
            .removePrefix("/")
            .removePrefix("~/")
            .removePrefix("workspace/")
        val candidate = if (cleaned.isBlank() || cleaned == ".") workspaceDir else File(workspaceDir, cleaned)
        val rootCanonical = workspaceDir.canonicalFile
        val targetCanonical = candidate.canonicalFile
        return if (targetCanonical == rootCanonical || targetCanonical.path.startsWith(rootCanonical.path + File.separator)) {
            targetCanonical
        } else {
            null
        }
    }

    fun toRelative(file: File): String {
        val rootPath = workspaceDir.canonicalFile.path
        val filePath = file.canonicalFile.path
        return if (filePath == rootPath) "" else filePath.removePrefix(rootPath + File.separator).replace('\\', '/')
    }

    fun listEntries(relativePath: String = ""): List<WorkspaceFile> {
        val dir = resolveSafe(relativePath) ?: return emptyList()
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles().orEmpty()
            .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            .map { file ->
                WorkspaceFile(
                    relativePath = toRelative(file),
                    name = file.name,
                    isDirectory = file.isDirectory,
                    sizeBytes = if (file.isFile) file.length() else 0L,
                    modifiedAt = file.lastModified()
                )
            }
    }

    fun listAllFiles(): List<WorkspaceFile> =
        workspaceDir.walkTopDown()
            .drop(1)
            .filter { it.isFile }
            .sortedBy { it.name.lowercase() }
            .map { file ->
                WorkspaceFile(
                    relativePath = toRelative(file),
                    name = file.name,
                    isDirectory = false,
                    sizeBytes = file.length(),
                    modifiedAt = file.lastModified()
                )
            }
            .toList()

    fun search(query: String, baseRelativePath: String = ""): List<WorkspaceFile> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) return listEntries(baseRelativePath)
        val tokens = q.split(Regex("\\s+")).filter { it.length >= 2 }
        val root = resolveSafe(baseRelativePath) ?: return emptyList()
        if (!root.exists()) return emptyList()

        return root.walkTopDown()
            .drop(1)
            .mapNotNull { file ->
                val rel = toRelative(file)
                val nameLower = file.name.lowercase(Locale.ROOT)
                val relLower = rel.lowercase(Locale.ROOT)
                val nameMatch = nameLower.contains(q) || relLower.contains(q) ||
                    (tokens.isNotEmpty() && tokens.all { tok -> relLower.contains(tok) })
                var snippet: String? = null
                if (file.isFile && DocumentTextExtractor.isSearchableDocument(file)) {
                    val content = getIndexedOrExtractedText(file)
                    if (content.isNotBlank()) {
                        val lines = content.lines()
                        val exactLine = lines.firstOrNull { it.lowercase(Locale.ROOT).contains(q) }
                        val tokenLine = if (exactLine == null && tokens.isNotEmpty()) {
                            lines.firstOrNull { line ->
                                val lower = line.lowercase(Locale.ROOT)
                                tokens.all { tok -> lower.contains(tok) }
                            }
                        } else null
                        val chosen = exactLine ?: tokenLine
                        if (chosen != null) {
                            snippet = chosen.trim().take(140)
                        }
                    }
                }
                if (nameMatch || snippet != null) {
                    WorkspaceFile(
                        relativePath = rel,
                        name = file.name,
                        isDirectory = file.isDirectory,
                        sizeBytes = if (file.isFile) file.length() else 0L,
                        modifiedAt = file.lastModified(),
                        matchedSnippet = snippet
                    )
                } else {
                    null
                }
            }
            .sortedWith(
                compareByDescending<WorkspaceFile> { it.matchedSnippet != null }
                    .thenBy { it.relativePath.lowercase(Locale.ROOT) }
            )
            .toList()
    }

    /**
     * Imports a document chosen via Android Storage Access Framework (zero storage permissions)
     * into aura_workspace/<targetFolder> (defaults to "imports") and indexes its text for search.
     */
    fun importDocument(context: Context, uri: Uri, targetFolder: String = "imports"): Result<WorkspaceFile> {
        return runCatching {
            val folder = resolveSafe(targetFolder)
                ?: throw SecurityException("Target folder escapes Aura Workspace.")
            folder.mkdirs()

            val displayName = DocumentTextExtractor.resolveDisplayName(context, uri)
            val baseName = displayName.substringBeforeLast('.', displayName)
            val ext = displayName.substringAfterLast('.', "")
            var dest = File(folder, displayName)
            var counter = 1
            while (dest.exists()) {
                val candidateName = if (ext.isNotEmpty()) "${baseName}_$counter.$ext" else "${baseName}_$counter"
                dest = File(folder, candidateName)
                counter++
            }

            var copiedBytes = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().buffered().use { output ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        copiedBytes += read
                        if (copiedBytes > DocumentTextExtractor.MAX_IMPORT_BYTES) {
                            output.close()
                            dest.delete()
                            throw IllegalArgumentException("File is larger than 100 MB limit.")
                        }
                        output.write(buf, 0, read)
                    }
                }
            } ?: throw IllegalStateException("Could not read selected file from device.")

            if (DocumentTextExtractor.isSearchableDocument(dest)) {
                val extracted = DocumentTextExtractor.extractSearchableText(dest)
                saveIndexText(dest, extracted)
            }

            WorkspaceFile(
                relativePath = toRelative(dest),
                name = dest.name,
                isDirectory = false,
                sizeBytes = dest.length(),
                modifiedAt = dest.lastModified()
            )
        }
    }

    fun getIndexedOrExtractedText(file: File): String {
        if (!file.exists() || !file.isFile) return ""
        if (DocumentTextExtractor.isEditableTextFile(file) && file.length() < 512_000L) {
            return runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
        }
        val idxFile = indexFileFor(file)
        if (idxFile.exists() && idxFile.lastModified() >= file.lastModified()) {
            val cached = runCatching { idxFile.readText(Charsets.UTF_8) }.getOrDefault("")
            if (!DocumentTextExtractor.isPdf(file) || DocumentTextExtractor.isReadableCleanText(cached)) {
                return cached
            }
            // Purge stale garbled PDF text extracted by older ASCII scanner
            runCatching { idxFile.delete() }
        }
        val extracted = DocumentTextExtractor.extractSearchableText(file)
        if (!DocumentTextExtractor.isPdf(file) || DocumentTextExtractor.isReadableCleanText(extracted)) {
            saveIndexText(file, extracted)
            return extracted
        }
        return ""
    }

    private fun indexFileFor(file: File): File {
        val relKey = toRelative(file).hashCode().toUInt().toString(16) + "_" + file.name.take(32).replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(indexDir, "$relKey.txt")
    }

    fun saveIndexText(file: File, text: String) {
        if (text.isBlank()) return
        runCatching {
            indexFileFor(file).writeText(text, Charsets.UTF_8)
        }
    }

    fun readFileText(relativePath: String): Result<String> {
        val file = resolveSafe(relativePath)
            ?: return Result.failure(SecurityException("Path escapes Aura Workspace."))
        if (!file.exists()) return Result.failure(IllegalArgumentException("File not found: $relativePath"))
        if (file.isDirectory) return Result.failure(IllegalArgumentException("Path is a folder: $relativePath"))
        return runCatching {
            if (DocumentTextExtractor.isEditableTextFile(file)) {
                file.readText(Charsets.UTF_8)
            } else {
                val extracted = getIndexedOrExtractedText(file)
                if (extracted.isNotBlank()) extracted else buildBinaryMetadataSummary(file)
            }
        }
    }

    fun readPdfBytes(relativePath: String): ByteArray? {
        val file = resolveSafe(relativePath) ?: return null
        if (!file.exists() || !file.isFile || !DocumentTextExtractor.isPdf(file)) return null
        if (file.length() > DocumentTextExtractor.MAX_IMPORT_BYTES) return null
        return try {
            file.readBytes()
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    fun findRelevantPersonalDocSnippets(query: String, maxMatches: Int = 20): List<String> {
        val stopWords = setOf(
            "the", "and", "for", "with", "that", "this", "from", "what", "when", "where", "which",
            "about", "into", "your", "have", "find", "search", "open", "read", "tell", "show", "give",
            "make", "can", "you", "file", "files", "document", "doc", "pdf", "ppt", "pptx", "mera",
            "mere", "mein", "hai", "kya", "batao", "dhoond", "please"
        )
        val keywords = query.lowercase(Locale.ROOT)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in stopWords }
            .distinct()
            .take(8)
        if (keywords.isEmpty()) return emptyList()

        val scored = mutableListOf<Pair<Int, String>>()
        workspaceDir.walkTopDown()
            .drop(1)
            .filter { file ->
                if (!file.isFile || !DocumentTextExtractor.isSearchableDocument(file)) return@filter false
                val relPath = toRelative(file)
                relPath.startsWith("imports/") || relPath.startsWith("exports/")
            }
            .forEach { file ->
                val rel = toRelative(file)
                val relLower = rel.lowercase(Locale.ROOT)
                val text = getIndexedOrExtractedText(file)
                val textLower = text.lowercase(Locale.ROOT)
                val score = keywords.sumOf { kw ->
                    var s = 0
                    if (kw in relLower) s += 3
                    if (kw in textLower) s += 2
                    s
                }
                if (score > 0) {
                    val bestLine = text.lines()
                        .firstOrNull { line ->
                            val l = line.lowercase(Locale.ROOT)
                            keywords.any { kw -> kw in l }
                        }?.trim()?.take(260)
                    val entry = if (!bestLine.isNullOrBlank()) {
                        "[$rel] \"$bestLine\""
                    } else {
                        "[$rel] (${LocalWorkspaceManager.formatBytes(file.length())})"
                    }
                    scored += score to entry
                }
            }

        return scored
            .sortedByDescending { it.first }
            .take(maxMatches)
            .map { it.second }
    }

    private fun buildBinaryMetadataSummary(file: File): String {
        val badge = DocumentTextExtractor.documentBadge(file.name)
        val pages = if (DocumentTextExtractor.isPdf(file)) DocumentTextExtractor.getPdfPageCount(file) else 0
        return buildString {
            appendLine("$badge Document: ${file.name}")
            appendLine("Size: ${formatBytes(file.length())}")
            if (pages > 0) appendLine("Pages: $pages")
            appendLine()
            append("No plain text preview extracted. Tap \"Ask Aura\" to analyze it with Gemini Flash-Lite or \"Open\" to view it externally.")
        }
    }

    fun executeFileOp(op: AgentAction.FileOp): ExecutionResult {
        val target = resolveSafe(op.path)
            ?: return ExecutionResult(ExecutionStatus.BLOCKED, "Blocked: path escapes Aura Workspace.")

        return try {
            when (op.operation) {
                FileOperation.LIST -> {
                    val entries = listEntries(op.path)
                    if (entries.isEmpty()) {
                        ExecutionResult(ExecutionStatus.DONE, "Folder is empty: ${op.path.ifBlank { "/" }}")
                    } else {
                        val listing = entries.joinToString("\n") {
                            if (it.isDirectory) "📁 ${it.name}/" else "📄 ${it.name} (${formatBytes(it.sizeBytes)})"
                        }
                        ExecutionResult(ExecutionStatus.DONE, "Contents of ${op.path.ifBlank { "/" }}:\n$listing")
                    }
                }

                FileOperation.SEARCH -> {
                    val q = op.query?.takeIf { it.isNotBlank() } ?: op.path
                    val base = if (op.query.isNullOrBlank()) "" else op.path
                    val matches = search(q, base)
                    if (matches.isEmpty()) {
                        ExecutionResult(ExecutionStatus.DONE, "No files matched \"$q\".")
                    } else {
                        val summary = matches.joinToString("\n") { m ->
                            if (m.matchedSnippet != null) "• ${m.relativePath}\n   \"${m.matchedSnippet}\""
                            else "• ${m.relativePath}"
                        }
                        ExecutionResult(ExecutionStatus.DONE, "Found ${matches.size} match(es) for \"$q\":\n$summary")
                    }
                }

                FileOperation.READ -> {
                    if (!target.exists()) {
                        ExecutionResult(ExecutionStatus.ERROR, "File not found: ${op.path}")
                    } else if (target.isDirectory) {
                        ExecutionResult(ExecutionStatus.ERROR, "${op.path} is a folder. Use list instead.")
                    } else {
                        val rel = toRelative(target)
                        val readRes = readFileText(rel)
                        readRes.fold(
                            onSuccess = { text ->
                                val preview = if (text.length > 6000) text.take(6000) + "\n…(truncated)" else text
                                ExecutionResult(ExecutionStatus.DONE, preview.ifBlank { "(No readable text found in $rel)" })
                            },
                            onFailure = { err ->
                                ExecutionResult(ExecutionStatus.ERROR, "Could not read $rel: ${err.localizedMessage ?: "error"}")
                            }
                        )
                    }
                }

                FileOperation.MKDIR -> {
                    if (target.exists()) {
                        ExecutionResult(ExecutionStatus.DONE, "Folder already exists: ${toRelative(target)}")
                    } else {
                        val created = target.mkdirs()
                        if (created) {
                            ExecutionResult(
                                status = ExecutionStatus.DONE,
                                output = "Created folder ${toRelative(target)}",
                                diffText = DiffUtils.unifiedDiff(toRelative(target), null, "(folder created)"),
                                undoMetadata = UndoMetadata(
                                    operation = FileOperation.MKDIR.wireName,
                                    originalPath = toRelative(target),
                                    existedBefore = false
                                )
                            )
                        } else {
                            ExecutionResult(ExecutionStatus.ERROR, "Could not create folder ${op.path}")
                        }
                    }
                }

                FileOperation.WRITE -> {
                    val existed = target.exists() && target.isFile
                    val before = if (existed) runCatching { target.readText(Charsets.UTF_8) }.getOrNull() else null
                    val backupName = if (existed) saveSnapshot(target) else null
                    val after = op.content.orEmpty()
                    target.parentFile?.mkdirs()
                    target.writeText(after, Charsets.UTF_8)
                    val rel = toRelative(target)
                    ExecutionResult(
                        status = ExecutionStatus.DONE,
                        output = if (existed) "Updated $rel (${after.length} chars)" else "Created $rel (${after.length} chars)",
                        diffText = DiffUtils.unifiedDiff(rel, before, after),
                        undoMetadata = UndoMetadata(
                            operation = FileOperation.WRITE.wireName,
                            originalPath = rel,
                            backupFileName = backupName,
                            existedBefore = existed
                        )
                    )
                }

                FileOperation.APPEND -> {
                    val existed = target.exists() && target.isFile
                    val before = if (existed) target.readText(Charsets.UTF_8) else ""
                    val backupName = if (existed) saveSnapshot(target) else null
                    val addition = op.content.orEmpty()
                    val separator = if (before.isNotEmpty() && !before.endsWith("\n") && !addition.startsWith("\n")) "\n" else ""
                    val after = before + separator + addition
                    target.parentFile?.mkdirs()
                    target.writeText(after, Charsets.UTF_8)
                    val rel = toRelative(target)
                    ExecutionResult(
                        status = ExecutionStatus.DONE,
                        output = "Appended ${addition.length} chars to $rel",
                        diffText = DiffUtils.unifiedDiff(rel, if (existed) before else null, after),
                        undoMetadata = UndoMetadata(
                            operation = FileOperation.APPEND.wireName,
                            originalPath = rel,
                            backupFileName = backupName,
                            existedBefore = existed
                        )
                    )
                }

                FileOperation.DELETE -> {
                    if (!target.exists()) {
                        return ExecutionResult(ExecutionStatus.ERROR, "Nothing to delete at ${op.path}")
                    }
                    val rel = toRelative(target)
                    if (target.isFile) {
                        val before = runCatching { target.readText(Charsets.UTF_8) }.getOrNull()
                        val backupName = saveSnapshot(target)
                        target.delete()
                        ExecutionResult(
                            status = ExecutionStatus.DONE,
                            output = "Deleted $rel (backup saved for Undo)",
                            diffText = DiffUtils.unifiedDiff(rel, before, null),
                            undoMetadata = UndoMetadata(
                                operation = FileOperation.DELETE.wireName,
                                originalPath = rel,
                                backupFileName = backupName,
                                existedBefore = true
                            )
                        )
                    } else {
                        val backupName = saveDirSnapshot(target)
                        target.deleteRecursively()
                        ExecutionResult(
                            status = ExecutionStatus.DONE,
                            output = "Deleted folder $rel (backup saved for Undo)",
                            diffText = DiffUtils.unifiedDiff(rel, "(folder)", null),
                            undoMetadata = UndoMetadata(
                                operation = FileOperation.DELETE.wireName,
                                originalPath = rel,
                                backupFileName = backupName,
                                existedBefore = true
                            )
                        )
                    }
                }

                FileOperation.MOVE, FileOperation.RENAME -> {
                    val destRaw = op.destination
                        ?: return ExecutionResult(ExecutionStatus.ERROR, "Missing destination path for ${op.operation.wireName}.")
                    if (!target.exists()) {
                        return ExecutionResult(ExecutionStatus.ERROR, "Source not found: ${op.path}")
                    }
                    val dest = resolveSafe(destRaw)
                        ?: return ExecutionResult(ExecutionStatus.BLOCKED, "Blocked: destination escapes Aura Workspace.")
                    dest.parentFile?.mkdirs()
                    val oldRel = toRelative(target)
                    val newRel = toRelative(dest)
                    val existedDest = dest.exists()
                    val destBackup = if (existedDest && dest.isFile) saveSnapshot(dest) else null
                    val moved = if (target.isFile) {
                        target.copyTo(dest, overwrite = true)
                        target.delete()
                    } else {
                        target.copyRecursively(dest, overwrite = true)
                        target.deleteRecursively()
                    }
                    if (!moved) {
                        ExecutionResult(ExecutionStatus.ERROR, "Failed to move $oldRel -> $newRel")
                    } else {
                        ExecutionResult(
                            status = ExecutionStatus.DONE,
                            output = "${op.operation.wireName.replaceFirstChar { it.uppercase() }}d $oldRel -> $newRel",
                            diffText = DiffUtils.renameDiff(oldRel, newRel),
                            undoMetadata = UndoMetadata(
                                operation = op.operation.wireName,
                                originalPath = oldRel,
                                destinationPath = newRel,
                                backupFileName = destBackup,
                                existedBefore = existedDest
                            )
                        )
                    }
                }

                FileOperation.COPY -> {
                    val destRaw = op.destination
                        ?: return ExecutionResult(ExecutionStatus.ERROR, "Missing destination path for copy.")
                    if (!target.exists()) {
                        return ExecutionResult(ExecutionStatus.ERROR, "Source not found: ${op.path}")
                    }
                    val dest = resolveSafe(destRaw)
                        ?: return ExecutionResult(ExecutionStatus.BLOCKED, "Blocked: destination escapes Aura Workspace.")
                    dest.parentFile?.mkdirs()
                    val oldRel = toRelative(target)
                    val newRel = toRelative(dest)
                    if (target.isFile) {
                        target.copyTo(dest, overwrite = true)
                    } else {
                        target.copyRecursively(dest, overwrite = true)
                    }
                    ExecutionResult(
                        status = ExecutionStatus.DONE,
                        output = "Copied $oldRel -> $newRel",
                        diffText = DiffUtils.unifiedDiff(newRel, null, "(copied from $oldRel)"),
                        undoMetadata = UndoMetadata(
                            operation = FileOperation.COPY.wireName,
                            originalPath = oldRel,
                            destinationPath = newRel,
                            existedBefore = false
                        )
                    )
                }
            }
        } catch (e: Exception) {
            ExecutionResult(ExecutionStatus.ERROR, e.localizedMessage ?: "File operation failed.")
        }
    }

    fun undo(meta: UndoMetadata): Result<String> {
        return try {
            when (FileOperation.fromWire(meta.operation)) {
                FileOperation.MKDIR -> {
                    val dir = resolveSafe(meta.originalPath) ?: return Result.failure(SecurityException("Invalid path"))
                    if (dir.exists() && dir.isDirectory && dir.listFiles().isNullOrEmpty()) {
                        dir.delete()
                        Result.success("Removed created folder ${meta.originalPath}")
                    } else if (dir.exists()) {
                        dir.deleteRecursively()
                        Result.success("Removed folder ${meta.originalPath}")
                    } else {
                        Result.success("Folder already removed.")
                    }
                }

                FileOperation.WRITE, FileOperation.APPEND -> {
                    val file = resolveSafe(meta.originalPath) ?: return Result.failure(SecurityException("Invalid path"))
                    if (!meta.existedBefore) {
                        if (file.exists()) file.delete()
                        Result.success("Removed newly created file ${meta.originalPath}")
                    } else if (!meta.backupFileName.isNullOrBlank()) {
                        val backup = File(snapshotDir, meta.backupFileName)
                        if (!backup.exists()) return Result.failure(IllegalStateException("Backup snapshot missing."))
                        file.parentFile?.mkdirs()
                        backup.copyTo(file, overwrite = true)
                        Result.success("Restored previous content of ${meta.originalPath}")
                    } else {
                        Result.failure(IllegalStateException("No snapshot available to restore."))
                    }
                }

                FileOperation.DELETE -> {
                    val target = resolveSafe(meta.originalPath) ?: return Result.failure(SecurityException("Invalid path"))
                    val backupName = meta.backupFileName ?: return Result.failure(IllegalStateException("Backup missing."))
                    val backup = File(snapshotDir, backupName)
                    if (!backup.exists()) return Result.failure(IllegalStateException("Backup snapshot missing."))
                    target.parentFile?.mkdirs()
                    if (backup.isDirectory) {
                        backup.copyRecursively(target, overwrite = true)
                    } else {
                        backup.copyTo(target, overwrite = true)
                    }
                    Result.success("Restored deleted item ${meta.originalPath}")
                }

                FileOperation.MOVE, FileOperation.RENAME -> {
                    val orig = resolveSafe(meta.originalPath) ?: return Result.failure(SecurityException("Invalid path"))
                    val dest = meta.destinationPath?.let(::resolveSafe)
                        ?: return Result.failure(IllegalStateException("Missing destination path."))
                    if (dest.exists()) {
                        orig.parentFile?.mkdirs()
                        if (dest.isFile) {
                            dest.copyTo(orig, overwrite = true)
                            dest.delete()
                        } else {
                            dest.copyRecursively(orig, overwrite = true)
                            dest.deleteRecursively()
                        }
                    }
                    if (meta.existedBefore && !meta.backupFileName.isNullOrBlank()) {
                        val backup = File(snapshotDir, meta.backupFileName)
                        if (backup.exists()) backup.copyTo(dest, overwrite = true)
                    }
                    Result.success("Moved ${meta.destinationPath} back to ${meta.originalPath}")
                }

                FileOperation.COPY -> {
                    val dest = meta.destinationPath?.let(::resolveSafe)
                        ?: return Result.failure(IllegalStateException("Missing copy destination."))
                    if (dest.exists()) {
                        if (dest.isDirectory) dest.deleteRecursively() else dest.delete()
                    }
                    Result.success("Removed copied item ${meta.destinationPath}")
                }

                else -> Result.failure(IllegalStateException("Operation is not reversible."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun saveSnapshot(file: File): String {
        val name = "snap_${UUID.randomUUID()}.bak"
        file.copyTo(File(snapshotDir, name), overwrite = true)
        return name
    }

    private fun saveDirSnapshot(dir: File): String {
        val name = "snap_dir_${UUID.randomUUID()}"
        dir.copyRecursively(File(snapshotDir, name), overwrite = true)
        return name
    }

    private fun isLikelyTextFile(file: File): Boolean {
        val ext = file.extension.lowercase()
        return ext in setOf("txt", "md", "json", "xml", "csv", "yaml", "yml", "ini", "cfg", "conf", "log", "kt", "py", "js", "ts", "html", "css", "")
    }

    companion object {
        fun formatBytes(bytes: Long): String = when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            else -> String.format("%.1f MB", bytes / (1024f * 1024f))
        }
    }
}
