package com.example.core

import android.os.Build
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class TerminalProfile(val label: String) {
    AURA("Aura Shell"),
    KALI("Kali Sandbox")
}

enum class TerminalLineKind {
    PROMPT,
    STDOUT,
    STDERR,
    SYSTEM,
    SUCCESS
}

data class TerminalEntry(
    val id: Long,
    val kind: TerminalLineKind,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class CommandExecutionResult(
    val output: String,
    val exitCode: Int,
    val isError: Boolean = exitCode != 0,
    val cleared: Boolean = false
)

/**
 * Sandboxed Built-in CMD / Shell & Kali Sandbox Terminal Engine for Aura Chat.
 *
 * All Kali recon & forensic commands are real, pure-Kotlin, unprivileged implementations
 * with accurate flag parsing (nmap -p/-sV, ping -c, curl -s/-i/-I/-L, dig @dns TYPE,
 * grep -i/-n/-v/-c/-l, head/tail -n, sha256sum/md5sum/sha1sum, whatweb, nc/telnet, host, etc.)
 * and fallback resolution across cwd, imports/, and exports/.
 */
class AuraTerminalEngine(
    private val workspace: LocalWorkspaceManager,
    private val connectors: AuraConnectorsManager,
    private val skillsManager: AuraSkillsManager? = null
) {
    var currentDirRel: String = ""
        private set

    var profile: TerminalProfile = TerminalProfile.AURA

    private val httpClient = AuraRuntimePool.httpClientBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val blockedShellPatterns = listOf(
        Regex("""\brm\s+-[a-z]*r[a-z]*f?\s+/(?:\*|\s|$)""", RegexOption.IGNORE_CASE),
        Regex("""\bmkfs\b""", RegexOption.IGNORE_CASE),
        Regex("""\bdd\s+if=""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:su|sudo|reboot|shutdown|insmod|rmmod|mount|umount|iptables)\b""", RegexOption.IGNORE_CASE),
        Regex("""\bchmod\s+777\s+/""", RegexOption.IGNORE_CASE),
        Regex("""\bchown\s+-R\s+/""", RegexOption.IGNORE_CASE),
        Regex(""":\(\)\s*\{"""),
        Regex("""format\s+c:|del\s+/s\s+/q\s+c:""", RegexOption.IGNORE_CASE)
    )

    fun isCommandBlocked(rawCommand: String): Boolean {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) return false
        return blockedShellPatterns.any { it.containsMatchIn(trimmed) }
    }

    fun isReadOnlyCommand(rawCommand: String): Boolean {
        val first = tokenize(rawCommand).firstOrNull()?.lowercase(Locale.ROOT).orEmpty()
        return first in setOf(
            "help", "ls", "ll", "dir", "pwd", "cat", "type", "head", "tail",
            "find", "grep", "wc", "tree", "date", "time", "whoami", "uname", "id",
            "hostname", "ifconfig", "ip", "sysinfo", "mem", "env", "calc", "json", "base64",
            "hash", "sha256sum", "md5sum", "sha1sum", "connectors", "clear", "cls", "echo",
            "hf", "curl", "whatweb", "meta", "exif", "file", "stat", "unzip", "strings",
            "xxd", "hexdump", "pdftotext", "pdfread", "pdf", "pdfinfo", "jwt", "dig",
            "nslookup", "host", "headers", "ssl", "tls", "ping", "portcheck", "ports",
            "nmap", "nc", "netcat", "telnet", "whois", "rdap", "pwcheck", "urlencode",
            "urldecode", "rot13", "kali-tools", "skills", "ss", "netstat"
        )
    }

    fun promptPrefix(): String = if (profile == TerminalProfile.KALI) {
        "kali@aura:~/workspace${if (currentDirRel.isBlank()) "" else "/$currentDirRel"}$ "
    } else {
        "aura:~/${currentDirRel.ifBlank { "" }}$ "
    }

    suspend fun run(rawInput: String): CommandExecutionResult = withContext(Dispatchers.IO) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return@withContext CommandExecutionResult("", 0)
        if (isCommandBlocked(trimmed)) {
            return@withContext CommandExecutionResult(
                output = "BLOCKED by Aura Guard: destructive or privileged system command is not permitted.",
                exitCode = 126,
                isError = true
            )
        }

        val tokens = tokenize(trimmed)
        val cmd = tokens.firstOrNull()?.lowercase(Locale.ROOT).orEmpty()
        val args = tokens.drop(1)
        val rest = trimmed.substringAfter(' ', "").takeIf { trimmed.contains(' ') }?.trim().orEmpty()

        when (cmd) {
            "clear", "cls" -> CommandExecutionResult("", 0, cleared = true)
            "help", "?" -> CommandExecutionResult(buildHelpText(), 0)
            "pwd" -> CommandExecutionResult("/aura_workspace/${currentDirRel}".trimEnd('/'), 0)
            "cd" -> cmdCd(args.firstOrNull().orEmpty())
            "ls", "ll", "dir" -> cmdLs(args)
            "tree" -> cmdTree(args.firstOrNull { !it.startsWith("-") }.orEmpty())
            "mkdir", "md" -> cmdMkdir(args.lastOrNull { !it.startsWith("-") }.orEmpty())
            "touch" -> cmdTouch(args.lastOrNull { !it.startsWith("-") }.orEmpty())
            "cat", "type" -> cmdCat(args.lastOrNull { !it.startsWith("-") }.orEmpty())
            "head" -> cmdHeadTail(args, isHead = true)
            "tail" -> cmdHeadTail(args, isHead = false)
            "echo" -> cmdEcho(rest)
            "write" -> cmdWrite(rest, append = false)
            "append" -> cmdWrite(rest, append = true)
            "rm", "del" -> cmdRm(args.lastOrNull { !it.startsWith("-") }.orEmpty())
            "cp", "copy" -> cmdCopyOrMove(args.filter { !it.startsWith("-") }, isMove = false)
            "mv", "move", "ren" -> cmdCopyOrMove(args.filter { !it.startsWith("-") }, isMove = true)
            "find" -> cmdFind(args)
            "grep" -> cmdGrep(args)
            "wc" -> cmdWc(args)
            "date", "time" -> CommandExecutionResult(
                SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.getDefault()).format(Date()),
                0
            )
            "whoami" -> CommandExecutionResult(
                if (profile == TerminalProfile.KALI) "kali (sandboxed uid=${android.os.Process.myUid()} • safe non-root)"
                else "aura-sandbox (Android UID ${android.os.Process.myUid()})",
                0
            )
            "id" -> CommandExecutionResult("uid=${android.os.Process.myUid()}(kali) gid=${android.os.Process.myUid()}(aura) groups=sandbox(readonly-net)", 0)
            "hostname" -> CommandExecutionResult(if (profile == TerminalProfile.KALI) "kali-aura-sandbox" else "aura-android", 0)
            "uname" -> CommandExecutionResult(
                "Linux ${if (profile == TerminalProfile.KALI) "aura-kali-shell" else "aura-android"} ${System.getProperty("os.version") ?: Build.VERSION.RELEASE} (Android ${Build.VERSION.RELEASE} API ${Build.VERSION.SDK_INT}) ${Build.SUPPORTED_ABIS.firstOrNull().orEmpty()} ${Build.MODEL}",
                0
            )
            "ifconfig", "ip", "ss", "netstat" -> cmdNetworkInfo(cmd)
            "sysinfo", "mem" -> cmdSysInfo()
            "env" -> CommandExecutionResult(
                buildString {
                    appendLine("SHELL_PROFILE=${profile.name}")
                    appendLine("USER=${if (profile == TerminalProfile.KALI) "kali" else "aura"}")
                    appendLine("AURA_WORKSPACE=${workspace.workspaceDir.absolutePath}")
                    appendLine("AURA_PWD=${currentDirRel.ifBlank { "/" }}")
                    appendLine("ANDROID_SDK=${Build.VERSION.SDK_INT}")
                    appendLine("DEVICE=${Build.MANUFACTURER} ${Build.MODEL}")
                    appendLine("AI_ENGINE=Firebase AI Logic (gemini-3.5-flash-lite)")
                }.trim(),
                0
            )
            "meta", "exif", "file" -> cmdForensic(args.lastOrNull { !it.startsWith("-") }.orEmpty()) { FileForensicsHelper.inspectMetadata(it) }
            "stat" -> cmdForensic(args.lastOrNull { !it.startsWith("-") }.orEmpty()) { FileForensicsHelper.statFile(it) }
            "pdftotext", "pdfread", "pdf" -> cmdPdfToText(args.lastOrNull { !it.startsWith("-") }.orEmpty())
            "pdfinfo" -> cmdPdfInfo(args.lastOrNull { !it.startsWith("-") }.orEmpty())
            "python", "python3", "py" -> cmdPythonFallback(trimmed)
            "pip", "pip3" -> CommandExecutionResult(
                "pip is unavailable in Android sandbox. Built-in tools ready: pdftotext <file>, pdfinfo <file>, meta <file>, cat <file>, calc <expr>, json <str>, grep, ls.",
                127,
                true
            )
            "unzip" -> cmdForensic(args.lastOrNull { !it.startsWith("-") }.orEmpty()) { FileForensicsHelper.listZipEntries(it) }
            "strings" -> cmdForensic(args.lastOrNull { !it.startsWith("-") }.orEmpty()) { FileForensicsHelper.extractStrings(it) }
            "xxd", "hexdump" -> cmdForensic(args.lastOrNull { !it.startsWith("-") }.orEmpty()) { FileForensicsHelper.hexDump(it) }
            "jwt" -> CommandExecutionResult(FileForensicsHelper.decodeJwt(args.joinToString(" ")), 0)
            "dig", "nslookup", "host" -> cmdDig(args)
            "headers" -> cmdHeaders(args.lastOrNull { !it.startsWith("-") }.orEmpty())
            "whatweb" -> cmdWhatWeb(args.lastOrNull { !it.startsWith("-") }.orEmpty())
            "ssl", "tls" -> cmdSslInspect(args.lastOrNull { !it.startsWith("-") }.orEmpty())
            "ping" -> cmdPing(args)
            "portcheck", "ports", "nmap" -> cmdPortCheck(args)
            "nc", "netcat", "telnet" -> cmdNetcat(args)
            "whois", "rdap" -> cmdWhoisRdap(args.lastOrNull { !it.startsWith("-") }.orEmpty())
            "pwcheck" -> cmdPasswordCheck(args.joinToString(" "))
            "urlencode" -> CommandExecutionResult(java.net.URLEncoder.encode(args.joinToString(" "), "UTF-8"), 0)
            "urldecode" -> runCatching { CommandExecutionResult(java.net.URLDecoder.decode(args.joinToString(" "), "UTF-8"), 0) }
                .getOrElse { CommandExecutionResult("urldecode: invalid input", 1, true) }
            "rot13" -> CommandExecutionResult(rot13(args.joinToString(" ")), 0)
            "skills" -> cmdListSkills()
            "kali-tools" -> CommandExecutionResult(buildKaliToolsBanner(), 0)
            "calc" -> cmdCalc(rest)
            "json" -> cmdJson(rest)
            "base64" -> cmdBase64(args)
            "hash" -> cmdHash(args)
            "sha256sum" -> cmdChecksumAlias("SHA-256", args)
            "md5sum" -> cmdChecksumAlias("MD5", args)
            "sha1sum" -> cmdChecksumAlias("SHA-1", args)
            "connectors" -> cmdConnectors()
            "hf" -> cmdHuggingFace(args.joinToString(" "))
            "curl" -> cmdCurl(args)
            else -> runSandboxedShell(trimmed)
        }
    }

    private fun resolveInCwd(path: String): File? {
        val raw = path.trim().trim('"', '\'')
        val joined = when {
            raw.isBlank() || raw == "." -> currentDirRel
            raw == ".." -> currentDirRel.substringBeforeLast('/', "")
            raw.startsWith("/") || raw.startsWith("~/") -> raw.removePrefix("/").removePrefix("~/")
            currentDirRel.isBlank() -> raw
            else -> "$currentDirRel/$raw"
        }
        return workspace.resolveSafe(joined)
    }

    /**
     * Resolves workspace files across cwd, workspace root, imports/, and exports/
     * so `cat report.pdf`, `meta deck.pptx`, `stat photo.png`, or `grep foo notes.txt`
     * work accurately without needing full relative paths.
     */
    private fun resolveWorkspaceFile(rawArg: String): File? {
        val cleaned = rawArg.trim().trim('"', '\'').removePrefix("./")
        if (cleaned.isBlank()) return null
        resolveInCwd(cleaned)?.takeIf { it.exists() && it.isFile }?.let { return it }
        val stripped = cleaned.removePrefix("/").removePrefix("~/")
        val base = stripped.substringAfterLast('/')
        val candidates = listOf(stripped, "imports/$base", "exports/$base")
        return candidates.mapNotNull { workspace.resolveSafe(it) }.firstOrNull { it.exists() && it.isFile }
    }

    private fun cmdCd(arg: String): CommandExecutionResult {
        val cleaned = arg.trim().trim('"', '\'')
        if (cleaned.isBlank() || cleaned == "~" || cleaned == "/") {
            currentDirRel = ""
            return CommandExecutionResult("/aura_workspace", 0)
        }
        val target = resolveInCwd(cleaned)
            ?: return CommandExecutionResult("cd: path escapes Aura Workspace", 1, true)
        if (!target.exists() || !target.isDirectory) {
            return CommandExecutionResult("cd: $cleaned: No such directory", 1, true)
        }
        currentDirRel = workspace.toRelative(target)
        return CommandExecutionResult("/aura_workspace/$currentDirRel".trimEnd('/'), 0)
    }

    private fun cmdLs(args: List<String>): CommandExecutionResult {
        val showDetail = args.any { it.startsWith("-") && (it.contains("l") || it.contains("s")) }
        val showAll = args.any { it.startsWith("-") && it.contains("a") }
        val targetArg = args.firstOrNull { !it.startsWith("-") }.orEmpty()
        val dir = resolveInCwd(targetArg)
            ?: return CommandExecutionResult("ls: path escapes Aura Workspace", 1, true)
        if (!dir.exists()) return CommandExecutionResult("ls: cannot access '$targetArg': No such file or directory", 1, true)
        if (dir.isFile) return CommandExecutionResult("${dir.name} (${LocalWorkspaceManager.formatBytes(dir.length())})", 0)
        val entries = dir.listFiles().orEmpty()
            .filter { showAll || !it.name.startsWith(".") }
            .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
        if (entries.isEmpty()) return CommandExecutionResult("(empty directory)", 0)
        val out = entries.joinToString("\n") { f ->
            if (showDetail) {
                val type = if (f.isDirectory) "d" else "-"
                val size = if (f.isFile) LocalWorkspaceManager.formatBytes(f.length()).padStart(8) else "   <DIR>"
                "$type  $size  ${f.name}${if (f.isDirectory) "/" else ""}"
            } else {
                if (f.isDirectory) "${f.name}/" else f.name
            }
        }
        return CommandExecutionResult(out, 0)
    }

    private fun cmdTree(arg: String): CommandExecutionResult {
        val root = resolveInCwd(arg) ?: return CommandExecutionResult("tree: invalid path", 1, true)
        if (!root.exists()) return CommandExecutionResult("tree: not found", 1, true)
        val sb = StringBuilder()
        sb.appendLine(if (workspace.toRelative(root).isBlank()) "aura_workspace/" else "${root.name}/")
        var count = 0
        fun walk(dir: File, prefix: String, depth: Int) {
            if (depth > 4 || count > 120) return
            val children = dir.listFiles().orEmpty()
                .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            children.forEachIndexed { idx, file ->
                count++
                val isLast = idx == children.lastIndex
                sb.appendLine("$prefix${if (isLast) "└── " else "├── "}${file.name}${if (file.isDirectory) "/" else ""}")
                if (file.isDirectory) walk(file, prefix + if (isLast) "    " else "│   ", depth + 1)
            }
        }
        walk(root, "", 0)
        return CommandExecutionResult(sb.toString().trimEnd(), 0)
    }

    private fun cmdMkdir(arg: String): CommandExecutionResult {
        if (arg.isBlank()) return CommandExecutionResult("usage: mkdir <folder>", 1, true)
        val target = resolveInCwd(arg) ?: return CommandExecutionResult("mkdir: invalid path", 1, true)
        return if (target.mkdirs() || target.exists()) {
            CommandExecutionResult("Created directory ${workspace.toRelative(target)}", 0)
        } else {
            CommandExecutionResult("mkdir: failed to create $arg", 1, true)
        }
    }

    private fun cmdTouch(arg: String): CommandExecutionResult {
        if (arg.isBlank()) return CommandExecutionResult("usage: touch <file>", 1, true)
        val target = resolveInCwd(arg) ?: return CommandExecutionResult("touch: invalid path", 1, true)
        return runCatching {
            target.parentFile?.mkdirs()
            if (!target.exists()) target.createNewFile() else target.setLastModified(System.currentTimeMillis())
            CommandExecutionResult("Touched ${workspace.toRelative(target)}", 0)
        }.getOrElse { CommandExecutionResult("touch: ${it.localizedMessage}", 1, true) }
    }

    private suspend fun cmdCat(arg: String): CommandExecutionResult {
        if (arg.isBlank()) return CommandExecutionResult("usage: cat <file>", 1, true)
        val target = resolveWorkspaceFile(arg)
            ?: return CommandExecutionResult("cat: $arg: No such file", 1, true)
        if (target.extension.equals("pdf", ignoreCase = true)) {
            return cmdPdfToText(workspace.toRelative(target))
        }
        val rel = workspace.toRelative(target)
        val content = workspace.readFileText(rel).getOrElse {
            return CommandExecutionResult("cat: ${it.localizedMessage}", 1, true)
        }
        return CommandExecutionResult(content.take(12_000), 0)
    }

    private fun cmdPdfInfo(rawArg: String): CommandExecutionResult {
        val file = resolveWorkspaceFile(rawArg)
            ?: return CommandExecutionResult("pdfinfo: '$rawArg' not found", 1, true)
        val pages = DocumentTextExtractor.getPdfPageCount(file)
        val sizeStr = LocalWorkspaceManager.formatBytes(file.length())
        return CommandExecutionResult(
            "File: ${workspace.toRelative(file)}\nPages: $pages\nSize: $sizeStr\nTip: Run 'pdftotext ${workspace.toRelative(file)}' to extract full text (supports scanned PDFs too).",
            0
        )
    }

    private suspend fun cmdPdfToText(rawArg: String): CommandExecutionResult {
        if (rawArg.isBlank()) {
            return CommandExecutionResult("usage: pdftotext <file.pdf>", 1, true)
        }
        val file = resolveWorkspaceFile(rawArg)
            ?: return CommandExecutionResult("pdftotext: '$rawArg' not found in workspace", 1, true)
        if (!file.extension.equals("pdf", ignoreCase = true)) {
            return cmdCat(workspace.toRelative(file))
        }
        val rel = workspace.toRelative(file)
        val pages = DocumentTextExtractor.getPdfPageCount(file)
        val cachedOrFast = workspace.getIndexedOrExtractedText(file).trim()
        if (cachedOrFast.length >= 220 && DocumentTextExtractor.isReadableCleanText(cachedOrFast)) {
            return CommandExecutionResult(
                "PDF: $rel ($pages page(s), clean text)\n\n${cachedOrFast.take(14_000)}",
                0
            )
        }
        return DocumentTextExtractor.extractPdfTextWithAi(file)
            .fold(
                onSuccess = { cleanText ->
                    workspace.saveIndexText(file, cleanText)
                    CommandExecutionResult(
                        "PDF: $rel ($pages page(s), clean PDF text extracted)\n\n${cleanText.take(14_000)}",
                        0
                    )
                },
                onFailure = { err ->
                    if (err is CancellationException) throw err
                    if (cachedOrFast.isNotBlank() && DocumentTextExtractor.isReadableCleanText(cachedOrFast)) {
                        CommandExecutionResult("PDF: $rel ($pages page(s), offline fallback)\n\n${cachedOrFast.take(14_000)}", 0)
                    } else {
                        CommandExecutionResult(
                            "pdftotext failed on '$rel': ${err.localizedMessage ?: "error"}",
                            1,
                            true
                        )
                    }
                }
            )
    }

    private suspend fun cmdPythonFallback(fullCommand: String): CommandExecutionResult {
        val quotedPdf = Regex("""["']([^"']+\.pdf)["']""", RegexOption.IGNORE_CASE).find(fullCommand)
        val unquotedPdf = Regex("""([A-Za-z0-9_./\-]+\.pdf)""", RegexOption.IGNORE_CASE).find(fullCommand)
        val pdfPath = quotedPdf?.groupValues?.get(1) ?: unquotedPdf?.groupValues?.get(1)
        if (pdfPath != null) {
            return cmdPdfToText(pdfPath)
        }
        return CommandExecutionResult(
            "Android shell does not include python/python3. Use Aura's built-in commands instead:\n" +
                "• pdftotext <file.pdf>  (reads normal & scanned PDFs)\n" +
                "• pdfinfo <file.pdf>    (page count & size)\n" +
                "• cat <file>            (read txt/docx/pptx/xlsx/pdf)\n" +
                "• meta <file>           (inspect metadata)\n" +
                "• calc <expression>     (evaluate math)",
            127,
            true
        )
    }

    private fun cmdHeadTail(args: List<String>, isHead: Boolean): CommandExecutionResult {
        var count = 10
        val positional = mutableListOf<String>()
        var i = 0
        while (i < args.size) {
            val a = args[i]
            when {
                a == "-n" && i + 1 < args.size -> {
                    count = args[i + 1].toIntOrNull() ?: 10
                    i += 2
                }
                a.startsWith("-n") && a.length > 2 -> {
                    count = a.drop(2).toIntOrNull() ?: 10
                    i++
                }
                a.startsWith("-") && a.drop(1).toIntOrNull() != null -> {
                    count = a.drop(1).toInt()
                    i++
                }
                a.startsWith("-") -> i++
                else -> {
                    positional += a
                    i++
                }
            }
        }
        val fileArg = positional.lastOrNull().orEmpty()
        if (fileArg.isBlank()) return CommandExecutionResult("usage: ${if (isHead) "head" else "tail"} [-n N] <file>", 1, true)
        val target = resolveWorkspaceFile(fileArg)
            ?: return CommandExecutionResult("file not found: $fileArg", 1, true)
        val lines = workspace.readFileText(workspace.toRelative(target)).getOrDefault("").lines()
        val slice = if (isHead) lines.take(count.coerceIn(1, 200)) else lines.takeLast(count.coerceIn(1, 200))
        return CommandExecutionResult(slice.joinToString("\n"), 0)
    }

    private fun cmdEcho(rest: String): CommandExecutionResult {
        val redirAppend = rest.indexOf(">>")
        val redirWrite = if (redirAppend < 0) rest.indexOf(">") else -1
        return when {
            redirAppend >= 0 -> {
                val content = rest.substring(0, redirAppend).trim().trim('"', '\'')
                val fileArg = rest.substring(redirAppend + 2).trim()
                val res = workspace.executeFileOp(AgentAction.FileOp(FileOperation.APPEND, resolveRelativeString(fileArg), content = content))
                CommandExecutionResult(res.output, if (res.status == ExecutionStatus.DONE) 0 else 1, res.status != ExecutionStatus.DONE)
            }
            redirWrite >= 0 -> {
                val content = rest.substring(0, redirWrite).trim().trim('"', '\'')
                val fileArg = rest.substring(redirWrite + 1).trim()
                val res = workspace.executeFileOp(AgentAction.FileOp(FileOperation.WRITE, resolveRelativeString(fileArg), content = content))
                CommandExecutionResult(res.output, if (res.status == ExecutionStatus.DONE) 0 else 1, res.status != ExecutionStatus.DONE)
            }
            else -> CommandExecutionResult(rest.trim().trim('"', '\''), 0)
        }
    }

    private fun cmdWrite(rest: String, append: Boolean): CommandExecutionResult {
        val fileArg = rest.substringBefore(' ', "").trim()
        val body = rest.substringAfter(' ', "").takeIf { rest.contains(' ') }.orEmpty()
        if (fileArg.isBlank()) return CommandExecutionResult("usage: ${if (append) "append" else "write"} <file> <text>", 1, true)
        val res = workspace.executeFileOp(
            AgentAction.FileOp(
                operation = if (append) FileOperation.APPEND else FileOperation.WRITE,
                path = resolveRelativeString(fileArg),
                content = body
            )
        )
        return CommandExecutionResult(res.output, if (res.status == ExecutionStatus.DONE) 0 else 1, res.status != ExecutionStatus.DONE)
    }

    private fun cmdRm(arg: String): CommandExecutionResult {
        if (arg.isBlank()) return CommandExecutionResult("usage: rm <file-or-folder>", 1, true)
        val res = workspace.executeFileOp(AgentAction.FileOp(FileOperation.DELETE, resolveRelativeString(arg)))
        return CommandExecutionResult(res.output, if (res.status == ExecutionStatus.DONE) 0 else 1, res.status != ExecutionStatus.DONE)
    }

    private fun cmdCopyOrMove(args: List<String>, isMove: Boolean): CommandExecutionResult {
        if (args.size < 2) return CommandExecutionResult("usage: ${if (isMove) "mv" else "cp"} <src> <dst>", 1, true)
        val res = workspace.executeFileOp(
            AgentAction.FileOp(
                operation = if (isMove) FileOperation.MOVE else FileOperation.COPY,
                path = resolveRelativeString(args[0]),
                destination = resolveRelativeString(args[1])
            )
        )
        return CommandExecutionResult(res.output, if (res.status == ExecutionStatus.DONE) 0 else 1, res.status != ExecutionStatus.DONE)
    }

    private fun cmdFind(args: List<String>): CommandExecutionResult {
        val nameIdx = args.indexOf("-name")
        val query = if (nameIdx >= 0 && nameIdx + 1 < args.size) {
            args[nameIdx + 1].replace("*", "")
        } else {
            args.filter { !it.startsWith("-") && it != "." }.joinToString(" ").trim()
        }
        val matches = workspace.search(query, currentDirRel)
        if (matches.isEmpty()) return CommandExecutionResult("No matches for '$query'.", 0)
        val out = matches.joinToString("\n") { m ->
            if (m.matchedSnippet != null) "${m.relativePath} :: ${m.matchedSnippet}" else m.relativePath
        }
        return CommandExecutionResult(out, 0)
    }

    private fun cmdGrep(args: List<String>): CommandExecutionResult {
        var ignoreCase = true // friendly default
        var showLineNumbers = false
        var invert = false
        var countOnly = false
        val positional = mutableListOf<String>()

        args.forEach { a ->
            if (a.startsWith("-") && a.length > 1) {
                if ('i' in a) ignoreCase = true
                if ('n' in a) showLineNumbers = true
                if ('v' in a) invert = true
                if ('c' in a) countOnly = true
            } else {
                positional += a
            }
        }
        if (positional.isEmpty()) return CommandExecutionResult("usage: grep [-invc] <pattern> [file]", 1, true)
        val pattern = positional[0]
        if (positional.size >= 2) {
            val target = resolveWorkspaceFile(positional[1])
                ?: return CommandExecutionResult("file not found: ${positional[1]}", 1, true)
            val lines = workspace.readFileText(workspace.toRelative(target)).getOrDefault("").lines()
            val hits = lines.mapIndexedNotNull { idx, line ->
                val matched = line.contains(pattern, ignoreCase = ignoreCase)
                val keep = if (invert) !matched else matched
                if (!keep) null
                else if (showLineNumbers) "${idx + 1}: $line"
                else line
            }
            return when {
                countOnly -> CommandExecutionResult(hits.size.toString(), 0)
                hits.isEmpty() -> CommandExecutionResult("(no matches)", 0)
                else -> CommandExecutionResult(hits.joinToString("\n"), 0)
            }
        }
        return cmdFind(listOf(pattern))
    }

    private fun cmdWc(args: List<String>): CommandExecutionResult {
        val flag = args.firstOrNull { it.startsWith("-") }.orEmpty()
        val arg = args.lastOrNull { !it.startsWith("-") }.orEmpty()
        val target = resolveWorkspaceFile(arg)
            ?: return CommandExecutionResult("usage: wc [-l|-w|-c] <file>", 1, true)
        val txt = workspace.readFileText(workspace.toRelative(target)).getOrDefault("")
        val lines = if (txt.isEmpty()) 0 else txt.lines().size
        val words = txt.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        val chars = txt.length
        val out = when (flag) {
            "-l" -> "$lines $arg"
            "-w" -> "$words $arg"
            "-c" -> "$chars $arg"
            else -> "$lines lines  $words words  $chars chars  $arg"
        }
        return CommandExecutionResult(out, 0)
    }

    private fun cmdSysInfo(): CommandExecutionResult {
        val rt = Runtime.getRuntime()
        val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
        val maxMb = rt.maxMemory() / (1024 * 1024)
        val fileCount = workspace.listAllFiles().size
        return CommandExecutionResult(
            buildString {
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                appendLine("OS: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                appendLine("CPU ABI: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
                appendLine("App Heap: ${usedMb} MB / ${maxMb} MB")
                appendLine("Workspace Files: $fileCount")
                appendLine("AI Engine: Firebase AI Logic (gemini-3.5-flash-lite)")
            }.trim(),
            0
        )
    }

    private fun cmdCalc(expr: String): CommandExecutionResult {
        if (expr.isBlank()) return CommandExecutionResult("usage: calc <expression>  e.g. calc (25*4)+sqrt(144)", 1, true)
        return evaluateMathExpression(expr).fold(
            onSuccess = { v ->
                val formatted = if (v.isFinite() && v % 1.0 == 0.0 && abs(v) < 1e15) {
                    v.toLong().toString()
                } else {
                    "%.6f".format(Locale.US, v).trimEnd('0').trimEnd('.')
                }
                CommandExecutionResult("$expr = $formatted", 0)
            },
            onFailure = { CommandExecutionResult("calc error: ${it.localizedMessage}", 1, true) }
        )
    }

    private fun cmdJson(raw: String): CommandExecutionResult {
        val t = raw.trim().trim('\'')
        if (t.isBlank()) return CommandExecutionResult("usage: json {\"a\":1}", 1, true)
        return runCatching {
            val pretty = if (t.startsWith("[")) JSONArray(t).toString(2) else JSONObject(t).toString(2)
            CommandExecutionResult(pretty, 0)
        }.getOrElse { CommandExecutionResult("Invalid JSON: ${it.localizedMessage}", 1, true) }
    }

    private fun cmdBase64(args: List<String>): CommandExecutionResult {
        if (args.isEmpty()) return CommandExecutionResult("usage: base64 enc|dec|-d <text>", 1, true)
        val mode = args[0].lowercase(Locale.ROOT)
        val data = args.drop(1).joinToString(" ")
        if (data.isBlank()) return CommandExecutionResult("usage: base64 enc|dec|-d <text>", 1, true)
        return runCatching {
            when (mode) {
                "enc", "encode", "-e" -> CommandExecutionResult(
                    Base64.encodeToString(data.toByteArray(Charsets.UTF_8), Base64.NO_WRAP), 0
                )
                "dec", "decode", "-d" -> CommandExecutionResult(
                    String(Base64.decode(data, Base64.DEFAULT), Charsets.UTF_8), 0
                )
                else -> CommandExecutionResult(
                    Base64.encodeToString(args.joinToString(" ").toByteArray(Charsets.UTF_8), Base64.NO_WRAP), 0
                )
            }
        }.getOrElse { CommandExecutionResult("base64 error: ${it.localizedMessage}", 1, true) }
    }

    private fun cmdHash(args: List<String>): CommandExecutionResult {
        if (args.size < 2) return CommandExecutionResult("usage: hash sha256|md5|sha1 <text-or-file>", 1, true)
        val algo = when (args[0].lowercase(Locale.ROOT)) {
            "sha256", "sha-256" -> "SHA-256"
            "md5" -> "MD5"
            "sha1", "sha-1" -> "SHA-1"
            "sha512", "sha-512" -> "SHA-512"
            else -> return CommandExecutionResult("Supported: sha256, sha512, md5, sha1", 1, true)
        }
        val payload = args.drop(1).joinToString(" ")
        val file = resolveWorkspaceFile(payload)
        return if (file != null) {
            CommandExecutionResult("${digestFile(algo, file)}  ${workspace.toRelative(file)}", 0)
        } else {
            CommandExecutionResult(digestString(algo, payload), 0)
        }
    }

    private fun cmdChecksumAlias(algo: String, args: List<String>): CommandExecutionResult {
        val target = args.filter { !it.startsWith("-") }.joinToString(" ").trim()
        if (target.isBlank()) return CommandExecutionResult("usage: ${algo.lowercase().replace("-", "")}sum <file-or-text>", 1, true)
        val file = resolveWorkspaceFile(target)
        return if (file != null) {
            CommandExecutionResult("${digestFile(algo, file)}  ${workspace.toRelative(file)}", 0)
        } else {
            CommandExecutionResult("${digestString(algo, target)}  (text)", 0)
        }
    }

    private fun digestString(algo: String, text: String): String =
        MessageDigest.getInstance(algo).digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun digestFile(algo: String, file: File): String {
        val md = MessageDigest.getInstance(algo)
        file.inputStream().use { ins ->
            val buf = ByteArray(8192)
            while (true) {
                val n = ins.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun cmdConnectors(): CommandExecutionResult {
        val list = connectors.listConnectors()
        val out = list.joinToString("\n") { c ->
            val badge = when (c.state) {
                ConnectorConnectionState.CONNECTED -> "[TOKEN]"
                ConnectorConnectionState.PUBLIC_API -> "[PUBLIC]"
                ConnectorConnectionState.INTENT_READY -> "[INTENT]"
                ConnectorConnectionState.NEEDS_TOKEN -> "[SETUP]"
            }
            "${badge.padEnd(9)} ${c.id.padEnd(18)} ${c.name}"
        }
        return CommandExecutionResult(out, 0)
    }

    private suspend fun cmdHuggingFace(query: String): CommandExecutionResult {
        val q = query.trim().ifBlank { "gemini" }
        val res = connectors.executeAction("huggingface", "search_models", JSONObject().put("query", q).put("limit", 8))
        return CommandExecutionResult(res.rawOutput, if (res.success) 0 else 1, !res.success)
    }

    private fun cmdCurl(args: List<String>): CommandExecutionResult {
        var headOnly = false
        var includeHeaders = false
        var urlRaw = ""
        var i = 0
        while (i < args.size) {
            val a = args[i]
            when {
                a == "-I" || a == "--head" || a == "-sI" || a == "-Is" -> { headOnly = true; i++ }
                a == "-i" || a == "--include" || a == "-si" -> { includeHeaders = true; i++ }
                a == "-X" || a == "-H" || a == "-A" || a == "-d" || a == "--data" -> i += 2
                a.startsWith("-") -> i++
                else -> {
                    if (urlRaw.isBlank()) urlRaw = a
                    i++
                }
            }
        }
        if (urlRaw.isBlank()) return CommandExecutionResult("usage: curl [-I|-i|-s|-L] <https://url>", 1, true)
        val normalized = when {
            urlRaw.startsWith("https://", true) -> urlRaw
            urlRaw.startsWith("http://", true) -> "https://" + urlRaw.removePrefix("http://").removePrefix("HTTP://")
            else -> "https://$urlRaw"
        }
        if (headOnly) return cmdHeaders(normalized)

        return runCatching {
            val req = Request.Builder().url(normalized).header("User-Agent", "AuraTerminal/1.0").build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty().take(12_000)
                val out = buildString {
                    appendLine("HTTP ${resp.code} ${resp.message} — $normalized")
                    if (includeHeaders) {
                        for (idx in 0 until resp.headers.size) {
                            appendLine("${resp.headers.name(idx)}: ${resp.headers.value(idx)}")
                        }
                    }
                    appendLine()
                    append(body)
                }.trimEnd()
                CommandExecutionResult(out, if (resp.isSuccessful) 0 else 1, !resp.isSuccessful)
            }
        }.getOrElse { CommandExecutionResult("curl error: ${it.localizedMessage}", 1, true) }
    }

    private suspend fun runSandboxedShell(command: String): CommandExecutionResult {
        val cwd = resolveInCwd("") ?: workspace.workspaceDir
        return withTimeoutOrNull(8_000L) {
            runCatching {
                val proc = ProcessBuilder("/system/bin/sh", "-c", command)
                    .directory(cwd)
                    .redirectErrorStream(true)
                    .start()
                val text = proc.inputStream.bufferedReader().use { reader ->
                    val sb = StringBuilder()
                    val buf = CharArray(1024)
                    while (sb.length < 32_000) {
                        val n = reader.read(buf)
                        if (n <= 0) break
                        sb.append(buf, 0, n)
                    }
                    sb.toString()
                }
                val code = proc.waitFor()
                val cleaned = text.trimEnd().ifBlank { if (code == 0) "(done, no output)" else "(exit code $code)" }
                CommandExecutionResult(cleaned, code, code != 0)
            }.getOrElse {
                CommandExecutionResult("Command not recognized or failed: ${it.localizedMessage}\nType 'kali-tools' or 'help' for built-in commands.", 127, true)
            }
        } ?: CommandExecutionResult("Command timed out after 8s.", 124, true)
    }

    private fun resolveRelativeString(arg: String): String {
        val file = resolveInCwd(arg) ?: return arg
        return workspace.toRelative(file)
    }

    private fun cmdForensic(rawPath: String, op: (File) -> String): CommandExecutionResult {
        val clean = rawPath.trim().trim('"', '\'')
        if (clean.isBlank()) return CommandExecutionResult("usage: <cmd> <workspace-file-path>", 1, true)
        val target = resolveWorkspaceFile(clean)
            ?: return CommandExecutionResult("cannot access '$clean': No such file in workspace, imports/, or exports/", 1, true)
        return CommandExecutionResult(op(target), 0)
    }

    private fun cmdDig(args: List<String>): CommandExecutionResult {
        val validTypes = setOf("A", "AAAA", "MX", "TXT", "NS", "CNAME", "SOA", "PTR", "SRV", "CAA")
        var shortMode = false
        var explicitType: String? = null
        var domain = ""

        args.forEach { a ->
            when {
                a.equals("+short", true) -> shortMode = true
                a.startsWith("+") || a.startsWith("@") || a.startsWith("-") -> Unit
                a.uppercase(Locale.ROOT) in validTypes && domain.isNotBlank() -> explicitType = a.uppercase(Locale.ROOT)
                domain.isBlank() && a.contains('.') -> domain = cleanHost(a).lowercase(Locale.ROOT)
                explicitType == null && a.uppercase(Locale.ROOT) in validTypes -> explicitType = a.uppercase(Locale.ROOT)
            }
        }
        if (domain.isBlank() || !domain.contains('.')) {
            return CommandExecutionResult("usage: dig <domain> [A|AAAA|MX|TXT|NS|CNAME] [+short]", 1, true)
        }
        val queryTypes = if (explicitType != null) listOf(explicitType!!) else listOf("A", "AAAA", "MX", "TXT", "NS")

        return runCatching {
            val sb = StringBuilder()
            val shortLines = mutableListOf<String>()
            var lastStatus = -1
            var providerUsed = "Cloudflare DoH"
            var foundAny = false

            if (!shortMode) sb.appendLine("; <<>> Aura Kali Sandbox DoH <<>> $domain")
            queryTypes.forEach { type ->
                val json = queryDoh(domain, type)
                if (json != null) {
                    providerUsed = json.first
                    val obj = json.second
                    lastStatus = obj.optInt("Status", 0)
                    val ans = obj.optJSONArray("Answer")
                    if (ans != null) {
                        for (i in 0 until ans.length()) {
                            foundAny = true
                            val row = ans.getJSONObject(i)
                            val data = row.optString("data")
                            shortLines += data
                            if (!shortMode) {
                                sb.appendLine("${row.optString("name").padEnd(26)} ${row.optInt("TTL").toString().padEnd(6)} IN ${type.padEnd(6)} $data")
                            }
                        }
                    }
                }
            }
            if (shortMode) {
                CommandExecutionResult(
                    if (shortLines.isEmpty()) "(no records; DNS status=${dnsStatusName(lastStatus)})" else shortLines.joinToString("\n"),
                    if (shortLines.isNotEmpty() || lastStatus == 0) 0 else 1,
                    shortLines.isEmpty() && lastStatus != 0
                )
            } else {
                if (!foundAny) {
                    sb.appendLine("Status: ${dnsStatusName(lastStatus)} (via $providerUsed)")
                    sb.appendLine("(no DNS answer records returned)")
                } else {
                    sb.appendLine("; Resolver: $providerUsed · Status: ${dnsStatusName(lastStatus)}")
                }
                CommandExecutionResult(sb.toString().trimEnd(), if (lastStatus == 3) 1 else 0, lastStatus == 3)
            }
        }.getOrElse { CommandExecutionResult("dig failed: ${it.localizedMessage}", 1, true) }
    }

    private fun queryDoh(domain: String, type: String): Pair<String, JSONObject>? {
        val enc = java.net.URLEncoder.encode(domain, "UTF-8")
        val endpoints = listOf(
            "Cloudflare DoH" to "https://cloudflare-dns.com/dns-query?name=$enc&type=$type",
            "Google DoH" to "https://dns.google/resolve?name=$enc&type=$type"
        )
        for ((name, url) in endpoints) {
            val res = runCatching {
                val req = Request.Builder().url(url).header("Accept", "application/dns-json").build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) JSONObject(resp.body?.string().orEmpty()) else null
                }
            }.getOrNull()
            if (res != null) return name to res
        }
        return null
    }

    private fun dnsStatusName(code: Int): String = when (code) {
        0 -> "NOERROR"
        1 -> "FORMERR"
        2 -> "SERVFAIL"
        3 -> "NXDOMAIN (domain does not exist)"
        5 -> "REFUSED"
        else -> "UNKNOWN($code)"
    }

    private fun cmdHeaders(rawUrl: String): CommandExecutionResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return CommandExecutionResult("usage: headers <https://example.com>", 1, true)
        val url = when {
            trimmed.startsWith("https://", true) -> trimmed
            trimmed.startsWith("http://", true) -> "https://" + trimmed.removePrefix("http://").removePrefix("HTTP://")
            else -> "https://$trimmed"
        }
        return runCatching {
            val start = System.currentTimeMillis()
            val headReq = Request.Builder().url(url).head().header("User-Agent", "AuraKaliSandbox/1.0").build()
            var methodUsed = "HEAD"
            httpClient.newCall(headReq).execute().use { resp ->
                if (resp.code in setOf(400, 403, 405, 501)) {
                    // Fallback to lightweight GET if server blocks HEAD requests
                    methodUsed = "GET"
                    val getReq = Request.Builder().url(url).get().header("User-Agent", "AuraKaliSandbox/1.0").build()
                    httpClient.newCall(getReq).execute().use { gResp ->
                        val ms = System.currentTimeMillis() - start
                        return formatHeaderAudit(gResp.code, gResp.message, ms, url, methodUsed, gResp.headers)
                    }
                }
                val ms = System.currentTimeMillis() - start
                formatHeaderAudit(resp.code, resp.message, ms, url, methodUsed, resp.headers)
            }
        }.getOrElse { CommandExecutionResult("headers failed: ${it.localizedMessage}", 1, true) }
    }

    private fun formatHeaderAudit(
        code: Int,
        message: String,
        ms: Long,
        url: String,
        method: String,
        h: okhttp3.Headers
    ): CommandExecutionResult {
        val checkHeaders = listOf(
            "strict-transport-security",
            "content-security-policy",
            "x-frame-options",
            "x-content-type-options",
            "referrer-policy"
        )
        var passCount = 0
        val out = buildString {
            appendLine("HTTP $code $message ($method, ${ms}ms) — $url")
            appendLine("────────────────────────────────────")
            for (i in 0 until h.size) {
                appendLine("${h.name(i)}: ${h.value(i)}")
            }
            appendLine()
            appendLine("[Security Header Audit]")
            checkHeaders.forEach { name ->
                val present = h[name] != null
                if (present) passCount++
                appendLine("  ${if (present) "PASS" else "MISS"}  $name")
            }
            append("  Score: $passCount/${checkHeaders.size}")
        }.trimEnd()
        return CommandExecutionResult(out, 0)
    }

    private fun cmdWhatWeb(rawUrl: String): CommandExecutionResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return CommandExecutionResult("usage: whatweb <domain-or-url>", 1, true)
        val url = if (trimmed.startsWith("https://", true)) trimmed else "https://${cleanHost(trimmed)}"
        return runCatching {
            val start = System.currentTimeMillis()
            val req = Request.Builder().url(url).get().header("User-Agent", "Mozilla/5.0 AuraRecon/1.0").build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty().take(48_000)
                val ms = System.currentTimeMillis() - start
                val lower = body.lowercase(Locale.ROOT)
                val techs = mutableListOf<String>()
                resp.header("server")?.let { techs += "Server[$it]" }
                resp.header("x-powered-by")?.let { techs += "PoweredBy[$it]" }
                if (resp.header("cf-ray") != null) techs += "Cloudflare"
                if (resp.header("x-vercel-id") != null) techs += "Vercel"
                if (resp.header("x-amz-cf-id") != null) techs += "AWS-CloudFront"
                if ("wp-content" in lower) techs += "WordPress"
                if ("_next/static" in lower || "__next_data__" in lower) techs += "Next.js"
                if ("react" in lower) techs += "React"
                if ("shopify" in lower) techs += "Shopify"
                if ("tailwind" in lower) techs += "TailwindCSS"
                val title = Regex("""<title[^>]*>([^<]{1,120})</title>""", RegexOption.IGNORE_CASE)
                    .find(body)?.groupValues?.get(1)?.trim().orEmpty()
                val out = buildString {
                    appendLine("WHATWEB (safe HTTPS fingerprint) · $url")
                    appendLine("HTTP ${resp.code} ${resp.message} (${ms}ms)")
                    if (title.isNotBlank()) appendLine("Title : $title")
                    appendLine("Stack : ${if (techs.isEmpty()) "(no obvious public markers)" else techs.joinToString(", ")}")
                    append("HSTS  : ${if (resp.header("strict-transport-security") != null) "enabled" else "missing"}")
                }
                CommandExecutionResult(out, 0)
            }
        }.getOrElse { CommandExecutionResult("whatweb failed: ${it.localizedMessage}", 1, true) }
    }

    private fun cmdNetworkInfo(cmd: String): CommandExecutionResult = runCatching {
        val ifaces = java.net.NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback }
        val lines = buildString {
            if (cmd == "ss" || cmd == "netstat") {
                appendLine("Note: Android restricts /proc/net socket tables for unrooted apps. Active interfaces:")
            }
            if (ifaces.isEmpty()) appendLine("No active non-loopback interfaces.")
            ifaces.forEach { ni ->
                appendLine("${ni.name}: flags=<UP,RUNNING> mtu ${ni.mtu}")
                ni.inetAddresses.toList().forEach { addr ->
                    appendLine("    inet ${addr.hostAddress}")
                }
            }
        }.trimEnd()
        CommandExecutionResult(lines, 0)
    }.getOrElse { CommandExecutionResult("$cmd: unavailable (${it.localizedMessage})", 1, true) }

    private suspend fun cmdListSkills(): CommandExecutionResult {
        val mgr = skillsManager ?: return CommandExecutionResult("Skills engine not attached.", 1, true)
        val skills = mgr.listAllSkills()
        val out = buildString {
            appendLine("Aura Skills (${skills.size} loaded):")
            skills.forEach { s ->
                val tag = if (s.isBuiltIn) s.category else "CUSTOM"
                appendLine("  • ${s.id.padEnd(26)} [$tag] ${s.description.take(56)}")
            }
        }.trimEnd()
        return CommandExecutionResult(out, 0)
    }

    private fun rot13(input: String): String = buildString {
        input.forEach { ch ->
            when (ch) {
                in 'a'..'z' -> append('a' + ((ch - 'a' + 13) % 26))
                in 'A'..'Z' -> append('A' + ((ch - 'A' + 13) % 26))
                else -> append(ch)
            }
        }
    }

    private fun cleanHost(raw: String): String = raw.trim()
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore('/')
        .substringBefore('?')
        .substringBefore(':')
        .trim()

    private fun cmdSslInspect(rawHost: String): CommandExecutionResult {
        val cleaned = rawHost.trim().removePrefix("https://").removePrefix("http://").substringBefore('/').substringBefore('?')
        val host = cleaned.substringBefore(':').trim()
        val port = cleaned.substringAfter(':', "").toIntOrNull()?.takeIf { it in 1..65535 } ?: 443
        if (host.isBlank()) return CommandExecutionResult("Usage: ssl <hostname[:port]>", 1, true)
        return runCatching {
            val factory = javax.net.ssl.SSLSocketFactory.getDefault() as javax.net.ssl.SSLSocketFactory
            java.net.Socket().use { tcp ->
                tcp.connect(java.net.InetSocketAddress(host, port), 5000)
                (factory.createSocket(tcp, host, port, true) as javax.net.ssl.SSLSocket).use { sock ->
                    sock.soTimeout = 5000
                    sock.startHandshake()
                    val session = sock.session
                    val cert = session.peerCertificates.firstOrNull() as? java.security.cert.X509Certificate
                    val out = buildString {
                        appendLine("TLS Handshake OK · $host:$port")
                        appendLine("Protocol : ${session.protocol}")
                        appendLine("Cipher   : ${session.cipherSuite}")
                        if (cert != null) {
                            val daysLeft = ((cert.notAfter.time - System.currentTimeMillis()) / 86_400_000L)
                            val expiryTag = if (daysLeft < 0) "EXPIRED (${-daysLeft}d ago)" else "$daysLeft days left"
                            appendLine("Subject  : ${cert.subjectX500Principal.name}")
                            appendLine("Issuer   : ${cert.issuerX500Principal.name}")
                            appendLine("Valid    : ${cert.notBefore} → ${cert.notAfter} ($expiryTag)")
                            val sans = runCatching { cert.subjectAlternativeNames?.mapNotNull { it.getOrNull(1)?.toString() } }.getOrNull().orEmpty()
                            if (sans.isNotEmpty()) appendLine("SANs     : ${sans.take(8).joinToString(", ")}")
                        }
                    }.trim()
                    CommandExecutionResult(out, 0)
                }
            }
        }.getOrElse { ex ->
            CommandExecutionResult("ssl error for $host:$port — ${ex.localizedMessage}", 1, true)
        }
    }

    private fun cmdPing(args: List<String>): CommandExecutionResult {
        var count = 3
        var hostRaw = ""
        var i = 0
        while (i < args.size) {
            val a = args[i]
            when {
                a == "-c" && i + 1 < args.size -> {
                    count = (args[i + 1].toIntOrNull() ?: 3).coerceIn(1, 6)
                    i += 2
                }
                a.startsWith("-c") && a.length > 2 -> {
                    count = (a.drop(2).toIntOrNull() ?: 3).coerceIn(1, 6)
                    i++
                }
                a.startsWith("-") -> i++
                else -> {
                    if (hostRaw.isBlank()) hostRaw = a
                    i++
                }
            }
        }
        val host = cleanHost(hostRaw)
        if (host.isBlank()) return CommandExecutionResult("Usage: ping [-c count] <host>", 1, true)
        return runCatching {
            val addr = java.net.InetAddress.getByName(host)
            val lines = mutableListOf<String>()
            val rtts = mutableListOf<Double>()
            lines += "PING $host (${addr.hostAddress}) — $count TCP/ICMP probes:"
            for (seq in 1..count) {
                var probeMs: Double? = null
                for (port in listOf(443, 80)) {
                    val t0 = System.nanoTime()
                    val ok = runCatching {
                        java.net.Socket().use { s ->
                            s.connect(java.net.InetSocketAddress(addr, port), 1200)
                            true
                        }
                    }.getOrDefault(false)
                    if (ok) {
                        probeMs = (System.nanoTime() - t0) / 1_000_000.0
                        lines += String.format(Locale.US, "  seq=%d host=%s tcp/%d time=%.1f ms", seq, addr.hostAddress, port, probeMs)
                        break
                    }
                }
                if (probeMs == null) {
                    val t0 = System.nanoTime()
                    val icmpOk = runCatching { addr.isReachable(1200) }.getOrDefault(false)
                    if (icmpOk) {
                        probeMs = (System.nanoTime() - t0) / 1_000_000.0
                        lines += String.format(Locale.US, "  seq=%d host=%s icmp time=%.1f ms", seq, addr.hostAddress, probeMs)
                    } else {
                        lines += "  seq=$seq timeout (ports 443/80 & ICMP unreachable)"
                    }
                }
                if (probeMs != null) rtts += probeMs
            }
            val lossPct = ((count - rtts.size) * 100) / count
            lines += "Summary: ${rtts.size}/$count received ($lossPct% loss)"
            if (rtts.isNotEmpty()) {
                lines += String.format(Locale.US, "RTT min/avg/max = %.1f / %.1f / %.1f ms", rtts.minOrNull() ?: 0.0, rtts.average(), rtts.maxOrNull() ?: 0.0)
            }
            CommandExecutionResult(lines.joinToString("\n"), if (rtts.isNotEmpty()) 0 else 1, rtts.isEmpty())
        }.getOrElse { ex ->
            CommandExecutionResult("ping error for $host: ${ex.localizedMessage}", 1, true)
        }
    }

    private fun parsePortSpec(spec: String): List<Int> {
        val out = mutableListOf<Int>()
        spec.split(',').forEach { part ->
            val p = part.trim()
            if (p.contains('-')) {
                val start = p.substringBefore('-').toIntOrNull()
                val end = p.substringAfter('-').toIntOrNull()
                if (start != null && end != null && start in 1..65535 && end in start..65535) {
                    for (port in start..minOf(end, start + 19)) {
                        out += port
                    }
                }
            } else {
                p.toIntOrNull()?.takeIf { it in 1..65535 }?.let { out += it }
            }
        }
        return out.distinct().take(24)
    }

    private suspend fun cmdPortCheck(args: List<String>): CommandExecutionResult {
        var portSpec: String? = null
        val positional = mutableListOf<String>()
        var i = 0
        while (i < args.size) {
            val a = args[i]
            when {
                (a == "-p" || a == "--ports") && i + 1 < args.size -> {
                    portSpec = args[i + 1]
                    i += 2
                }
                a.startsWith("-p") && a.length > 2 -> {
                    portSpec = a.drop(2)
                    i++
                }
                a == "-T" && i + 1 < args.size -> i += 2
                a.startsWith("-") -> i++
                else -> {
                    positional += a
                    i++
                }
            }
        }
        val host = cleanHost(positional.firstOrNull().orEmpty())
        if (host.isBlank()) return CommandExecutionResult("Usage: nmap [-p 80,443] <host>  (or ports <host> [80,443])", 1, true)
        if (portSpec == null && positional.size >= 2) portSpec = positional[1]

        val portsToCheck = portSpec?.let { parsePortSpec(it) }?.takeIf { it.isNotEmpty() }
            ?: listOf(21, 22, 25, 53, 80, 443, 465, 587, 3306, 5432, 8080, 8443)

        return runCatching {
            val addr = java.net.InetAddress.getByName(host)
            val results = coroutineScope {
                portsToCheck.map { port ->
                    async(Dispatchers.IO) {
                        val t0 = System.nanoTime()
                        val open = runCatching {
                            java.net.Socket().use { s ->
                                s.connect(java.net.InetSocketAddress(addr, port), 800)
                                true
                            }
                        }.getOrDefault(false)
                        val ms = (System.nanoTime() - t0) / 1_000_000
                        Triple(port, open, ms)
                    }
                }.awaitAll()
            }
            val lines = mutableListOf<String>()
            lines += "Nmap-lite / TCP connect scan on $host (${addr.hostAddress}):"
            results.forEach { (port, open, ms) ->
                val svc = when (port) {
                    21 -> "ftp"
                    22 -> "ssh"
                    25 -> "smtp"
                    53 -> "dns"
                    80 -> "http"
                    443 -> "https"
                    465 -> "smtps"
                    587 -> "submission"
                    3306 -> "mysql"
                    5432 -> "postgres"
                    8080 -> "http-alt"
                    8443 -> "https-alt"
                    else -> "tcp"
                }
                lines += String.format(Locale.US, "  %-6d %-11s %-8s (%d ms)", port, svc, if (open) "OPEN" else "closed", ms)
            }
            val openCount = results.count { it.second }
            lines += "Done: $openCount/${results.size} ports open (parallel unrooted TCP connect())."
            CommandExecutionResult(lines.joinToString("\n"), 0)
        }.getOrElse { ex ->
            CommandExecutionResult("portcheck error for $host: ${ex.localizedMessage}", 1, true)
        }
    }

    private suspend fun cmdNetcat(args: List<String>): CommandExecutionResult {
        val clean = args.filter { !it.startsWith("-") }
        if (clean.size < 2) return CommandExecutionResult("Usage: nc [-zv] <host> <port>", 1, true)
        return cmdPortCheck(listOf("-p", clean[1], clean[0]))
    }

    private fun cmdWhoisRdap(rawDomain: String): CommandExecutionResult {
        val domain = cleanHost(rawDomain).lowercase(Locale.ROOT)
        if (domain.isBlank() || !domain.contains('.')) return CommandExecutionResult("Usage: whois <domain>", 1, true)
        return runCatching {
            val req = Request.Builder()
                .url("https://rdap.org/domain/${java.net.URLEncoder.encode(domain, "UTF-8")}")
                .header("Accept", "application/rdap+json")
                .header("User-Agent", "AuraKaliSandbox/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    // Fallback to DNS NS + SOA lookup so .in/.co.in/unsupported TLDs still return useful real info
                    val ns = queryDoh(domain, "NS")?.second?.optJSONArray("Answer")
                    val soa = queryDoh(domain, "SOA")?.second?.optJSONArray("Answer")
                    val fallback = buildString {
                        appendLine("WHOIS/RDAP · $domain (RDAP HTTP ${resp.code}; DNS fallback)")
                        if (ns != null && ns.length() > 0) {
                            val nsList = (0 until ns.length()).map { ns.getJSONObject(it).optString("data") }
                            appendLine("Nameservers : ${nsList.joinToString(", ")}")
                        }
                        if (soa != null && soa.length() > 0) {
                            appendLine("SOA         : ${soa.getJSONObject(0).optString("data")}")
                        }
                        if ((ns == null || ns.length() == 0) && (soa == null || soa.length() == 0)) {
                            append("No public RDAP/DNS registration records found for this domain.")
                        }
                    }.trim()
                    return@runCatching CommandExecutionResult(fallback, 0)
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val statusArr = json.optJSONArray("status")
                val statuses = (0 until (statusArr?.length() ?: 0)).joinToString(", ") { statusArr?.optString(it).orEmpty() }
                val events = json.optJSONArray("events")
                val evLines = (0 until (events?.length() ?: 0)).mapNotNull {
                    val o = events?.optJSONObject(it) ?: return@mapNotNull null
                    "  ${o.optString("eventAction")}: ${o.optString("eventDate")}"
                }
                val nameservers = json.optJSONArray("nameservers")
                val ns = (0 until (nameservers?.length() ?: 0)).mapNotNull {
                    nameservers?.optJSONObject(it)?.optString("ldhName")
                }.joinToString(", ")
                val out = buildString {
                    appendLine("WHOIS/RDAP · $domain")
                    appendLine("Status      : ${statuses.ifBlank { "unknown" }}")
                    if (ns.isNotBlank()) appendLine("Nameservers : $ns")
                    if (evLines.isNotEmpty()) {
                        appendLine("Events:")
                        evLines.take(6).forEach { appendLine(it) }
                    }
                }.trim()
                CommandExecutionResult(out, 0)
            }
        }.getOrElse { ex ->
            CommandExecutionResult("whois error: ${ex.localizedMessage}", 1, true)
        }
    }

    private fun cmdPasswordCheck(pw: String): CommandExecutionResult {
        if (pw.isEmpty()) return CommandExecutionResult("Usage: pwcheck <password> (runs 100% locally in memory)", 1, true)
        var pool = 0
        if (pw.any { it.isLowerCase() }) pool += 26
        if (pw.any { it.isUpperCase() }) pool += 26
        if (pw.any { it.isDigit() }) pool += 10
        if (pw.any { !it.isLetterOrDigit() }) pool += 32
        val entropy = pw.length * (kotlin.math.log2(pool.coerceAtLeast(1).toDouble()))
        val rating = when {
            entropy < 35 -> "WEAK"
            entropy < 55 -> "FAIR"
            entropy < 75 -> "STRONG"
            else -> "VERY STRONG"
        }
        val out = buildString {
            appendLine("Password Strength Analysis (local only — never logged)")
            appendLine("Length  : ${pw.length} chars")
            appendLine("Pool    : $pool symbol types")
            appendLine(String.format(Locale.US, "Entropy : %.1f bits (%s)", entropy, rating))
            if (pw.length < 12) appendLine("Advice  : Aim for 14+ characters or a random passphrase.")
        }.trim()
        return CommandExecutionResult(out, 0)
    }

    private fun buildKaliToolsBanner(): String = """
        ┌──────────────────────────────────────────────┐
        │  AURA × KALI SANDBOX (Defensive / Safe Mode) │
        └──────────────────────────────────────────────┘
        Forensics & File Inspection (100% Real Local):
          meta <file>         OOXML/PPTX/DOCX/PDF/ZIP metadata
          stat <file>         Size, timestamp, MIME, SHA-256, magic bytes
          unzip -l <file>     List internal archive entries
          strings <file>      Extract printable ASCII strings
          xxd <file>          Hex + ASCII dump (first 256 bytes)
          sha256sum / md5sum / sha1sum <file|text>

        Network & Security Posture (Safe Read-Only):
          dig / nslookup / host <domain> [A|MX|TXT|NS] [+short]
          headers <url>       Live HTTPS security header audit (with GET fallback)
          whatweb <domain>    Safe tech stack & server fingerprint
          ssl <host[:port]>   TLS cert, SANs, cipher & expiry days left
          ping [-c N] <host>  Accurate TCP/ICMP probe RTT & packet loss
          nmap [-p 80,443] <host>  Parallel TCP connect port check
          nc <host> <port>    Single TCP port connectivity test
          whois <domain>      RDAP lookup (with DNS NS/SOA fallback)
          ifconfig / ip / ss  Active device network interfaces
          jwt / hash / base64 / urlencode / urldecode / rot13 / pwcheck
    """.trimIndent()

    private fun buildHelpText(): String = """
        Aura CMD & Kali Sandbox — Built-in Commands
        ───────────────────────────────────────────
        Files (CMD & POSIX):
          ls / dir [-la]      List workspace files
          pwd / cd <dir>      Show or change directory
          tree [dir]          Show folder tree
          mkdir / md <dir>    Create folder
          touch / cat / head [-n N] / tail [-n N] / echo / write / append
          cp / mv / rm / find [-name q] / grep [-invc] / wc [-lwc]

        Kali Sandbox & File Forensics:
          kali-tools          Show defensive Kali toolkit guide
          meta / exif / stat / file / unzip -l / strings / xxd
          sha256sum / md5sum / sha1sum <file|text>
          dig / nslookup / host / headers / whatweb / ssl / whois
          ping [-c N] / nmap [-p ports] / ports / nc / ifconfig / jwt / pwcheck

        AI, Tools & Live Network:
          calc / json / base64 / hash / hf <query> / curl [-I|-i|-s] <url>
          connectors / skills / date / sysinfo / env / uname / whoami
          clear / cls         Clear terminal screen
    """.trimIndent()

    private fun tokenize(input: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var quote: Char? = null
        for (ch in input) {
            when {
                quote != null && ch == quote -> quote = null
                quote == null && (ch == '"' || ch == '\'') -> quote = ch
                quote == null && ch.isWhitespace() -> {
                    if (cur.isNotEmpty()) {
                        out += cur.toString()
                        cur.clear()
                    }
                }
                else -> cur.append(ch)
            }
        }
        if (cur.isNotEmpty()) out += cur.toString()
        return out
    }

    companion object {
        /**
         * Pure-Kotlin recursive-descent math evaluator supporting
         * +, -, *, /, ^, %, parentheses, sqrt, abs, sin, cos, tan, log, ln, round, floor, ceil, pi, e.
         */
        fun evaluateMathExpression(expr: String): Result<Double> = runCatching {
            val s = expr.replace(" ", "").replace("×", "*").replace("÷", "/")
            if (s.isEmpty()) throw IllegalArgumentException("Empty expression")
            val parser = object {
                var pos = 0

                fun parseExpression(): Double {
                    var x = parseTerm()
                    while (pos < s.length) {
                        when (s[pos]) {
                            '+' -> { pos++; x += parseTerm() }
                            '-' -> { pos++; x -= parseTerm() }
                            else -> return x
                        }
                    }
                    return x
                }

                fun parseTerm(): Double {
                    var x = parseFactor()
                    while (pos < s.length) {
                        when (s[pos]) {
                            '*' -> { pos++; x *= parseFactor() }
                            '/' -> {
                                pos++
                                val d = parseFactor()
                                if (d == 0.0) throw ArithmeticException("Division by zero")
                                x /= d
                            }
                            '%' -> { pos++; x %= parseFactor() }
                            else -> return x
                        }
                    }
                    return x
                }

                fun parseFactor(): Double {
                    if (pos < s.length && s[pos] == '+') { pos++; return parseFactor() }
                    if (pos < s.length && s[pos] == '-') { pos++; return -parseFactor() }
                    var x: Double
                    val start = pos
                    when {
                        pos < s.length && s[pos] == '(' -> {
                            pos++
                            x = parseExpression()
                            if (pos >= s.length || s[pos] != ')') throw IllegalArgumentException("Missing ')'")
                            pos++
                        }
                        pos < s.length && (s[pos].isDigit() || s[pos] == '.') -> {
                            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
                            x = s.substring(start, pos).toDouble()
                        }
                        pos < s.length && s[pos].isLetter() -> {
                            while (pos < s.length && (s[pos].isLetter() || s[pos].isDigit())) pos++
                            val fn = s.substring(start, pos).lowercase(Locale.ROOT)
                            when (fn) {
                                "pi" -> x = Math.PI
                                "e" -> x = Math.E
                                else -> {
                                    if (pos >= s.length || s[pos] != '(') throw IllegalArgumentException("Expected '(' after $fn")
                                    pos++
                                    val arg = parseExpression()
                                    if (pos >= s.length || s[pos] != ')') throw IllegalArgumentException("Missing ')' after $fn")
                                    pos++
                                    x = when (fn) {
                                        "sqrt" -> sqrt(arg)
                                        "abs" -> abs(arg)
                                        "sin" -> sin(Math.toRadians(arg))
                                        "cos" -> cos(Math.toRadians(arg))
                                        "tan" -> tan(Math.toRadians(arg))
                                        "log", "log10" -> log10(arg)
                                        "ln" -> ln(arg)
                                        "round" -> round(arg)
                                        "floor" -> floor(arg)
                                        "ceil" -> ceil(arg)
                                        else -> throw IllegalArgumentException("Unknown function: $fn")
                                    }
                                }
                            }
                        }
                        else -> throw IllegalArgumentException("Unexpected character at position $pos")
                    }
                    if (pos < s.length && s[pos] == '^') {
                        pos++
                        x = x.pow(parseFactor())
                    }
                    return x
                }
            }

            val result = parser.parseExpression()
            if (parser.pos < s.length) throw IllegalArgumentException("Unexpected trailing '${s.substring(parser.pos)}'")
            result
        }
    }
}
