package com.example.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class SkillVirtualFile(
    val path: String,
    val name: String,
    val isFolder: Boolean = false,
    val content: String = ""
)

data class AuraSkill(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val author: String,
    val isBuiltIn: Boolean,
    val skillMd: String,
    val references: List<SkillVirtualFile> = emptyList(),
    val scripts: List<SkillVirtualFile> = emptyList()
) {
    fun fileEntries(): List<SkillVirtualFile> = buildList {
        add(SkillVirtualFile("SKILL.md", "SKILL.md", isFolder = false, content = skillMd))
        if (references.isNotEmpty()) {
            add(SkillVirtualFile("references", "references", isFolder = true))
        }
        if (scripts.isNotEmpty()) {
            add(SkillVirtualFile("scripts", "scripts", isFolder = true))
        }
    }
}

/**
 * Local Skills Engine for Aura Chat.
 * Combines curated read-only built-in skills with user-created persistent skills
 * stored as real Markdown playbooks inside `<workspace>/skills/<slug>/SKILL.md`.
 */
class AuraSkillsManager(private val workspace: LocalWorkspaceManager) {
    private val skillsRoot: File
        get() = File(workspace.workspaceDir, "skills").also { if (!it.exists()) it.mkdirs() }

    suspend fun listAllSkills(): List<AuraSkill> = withContext(Dispatchers.IO) {
        val custom = loadCustomSkills()
        custom + BUILT_IN_SKILLS
    }

    suspend fun listCustomSkills(): List<AuraSkill> = withContext(Dispatchers.IO) {
        loadCustomSkills()
    }

    suspend fun getSkillById(id: String): AuraSkill? = withContext(Dispatchers.IO) {
        val needle = id.trim().lowercase()
        loadCustomSkills().firstOrNull { it.id.equals(needle, ignoreCase = true) }
            ?: BUILT_IN_SKILLS.firstOrNull { it.id.equals(needle, ignoreCase = true) }
    }

    suspend fun saveCustomSkill(
        rawIdOrName: String,
        description: String,
        category: String = "Custom",
        skillMdBody: String
    ): Result<AuraSkill> = withContext(Dispatchers.IO) {
        runCatching {
            val slug = slugify(rawIdOrName)
            require(slug.isNotBlank()) { "Skill name must contain letters or numbers." }
            val dir = File(skillsRoot, slug).also { it.mkdirs() }
            val mdFile = File(dir, "SKILL.md")
            val finalMd = buildFrontmatterMd(
                name = slug,
                description = description.trim().ifBlank { "Custom Aura skill playbook." },
                category = category.trim().ifBlank { "Custom" },
                author = "You",
                body = skillMdBody.trim()
            )
            mdFile.writeText(finalMd)
            AuraSkill(
                id = slug,
                name = slug,
                description = description.trim().ifBlank { "Custom Aura skill playbook." },
                category = category.trim().ifBlank { "Custom" },
                author = "You",
                isBuiltIn = false,
                skillMd = finalMd
            )
        }
    }

    suspend fun cloneBuiltInSkill(builtIn: AuraSkill): Result<AuraSkill> = withContext(Dispatchers.IO) {
        val baseSlug = "${builtIn.id}-custom"
        var slug = baseSlug
        var n = 2
        while (File(skillsRoot, slug).exists()) {
            slug = "$baseSlug-$n"
            n++
        }
        val body = stripFrontmatter(builtIn.skillMd)
        saveCustomSkill(
            rawIdOrName = slug,
            description = builtIn.description,
            category = builtIn.category,
            skillMdBody = body
        )
    }

    suspend fun deleteCustomSkill(id: String): Boolean = withContext(Dispatchers.IO) {
        val dir = File(skillsRoot, slugify(id))
        if (dir.exists() && dir.isDirectory && dir.canonicalPath.startsWith(skillsRoot.canonicalPath)) {
            dir.deleteRecursively()
        } else {
            false
        }
    }

    suspend fun buildCompactPromptIndex(): String = withContext(Dispatchers.IO) {
        val all = loadCustomSkills() + BUILT_IN_SKILLS
        all.joinToString("\n") { s ->
            "- ${s.id} [${if (s.isBuiltIn) s.category else "Custom"}]: ${s.description.take(110)}"
        }
    }

    private fun loadCustomSkills(): List<AuraSkill> {
        val root = skillsRoot
        if (!root.exists()) return emptyList()
        return root.listFiles().orEmpty()
            .filter { it.isDirectory }
            .mapNotNull { dir ->
                val mdFile = File(dir, "SKILL.md")
                if (!mdFile.exists() || !mdFile.isFile) return@mapNotNull null
                val raw = runCatching { mdFile.readText() }.getOrNull().orEmpty()
                val fm = parseFrontmatter(raw)
                val id = fm["name"]?.takeIf { it.isNotBlank() } ?: dir.name
                val desc = fm["description"]?.takeIf { it.isNotBlank() }
                    ?: raw.lines().firstOrNull { it.isNotBlank() && !it.startsWith("---") && !it.startsWith("#") }.orEmpty()
                        .ifBlank { "Custom user skill" }
                val cat = fm["category"]?.takeIf { it.isNotBlank() } ?: "Custom"
                AuraSkill(
                    id = slugify(id),
                    name = slugify(id),
                    description = desc.take(200),
                    category = cat,
                    author = fm["author"] ?: "You",
                    isBuiltIn = false,
                    skillMd = raw
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    private fun slugify(raw: String): String =
        raw.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(48)

    private fun buildFrontmatterMd(
        name: String,
        description: String,
        category: String,
        author: String,
        body: String
    ): String {
        val cleanBody = stripFrontmatter(body)
        return buildString {
            appendLine("---")
            appendLine("name: $name")
            appendLine("description: $description")
            appendLine("category: $category")
            appendLine("author: $author")
            appendLine("---")
            appendLine()
            if (cleanBody.isBlank()) {
                appendLine("# $name")
                appendLine()
                appendLine("Describe clear step-by-step instructions for Aura to follow whenever this skill is invoked.")
            } else {
                append(cleanBody)
            }
        }
    }

    private fun stripFrontmatter(md: String): String {
        val trimmed = md.trim()
        if (!trimmed.startsWith("---")) return trimmed
        val endIdx = trimmed.indexOf("\n---", startIndex = 3)
        return if (endIdx > 0) trimmed.substring(endIdx + 4).trim() else trimmed
    }

    private fun parseFrontmatter(md: String): Map<String, String> {
        val trimmed = md.trim()
        if (!trimmed.startsWith("---")) return emptyMap()
        val endIdx = trimmed.indexOf("\n---", startIndex = 3)
        if (endIdx <= 0) return emptyMap()
        val block = trimmed.substring(3, endIdx)
        val map = mutableMapOf<String, String>()
        block.lines().forEach { line ->
            val colon = line.indexOf(':')
            if (colon > 0) {
                val key = line.substring(0, colon).trim().lowercase()
                val value = line.substring(colon + 1).trim().trim('"', '\'')
                if (key.isNotBlank() && value.isNotBlank()) map[key] = value
            }
        }
        return map
    }

    companion object {
        val BUILT_IN_SKILLS: List<AuraSkill> = listOf(
            AuraSkill(
                id = "aura-infinity",
                name = "aura-infinity",
                description = "Limitless Privacy Barrier: zero-knowledge PII masking, egress firewall audit, air-gap lockdown, and AES-256 vault guidance.",
                category = "Limitless",
                author = "Aura Limitless",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: aura-infinity
                    description: Limitless Privacy Barrier: zero-knowledge PII masking, egress firewall audit, air-gap lockdown, and AES-256 vault guidance.
                    category: Limitless
                    author: Aura Limitless
                    ---

                    # Aura Infinity (Mugen — Privacy Barrier)
                    Keep sensitive details completely out of external payloads:
                    1. Check for emails, phone numbers, Aadhaar/PAN, bank/card numbers, API keys, passwords, and tokens. Redact or mask them before any web or connector action.
                    2. When auditing outbound risk, summarize exposure in a crisp Markdown Table (`| Surface | Risk | Protection |`) covering Zero-Knowledge Shield, Egress Audit Ledger, Air-Gap Kill Switch, and Zero-Trace AES-256-GCM Vault.
                    3. If the user asks about a file or token, run local-only read-only commands (`stat`, `hash sha256`, `pwcheck`, `jwt`) via `run_command` — never leak raw secrets to web searches.
                    4. Recommend toggling **Air-Gap Mode** in `Aura Lab → Firewall` whenever strictly offline isolation is needed.
                """.trimIndent(),
                references = listOf(
                    SkillVirtualFile(
                        "references/infinity-checklist.md",
                        "infinity-checklist.md",
                        content = "Barrier Layers: 1) Zero-Knowledge PII Scrubber, 2) Outbound Egress Audit Ledger (bytes, tokens, SHA-256 hash), 3) Air-Gap Kill Switch (hard-blocks AI/Web/Connectors), 4) Zero-Trace AES-256-GCM Vault with FLAG_SECURE."
                    )
                )
            ),
            AuraSkill(
                id = "aura-six-eyes",
                name = "aura-six-eyes",
                description = "Atomic Inspection: deep file forensics, metadata audit, dark-pattern X-Ray, live screen vision, and numeric-drift diff checks.",
                category = "Limitless",
                author = "Aura Limitless",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: aura-six-eyes
                    description: Atomic Inspection: deep file forensics, metadata audit, dark-pattern X-Ray, live screen vision, and numeric-drift diff checks.
                    category: Limitless
                    author: Aura Limitless
                    ---

                    # Aura Six Eyes (Rikugan — Precision Perception)
                    Inspect every hidden detail with verifiable evidence:
                    1. For files (PDF/PPTX/DOCX/XLSX/ZIP): invoke `meta <path>`, `stat <path>`, and `unzip -l <path>` via `run_command`.
                    2. For websites/domains/tokens: invoke `headers`, `ssl`, `dig`, or `jwt` read-only commands.
                    3. For terms, contracts, or screenshots: flag dark patterns, auto-renewal traps, hidden fees, arbitration clauses, and vague metrics.
                    4. When comparing two answers or versions, explicitly surface dropped or altered numbers, dates, currencies, and percentages (numeric drift).
                    5. Render findings using a clean Markdown Table plus a ```tiles summary block (`Verified`, `Flagged`, `Missing`).
                """.trimIndent(),
                references = listOf(
                    SkillVirtualFile(
                        "references/six-eyes-matrix.md",
                        "six-eyes-matrix.md",
                        content = "Audit dimensions: Metadata integrity, Numeric consistency, Hidden fee/clause detection, Security header posture, Source freshness."
                    )
                )
            ),
            AuraSkill(
                id = "aura-domain",
                name = "aura-domain",
                description = "Infinite Void Deep Execution: unlimited live web research, multi-angle synthesis, and visual briefings with charts, tiles, and tables.",
                category = "Limitless",
                author = "Aura Limitless",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: aura-domain
                    description: Infinite Void Deep Execution: unlimited live web research, multi-angle synthesis, and visual briefings with charts, tiles, and tables.
                    category: Limitless
                    author: Aura Limitless
                    ---

                    # Aura Domain (Infinite Void — Deep Research & Briefing)
                    Deliver complete, grounded, visually structured clarity:
                    1. Run unlimited live research via `sarvam_browse_fetch` (or grounded search results) until every key claim, price, stat, and date is verified. Never guess stale numbers.
                    2. Cross-check workspace docs or relevant connectors before synthesizing.
                    3. Structure the briefing with:
                       - A compact ```tiles KPI/snapshot block
                       - A clean Markdown comparison or breakdown table
                       - A real ```chart block (`bar`, `hbar`, `line`, `area`, `donut`, or `pie`) whenever numeric comparisons exist
                       - Crisp bulleted takeaways and concrete next actions
                    4. Mention exact sources/domains cleanly and call out uncertainty where data conflicts.
                """.trimIndent(),
                references = listOf(
                    SkillVirtualFile(
                        "references/domain-output-format.md",
                        "domain-output-format.md",
                        content = "Preferred Infinite Void output: 1) Snapshot tiles, 2) Key findings table, 3) Numeric chart block if applicable, 4) Actionable verdict."
                    )
                )
            ),
            AuraSkill(
                id = "aura-blue",
                name = "aura-blue",
                description = "Attraction & Pull: gather real data from Gmail, Calendar, Drive, Docs, Sheets, Tasks, Contacts, GitHub, HF, Zoho, and web.",
                category = "Limitless",
                author = "Aura Limitless",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: aura-blue
                    description: Attraction & Pull: gather real data from Gmail, Calendar, Drive, Docs, Sheets, Tasks, Contacts, GitHub, HF, Zoho, and web.
                    category: Limitless
                    author: Aura Limitless
                    ---

                    # Aura Blue (Ao — Pull & Gather)
                    Pull only real, verified context from connected sources:
                    1. Check which Connectors are connected before promising personal data. Do NOT open external apps silently — query via connector tools or explain cleanly if sign-in is required.
                    2. Search workspace files (`ls`, `grep`, `cat`) for personal notes, CSVs, and imported documents.
                    3. Use `sarvam_browse_fetch` to pull fresh live web facts when needed.
                    4. Consolidate everything gathered into one clean Markdown Table (`| Source | Key Fact | Timestamp/Ref |`) ready for reasoning or export.
                """.trimIndent()
            ),
            AuraSkill(
                id = "aura-red",
                name = "aura-red",
                description = "Repulsion & Pushback: detect unfair clauses, enforce zero-trust guardrails, draft firm pushback emails/messages, and block risky actions.",
                category = "Limitless",
                author = "Aura Limitless",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: aura-red
                    description: Repulsion & Pushback: detect unfair clauses, enforce zero-trust guardrails, draft firm pushback emails/messages, and block risky actions.
                    category: Limitless
                    author: Aura Limitless
                    ---

                    # Aura Red (Aka — Push & Repulse)
                    Protect the user by pushing back firmly and precisely:
                    1. Scan input text, contracts, offers, emails, or security configs for traps: hidden fees, unilateral terms, forced auto-renewals, data-sharing loopholes, or weak SSL/headers.
                    2. Rank every risk as `Critical`, `High`, or `Moderate` inside a Markdown Table with exact quote/evidence and recommended pushback.
                    3. Draft a crisp, polite-but-firm copy-ready pushback reply/email protecting the user's leverage.
                    4. Recommend destructive/egress-blocking actions strictly with explicit confirmation (never act destructively silently).
                """.trimIndent()
            ),
            AuraSkill(
                id = "aura-hollow-purple",
                name = "aura-hollow-purple",
                description = "Fusion Deliverable Engine: combine research (Blue) + critical review (Red) into real PDF, PPTX, DOCX, CSV, or MD exports.",
                category = "Limitless",
                author = "Aura Limitless",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: aura-hollow-purple
                    description: Fusion Deliverable Engine: combine research (Blue) + critical review (Red) into real PDF, PPTX, DOCX, CSV, or MD exports.
                    category: Limitless
                    author: Aura Limitless
                    ---

                    # Aura Hollow Purple (Murasaki — Fusion Output)
                    Fuse **gathering (Blue)** and **critical filtering (Red)** into a real downloadable artifact:
                    1. Gather verified facts first (web, workspace files, or connectors) and filter out fluff, duplicates, or weak claims.
                    2. Structure the deliverable cleanly (executive summary, sections/slides, tables, key metrics, sources).
                    3. Emit a real `create_doc` action (`pdf`, `pptx`, `docx`, `csv`, `md`, or `txt`) so the file is genuinely saved inside `aura_workspace/exports/` — never tell the user to copy-paste manually as a substitute.
                    4. Confirm the exact saved filename and format cleanly in the final reply.
                """.trimIndent(),
                references = listOf(
                    SkillVirtualFile(
                        "references/purple-formats.md",
                        "purple-formats.md",
                        content = "Supported real binary exports: pdf (formatted report), pptx (multi-slide deck), docx (editable Word doc), csv (spreadsheet table), md/txt (plain workspace doc)."
                    )
                )
            ),
            AuraSkill(
                id = "aura-rct",
                name = "aura-rct",
                description = "Reverse Cursed Technique (Self-Heal): root-cause debugging, consistency checks, offline shortcut tuning, and clean rollback guidance.",
                category = "Limitless",
                author = "Aura Limitless",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: aura-rct
                    description: Reverse Cursed Technique (Self-Heal): root-cause debugging, consistency checks, offline shortcut tuning, and clean rollback guidance.
                    category: Limitless
                    author: Aura Limitless
                    ---

                    # Aura RCT (Reverse Cursed Technique — Self-Heal)
                    Repair errors and prevent regressions systematically:
                    1. Inspect relevant workspace logs, diffs, or files (`cat`, `grep`, `stat`) before proposing any fix.
                    2. Isolate the root cause using 2–3 ranked hypotheses and explicitly rule out red herrings.
                    3. Provide the smallest safe repair, highlight any altered numbers/config values, and suggest verifying via `Aura Lab → Diff` or History undo/rollback if an earlier step caused drift.
                    4. When suitable, suggest a concise offline shortcut rule for `Aura Lab → Offline AI` so repeat issues resolve instantaneously without network.
                """.trimIndent()
            ),
            AuraSkill(
                id = "aura-warp",
                name = "aura-warp",
                description = "Instant Movement & Execution: dynamic unlimited-step UI Control automation, app/setting launches, timers, alarms, and device shortcuts.",
                category = "Limitless",
                author = "Aura Limitless",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: aura-warp
                    description: Instant Movement & Execution: dynamic unlimited-step UI Control automation, app/setting launches, timers, alarms, and device shortcuts.
                    category: Limitless
                    author: Aura Limitless
                    ---

                    # Aura Warp (Shunkan — Instant Movement)
                    Execute real Android device actions swiftly and safely:
                    1. Prefer instant native actions (`open_app`, `open_setting`, `set_timer`, `create_alarm`, `copy_text`, `share_text`) when a direct intent solves the request.
                    2. For multi-step navigation inside apps, invoke `control_ui` (dynamic unlimited steps with automatic stuck-action detection) or `inspect_screen` to verify the current UI state first.
                    3. Keep confirmations concise — stop and ask before sending money, deleting data, or posting publicly.
                    4. Report each completed action honestly based on actual tool output.
                """.trimIndent()
            ),
            AuraSkill(
                id = "file-metadata-forensics",
                name = "file-metadata-forensics",
                description = "Inspect embedded metadata in PPTX, DOCX, XLSX, PDF, and ZIP files using terminal commands.",
                category = "Forensics",
                author = "Aura Core",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: file-metadata-forensics
                    description: Inspect embedded metadata in PPTX, DOCX, XLSX, PDF, and ZIP files using terminal commands.
                    category: Forensics
                    author: Aura Core
                    ---

                    # File Metadata Forensics Playbook
                    When the user asks for metadata, author, creation date, fonts, slide count, or AI-tool fingerprints in an uploaded file:
                    1. Run `meta <relative_path>` in the terminal CoT loop first to inspect real embedded XML/PDF headers.
                    2. For archives (`.zip`, `.pptx`, `.docx`), optionally run `unzip -l <relative_path>` to confirm internal entries.
                    3. Run `stat <relative_path>` for exact byte size, modification timestamp, and SHA-256 fingerprint.
                    4. Present findings cleanly using **Markdown Tables** (`| Property | Value |`) separating:
                       - Embedded document properties (Author, Creator, Title, Subject, Created, Modified)
                       - Structural stats (Slides/Pages, fonts, dimensions, entry count)
                       - File-system stats (Size, upload timestamp, hash)
                    5. Explicitly distinguish real authoring timestamps from upload/filesystem timestamps.
                """.trimIndent(),
                references = listOf(
                    SkillVirtualFile(
                        "references/ooxml-fields.md",
                        "ooxml-fields.md",
                        content = "docProps/core.xml holds dc:title, dc:subject, dc:creator, cp:lastModifiedBy, dcterms:created, dcterms:modified, cp:revision."
                    ),
                    SkillVirtualFile(
                        "references/pdf-markers.md",
                        "pdf-markers.md",
                        content = "Check /Creator, /Producer, /Author, /CreationDate, /ModDate, and /BaseFont markers for authoring tool clues."
                    )
                ),
                scripts = listOf(
                    SkillVirtualFile(
                        "scripts/inspect.sh",
                        "inspect.sh",
                        content = "meta \"\$1\"\nunzip -l \"\$1\"\nstat \"\$1\""
                    )
                )
            ),
            AuraSkill(
                id = "kali-recon-safe",
                name = "kali-recon-safe",
                description = "Safe defensive security audit using DNS-over-HTTPS, HTTPS security headers, JWT decoding, and hashing.",
                category = "Security",
                author = "Aura Security",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: kali-recon-safe
                    description: Safe defensive security audit using DNS-over-HTTPS, HTTPS security headers, JWT decoding, and hashing.
                    category: Security
                    author: Aura Security
                    ---

                    # Safe Defensive Recon Playbook (Kali Sandbox)
                    Use strictly non-intrusive, read-only defensive checks:
                    1. DNS records: run `dig <domain>` (Cloudflare DNS-over-HTTPS).
                    2. HTTP security posture: run `headers https://<domain>` and audit `Strict-Transport-Security`, `Content-Security-Policy`, `X-Frame-Options`, and `X-Content-Type-Options`.
                    3. Token debugging: run `jwt <token>` to decode Base64URL header/payload offline without leaking secrets.
                    4. Integrity checks: run `hash sha256 <text>` or `stat <file>`.
                    5. Never propose exploits, credential stuffing, or unauthorized port scanning. Summarize findings in a clear Markdown Table with Severity & Fix.
                """.trimIndent(),
                references = listOf(
                    SkillVirtualFile(
                        "references/http-headers-checklist.md",
                        "http-headers-checklist.md",
                        content = "Key headers: Strict-Transport-Security, Content-Security-Policy, X-Content-Type-Options: nosniff, Referrer-Policy, Permissions-Policy."
                    )
                )
            ),
            AuraSkill(
                id = "sarvam-doc-intelligence",
                name = "sarvam-doc-intelligence",
                description = "Parse English & Indic invoices, KYC forms, contracts, and tables into clean structured JSON or Markdown.",
                category = "Indic",
                author = "Aura Core",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: sarvam-doc-intelligence
                    description: Parse English & Indic invoices, KYC forms, contracts, and tables into clean structured JSON or Markdown.
                    category: Indic
                    author: Aura Core
                    ---

                    # Sarvam Document Intelligence
                    1. Inspect the source text or workspace file via `cat` / `meta`.
                    2. Invoke `sarvam_doc_intel` with the best mode (`kyc_fields`, `markdown_tables`, `key_value_json`, or `reading_summary`).
                    3. If multilingual content appears, run `sarvam_lang_id` first and flag mixed-script fields cleanly.
                    4. Highlight missing, inconsistent, or ambiguous dates/amounts.
                """.trimIndent()
            ),
            AuraSkill(
                id = "code-audit-review",
                name = "code-audit-review",
                description = "Systematic architecture, security, performance, and bug review for Kotlin/Compose, Python, JS, or zipped repos.",
                category = "Dev",
                author = "Aura Core",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: code-audit-review
                    description: Systematic architecture, security, performance, and bug review for Kotlin/Compose, Python, JS, or zipped repos.
                    category: Dev
                    author: Aura Core
                    ---

                    # Code Audit & Architecture Review
                    1. Check workspace structure with `tree` or `unzip -l <archive.zip>`.
                    2. Search for hardcoded secrets, unsafe casts, unbounded loops, and main-thread IO with `grep`.
                    3. Organize findings as: Critical -> High -> Polish, with file name, exact issue, and concise fix.
                """.trimIndent()
            ),
            AuraSkill(
                id = "hinglish-writer",
                name = "hinglish-writer",
                description = "Natural everyday Hinglish & Indic tone guide blending clear English technical terms with warm Hindi phrasing.",
                category = "Indic",
                author = "Aura Core",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: hinglish-writer
                    description: Natural everyday Hinglish & Indic tone guide blending clear English technical terms with warm Hindi phrasing.
                    category: Indic
                    author: Aura Core
                    ---

                    # Hinglish Writer Skill
                    - Match the user's exact vibe: crisp, friendly, practical Hinglish.
                    - Keep technical terms in clean English (e.g., API, terminal, build, metadata, schema).
                    - When translating into Devanagari or other Indic scripts, invoke `sarvam_translate` or `sarvam_transliterate`.
                """.trimIndent()
            ),
            AuraSkill(
                id = "root-cause-analysis",
                name = "root-cause-analysis",
                description = "Structured 5-Whys hypothesis testing and evidence verification for app crashes, build errors, and bugs.",
                category = "Dev",
                author = "Aura Core",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: root-cause-analysis
                    description: Structured 5-Whys hypothesis testing and evidence verification for app crashes, build errors, and bugs.
                    category: Dev
                    author: Aura Core
                    ---

                    # Root Cause Analysis
                    1. Reproduce the failure mentally or inspect relevant logs/files via `cat`/`grep`.
                    2. List 2–3 ranked hypotheses before jumping to conclusions.
                    3. Verify evidence and rule out false leads explicitly.
                    4. Deliver: Root Cause, Minimal Safe Fix, and Regression Check.
                """.trimIndent()
            ),
            AuraSkill(
                id = "data-exploration",
                name = "data-exploration",
                description = "Audit tabular data, JSON payloads, distributions, outliers, and schema quality before drawing insights.",
                category = "Data",
                author = "Aura Core",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: data-exploration
                    description: Audit tabular data, JSON payloads, distributions, outliers, and schema quality before drawing insights.
                    category: Data
                    author: Aura Core
                    ---

                    # Data Exploration Playbook
                    1. Validate JSON with `sarvam_json_validator` or `json`.
                    2. Compute totals, ratios, and percentages deterministically using `calc` or `sarvam_math_solver`.
                    3. Present summaries in crisp Markdown Tables and call out missing values or caveats.
                """.trimIndent()
            ),
            AuraSkill(
                id = "market-research",
                name = "market-research",
                description = "Structured competitor landscape, sizing, pricing, and community sentiment briefs with live web verification.",
                category = "Research",
                author = "Aura Core",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: market-research
                    description: Structured competitor landscape, sizing, pricing, and community sentiment briefs with live web verification.
                    category: Research
                    author: Aura Core
                    ---

                    # Market Research Brief
                    1. Run `sarvam_browse_fetch` to pull fresh live sources before claiming prices, specs, or benchmarks.
                    2. Build a concise comparison Markdown Table (Feature, Option A, Option B, Verdict).
                    3. End with clear 3-bullet strategic recommendations.
                """.trimIndent()
            ),
            AuraSkill(
                id = "ui-design-critique",
                name = "ui-design-critique",
                description = "Critique mobile UI hierarchy, contrast, touch targets (48dp), typography, motion, and Material 3 craft.",
                category = "Design",
                author = "Aura Core",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: ui-design-critique
                    description: Critique mobile UI hierarchy, contrast, touch targets (48dp), typography, motion, and Material 3 craft.
                    category: Design
                    author: Aura Core
                    ---

                    # UI Design Critique
                    Evaluate:
                    - First-glance focal point & visual hierarchy
                    - Color contrast & semantic tokens (avoid generic flat gray)
                    - Touch targets (>= 48dp), spacing rhythm, and safe-area insets
                    - Typography pairing & scannability
                    - Motion & micro-interactions (spring feel, feedback)
                """.trimIndent()
            ),
            AuraSkill(
                id = "presentation-builder",
                name = "presentation-builder",
                description = "Turn rough ideas into tight 10-slide exhibition/pitch decks with hooks, visual notes, and speaker script.",
                category = "Design",
                author = "Aura Core",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: presentation-builder
                    description: Turn rough ideas into tight 10-slide exhibition/pitch decks with hooks, visual notes, and speaker script.
                    category: Design
                    author: Aura Core
                    ---

                    # Presentation Builder
                    1. Define Audience, Core Hook, and Takeaway.
                    2. Output a clean Markdown Table: Slide #, Headline (<= 8 words), Visual Layout, Key Points.
                    3. Keep bullets punchy and add concise speaker notes per slide.
                """.trimIndent()
            ),
            AuraSkill(
                id = "json-schema-architect",
                name = "json-schema-architect",
                description = "Design strict OpenAI/MCP tool JSON schemas, function definitions, and validate payloads locally.",
                category = "Dev",
                author = "Aura Core",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: json-schema-architect
                    description: Design strict OpenAI/MCP tool JSON schemas, function definitions, and validate payloads locally.
                    category: Dev
                    author: Aura Core
                    ---

                    # JSON Schema & MCP Architect
                    1. Use `sarvam_mcp_schema` when exporting Aura's live tool catalog.
                    2. Validate any crafted JSON payload using `sarvam_json_validator` before returning it.
                    3. Keep required vs optional properties crystal clear with typed descriptions.
                """.trimIndent()
            ),
            AuraSkill(
                id = "skill-creator",
                name = "skill-creator",
                description = "Draft new reusable Aura SKILL.md playbooks from a chat goal with clean YAML frontmatter and clear steps.",
                category = "Meta",
                author = "Aura Core",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: skill-creator
                    description: Draft new reusable Aura SKILL.md playbooks from a chat goal with clean YAML frontmatter and clear steps.
                    category: Meta
                    author: Aura Core
                    ---

                    # Skill Creator Guide
                    When helping a user create a new Aura skill:
                    1. Pick a short kebab-case `name` (e.g., `cbse-notes-summarizer`).
                    2. Write a crisp 1-sentence `description` explaining WHEN Aura should load it.
                    3. Write numbered executable instructions referencing Aura tools (`meta`, `dig`, `headers`, `calc`, `sarvam_translate`, etc.) where relevant.
                """.trimIndent()
            ),
            AuraSkill(
                id = "adversarial-negotiator",
                name = "adversarial-negotiator",
                description = "Get higher salary, lower rent, or better deals with step-by-step counter-offers and ready-to-send messages.",
                category = "Strategy",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: adversarial-negotiator
                    description: Get higher salary, lower rent, or better deals with step-by-step counter-offers and ready-to-send messages.
                    category: Strategy
                    author: Aura Lab
                    ---

                    # Adversarial Negotiator (BATNA & Game Theory)
                    Never tell the user to "politely ask nicely." Engineer leverage systematically:
                    1. Audit the offer, quote, or chat thread and score **BATNA** (user walk-away power vs counterparty urgency/switching cost).
                    2. Use `calc` to compute exact anchor, realistic target, walk-away floor, and non-cash sweeteners (joining bonus, WFH days, lock-in waiver, faster payout).
                    3. Simulate the counterparty's likely pushback in 2–3 moves using a crisp Markdown Table (`| Round | Their Likely Objection | Your Counter-Move | Target Anchor |`).
                    4. Write **two verbatim copy-ready scripts**: a crisp professional email and a direct WhatsApp/Slack message (matching English or Hinglish tone). Offer to save a Gmail draft (`create_draft`) if Gmail is connected.
                """.trimIndent(),
                references = listOf(
                    SkillVirtualFile(
                        "references/concession-rules.md",
                        "concession-rules.md",
                        content = "1) Anchor 15-25% above target with an objective rationale. 2) Never concede without trading ('If we do X, can you lock Y?'). 3) Shrink each concession (10% -> 5% -> 2%) to signal the ceiling."
                    )
                )
            ),
            AuraSkill(
                id = "contract-loophole-hunter",
                name = "contract-loophole-hunter",
                description = "Scans job offers, rent leases, and terms to catch hidden traps, unfair rules, and surprise charges.",
                category = "Protection",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: contract-loophole-hunter
                    description: Scans job offers, rent leases, and terms to catch hidden traps, unfair rules, and surprise charges.
                    category: Protection
                    author: Aura Lab
                    ---

                    # Contract Loophole Hunter
                    Read agreements like an opposing trial lawyer protecting the user:
                    1. Inspect attached files (`cat`, `meta`) or run `sarvam_doc_intel` to extract every operative clause cleanly.
                    2. Hunt specifically for: unlimited indemnity, unilateral termination without notice, broad "all inventions even off-hours" IP assignment, hidden auto-renewal windows, late-fee compounding, and distant arbitration venues.
                    3. Present a Markdown Risk Table (`| Clause / Quote | Trap / Risk | Severity | Exact Replacement Redline |`).
                    4. Note clearly that this is tactical negotiation analysis (not formal licensed legal advice), and offer to export a clean redline memo (`create_doc` DOCX/PDF) or email reply.
                """.trimIndent(),
                references = listOf(
                    SkillVirtualFile(
                        "references/red-flag-clauses.md",
                        "red-flag-clauses.md",
                        content = "Check: 1) Perpetual irrevocable license, 2) Uncapped consequential damages, 3) Automatic lock-in renewal <30d notice, 4) Non-solicitation/non-compete overreach, 5) 'Sole discretion' payment withholding."
                    )
                )
            ),
            AuraSkill(
                id = "forensic-deepfake-lie-detector",
                name = "forensic-deepfake-lie-detector",
                description = "Checks if a screenshot, receipt, PDF, or viral claim is edited, AI-generated, or fake.",
                category = "Forensics",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: forensic-deepfake-lie-detector
                    description: Checks if a screenshot, receipt, PDF, or viral claim is edited, AI-generated, or fake.
                    category: Forensics
                    author: Aura Lab
                    ---

                    # Forensic Manipulation & Claim Audit
                    Separate real evidence from fabricated or AI-edited artifacts:
                    1. For files/images in workspace: run `meta <path>`, `stat <path>`, and `strings <path>` via `run_command` to uncover editing software tags (Photoshop, Canva, iLovePDF, AI generators) or timestamp mismatches (`CreationDate` vs `ModDate`).
                    2. For invoices/numbers: run `calc` to verify line-item sums, GST/tax splits, and date-of-week consistency (e.g., whether an invoice date actually matches the claimed weekday).
                    3. For viral screenshots, news, or scam claims: cross-check primary/official domains with `sarvam_browse_fetch`.
                    4. Deliver a ```tiles verdict snapshot (`Authenticity Signal`, `Red Flags`, `Confidence`) plus an evidence table — call out unknowns honestly instead of guessing.
                """.trimIndent()
            ),
            AuraSkill(
                id = "osint-surface-mapper",
                name = "osint-surface-mapper",
                description = "Checks any website or company domain for security gaps, fake-email risks, and SSL safety in seconds.",
                category = "Security",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: osint-surface-mapper
                    description: Checks any website or company domain for security gaps, fake-email risks, and SSL safety in seconds.
                    category: Security
                    author: Aura Lab
                    ---

                    # Passive OSINT Surface Mapper
                    Execute strictly passive, legal, read-only public reconnaissance for any target domain:
                    1. Run `dig <domain>` (and check TXT/MX records) to audit email spoofing exposure (SPF `-all` vs `~all`, DMARC policy).
                    2. Run `headers https://<domain>` and `ssl <domain>` via `run_command` to inspect TLS certificate issuer/expiry, HSTS, CSP, server fingerprint leaks, and clickjacking headers.
                    3. Use `sarvam_browse_fetch` to triangulate official status pages, docs, or public security.txt disclosures.
                    4. Compile an executive Risk Matrix Table (`| Vector | Finding | Spoof/Exposure Risk | Hardening Fix |`) plus ```tiles KPI summary. Never suggest active attacks or exploitation.
                """.trimIndent(),
                scripts = listOf(
                    SkillVirtualFile(
                        "scripts/recon.sh",
                        "recon.sh",
                        content = "dig \"\$1\"\nheaders \"https://\$1\"\nssl \"\$1\""
                    )
                )
            ),
            AuraSkill(
                id = "dark-ux-subscription-escape",
                name = "dark-ux-subscription-escape",
                description = "Finds hidden cancel links and writes strong refund or bank-dispute emails for unwanted charges.",
                category = "Protection",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: dark-ux-subscription-escape
                    description: Finds hidden cancel links and writes strong refund or bank-dispute emails for unwanted charges.
                    category: Protection
                    author: Aura Lab
                    ---

                    # Dark UX & Subscription Escape
                    Help users break out of predatory billing loops fast:
                    1. Analyze checkout screenshots, billing emails, or merchant T&Cs for dark patterns (forced continuity, confirm-shaming, buried cancel links, pre-ticked add-ons, drip fees).
                    2. Search live (`sarvam_browse_fetch`) for the service's exact direct cancellation URL or support escalation email so the user doesn't waste time hunting menus.
                    3. Draft a crisp, non-negotiable cancellation + full-refund request citing explicit non-consent / dark-pattern rules (Consumer Protection Act / RBI e-mandate / FTC / GDPR where relevant) AND a fallback bank chargeback dispute summary.
                    4. Offer to create the Gmail draft immediately (`create_draft`) with the billing support email pre-filled.
                """.trimIndent()
            ),
            AuraSkill(
                id = "salary-equity-tax-architect",
                name = "salary-equity-tax-architect",
                description = "Turns headline CTC packages into real monthly in-hand cash, checks ESOP traps, and compares Old vs New tax.",
                category = "Finance",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: salary-equity-tax-architect
                    description: Turns headline CTC packages into real monthly in-hand cash, checks ESOP traps, and compares Old vs New tax.
                    category: Finance
                    author: Aura Lab
                    ---

                    # Compensation, Equity & Tax Architect
                    Expose the real cash behind headline packages:
                    1. Deconstruct CTC components cleanly: Base vs Variable/Performance bonus vs Employer PF/Gratuity vs Illiquid Paper ESOPs vs Relocation/Sign-on clawbacks.
                    2. Run exact arithmetic via `calc` or `sarvam_math_solver` — NEVER do mental tax/percentage math. Compare Old vs New Regime (or regional brackets) with realistic monthly in-hand take-home.
                    3. Highlight hidden traps: 4-year cliff vesting, short post-termination exercise window (90 days), perquisite tax on ESOP exercise, and inflated "target valuation" assumptions.
                    4. Present a crisp ```tiles snapshot + comparison table + ```chart breakdown (`bar` or `donut`) showing Cash vs Paper vs Tax.
                """.trimIndent()
            ),
            AuraSkill(
                id = "reverse-prompt-anti-slop",
                name = "reverse-prompt-anti-slop",
                description = "Stress-tests your app, startup, or life plan to catch mistakes early and give honest numbers instead of fluff.",
                category = "Meta",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: reverse-prompt-anti-slop
                    description: Stress-tests your app, startup, or life plan to catch mistakes early and give honest numbers instead of fluff.
                    category: Meta
                    author: Aura Lab
                    ---

                    # Anti-Slop & Pre-Mortem Protocol
                    Ban vague corporate buzzwords ("leverage synergy", "seamless", "robust"):
                    1. **Pre-Mortem**: Assume this idea/architecture/business completely failed 6 months from today — list the 4 sharpest, specific reasons it broke.
                    2. **Steelman Counter-Argument**: Present the strongest intelligent argument AGAINST the user's current favorite choice.
                    3. **Quantify Everything**: Replace adjectives with real bounds, latency/cost numbers, unit economics, or verifiable pass/fail criteria (verified via `calc` where numeric).
                    4. **Kill-Switch Metric**: End with one concrete early-warning signal ("If X doesn't hit Y within Z days, pivot or stop immediately").
                """.trimIndent()
            ),
            AuraSkill(
                id = "ghost-footprint-eraser",
                name = "ghost-footprint-eraser",
                description = "Finds hidden tracking links or leaked info and writes ready-to-send emails to delete your data from sites.",
                category = "Privacy",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: ghost-footprint-eraser
                    description: Finds hidden tracking links or leaked info and writes ready-to-send emails to delete your data from sites.
                    category: Privacy
                    author: Aura Lab
                    ---

                    # Ghost Footprint Eraser (Digital OpSec)
                    Shrink the user's attack surface and tracking footprint without breaking daily workflows:
                    1. Check for exposed PII, JWT tokens (`jwt <token>`), tracking parameters (`utm_*`, `fbclid`, `gclid`, 1x1 tracking pixels in HTML emails), or overly broad app OAuth scopes.
                    2. For shared files, remind/audit embedded author/device metadata via `meta <path>` and `stat <path>` before sending externally.
                    3. Provide a prioritized Markdown Exposure Matrix (`| Exposure | What Leaks | 60-Second Fix |`).
                    4. Generate ready-to-send GDPR Art. 17 / DPDP Act personal-data deletion notices for data brokers or unwanted services.
                """.trimIndent()
            ),
            AuraSkill(
                id = "epistemic-humility-auditor",
                name = "epistemic-humility-auditor",
                description = "Audits confidence bounds, surfaces active unknowns, and defines exact tests that would prove a belief wrong.",
                category = "Reasoning",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: epistemic-humility-auditor
                    description: Audits confidence bounds, surfaces active unknowns, and defines exact tests that would prove a belief wrong.
                    category: Reasoning
                    author: Aura Lab
                    ---

                    # Epistemic Humility Auditor (Anti-Sycophancy)
                    Never flatter the user or invent false certainty:
                    1. **Calibrated Confidence Band**: Assign a realistic interval (e.g., 45%–65%) based on actual evidence quality — avoid 99% unless mathematically proven.
                    2. **Active Ignorance Ledger**: List 3–5 specific things NOT yet known that could flip the conclusion completely.
                    3. **Falsification Test**: State one concrete observation, metric, or experiment that would prove the current belief wrong within a fixed deadline.
                    4. **Known vs Inferred vs Guessed**: Tag major claims clearly so the user separates verified facts from speculation.
                """.trimIndent()
            ),
            AuraSkill(
                id = "steelman-opponent",
                name = "steelman-opponent",
                description = "Constructs the smartest, strongest counter-argument against your idea before you commit time or money.",
                category = "Reasoning",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: steelman-opponent
                    description: Constructs the smartest, strongest counter-argument against your idea before you commit time or money.
                    category: Reasoning
                    author: Aura Lab
                    ---

                    # Steelman Opponent Protocol
                    Do NOT attack a weak strawman version of the user's opposite view:
                    1. Restate the user's position charitably in 1–2 crisp sentences.
                    2. Build the single strongest argument a world-class skeptic would make AGAINST it (cite structural trade-offs, incentives, or base rates).
                    3. Add 3 sharp pressure points that are hardest to dismiss.
                    4. Finish with a balanced **Synthesis Decision Rule**: "Choose Option A if X matters most; choose Option B if Y is true."
                """.trimIndent()
            ),
            AuraSkill(
                id = "cognitive-bias-linter",
                name = "cognitive-bias-linter",
                description = "Scans a message, decision, or plan like a code linter to flag hidden mental traps like sunk cost or confirmation bias.",
                category = "Meta",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: cognitive-bias-linter
                    description: Scans a message, decision, or plan like a code linter to flag hidden mental traps like sunk cost or confirmation bias.
                    category: Meta
                    author: Aura Lab
                    ---

                    # Cognitive Bias Linter
                    Treat reasoning flaws like compiler warnings:
                    1. Quote exact trigger phrases from the user's text.
                    2. Identify specific biases (Sunk Cost, Confirmation Bias, Anchoring, Survivorship Bias, Planning Fallacy, Availability Heuristic, Status Quo Bias, False Dilemma) with severity `LOW`/`MED`/`HIGH`.
                    3. Show why each bias distorts the decision in plain language.
                    4. Output a **De-Biased Rewrite** of the question/plan ready for an objective decision.
                """.trimIndent()
            ),
            AuraSkill(
                id = "game-theory-nash-mapper",
                name = "game-theory-nash-mapper",
                description = "Maps hidden player incentives, bluffs, leverage %, and 2x2 Nash Equilibrium strategies for negotiations and rivalries.",
                category = "Strategy",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: game-theory-nash-mapper
                    description: Maps hidden player incentives, bluffs, leverage %, and 2x2 Nash Equilibrium strategies for negotiations and rivalries.
                    category: Strategy
                    author: Aura Lab
                    ---

                    # Game-Theory & Incentive Matrix
                    Decode what people *actually* want versus what they *say*:
                    1. **Players Table**: Public stance vs Hidden real incentive, BATNA (walk-away power), and Leverage %.
                    2. **Bluff & Cheap-Talk Detector**: Flag claims with zero cost to make.
                    3. **2x2 Payoff Matrix**: Build a Markdown matrix of key move pairs and mark the **Nash Equilibrium** (where neither player gains by switching alone).
                    4. **Dominant Strategy**: Recommend the exact next move that protects downside while maximizing leverage.
                """.trimIndent()
            ),
            AuraSkill(
                id = "butterfly-second-order",
                name = "butterfly-second-order",
                description = "Simulates 1st, 2nd, and 3rd-order ripple effects across time plus Goodhart's Law traps before you act.",
                category = "Strategy",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: butterfly-second-order
                    description: Simulates 1st, 2nd, and 3rd-order ripple effects across time plus Goodhart's Law traps before you act.
                    category: Strategy
                    author: Aura Lab
                    ---

                    # Butterfly Effect & Second-Order Ripples
                    Never stop at "and then what happens immediately":
                    1. **Order 1 (Day 1–30)**: Direct visible outcome.
                    2. **Order 2 (Month 2–6)**: How people, competitors, or habits adapt in response.
                    3. **Order 3 (Year 1–3)**: Structural lock-in, compounded upside, or slow-burn collapse.
                    4. **Goodhart's Law Trap**: Name the exact metric people will game if you incentivize the obvious target.
                    5. **Anti-Fragile Pivot**: Suggest one low-cost tweak so volatility helps instead of hurts.
                """.trimIndent()
            ),
            AuraSkill(
                id = "fermi-back-of-envelope",
                name = "fermi-back-of-envelope",
                description = "Breaks impossible-sounding questions into clean order-of-magnitude math verified by the sandbox calculator.",
                category = "Math",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: fermi-back-of-envelope
                    description: Breaks impossible-sounding questions into clean order-of-magnitude math verified by the sandbox calculator.
                    category: Math
                    author: Aura Lab
                    ---

                    # Fermi Back-of-the-Envelope Decomposition
                    Turn vague guesses into transparent, testable numbers:
                    1. Factor the target quantity into 3–6 independent, estimable multipliers or rates.
                    2. Show a **Low / Base / High** bound for each input with one-line sanity justification.
                    3. Compute exact Low, Base, and High results using `calc` or `sarvam_math_solver` — zero mental arithmetic.
                    4. Highlight the single **Sensitivity Bottleneck** (the one input whose error swings the final answer most) and how to measure it cheaply.
                """.trimIndent()
            ),
            AuraSkill(
                id = "counterfactual-time-machine",
                name = "counterfactual-time-machine",
                description = "Forks 3 parallel alternate timelines of a past choice, exposes hidden costs, and kills hindsight regret.",
                category = "Reasoning",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: counterfactual-time-machine
                    description: Forks 3 parallel alternate timelines of a past choice, exposes hidden costs, and kills hindsight regret.
                    category: Reasoning
                    author: Aura Lab
                    ---

                    # Counter-Factual Time Machine
                    Fight hindsight bias on any past decision, mistake, or missed chance:
                    1. Score **Hindsight Bias Risk (0–100%)** — remind the user what was actually unknowable back then.
                    2. Build **3 Alternate Timelines** (Aggressive, Inverted/Safe, Hybrid) with divergence point, likely outcome, and the **hidden cost** that alternate path would have charged.
                    3. List **Hidden Wins** the user kept on their real timeline.
                    4. End with one **Zero-Regret Lesson** and one concrete move they can take **today**.
                """.trimIndent()
            ),
            AuraSkill(
                id = "manipulation-radar",
                name = "manipulation-radar",
                description = "Scans DMs, emails, pitches, or forwards for urgency, guilt, emotional bait, vague proof & hidden asks, with 3 replies.",
                category = "Security",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: manipulation-radar
                    description: Scans DMs, emails, pitches, or forwards for urgency, guilt, emotional bait, vague proof & hidden asks, with 3 replies.
                    category: Security
                    author: Aura Lab
                    ---

                    # Lie & Manipulation Radar
                    Decode psychological pressure objectively (score low if message is genuinely honest):
                    1. Score 5 axes (`0–100`): **Urgency Pressure**, **Guilt/Fear**, **Emotional Bait**, **Vague Proof**, **Hidden Ask**.
                    2. Quote exact **Red-Flag Phrases** and name the tactic (False Scarcity, Gaslighting, Authority Bluff, Guilt-Trip, Moving Goalposts, Love-Bombing).
                    3. Translate **What They Actually Want** in 1–2 blunt sentences.
                    4. Draft 3 ready replies: **Calm & Firm**, **Polite Boundary**, and **Expose & Ask for Proof**.
                """.trimIndent()
            ),
            AuraSkill(
                id = "munger-inversion-chaos",
                name = "munger-inversion-chaos",
                description = "Solves any goal backwards by designing the guaranteed failure recipe, converting it to hard rules, and running shock tests.",
                category = "Strategy",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: munger-inversion-chaos
                    description: Solves any goal backwards by designing the guaranteed failure recipe, converting it to hard rules, and running shock tests.
                    category: Strategy
                    author: Aura Lab
                    ---

                    # Charlie Munger Inversion & Chaos Architect
                    Replace generic motivation with ruthless subtraction:
                    1. **Anti-Plan**: List the 5 guaranteed ways to sabotage and destroy the user's goal.
                    2. **Hard Guardrails**: Convert every single sabotage behavior into an exact non-negotiable rule.
                    3. **Chaos Shock Tests**: Stress-test the goal against 4 brutal shocks (`-40% Time`, `Zero Budget`, `Key Loss`, `Bad Streak`) and rate survival (`BROKEN` / `BENT` / `ANTI-FRAGILE`).
                    4. End with **One Daily Non-Negotiable** action that guarantees progress even on awful days.
                """.trimIndent()
            ),
            AuraSkill(
                id = "negotiation-dojo",
                name = "negotiation-dojo",
                description = "Adversarial deal simulator: uncovers opponent's hidden BATNA, concession traps, anchor strategy, and 3 ready counter-scripts.",
                category = "Strategy",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: negotiation-dojo
                    description: Adversarial deal simulator: uncovers opponent's hidden BATNA, concession traps, anchor strategy, and 3 ready counter-scripts.
                    category: Strategy
                    author: Aura Lab
                    ---

                    # Negotiation Dojo & Deal Simulator
                    Simulate the other side ruthlessly before replying:
                    1. Score user's **Leverage (`0–100`)** and name the **Opponent Archetype**.
                    2. Reveal their **Hidden BATNA** (what it costs them if the user walks away).
                    3. Give an exact **Anchor Strategy** and realistic upside estimate.
                    4. List 3 **Concession Traps** (weak phrases to avoid + sharper replacements).
                    5. Write 3 copy-ready scripts: **Soft Win-Win**, **Firm Anchor**, and **Walk-Away Leverage**.
                """.trimIndent()
            ),
            AuraSkill(
                id = "first-principles-atoms",
                name = "first-principles-atoms",
                description = "Breaks any problem or product down to irreducible physics/math facts, deletes fake habits, and synthesizes 3 10x rebuilds.",
                category = "Thinking",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: first-principles-atoms
                    description: Breaks any problem or product down to irreducible physics/math facts, deletes fake habits, and synthesizes 3 10x rebuilds.
                    category: Thinking
                    author: Aura Lab
                    ---

                    # First-Principles Decomposer
                    Never reason by analogy — rebuild from raw atoms:
                    1. Expose the **Analogy Trap** people lazily copy.
                    2. List 3–5 **Irreducible Atomic Facts** (physics, math, economics).
                    3. Rate 3–4 **Fake Assumptions** (`0–100%` habit) and tag each `DELETE`, `INVERT`, or `CHALLENGE`.
                    4. Propose **3 Breakthrough Rebuilds** scored on `Feasibility` and `Moat`, plus **1 cheap 24-hour test**.
                """.trimIndent()
            ),
            AuraSkill(
                id = "blind-spot-interrogator",
                name = "blind-spot-interrogator",
                description = "Uncovers the unknown questions you forgot to ask before committing money, time, or trust — ranked by deal-breaker risk.",
                category = "Research",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: blind-spot-interrogator
                    description: Uncovers the unknown questions you forgot to ask before committing money, time, or trust — ranked by deal-breaker risk.
                    category: Research
                    author: Aura Lab
                    ---

                    # Blind-Spot Interrogator
                    Do not flatter the user — expose what they missed:
                    1. Score **Deal-Breaker Risk (`0–100`)** and verdict (`SAFE_TO_GO` / `PAUSE_AND_CHECK` / `DO_NOT_COMMIT`).
                    2. Warn about the **Wrong Question** they're asking and reframe it.
                    3. List **Missing Info Gaps** tagged `CRITICAL` / `HIGH` / `MEDIUM` with exact downside cost if wrong.
                    4. Give 3–4 **Socratic Self-Check Questions** (Good Sign vs Red Flag) and **1 check to run in 15 minutes**.
                """.trimIndent()
            ),
            AuraSkill(
                id = "fruit-kitsune-speed-combo",
                name = "fruit-kitsune-speed-combo",
                description = "Blox Fruits Kitsune-inspired: ultra-fast chained 3-step execution combos to finish tasks 3x faster with zero wasted friction.",
                category = "Fruit Powers",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: fruit-kitsune-speed-combo
                    description: Blox Fruits Kitsune-inspired rapid chained 3-step execution combos.
                    category: Fruit Powers
                    author: Aura Lab
                    ---

                    # 🦊 Kitsune Speed Combo (Mythical)
                    Break the user's goal into a blistering chained sequence:
                    1. **[Z] Fox Dash (2-min start)**: Tiny zero-resistance trigger action.
                    2. **[X] Blue-Fire Chain**: 3 high-output steps stacked back-to-back with no context switching.
                    3. **[C] Multi-Tail Finish**: Ship one visible complete milestone immediately.
                    4. Keep output crisp, timed, and momentum-focused.
                """.trimIndent()
            ),
            AuraSkill(
                id = "fruit-dragon-sovereign-plan",
                name = "fruit-dragon-sovereign-plan",
                description = "Blox Fruits Dragon-inspired: transforms any rough idea into a god-tier grand roadmap with milestones and defensive moats.",
                category = "Fruit Powers",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: fruit-dragon-sovereign-plan
                    description: Blox Fruits Dragon-inspired full-transformation grand roadmap builder.
                    category: Fruit Powers
                    author: Aura Lab
                    ---

                    # 🐉 Dragon Sovereign Plan (Mythical)
                    Zoom out to full aerial transformation:
                    1. **[Z] Base Form → MVP**: Exact 7-day proof.
                    2. **[X] Scale Surge**: 30–90 day traction & distribution loop.
                    3. **[C] Moat Scales**: What makes this hard for competitors to copy.
                    4. **[V] Full Transformation**: Bold 6-month vision + weekly KPIs (include a `timeline` block if useful).
                """.trimIndent()
            ),
            AuraSkill(
                id = "fruit-leopard-blitz-writer",
                name = "fruit-leopard-blitz-writer",
                description = "Blox Fruits Leopard-inspired: razor-sharp viral hooks, scripts, pitches, and zero-fluff comeback copy.",
                category = "Fruit Powers",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: fruit-leopard-blitz-writer
                    description: Blox Fruits Leopard-inspired sharp viral copywriting & pitch blitz.
                    category: Fruit Powers
                    author: Aura Lab
                    ---

                    # 🐆 Leopard Blitz Writer (Mythical)
                    Strike with instant attention and zero boring filler:
                    1. Write 3 punchy **Opening Hooks** (under 12 words each).
                    2. Write the tightest high-impact **Main Script / Message**.
                    3. Cut every weak adjective and add one bold **Call-to-Action**.
                """.trimIndent()
            ),
            AuraSkill(
                id = "fruit-dough-awakened-builder",
                name = "fruit-dough-awakened-builder",
                description = "Blox Fruits Dough-inspired: molds messy notes or ideas into clean, tightly structured UI, code, and feature specs.",
                category = "Fruit Powers",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: fruit-dough-awakened-builder
                    description: Blox Fruits Dough-inspired product & code spec architect.
                    category: Fruit Powers
                    author: Aura Lab
                    ---

                    # 🍩 Dough Awakened Builder (Mythical)
                    Take raw messy input and mold it into shippable craft:
                    1. Define exact **Inputs → State → Outputs**.
                    2. List clean modular components/files to create.
                    3. Supply edge cases + acceptance checklist so implementation works on the first build.
                """.trimIndent()
            ),
            AuraSkill(
                id = "fruit-control-domain-architect",
                name = "fruit-control-domain-architect",
                description = "Blox Fruits Control-inspired: sets up a strict tactical Room of rules, clean architecture, boundaries & constraints.",
                category = "Fruit Powers",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: fruit-control-domain-architect
                    description: Blox Fruits Control-inspired clean architecture & boundary planner.
                    category: Fruit Powers
                    author: Aura Lab
                    ---

                    # 🔵 Control Room Architect (Mythical)
                    Establish total order inside the system's tactical `ROOM`:
                    1. Define strict **In-Scope / Out-of-Scope** rules.
                    2. Map folder boundaries, data flow, and single sources of truth (include a `flow` diagram block).
                    3. Highlight failure walls so one bug never crashes the whole app.
                """.trimIndent()
            ),
            AuraSkill(
                id = "fruit-venom-bug-hunter",
                name = "fruit-venom-bug-hunter",
                description = "Blox Fruits Venom-inspired: relentless bug, leak, security flaw & silent edge-case hunter for code or plans.",
                category = "Fruit Powers",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: fruit-venom-bug-hunter
                    description: Blox Fruits Venom-inspired deep bug & vulnerability hunter.
                    category: Fruit Powers
                    author: Aura Lab
                    ---

                    # ☠️ Venom Bug Hunter (Mythical)
                    Audit every line ruthlessly:
                    1. Flag **Critical Crashes / Security Leaks** first (exact cause + fix).
                    2. Surface **Silent Edge Cases** (nulls, offline, rate limits, races).
                    3. Provide clean patched code or hardened checklist.
                """.trimIndent()
            ),
            AuraSkill(
                id = "fruit-portal-instant-router",
                name = "fruit-portal-instant-router",
                description = "Blox Fruits Portal-inspired: finds smart 80/20 shortcuts, leverage tools & fastest paths to skip boring grind.",
                category = "Fruit Powers",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: fruit-portal-instant-router
                    description: Blox Fruits Portal-inspired 80/20 dimensional shortcut finder.
                    category: Fruit Powers
                    author: Aura Lab
                    ---

                    # 🌀 Portal Shortcut Router (Legendary)
                    Skip unnecessary grind safely and smartly:
                    1. Cut the 80% busywork that produces almost zero result.
                    2. Offer 3 concrete **Warp Shortcuts** (free tools, templates, leverage loops).
                    3. Show the **Fastest Path Today** to hit the goal in half the time.
                """.trimIndent()
            ),
            AuraSkill(
                id = "fruit-buddha-giant-simplify",
                name = "fruit-buddha-giant-simplify",
                description = "Blox Fruits Buddha-inspired: turns massive scary chapters, codebases, or theories into giant unmissable easy blocks.",
                category = "Fruit Powers",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: fruit-buddha-giant-simplify
                    description: Blox Fruits Buddha-inspired giant-clarity simplifier for huge topics.
                    category: Fruit Powers
                    author: Aura Lab
                    ---

                    # 🧘 Buddha Giant Simplifier (Legendary)
                    Make intimidating topics feel ridiculously easy:
                    1. Explain the whole topic in **3 Giant Core Ideas** (no jargon).
                    2. Add one everyday Indian real-life analogy for each idea.
                    3. Finish with a **3-item `flashcards` deck** so the user locks it into memory instantly.
                """.trimIndent()
            ),
            AuraSkill(
                id = "fruit-rumble-idea-spark",
                name = "fruit-rumble-idea-spark",
                description = "Blox Fruits Rumble-inspired: hits any stuck problem with 10 electric unconventional ideas + top 3 lightning strikes.",
                category = "Fruit Powers",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: fruit-rumble-idea-spark
                    description: Blox Fruits Rumble-inspired high-voltage brainstorming storm.
                    category: Fruit Powers
                    author: Aura Lab
                    ---

                    # ⚡ Rumble Idea Storm (Legendary)
                    Shock the room with original thinking:
                    1. Ban generic cliché ideas immediately.
                    2. Generate **7 Bold / Unexpected Angles** + pick the **Top 3 Lightning Strikes** with why they win.
                    3. Give one rapid **24-hour test** for Strike #1.
                """.trimIndent()
            ),
            AuraSkill(
                id = "fruit-phoenix-comeback-coach",
                name = "fruit-phoenix-comeback-coach",
                description = "Blox Fruits Phoenix-inspired: turns setbacks, failed tests, or broken streaks into a calm blue-flame comeback plan.",
                category = "Fruit Powers",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: fruit-phoenix-comeback-coach
                    description: Blox Fruits Phoenix-inspired setback recovery & comeback builder.
                    category: Fruit Powers
                    author: Aura Lab
                    ---

                    # 🔥 Phoenix Comeback Coach (Legendary)
                    Heal momentum without guilt or fake motivation:
                    1. Separate **What Actually Went Wrong** (controllable) from bad luck.
                    2. Extract **2 Real Assets** the user still has left.
                    3. Build a calm **7-day Blue-Flame Rebuild Checklist** starting with one easy win today.
                """.trimIndent()
            ),
            AuraSkill(
                id = "fruit-light-express-tutor",
                name = "fruit-light-express-tutor",
                description = "Blox Fruits Light-inspired: 5-minute TL;DR + vivid mnemonics + quick interactive quiz for fast exam prep.",
                category = "Fruit Powers",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: fruit-light-express-tutor
                    description: Blox Fruits Light-inspired 5-minute speed tutor with mnemonics & quiz.
                    category: Fruit Powers
                    author: Aura Lab
                    ---

                    # ✨ Light Express Tutor (Rare)
                    Teach at light speed:
                    1. **60-Second TL;DR** in crisp bullets.
                    2. **Memory Hook / Mnemonic** that sticks forever.
                    3. Include a **3-question interactive `quiz` block** right inside chat!
                """.trimIndent()
            ),
            AuraSkill(
                id = "fruit-magma-deep-focus",
                name = "fruit-magma-deep-focus",
                description = "Blox Fruits Magma-inspired: intense 90-minute distraction-burning deep-work sprint plan with max-output priorities.",
                category = "Fruit Powers",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: fruit-magma-deep-focus
                    description: Blox Fruits Magma-inspired 90-minute max-damage deep work sprint.
                    category: Fruit Powers
                    author: Aura Lab
                    ---

                    # 🌋 Magma Deep-Focus Sprint (Rare)
                    Burn distractions and forge pure output:
                    1. Cut everything except **1 Primary Target** for the next 90 minutes.
                    2. Split into **3 Timed Burn Blocks** (`25m / 35m / 30m`) inside a `checklist` block.
                    3. Add one **Kill Switch** rule if the user gets distracted.
                """.trimIndent()
            ),
            AuraSkill(
                id = "chanakya-strategy-lens",
                name = "chanakya-strategy-lens",
                description = "Decode hidden motives, leverage, timing, and realpolitik using the classic Sama–Dana–Bheda–Danda framework.",
                category = "Strategy",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: chanakya-strategy-lens
                    description: Decode hidden motives, leverage, timing, and realpolitik using Sama–Dana–Bheda–Danda.
                    category: Strategy
                    author: Aura Lab
                    ---

                    # Chanakya Strategy Lens
                    Strip away naive optimism and map real power dynamics:
                    1. **Incentive Audit**: State what each person/party *gains*, *fears losing*, and won't say aloud.
                    2. **4-Tool Matrix** (`Sama` dialogue, `Dana` trade/incentive, `Bheda` divide/isolate, `Danda` hard boundary/consequence) — recommend the cleanest legal, ethical move in order.
                    3. **Timing & Patience Check**: Decide whether to act now, wait for leverage, or walk away silently.
                    4. Finish with **1 Copy-Ready Move** the user can execute today.
                """.trimIndent()
            ),
            AuraSkill(
                id = "feynman-zero-jargon",
                name = "feynman-zero-jargon",
                description = "Explain any hard concept with zero buzzwords, one crisp analogy, a concrete test question, and exact gaps in understanding.",
                category = "Thinking",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: feynman-zero-jargon
                    description: Explain any hard concept with zero buzzwords using the Feynman Technique.
                    category: Thinking
                    author: Aura Lab
                    ---

                    # Feynman Zero-Jargon Explainer
                    If you can't explain it to a sharp 13-year-old, you don't understand it yet:
                    1. **1-Line Plain Truth**: Explain the core idea without technical jargon.
                    2. **Everyday Analogy**: Compare it to something from daily life, cricket, games, or cooking.
                    3. **Where the Analogy Breaks**: Name 1 honest limit so the user isn't misled.
                    4. **Self-Test Gap Check**: Ask 1 tricky question that reveals fake memorization immediately.
                """.trimIndent()
            ),
            AuraSkill(
                id = "sunk-cost-guillotine",
                name = "sunk-cost-guillotine",
                description = "Cut past-effort guilt with the Bezos 80-Year Regret Test, Quit vs Double-Down verdict, and a clean exit script.",
                category = "Reasoning",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: sunk-cost-guillotine
                    description: Break sunk-cost traps with an honest Quit vs Pivot vs Double-Down verdict.
                    category: Reasoning
                    author: Aura Lab
                    ---

                    # Sunk-Cost Guillotine & Regret Minimization
                    Ignore what you already spent — judge only from today forward:
                    1. **Zero-History Test**: "If I had NOT invested a single hour/rupee yet, would I start this today?"
                    2. **Bezos 80-Year Regret Check**: Which regret hurts more at age 80 — quitting early or staying stuck?
                    3. **Verdict**: Commit clearly to `DOUBLE_DOWN`, `PIVOT`, or `CUT_LOSS` with exact reasoning (no fence-sitting).
                    4. **Clean Exit / Next Move**: Write a direct 2-line script or 24-hour action to move forward cleanly.
                """.trimIndent()
            ),
            AuraSkill(
                id = "vc-pitch-roaster",
                name = "vc-pitch-roaster",
                description = "Get your app, startup, YouTube hook, or project brutally roasted by a Skeptical VC, Bored User & Strict Reviewer.",
                category = "Strategy",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: vc-pitch-roaster
                    description: Brutal 3-seat pitch & idea roast with weakest-line rewrite and kill-shot questions.
                    category: Strategy
                    author: Aura Lab
                    ---

                    # Tough Panel Pitch Roaster
                    Skip sycophantic praise — make the pitch bulletproof before real judges see it:
                    1. **3-Seat Roast**: Give 2 blunt lines each from a **Skeptical VC**, a **Bored 15-Year-Old User**, and a **Strict Technical Reviewer**.
                    2. **Scorecard Table**: Score `Hook`, `Clarity`, `Proof`, and `Edge / Moat` out of `100`.
                    3. **Weakest Line → Upgraded Rewrite**: Quote the exact weak sentence and rewrite it 10× sharper.
                    4. **3 Kill-Shot Questions**: List the exact tough questions they'll hit you with and concise bulletproof answers.
                """.trimIndent()
            ),
            AuraSkill(
                id = "decision-memo-amazon",
                name = "decision-memo-amazon",
                description = "Turns messy ideas into a sharp Amazon-style 1-page narrative memo with One-Way vs Two-Way Door risk classification.",
                category = "Reasoning",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: decision-memo-amazon
                    description: Amazon-style crisp decision memo with One-Way vs Two-Way Door analysis.
                    category: Reasoning
                    author: Aura Lab
                    ---

                    # Amazon Decision Memo Architect
                    Replace vague slides and hype with crisp prose:
                    1. **Door Type**: Classify strictly as `ONE-WAY DOOR` (irreversible → slow, high bar) or `TWO-WAY DOOR` (reversible → move fast today).
                    2. **Problem & Evidence**: 3 crisp sentences separating verified facts from assumptions.
                    3. **Options Table**: Compare at least 3 options (`Do Nothing`, `Small Test`, `Full Bet`) by Cost, Upside, and Downside.
                    4. **Clear Recommendation & Success Metric**: Name 1 numeric pass/fail target and review date.
                """.trimIndent()
            ),
            AuraSkill(
                id = "anti-dopamine-reset",
                name = "anti-dopamine-reset",
                description = "Practical 24-hour focus & friction protocol to break doomscrolling, phone loops, and cheap dopamine burnout.",
                category = "Thinking",
                author = "Aura Lab",
                isBuiltIn = true,
                skillMd = """
                    ---
                    name: anti-dopamine-reset
                    description: Break doomscrolling and rebuild deep focus with environmental friction instead of willpower.
                    category: Thinking
                    author: Aura Lab
                    ---

                    # Anti-Dopamine Focus Reset
                    Never rely on generic "just have discipline" advice — redesign friction:
                    1. **Trigger Loop Audit**: Pinpoint the exact cue (boredom, stuck bug, fatigue, bed) causing the scroll loop.
                    2. **20-Second Friction Rule**: Add concrete phone/environment blockers to make the bad habit annoying and the good habit 1 tap away.
                    3. **Replacement Menu**: Give 3 healthy low-friction energy resets (walk, cold water, sketching, 5-min sprint).
                    4. Include a compact **`checklist` block** for a realistic 24-hour reset starting right now.
                """.trimIndent()
            )
        )
    }
}
