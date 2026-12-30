package com.example.core

import org.json.JSONArray
import org.json.JSONObject

data class DarkPatternFinding(
    val patternName: String,
    val severity: String, // "high", "medium", "low"
    val quote: String,
    val whyItHurts: String,
    val counterMove: String
)

data class DarkPatternAuditReport(
    val sourceLabel: String,
    val manipulationScore: Int, // 0..100
    val verdict: String, // "Clean", "Watch Out", "High Friction", "Predatory"
    val tldr: String,
    val hiddenRisks: List<String>,
    val findings: List<DarkPatternFinding>,
    val pushbackEmailSubject: String,
    val pushbackEmailBody: String,
    val scrubbedCount: Int = 0,
    val engineUsed: String = "Firebase • Flash-Lite • X-Ray",
    val analyzedAt: Long = System.currentTimeMillis()
) {
    companion object {
        fun fromJson(
            rawJson: String,
            sourceLabel: String,
            scrubbedCount: Int,
            engineUsed: String
        ): DarkPatternAuditReport? {
            val trimmed = rawJson.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = trimmed.indexOf('{')
            val end = trimmed.lastIndexOf('}')
            val slice = if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
            val obj = runCatching { JSONObject(slice) }.getOrNull() ?: return null

            val score = obj.optInt("manipulation_score", 0).coerceIn(0, 100)
            val verdict = obj.optString("verdict", "").trim().ifBlank {
                when {
                    score >= 70 -> "Predatory"
                    score >= 45 -> "High Friction"
                    score >= 20 -> "Watch Out"
                    else -> "Clean"
                }
            }
            val tldr = obj.optString("tldr", "").trim()
                .ifBlank { "No severe manipulation tactics were returned." }

            val hiddenRisksArr = obj.optJSONArray("hidden_risks") ?: JSONArray()
            val hiddenRisks = buildList {
                for (i in 0 until hiddenRisksArr.length()) {
                    val r = hiddenRisksArr.optString(i).trim()
                    if (r.isNotBlank()) add(r)
                }
            }

            val findingsArr = obj.optJSONArray("findings") ?: JSONArray()
            val findings = buildList {
                for (i in 0 until findingsArr.length()) {
                    val f = findingsArr.optJSONObject(i) ?: continue
                    val name = f.optString("pattern_name").trim()
                    if (name.isBlank()) continue
                    add(
                        DarkPatternFinding(
                            patternName = name,
                            severity = f.optString("severity", "medium").trim().lowercase(),
                            quote = f.optString("quote").trim(),
                            whyItHurts = f.optString("why_it_hurts").trim(),
                            counterMove = f.optString("counter_move").trim()
                        )
                    )
                }
            }

            return DarkPatternAuditReport(
                sourceLabel = sourceLabel,
                manipulationScore = score,
                verdict = verdict,
                tldr = tldr,
                hiddenRisks = hiddenRisks,
                findings = findings,
                pushbackEmailSubject = obj.optString("pushback_subject").trim()
                    .ifBlank { "Request for Cancellation / Data Rights Clarification" },
                pushbackEmailBody = obj.optString("pushback_body").trim(),
                scrubbedCount = scrubbedCount,
                engineUsed = engineUsed
            )
        }
    }
}

/**
 * Offline heuristic dark-pattern scanner so Consumer Advocate X-Ray still works
 * instantaneously with zero internet connection.
 */
object OfflineDarkPatternScanner {
    private data class Rule(
        val patternName: String,
        val severity: String,
        val weight: Int,
        val triggers: List<String>,
        val whyItHurts: String,
        val counterMove: String
    )

    private val RULES = listOf(
        Rule(
            patternName = "Forced Continuity / Auto-Renew",
            severity = "high",
            weight = 22,
            triggers = listOf("auto-renew", "automatically renew", "recurring charge", "until canceled", "unless cancelled", "renews automatically"),
            whyItHurts = "Your card can be billed again without explicit fresh approval at the end of a trial or billing cycle.",
            counterMove = "Set a calendar reminder 48 hours before renewal or cancel right after subscribing so access ends cleanly."
        ),
        Rule(
            patternName = "Roach Motel Cancellation",
            severity = "high",
            weight = 24,
            triggers = listOf("call to cancel", "phone call", "30 days notice", "written notice", "cancellation fee", "early termination fee"),
            whyItHurts = "Signup is instant, while leaving requires phone calls, long notice windows, or penalty fees.",
            counterMove = "Document your cancellation request in writing via email and save timestamped proof for your bank if charged."
        ),
        Rule(
            patternName = "Rights Waiver / Binding Arbitration",
            severity = "high",
            weight = 20,
            triggers = listOf("binding arbitration", "class action waiver", "waive your right", "jury trial"),
            whyItHurts = "Limits your ability to join group lawsuits or pursue disputes in public court.",
            counterMove = "Check for a 30-day arbitration opt-out address inside the agreement and send an opt-out notice."
        ),
        Rule(
            patternName = "Broad Data Sharing / Tracking",
            severity = "medium",
            weight = 16,
            triggers = listOf("third-party partners", "sell your", "share with affiliates", "advertising partners", "data brokers", "perpetual license"),
            whyItHurts = "Allows profiling, ad targeting, or onward transfer of your data across unrelated companies.",
            counterMove = "Submit a formal DPDP/GDPR data deletion & marketing opt-out request to the company's privacy contact."
        ),
        Rule(
            patternName = "Non-Refundable Lock-In",
            severity = "medium",
            weight = 14,
            triggers = listOf("non-refundable", "no refunds", "all sales are final", "forfeit"),
            whyItHurts = "Prevents recovering unused balance even if pricing or service quality changes.",
            counterMove = "Test with the shortest monthly tier or prepaid virtual card with a strict spend cap."
        ),
        Rule(
            patternName = "Urgency / Confirmshaming",
            severity = "low",
            weight = 10,
            triggers = listOf("limited time", "act now", "only 1 left", "no thanks, i prefer", "no, i don't want"),
            whyItHurts = "Uses artificial urgency or guilt framing to rush consent before you read terms.",
            counterMove = "Pause for 5 minutes and verify the real price/policy outside the checkout pop-up."
        )
    )

    fun scan(text: String, sourceLabel: String, scrubbedCount: Int): DarkPatternAuditReport {
        val lower = text.lowercase()
        val findings = mutableListOf<DarkPatternFinding>()
        var score = 0

        RULES.forEach { rule ->
            val matched = rule.triggers.firstOrNull { it in lower } ?: return@forEach
            val idx = lower.indexOf(matched).coerceAtLeast(0)
            val start = (idx - 35).coerceAtLeast(0)
            val end = (idx + matched.length + 55).coerceAtMost(text.length)
            val snippet = text.substring(start, end).replace("\n", " ").trim()
            findings += DarkPatternFinding(
                patternName = rule.patternName,
                severity = rule.severity,
                quote = "…$snippet…",
                whyItHurts = rule.whyItHurts,
                counterMove = rule.counterMove
            )
            score += rule.weight
        }

        val cappedScore = score.coerceIn(0, 100)
        val verdict = when {
            cappedScore >= 70 -> "Predatory"
            cappedScore >= 45 -> "High Friction"
            cappedScore >= 20 -> "Watch Out"
            else -> "Clean"
        }
        val tldr = if (findings.isEmpty()) {
            "Offline scan found no obvious subscription trap, data-sharing, or rights-waiver keywords. Switch online for deeper AI clause analysis."
        } else {
            "Detected ${findings.size} consumer friction or privacy risk pattern(s) offline (${findings.joinToString(", ") { it.patternName }})."
        }

        return DarkPatternAuditReport(
            sourceLabel = sourceLabel,
            manipulationScore = cappedScore,
            verdict = verdict,
            tldr = tldr,
            hiddenRisks = findings.map { it.whyItHurts }.take(4),
            findings = findings,
            pushbackEmailSubject = "Request for Cancellation Confirmation & Personal Data Opt-Out",
            pushbackEmailBody = buildString {
                appendLine("Hello Privacy & Billing Support Team,")
                appendLine()
                appendLine("I am writing to formally request written confirmation of:")
                appendLine("1. Immediate cancellation of any auto-renewing billing tied to my account.")
                appendLine("2. Full deletion / opt-out of non-essential personal data sharing under applicable consumer privacy laws (GDPR / India DPDP / FTC rules).")
                if (findings.isNotEmpty()) {
                    appendLine()
                    appendLine("Specifically, please clarify the following terms I flagged:")
                    findings.forEach { appendLine("- ${it.patternName}") }
                }
                appendLine()
                appendLine("Please confirm completion in writing. Thank you.")
            }.trim(),
            scrubbedCount = scrubbedCount,
            engineUsed = "Offline Heuristic X-Ray"
        )
    }
}
