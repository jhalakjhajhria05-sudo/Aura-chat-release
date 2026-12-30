package com.example.core

import java.util.Locale

enum class PiiCategory(val label: String, val tokenPrefix: String) {
    API_KEY("API Key / Token", "KEY"),
    CARD("Payment Card", "CARD"),
    GOV_ID("Gov ID / Aadhaar / SSN", "ID"),
    PAN("PAN Number", "PAN"),
    UPI("UPI ID", "UPI"),
    IFSC("Bank IFSC", "IFSC"),
    EMAIL("Email", "EMAIL"),
    PHONE("Phone", "PHONE"),
    IP("IP Address", "IP")
}

data class ScrubbedItem(
    val placeholder: String,
    val category: PiiCategory,
    val originalValue: String
)

data class ScrubResult(
    val originalText: String,
    val scrubbedText: String,
    val tokenMap: Map<String, String>,
    val items: List<ScrubbedItem>
) {
    val count: Int get() = items.size
    val hasRedactions: Boolean get() = items.isNotEmpty()

    fun categoryBreakdown(): Map<PiiCategory, Int> =
        items.groupingBy { it.category }.eachCount()

    /**
     * Restores original sensitive values locally inside Aura after the cloud AI replies.
     */
    fun restore(replyText: String): String {
        if (tokenMap.isEmpty() || replyText.isEmpty()) return replyText
        var restored = replyText
        tokenMap.forEach { (placeholder, original) ->
            restored = restored.replace(placeholder, original)
        }
        return restored
    }

    /**
     * Produces a human-auditable unified diff showing exactly what stayed on device vs what went to AI.
     */
    fun buildAuditDiff(): String = buildString {
        appendLine("--- ON YOUR PHONE (LOCAL ONLY)")
        appendLine("+++ SENT TO CLOUD AI (ZERO-KNOWLEDGE)")
        appendLine("@@ Redacted ${items.size} private item(s) @@")
        appendLine("- ${originalText.replace("\n", "\n- ")}")
        appendLine("+ ${scrubbedText.replace("\n", "\n+ ")}")
        if (items.isNotEmpty()) {
            appendLine()
            appendLine("@@ Local Vault Mapping (Never Uploaded) @@")
            items.forEach { item ->
                val maskedPreview = maskForSummary(item.originalValue)
                appendLine("  ${item.placeholder} <- ${item.category.label} ($maskedPreview)")
            }
        }
    }.trim()

    companion object {
        private fun maskForSummary(value: String): String {
            val trimmed = value.trim()
            if (trimmed.length <= 4) return "••••"
            return "${trimmed.take(2)}••••${trimmed.takeLast(2)}"
        }
    }
}

data class ShieldReceipt(
    val timestamp: Long,
    val scrubbedCount: Int,
    val categoryCounts: Map<PiiCategory, Int>,
    val diffText: String,
    val cloudPreview: String
)

/**
 * 100% on-device reversible PII scrubber.
 * Runs locally before any prompt or document text leaves the phone, keeping raw personal
 * identifiers in RAM only and restoring placeholders back locally after Firebase AI responds.
 */
object LocalPrivacyScrubber {

    private val API_KEY_REGEX = Regex(
        """\b(?:AIza[0-9A-Za-z\-_]{20,}|sk-[0-9A-Za-z\-_]{16,}|ghp_[0-9A-Za-z]{20,}|xox[baprs]-[0-9A-Za-z\-]{16,}|AKIA[0-9A-Z]{16}|ya29\.[0-9A-Za-z\-_]{20,})\b"""
    )

    private val CANDIDATE_CARD_REGEX = Regex(
        """(?<!\d)(?:\d[ \-]?){12,18}\d(?!\d)"""
    )

    private val SSN_REGEX = Regex(
        """\b\d{3}-\d{2}-\d{4}\b"""
    )

    private val AADHAAR_REGEX = Regex(
        """(?<!\d)[2-9]\d{3}[\s\-]\d{4}[\s\-]\d{4}(?!\d)"""
    )

    private val PAN_REGEX = Regex(
        """\b[A-Z]{5}\d{4}[A-Z]\b"""
    )

    private val IFSC_REGEX = Regex(
        """\b[A-Z]{4}0[A-Z0-9]{6}\b"""
    )

    private val EMAIL_REGEX = Regex(
        """\b[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}\b"""
    )

    private val UPI_REGEX = Regex(
        """\b[A-Za-z0-9.\-_]{2,64}@(?:okhdfcbank|okaxis|okicici|oksbi|ybl|ibl|axl|paytm|upi|apl|fbl|jupiteraxis|icici|sbi|hdfcbank|kotak|barodampay|pnb|boi|federal|indus|pingpay|naviaxis|postbank|airtel|freecharge)\b""",
        RegexOption.IGNORE_CASE
    )

    private val PHONE_REGEX = Regex(
        """(?<!\d)(?:\+\d{1,3}[\s\-]?)?(?:\(?\d{2,4}\)?[\s\-]?)?\d{3,5}[\s\-]?\d{4,6}(?!\d)"""
    )

    private val IPV4_REGEX = Regex(
        """\b(?:(?:25[0-5]|2[0-4]\d|1?\d?\d)\.){3}(?:25[0-5]|2[0-4]\d|1?\d?\d)\b"""
    )

    fun scrub(
        input: String,
        existingVault: MutableMap<String, String>? = null,
        existingReverse: MutableMap<String, String>? = null,
        counters: MutableMap<PiiCategory, Int>? = null
    ): ScrubResult {
        if (input.isBlank()) {
            return ScrubResult(input, input, emptyMap(), emptyList())
        }

        val tokenMap = existingVault ?: linkedMapOf()
        val reverseMap = existingReverse ?: mutableMapOf<String, String>().apply {
            tokenMap.forEach { (k, v) -> put(v, k) }
        }
        val catCounters = counters ?: mutableMapOf()
        val items = mutableListOf<ScrubbedItem>()

        fun placeholderFor(raw: String, category: PiiCategory): String {
            reverseMap[raw]?.let { return it }
            val next = (catCounters[category] ?: 0) + 1
            catCounters[category] = next
            val token = "[${category.tokenPrefix}_$next]"
            tokenMap[token] = raw
            reverseMap[raw] = token
            items += ScrubbedItem(placeholder = token, category = category, originalValue = raw)
            return token
        }

        var working = input

        // Order matters: secrets & structured IDs before generic phone numbers.
        working = API_KEY_REGEX.replace(working) { match ->
            placeholderFor(match.value, PiiCategory.API_KEY)
        }
        working = CANDIDATE_CARD_REGEX.replace(working) { match ->
            val digits = match.value.filter(Char::isDigit)
            if (digits.length in 13..19 && passesLuhn(digits)) {
                placeholderFor(match.value, PiiCategory.CARD)
            } else {
                match.value
            }
        }
        working = SSN_REGEX.replace(working) { match ->
            placeholderFor(match.value, PiiCategory.GOV_ID)
        }
        working = AADHAAR_REGEX.replace(working) { match ->
            placeholderFor(match.value, PiiCategory.GOV_ID)
        }
        working = PAN_REGEX.replace(working) { match ->
            placeholderFor(match.value, PiiCategory.PAN)
        }
        working = IFSC_REGEX.replace(working) { match ->
            placeholderFor(match.value, PiiCategory.IFSC)
        }
        // Check UPI before generic email so UPI handles get tagged accurately.
        working = UPI_REGEX.replace(working) { match ->
            placeholderFor(match.value, PiiCategory.UPI)
        }
        working = EMAIL_REGEX.replace(working) { match ->
            placeholderFor(match.value, PiiCategory.EMAIL)
        }
        working = IPV4_REGEX.replace(working) { match ->
            placeholderFor(match.value, PiiCategory.IP)
        }
        working = PHONE_REGEX.replace(working) { match ->
            val raw = match.value.trim()
            val digits = raw.filter(Char::isDigit)
            val looksLikeDate = Regex("""^\d{4}[\s\-]\d{2}[\s\-]\d{2}$""").matches(raw)
            val alreadyMasked = raw.contains('[') || raw.contains(']')
            if (!looksLikeDate && !alreadyMasked && digits.length in 10..15) {
                placeholderFor(match.value, PiiCategory.PHONE)
            } else {
                match.value
            }
        }

        return ScrubResult(
            originalText = input,
            scrubbedText = working,
            tokenMap = tokenMap.toMap(),
            items = items
        )
    }

    /**
     * Scrubs multiple strings (e.g., message + history + document snippets) using ONE shared vault
     * so identical values map consistently to the same placeholder (e.g., [EMAIL_1]).
     */
    fun createSessionVault(): SessionScrubVault = SessionScrubVault()

    private fun passesLuhn(digits: String): Boolean {
        var sum = 0
        var doubleDigit = false
        for (i in digits.length - 1 downTo 0) {
            var d = digits[i] - '0'
            if (d !in 0..9) return false
            if (doubleDigit) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
            doubleDigit = !doubleDigit
        }
        return sum % 10 == 0
    }
}

class SessionScrubVault {
    private val tokenToOriginal = linkedMapOf<String, String>()
    private val originalToToken = mutableMapOf<String, String>()
    private val counters = mutableMapOf<PiiCategory, Int>()
    private val allItems = mutableListOf<ScrubbedItem>()

    fun scrub(text: String): String {
        val result = LocalPrivacyScrubber.scrub(
            input = text,
            existingVault = tokenToOriginal,
            existingReverse = originalToToken,
            counters = counters
        )
        allItems.addAll(result.items)
        return result.scrubbedText
    }

    fun restore(text: String): String {
        if (tokenToOriginal.isEmpty() || text.isEmpty()) return text
        var out = text
        tokenToOriginal.forEach { (placeholder, original) ->
            out = out.replace(placeholder, original)
        }
        return out
    }

    val totalRedactions: Int get() = allItems.size

    fun categoryBreakdown(): Map<PiiCategory, Int> =
        allItems.groupingBy { it.category }.eachCount()

    fun buildReceipt(originalUserMessage: String, scrubbedUserMessage: String): ShieldReceipt? {
        if (allItems.isEmpty()) return null
        val diff = buildString {
            appendLine("--- ON YOUR PHONE (LOCAL ONLY)")
            appendLine("+++ SENT TO CLOUD AI (ZERO-KNOWLEDGE)")
            appendLine("@@ Masked ${allItems.size} private item(s) across this turn @@")
            if (originalUserMessage != scrubbedUserMessage) {
                appendLine("- ${originalUserMessage.replace("\n", "\n- ")}")
                appendLine("+ ${scrubbedUserMessage.replace("\n", "\n+ ")}")
            } else {
                appendLine("  (Message text had no PII; attached/history context was masked.)")
            }
            appendLine()
            appendLine("@@ Local Vault Mapping (Never Left Phone) @@")
            allItems.forEach { item ->
                val v = item.originalValue.trim()
                val preview = if (v.length <= 4) "••••" else "${v.take(2)}••••${v.takeLast(2)}"
                appendLine("  ${item.placeholder} <- ${item.category.label} ($preview)")
            }
        }.trim()
        return ShieldReceipt(
            timestamp = System.currentTimeMillis(),
            scrubbedCount = allItems.size,
            categoryCounts = categoryBreakdown(),
            diffText = diff,
            cloudPreview = scrubbedUserMessage.take(220)
        )
    }

    fun summaryTag(): String? {
        if (allItems.isEmpty()) return null
        val parts = categoryBreakdown().entries.joinToString(", ") { (cat, count) ->
            "$count ${cat.label.lowercase(Locale.ROOT)}${if (count == 1) "" else "s"}"
        }
        return "Zero-Knowledge Shield kept ${allItems.size} private item(s) on your phone ($parts)"
    }
}
