package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Xml
import androidx.core.content.FileProvider
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Extracts searchable text from phone-imported PDF, PPTX, DOCX, XLSX, and plain-text documents
 * without requiring third-party office dependencies or broad storage permissions.
 */
object DocumentTextExtractor {

    const val MAX_IMPORT_BYTES: Long = 100L * 1024L * 1024L // 100 MB max file/PDF limit
    private const val MAX_EXTRACTED_CHARS = 120_000

    val SUPPORTED_PICKER_MIMES: Array<String> = arrayOf(
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.ms-excel",
        "text/*",
        "application/json",
        "application/xml",
        "application/csv"
    )

    val TEXT_EXTENSIONS = setOf(
        "txt", "md", "markdown", "json", "xml", "csv", "tsv", "yaml", "yml",
        "ini", "cfg", "conf", "log", "kt", "kts", "java", "py", "js", "ts",
        "html", "htm", "css", "sql", "sh", "bat", "c", "cpp", "h", "go", "rs", ""
    )

    val OFFICE_EXTENSIONS = setOf("pptx", "docx", "xlsx")
    val PDF_EXTENSIONS = setOf("pdf")
    val LEGACY_BINARY_OFFICE = setOf("ppt", "doc", "xls")

    fun resolveDisplayName(context: Context, uri: Uri): String {
        val queried = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()

        val raw = queried?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "document_${System.currentTimeMillis()}"

        val sanitized = raw
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .trim()
            .take(120)
            .ifBlank { "document_${System.currentTimeMillis()}" }

        val hasExt = sanitized.contains('.') && sanitized.substringAfterLast('.').length in 1..10
        if (hasExt) return sanitized

        val mimeExt = when (context.contentResolver.getType(uri)?.lowercase(Locale.ROOT)) {
            "application/pdf" -> "pdf"
            "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "pptx"
            "application/vnd.ms-powerpoint" -> "ppt"
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
            "application/msword" -> "doc"
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xlsx"
            "application/vnd.ms-excel" -> "xls"
            "text/csv" -> "csv"
            "text/markdown" -> "md"
            "application/json" -> "json"
            "text/html" -> "html"
            "text/plain" -> "txt"
            else -> ""
        }
        return if (mimeExt.isNotEmpty()) "$sanitized.$mimeExt" else sanitized
    }

    fun isEditableTextFile(file: File): Boolean = file.extension.lowercase(Locale.ROOT) in TEXT_EXTENSIONS

    fun isPdf(file: File): Boolean = file.extension.lowercase(Locale.ROOT) == "pdf"

    fun isSearchableDocument(file: File): Boolean {
        val ext = file.extension.lowercase(Locale.ROOT)
        return ext in TEXT_EXTENSIONS || ext in OFFICE_EXTENSIONS || ext in PDF_EXTENSIONS
    }

    fun documentBadge(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "pdf" -> "PDF"
        "pptx", "ppt" -> "PPT"
        "docx", "doc" -> "DOC"
        "xlsx", "xls" -> "XLS"
        "csv", "tsv" -> "CSV"
        "md", "markdown" -> "MD"
        "json" -> "JSON"
        "html", "htm" -> "HTML"
        "xml" -> "XML"
        "kt", "java", "py", "js", "ts" -> "CODE"
        else -> "TXT"
    }

    fun extractSearchableText(file: File): String {
        val ext = file.extension.lowercase(Locale.ROOT)
        return when {
            ext in TEXT_EXTENSIONS -> runCatching {
                file.readText(Charsets.UTF_8).take(MAX_EXTRACTED_CHARS)
            }.getOrDefault("")
            ext == "pptx" -> extractPptxText(file)
            ext == "docx" -> extractDocxText(file)
            ext == "xlsx" -> extractXlsxText(file)
            ext == "pdf" -> extractPdfBestEffortText(file)
            ext in LEGACY_BINARY_OFFICE -> "Legacy .${ext} presentation/document imported (${LocalWorkspaceManager.formatBytes(file.length())}). Tap Open to view in another app, or save as .${ext}x / .pdf for deep Aura search."
            else -> ""
        }
    }

    fun getPdfPageCount(file: File): Int {
        if (!isPdf(file) || !file.exists()) return 0
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        }.getOrDefault(0)
    }

    fun renderPdfPageBitmap(file: File, pageIndex: Int, maxWidthPx: Int = 1080): Bitmap? {
        if (!isPdf(file) || !file.exists()) return null
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(safeIndex).use { page ->
                        val scale = (maxWidthPx.toFloat() / page.width.coerceAtLeast(1)).coerceIn(0.5f, 3.0f)
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }.getOrNull()
    }

    fun openFileExternally(context: Context, file: File): Result<Unit> {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val mime = guessMimeType(file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open ${file.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun guessMimeType(file: File): String = when (file.extension.lowercase(Locale.ROOT)) {
        "pdf" -> "application/pdf"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "ppt" -> "application/vnd.ms-powerpoint"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "doc" -> "application/msword"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "xls" -> "application/vnd.ms-excel"
        "csv" -> "text/csv"
        "md", "markdown" -> "text/markdown"
        "json" -> "application/json"
        "html", "htm" -> "text/html"
        "xml" -> "application/xml"
        else -> "text/plain"
    }

    private fun extractPptxText(file: File): String {
        val slides = mutableListOf<Pair<Int, String>>()
        val slideRegex = Regex("^ppt/slides/slide(\\d+)\\.xml$", RegexOption.IGNORE_CASE)
        runCatching {
            ZipInputStream(file.inputStream().buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val match = slideRegex.matchEntire(entry.name)
                    if (match != null) {
                        val slideNum = match.groupValues[1].toIntOrNull() ?: 0
                        val xmlBytes = zip.readBytes()
                        val text = parseOfficeXmlText(ByteArrayInputStream(xmlBytes), paragraphTags = setOf("p"))
                        if (text.isNotBlank()) {
                            slides += slideNum to text
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        if (slides.isEmpty()) return ""
        return slides
            .sortedBy { it.first }
            .joinToString("\n\n") { (num, text) -> "--- Slide $num ---\n$text" }
            .take(MAX_EXTRACTED_CHARS)
    }

    private fun extractDocxText(file: File): String {
        val sb = StringBuilder()
        runCatching {
            ZipInputStream(file.inputStream().buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name.equals("word/document.xml", ignoreCase = true)) {
                        val xmlBytes = zip.readBytes()
                        sb.append(parseOfficeXmlText(ByteArrayInputStream(xmlBytes), paragraphTags = setOf("p", "tr")))
                        break
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        return sb.toString().take(MAX_EXTRACTED_CHARS)
    }

    private fun extractXlsxText(file: File): String {
        val sb = StringBuilder()
        runCatching {
            ZipInputStream(file.inputStream().buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name.equals("xl/sharedStrings.xml", ignoreCase = true)) {
                        val xmlBytes = zip.readBytes()
                        sb.append(parseOfficeXmlText(ByteArrayInputStream(xmlBytes), paragraphTags = setOf("si")))
                        break
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        return sb.toString().take(MAX_EXTRACTED_CHARS)
    }

    private fun parseOfficeXmlText(input: InputStream, paragraphTags: Set<String>): String {
        val out = StringBuilder()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(input, "UTF-8")

        var inTextNode = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && out.length < MAX_EXTRACTED_CHARS) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val local = parser.name?.lowercase(Locale.ROOT).orEmpty()
                    if (local == "t") inTextNode = true
                    else if (local == "tab") out.append('\t')
                    else if (local == "br") out.append('\n')
                }
                XmlPullParser.TEXT -> {
                    if (inTextNode) {
                        val chunk = parser.text.orEmpty()
                        if (chunk.isNotEmpty()) out.append(chunk)
                    }
                }
                XmlPullParser.END_TAG -> {
                    val local = parser.name?.lowercase(Locale.ROOT).orEmpty()
                    if (local == "t") {
                        inTextNode = false
                    } else if (local in paragraphTags) {
                        if (out.isNotEmpty() && !out.endsWith("\n")) out.append('\n')
                    }
                }
            }
            event = parser.next()
        }
        return out.toString()
            .lines()
            .map { it.trimEnd() }
            .filterIndexed { idx, line -> line.isNotBlank() || idx > 0 }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    /**
     * Validates that extracted text is genuinely readable human text (supports English, Hindi/Devanagari,
     * and other Unicode scripts) rather than PDF binary stream garbage, replacement chars, or shifted glyph mojibake.
     */
    fun isReadableCleanText(raw: String): Boolean {
        val text = raw.trim()
        if (text.length < 20) return false
        var badControl = 0
        var lettersOrDigits = 0
        var garbageSymbols = 0
        var nonSpace = 0
        val junkSet = setOf('~', '^', '`', '\\', '|', '{', '}', '<', '>', '#', '@', '$', '%', '*', '_', '=', '+', ';')
        for (ch in text) {
            if (ch == '\uFFFD' || (ch.code < 32 && ch != '\n' && ch != '\r' && ch != '\t')) {
                badControl++
            }
            if (!ch.isWhitespace()) {
                nonSpace++
                if (Character.isLetterOrDigit(ch) || Character.getType(ch) in listOf(
                        Character.NON_SPACING_MARK.toInt(),
                        Character.COMBINING_SPACING_MARK.toInt()
                    )
                ) {
                    lettersOrDigits++
                } else if (ch in junkSet) {
                    garbageSymbols++
                }
            }
        }
        if (nonSpace == 0) return false
        if (badControl.toFloat() / text.length > 0.008f) return false
        if (lettersOrDigits.toFloat() / nonSpace < 0.62f) return false
        if (garbageSymbols.toFloat() / nonSpace > 0.14f) return false
        val words = text.split(Regex("\\s+")).filter { w -> w.any(Character::isLetter) }
        return words.size >= 4
    }

    /**
     * Native multimodal PDF text extractor via Firebase AI Logic (`gemini-3.5-flash-lite`).
     * Handles scanned PDFs, compressed FlateDecode worksheets, and Hindi/Devanagari custom fonts cleanly
     * without producing special-character mojibake. Supports PDFs up to 100 MB.
     */
    suspend fun extractPdfTextWithAi(file: File): Result<String> = withContext(Dispatchers.IO) {
        if (!file.exists() || !file.isFile || !isPdf(file)) {
            return@withContext Result.failure(IllegalArgumentException("Not a valid PDF file."))
        }
        if (file.length() > MAX_IMPORT_BYTES) {
            return@withContext Result.failure(
                IllegalStateException("PDF is larger than 100 MB. Please split it or ask Aura about specific pages.")
            )
        }
        try {
            val pdfBytes = file.readBytes()
            val model = Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = generationConfig {
                    maxOutputTokens = 4096
                    temperature = 0.1f
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = ThinkingLevel.LOW
                    }
                }
            )
            val response = withTimeout(60_000L) {
                model.generateContent(
                    content {
                        inlineData(bytes = pdfBytes, mimeType = "application/pdf")
                        text(
                            "Extract ALL readable text, questions, numbers, tables, and headings verbatim from this PDF " +
                                "in clean reading order (English/Hindi/Hinglish preserved accurately). " +
                                "Do NOT output garbled symbols, encoding artifacts, or invented words. " +
                                "Use clean plain text without unnecessary markdown decoration."
                        )
                    }
                ).text.orEmpty().trim()
            }
            if (response.isBlank()) {
                Result.failure(IllegalStateException("No readable text found in this PDF."))
            } else {
                Result.success(response.take(MAX_EXTRACTED_CHARS))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: OutOfMemoryError) {
            Result.failure(IllegalStateException("Not enough device RAM to load this PDF into memory. Try a smaller file or split it."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Strict best-effort text scan for simple uncompressed PDF text operators so local keyword search
     * works offline. Rejects compressed streams, CID/ToUnicode font artifacts, and special-character
     * mojibake by returning "" so callers cleanly switch to multimodal PDF reading.
     */
    private fun extractPdfBestEffortText(file: File): String {
        val maxReadBytes = minOf(file.length(), 4L * 1024L * 1024L).toInt()
        if (maxReadBytes <= 0) return ""
        return runCatching {
            val bytes = ByteArray(maxReadBytes)
            file.inputStream().buffered().use { it.read(bytes) }
            val rawLatin = String(bytes, Charsets.ISO_8859_1)
            val pdfNoiseTokens = setOf(
                "obj", "endobj", "stream", "endstream", "flatedecode", "mediabox",
                "fontdescriptor", "xref", "startxref", "catalog", "pages", "encoding",
                "identity-h", "tounicode", "cmap", "fontbbox", "procset", "resources"
            )
            val safePunctuation = setOf(' ', '.', ',', '?', '!', ':', '-', '\'', '"', '/', '(', ')', '&', '%')
            val parenTextRegex = Regex("\\(([^()]{3,200})\\)\\s*(?:Tj|TJ|')")
            val matches = parenTextRegex.findAll(rawLatin)
                .map { unescapePdfLiteral(it.groupValues[1]).trim() }
                .filter { seg ->
                    if (seg.length < 3) return@filter false
                    val lower = seg.lowercase(Locale.ROOT)
                    if (lower.startsWith("/") || pdfNoiseTokens.any { tok -> lower == tok || lower.contains("/$tok") }) {
                        return@filter false
                    }
                    // Reject any binary/control/non-ASCII Latin-1 mojibake bytes
                    if (seg.any { ch -> ch.code < 32 || ch.code > 126 }) return@filter false
                    val alphaNum = seg.count { it.isLetterOrDigit() }
                    val cleanChars = seg.count { it.isLetterOrDigit() || it in safePunctuation }
                    val letterCount = seg.count { it.isLetter() }
                    letterCount >= 2 &&
                        cleanChars.toFloat() / seg.length >= 0.90f &&
                        alphaNum.toFloat() / seg.length >= 0.65f
                }
                .take(400)
                .toList()
            val joined = matches.joinToString(" ").replace(Regex("\\s{2,}"), " ").trim()
            if (isReadableCleanText(joined)) joined.take(MAX_EXTRACTED_CHARS) else ""
        }.getOrDefault("")
    }

    private fun unescapePdfLiteral(input: String): String {
        val sb = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (ch == '\\' && i + 1 < input.length) {
                when (val next = input[i + 1]) {
                    'n' -> { sb.append(' '); i += 2 }
                    'r' -> { sb.append(' '); i += 2 }
                    't' -> { sb.append(' '); i += 2 }
                    '(', ')', '\\' -> { sb.append(next); i += 2 }
                    else -> { sb.append(next); i += 2 }
                }
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }
}
