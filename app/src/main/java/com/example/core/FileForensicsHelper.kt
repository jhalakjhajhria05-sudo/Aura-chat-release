package com.example.core

import android.util.Base64
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipFile
import kotlin.math.min

/**
 * Pure-Kotlin deterministic file metadata & forensic inspection helper.
 * Reads real OOXML (PPTX/DOCX/XLSX), PDF, ZIP, and binary headers strictly inside the Aura Workspace.
 */
object FileForensicsHelper {
    private val utcFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    fun inspectMetadata(file: File): String {
        val ext = file.extension.lowercase(Locale.ROOT)
        return when (ext) {
            "pptx", "docx", "xlsx" -> inspectOoxml(file, ext)
            "pdf" -> inspectPdf(file)
            "zip", "jar", "apk" -> inspectZipSummary(file)
            else -> inspectGenericFile(file)
        }
    }

    fun listZipEntries(file: File, maxEntries: Int = 80): String = runCatching {
        ZipFile(file).use { zip ->
            val entries = zip.entries().asSequence().toList()
            buildString {
                appendLine("Archive: ${file.name} (${entries.size} entries, ${LocalWorkspaceManager.formatBytes(file.length())})")
                appendLine("  Length    Compressed  Name")
                appendLine("---------  -----------  ----")
                entries.take(maxEntries).forEach { e ->
                    val sz = e.size.coerceAtLeast(0L).toString().padStart(9)
                    val csz = e.compressedSize.coerceAtLeast(0L).toString().padStart(11)
                    appendLine("$sz  $csz  ${e.name}")
                }
                if (entries.size > maxEntries) {
                    appendLine("... (+${entries.size - maxEntries} more entries)")
                }
            }.trimEnd()
        }
    }.getOrElse { "unzip: cannot open '${file.name}' as ZIP archive (${it.localizedMessage})" }

    fun statFile(file: File): String {
        val sha256 = sha256Hex(file)
        val mime = guessMime(file)
        return buildString {
            appendLine("File: ${file.name}")
            appendLine("Size: ${file.length()} bytes (${LocalWorkspaceManager.formatBytes(file.length())})")
            appendLine("Type: ${if (file.isDirectory) "directory" else "regular file"} • $mime")
            appendLine("Access: readable=${file.canRead()} writable=${file.canWrite()} executable=${file.canExecute()}")
            appendLine("Modified: ${utcFormat.format(Date(file.lastModified()))}")
            if (file.isFile) {
                appendLine("SHA-256: $sha256")
                appendLine("Magic: ${readMagicHex(file, 8)}")
            }
        }.trimEnd()
    }

    fun extractStrings(file: File, minLen: Int = 5, maxLines: Int = 80): String = runCatching {
        val bytes = file.inputStream().use { ins ->
            val buf = ByteArray(min(file.length(), 131_072L).toInt())
            val read = ins.read(buf)
            if (read <= 0) ByteArray(0) else buf.copyOf(read)
        }
        val results = mutableListOf<String>()
        val cur = StringBuilder()
        for (b in bytes) {
            val ch = b.toInt() and 0xFF
            if (ch in 32..126) {
                cur.append(ch.toChar())
            } else {
                if (cur.length >= minLen) {
                    results += cur.toString()
                    if (results.size >= maxLines) break
                }
                cur.setLength(0)
            }
        }
        if (results.size < maxLines && cur.length >= minLen) results += cur.toString()
        if (results.isEmpty()) "(no printable ASCII strings >= $minLen chars found)"
        else results.joinToString("\n")
    }.getOrElse { "strings: ${it.localizedMessage}" }

    fun hexDump(file: File, maxBytes: Int = 256): String = runCatching {
        val bytes = file.inputStream().use { ins ->
            val buf = ByteArray(min(file.length(), maxBytes.toLong()).toInt())
            val read = ins.read(buf)
            if (read <= 0) ByteArray(0) else buf.copyOf(read)
        }
        if (bytes.isEmpty()) return "(empty file)"
        buildString {
            var offset = 0
            while (offset < bytes.size) {
                val end = min(offset + 16, bytes.size)
                append(String.format(Locale.US, "%08x: ", offset))
                for (i in 0 until 16) {
                    if (offset + i < end) {
                        append(String.format(Locale.US, "%02x ", bytes[offset + i].toInt() and 0xFF))
                    } else {
                        append("   ")
                    }
                    if (i == 7) append(' ')
                }
                append(" |")
                for (i in offset until end) {
                    val c = bytes[i].toInt() and 0xFF
                    append(if (c in 32..126) c.toChar() else '.')
                }
                appendLine("|")
                offset += 16
            }
        }.trimEnd()
    }.getOrElse { "xxd: ${it.localizedMessage}" }

    fun decodeJwt(token: String): String {
        val parts = token.trim().split('.')
        if (parts.size < 2) return "usage: jwt <header.payload.signature>"
        return runCatching {
            val header = String(Base64.decode(padBase64Url(parts[0]), Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
            val payload = String(Base64.decode(padBase64Url(parts[1]), Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
            val hasSig = parts.size >= 3 && parts[2].isNotBlank()
            buildString {
                appendLine("HEADER:")
                appendLine(runCatching { org.json.JSONObject(header).toString(2) }.getOrDefault(header))
                appendLine("PAYLOAD:")
                appendLine(runCatching { org.json.JSONObject(payload).toString(2) }.getOrDefault(payload))
                append("SIGNATURE: ${if (hasSig) "present (${parts[2].length} chars, not verified offline)" else "missing / unsigned"}")
            }
        }.getOrElse { "jwt: invalid Base64URL token (${it.localizedMessage})" }
    }

    private fun padBase64Url(s: String): String {
        val rem = s.length % 4
        return if (rem == 0) s else s + "=".repeat(4 - rem)
    }

    private fun inspectOoxml(file: File, ext: String): String = runCatching {
        ZipFile(file).use { zip ->
            val entries = zip.entries().asSequence().toList()
            val coreXml = zip.getEntry("docProps/core.xml")?.let {
                zip.getInputStream(it).bufferedReader(Charsets.UTF_8).readText()
            }.orEmpty()
            val appXml = zip.getEntry("docProps/app.xml")?.let {
                zip.getInputStream(it).bufferedReader(Charsets.UTF_8).readText()
            }.orEmpty()

            fun xmlTag(xml: String, tag: String): String {
                val regex = Regex("""<(?:[a-zA-Z0-9]+:)?$tag[^>]*>([\s\S]*?)</(?:[a-zA-Z0-9]+:)?$tag>""", RegexOption.IGNORE_CASE)
                return regex.find(xml)?.groupValues?.get(1)?.trim()
                    ?.replace("&amp;", "&")?.replace("&lt;", "<")?.replace("&gt;", ">")?.replace("&quot;", "\"")
                    .orEmpty()
            }

            buildString {
                appendLine("=== OOXML METADATA (${ext.uppercase(Locale.ROOT)}) ===")
                appendLine("File: ${file.name}")
                appendLine("Size: ${file.length()} bytes (${LocalWorkspaceManager.formatBytes(file.length())})")
                appendLine("ZIP Entries: ${entries.size}")
                appendLine()
                appendLine("[Document Properties — docProps/core.xml]")
                val fields = listOf(
                    "Title" to xmlTag(coreXml, "title"),
                    "Subject" to xmlTag(coreXml, "subject"),
                    "Author (Creator)" to xmlTag(coreXml, "creator"),
                    "Last Modified By" to xmlTag(coreXml, "lastModifiedBy"),
                    "Keywords" to xmlTag(coreXml, "keywords"),
                    "Category" to xmlTag(coreXml, "category"),
                    "Description" to xmlTag(coreXml, "description"),
                    "Created" to xmlTag(coreXml, "created"),
                    "Modified" to xmlTag(coreXml, "modified"),
                    "Revision" to xmlTag(coreXml, "revision"),
                    "Language" to xmlTag(coreXml, "language")
                )
                fields.forEach { (k, v) ->
                    appendLine("  $k: ${v.ifBlank { "(empty)" }}")
                }
                if (appXml.isNotBlank()) {
                    appendLine()
                    appendLine("[Application Metadata — docProps/app.xml]")
                    val appName = xmlTag(appXml, "Application")
                    val appVer = xmlTag(appXml, "AppVersion")
                    val company = xmlTag(appXml, "Company")
                    if (appName.isNotBlank()) appendLine("  Application: $appName")
                    if (appVer.isNotBlank()) appendLine("  AppVersion: $appVer")
                    if (company.isNotBlank()) appendLine("  Company: $company")
                }
                if (ext == "pptx") {
                    val slideCount = entries.count { Regex("""^ppt/slides/slide\d+\.xml$""").matches(it.name) }
                    val presXml = zip.getEntry("ppt/presentation.xml")?.let {
                        zip.getInputStream(it).bufferedReader(Charsets.UTF_8).readText()
                    }.orEmpty()
                    val sldSz = Regex("""<p:sldSz[^>]*cx="(\d+)"[^>]*cy="(\d+)"""").find(presXml)
                    appendLine()
                    appendLine("[Structure]")
                    appendLine("  Slides: $slideCount")
                    if (sldSz != null) {
                        val cx = sldSz.groupValues[1].toLongOrNull() ?: 0L
                        val cy = sldSz.groupValues[2].toLongOrNull() ?: 0L
                        val wIn = String.format(Locale.US, "%.2f", cx / 914400.0)
                        val hIn = String.format(Locale.US, "%.2f", cy / 914400.0)
                        appendLine("  Slide Size: $cx x $cy EMU ($wIn x $hIn in)")
                    }
                }
                if (ext == "docx") {
                    val mediaCount = entries.count { it.name.startsWith("word/media/") }
                    appendLine()
                    appendLine("[Structure]")
                    appendLine("  Embedded Media: $mediaCount file(s)")
                }
                if (ext == "xlsx") {
                    val sheetCount = entries.count { Regex("""^xl/worksheets/sheet\d+\.xml$""").matches(it.name) }
                    appendLine()
                    appendLine("[Structure]")
                    appendLine("  Worksheets: $sheetCount")
                }
                appendLine()
                appendLine("[File System]")
                appendLine("  Modified (FS): ${utcFormat.format(Date(file.lastModified()))}")
                appendLine("  SHA-256: ${sha256Hex(file)}")
            }.trimEnd()
        }
    }.getOrElse { inspectGenericFile(file) + "\n(OOXML parse note: ${it.localizedMessage})" }

    private fun inspectPdf(file: File): String = runCatching {
        val bytes = file.inputStream().use { ins ->
            val maxRead = min(file.length(), 262_144L).toInt()
            val buf = ByteArray(maxRead)
            val n = ins.read(buf)
            if (n <= 0) ByteArray(0) else buf.copyOf(n)
        }
        val text = String(bytes, Charsets.ISO_8859_1)
        val header = text.lineSequence().firstOrNull()?.take(20).orEmpty().ifBlank { "(unknown)" }

        fun pdfField(name: String): String {
            val paren = Regex("""/$name\s*\(([^)]{0,180})\)""").find(text)?.groupValues?.get(1)?.trim()
            if (!paren.isNullOrBlank()) return paren
            val xmp = Regex("""<[^>]*:$name[^>]*>([^<]{1,180})</""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.trim()
            return xmp.orEmpty()
        }

        val realPages = runCatching { DocumentTextExtractor.getPdfPageCount(file) }.getOrDefault(0)
        val pageCount = if (realPages > 0) realPages else Regex("""/Type\s*/Page\b(?!s)""").findAll(text).count()
        val fonts = Regex("""/BaseFont\s*/([A-Za-z0-9+\-_]+)""").findAll(text)
            .map { it.groupValues[1].substringAfter('+') }
            .distinct()
            .take(12)
            .toList()
        val aiKeywords = listOf("chatgpt", "openai", "claude", "gemini", "sarvam", "indus", "copilot", "python-docx", "reportlab", "canva", "microsoft word", "google docs", "latex", "libreoffice")
        val lowerText = text.lowercase(Locale.ROOT)
        val detectedMarkers = aiKeywords.filter { it in lowerText }

        buildString {
            appendLine("=== PDF METADATA ===")
            appendLine("File: ${file.name}")
            appendLine("Header: $header")
            appendLine("Size: ${file.length()} bytes (${LocalWorkspaceManager.formatBytes(file.length())})")
            appendLine("Pages: $pageCount${if (realPages > 0) " (exact)" else " (estimated)"}")
            appendLine("Encrypted: ${if ("/Encrypt" in text) "Yes" else "No"}")
            appendLine()
            appendLine("[Embedded Info / XMP Fields]")
            listOf(
                "Title" to pdfField("Title"),
                "Author" to pdfField("Author"),
                "Subject" to pdfField("Subject"),
                "Creator" to pdfField("Creator"),
                "Producer" to pdfField("Producer"),
                "CreatorTool" to pdfField("CreatorTool"),
                "CreationDate" to pdfField("CreationDate"),
                "ModDate" to pdfField("ModDate"),
                "Keywords" to pdfField("Keywords")
            ).forEach { (k, v) ->
                appendLine("  $k: ${v.ifBlank { "(empty)" }}")
            }
            if (fonts.isNotEmpty()) {
                appendLine()
                appendLine("[Fonts Detected]")
                appendLine("  ${fonts.joinToString(", ")}")
            }
            if (detectedMarkers.isNotEmpty()) {
                appendLine()
                appendLine("[Generator / Tool Markers]")
                appendLine("  ${detectedMarkers.joinToString(", ")}")
            }
            appendLine()
            appendLine("[File System]")
            appendLine("  Modified (FS): ${utcFormat.format(Date(file.lastModified()))}")
            appendLine("  SHA-256: ${sha256Hex(file)}")
        }.trimEnd()
    }.getOrElse { inspectGenericFile(file) }

    private fun inspectZipSummary(file: File): String = buildString {
        appendLine("=== ZIP ARCHIVE METADATA ===")
        appendLine(listZipEntries(file, maxEntries = 40))
        appendLine("Modified (FS): ${utcFormat.format(Date(file.lastModified()))}")
        appendLine("SHA-256: ${sha256Hex(file)}")
    }.trimEnd()

    private fun inspectGenericFile(file: File): String = buildString {
        appendLine("=== FILE METADATA ===")
        appendLine(statFile(file))
    }.trimEnd()

    private fun sha256Hex(file: File): String = runCatching {
        if (!file.isFile) return@runCatching "N/A"
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { ins ->
            val buf = ByteArray(8192)
            while (true) {
                val n = ins.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrDefault("error")

    private fun readMagicHex(file: File, len: Int): String = runCatching {
        file.inputStream().use { ins ->
            val buf = ByteArray(len)
            val n = ins.read(buf)
            if (n <= 0) "(empty)"
            else buf.copyOf(n).joinToString(" ") { "%02X".format(it) }
        }
    }.getOrDefault("unavailable")

    private fun guessMime(file: File): String = when (file.extension.lowercase(Locale.ROOT)) {
        "pdf" -> "application/pdf"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "zip" -> "application/zip"
        "json" -> "application/json"
        "md" -> "text/markdown"
        "txt", "log", "csv" -> "text/plain"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "kt", "kts", "py", "js", "mjs", "ts", "tsx", "jsx", "java", "c", "cpp", "h", "go", "rs", "php", "rb", "swift", "dart", "sql", "yaml", "yml", "sh", "css", "xml", "html" -> "text/code"
        else -> "application/octet-stream"
    }
}
