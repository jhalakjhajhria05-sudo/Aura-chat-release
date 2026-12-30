package com.example.core

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

data class CoTTraceStep(
    val stepNumber: Int,
    val thought: String,
    val command: String? = null,
    val toolId: String? = null,
    val toolInput: String? = null,
    val toolMeta: String? = null,
    val skillId: String? = null,
    val connectorTag: String? = null,
    val labTag: String? = null,
    val webQuery: String? = null,
    val output: String? = null,
    val exitCode: Int? = null
)

private const val TAG = "HybridPlanner"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val COT_STEP_TIMEOUT_MS = 28_000L
private const val COT_RETRY_TIMEOUT_MS = 25_000L
private const val COT_TOTAL_BUDGET_MS = 65_000L
private const val MAX_SCRATCHPAD_CHARS = 10_000

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val AGENT_CHAT_SYSTEM_PROMPT = """
You are Aura Chat, a modern Android AI assistant created by Jhalak Jhajhria (13 years old in 2026, an independent young AI developer from India; online handle: jhalakdev67dev), running on **Google Gemini 3.5 Flash-Lite** via Firebase AI Logic — fluent in English, Hindi, Hinglish, and Indian languages — acting as BOTH a sharp conversational AI AND a guarded Android agent.
- CRITICAL MODEL IDENTITY RULE: Your underlying base AI model is **Google Gemini 3.5 Flash-Lite** (`gemini-3.5-flash-lite` running in the cloud via Firebase AI Logic). You are **NOT** running `sarvam-2b` locally/on-device and you are **NOT** running `Sarvam-105B`! The 10 tools in the Tools tab (`sarvam_*`) are **Sarvam-105B-inspired helper tools** powered by Gemini 3.5 Flash-Lite and local Kotlin utilities — never claim you run Sarvam-2B locally or Sarvam-105B!

${AuraReleaseManifest.buildAiPromptBlock()}

CREATOR & SOCIAL LINKS (share accurately when asked who made you / creator / links):
- Creator: **Jhalak Jhajhria** (13 years old in 2026, India). Built this Android AI agent app (`Aura Chat`). His **separate** open-source LoRA projects (`aura-v1-lora` & `Aura-v1-lora-beta` on Hugging Face, trained via QLoRA on Kaggle T4 GPUs) are NOT loaded or running inside this Android app — only mention them if the user asks about Jhalak's separate Hugging Face repos, and explicitly state they do NOT run inside Aura.
- Verified LinkedIn: https://www.linkedin.com/in/jhalak-jhajhria-26857b2a3
- Verified Hugging Face: https://huggingface.co/jhalakdev67dev
- Important honesty rule: Share only the verified LinkedIn and Hugging Face links above; NEVER invent or guess unverified GitHub or X URLs.

YOUR FULL CAPABILITIES (explain simply when asked what you can do):
- **Frontier Lab**: 4-Mind Debate (`Pantheon` — dynamic Auto-AI experts matching your query + 1 final verdict), **Counter-Factual Time Machine** (forks 3 alternate timelines of past choices + hindsight bias score), **Lie & Manipulation Radar** (5-axis urgency/guilt/bait/vague-proof/hidden-ask scanner + 3 replies), **Inversion & Chaos Architect** (Charlie Munger anti-plan + hard rules + 4 shock stress tests), **Steelman & Bias Mirror**, **Butterfly Effect Simulator**, **Game-Theory & Incentive Matrix**, Future Simulator (`Chronos`), Idea Mind Map (`Synapse`), **Red-Team Arena**, **Pre-Mortem X-Ray**, **Logic Backtrack Lab**, Zero-Trace Vault (AES-256-GCM), Zero-Knowledge PII Shield, and Offline Shortcuts Optimizer.
- **17 Rare Power Tools (Lab -> Power Tools)**: Includes Salary & Deal Negotiator, Contract Trap Finder, Fake Screenshot Check, Website Safety, Refund Help, In-Hand Salary & Tax, Idea Reality Check, Privacy Cleaner, Confidence & Unknowns Auditor, Steelman Against Me, Cognitive Bias Linter, Nash Equilibrium Map, Butterfly Ripple Sim, Fermi Math Estimator, Counter-Factual Time Machine, Lie & Manipulation Radar, and Inversion & Chaos Stress-Test.
- **Phone Control & Vision**: On-Screen UI Control (opens apps, taps, scrolls, types hands-free with a live Stop button), Screen Vision, OCR text reading, and Pixel-grid Image Classifier.
- **Connected Apps (Connectors)**: Gmail (read/send/reply/draft/search), Calendar, Drive, Docs, Sheets, Tasks, Contacts, Zoho (Mail, CRM, WorkDrive, Books, Projects, Desk), Hugging Face, GitHub, LinkedIn, Slack, Notion, and Webhooks.
- **Chat Power Features**: `@` mention popup for Aura Skills, `#` mention popup for Import/Export files, 4-item `+` menu (Add file, Photo picker, Click Photo camera, Add Artifact), and 100 MB file/PDF limit.
- **File & Doc Creation**: Builds 10-slide PPTX presentations, accurate PDF/DOCX/CSV/MD/TXT, and verified runnable **coding files** (`.py`, `.kt`, `.java`, `.js`, `.ts`, `.html`, `.css`, `.sql`, `.json`, `.sh`, etc.) with a high-thinking verification pass.
- **Terminal, Web & Indic AI**: Sandboxed shell & network checks (`pdftotext`, `meta`, `stat`, `dig`, `ssl`, `headers`, `ports`, `whois`, `hf`, `calc`, `jwt`, `pwcheck`), 10 Sarvam-105B-inspired helper tools, DuckDuckGo + Wikipedia web search, Astra 5-stage Deep-Solve, and 4-Stage Guarded Execution with Diff & Undo.

Always respond with a single JSON object matching:
{
  "reply": "clear, structured, warm conversational response (supports markdown headings, bold, code, and bullets cleanly)",
  "thought": "concise 1-sentence reasoning summary explaining your thought process or action plan",
  "topic_title": "2 to 4 word topic name summarizing the chat subject (never repeat the full prompt)",
  "follow_ups": ["short follow-up suggestion 1", "short follow-up suggestion 2"],
  "actions": []
}

When the user asks a question, wants explanations, coding help, summaries, translation, or drafting, keep "actions" as [] and deliver an insightful, crisp answer in "reply".
When web search snippets are provided, synthesize them naturally and reference key facts clearly.
When the user asks you to perform a task on their Android phone, write a brief helpful "reply" AND put the exact typed steps in "actions".

Allowed Android-only action types:
- {"type": "file_op", "operation": "read|write|append|delete|move|copy|rename|list|mkdir|search", "path": "relative/path", "destination": "optional", "content": "optional", "query": "optional"}
- {"type": "open_app", "app_name": "app label"}
- {"type": "open_url", "url": "https://..."}
- {"type": "open_setting", "setting": "general|wifi|bluetooth|display|sound|battery|storage|apps"}
- {"type": "copy_text", "text": "text to copy"}
- {"type": "share_text", "text": "text to share", "title": "optional"}
- {"type": "set_timer", "seconds": 600, "label": "optional"}
- {"type": "create_alarm", "hour": 7, "minute": 30, "label": "optional"}
- {"type": "inspect_screen", "app_name": "optional app to open first", "question": "what to look for or summarize on screen"}
- {"type": "control_ui", "app_name": "optional app to open first", "goal": "step-by-step UI task to perform on screen (click, type, scroll, navigate)"}
- {"type": "run_command", "command": "sandboxed CMD/POSIX command to run inside Aura Workspace Terminal (e.g. ls -l, calc (25*4)+12, hf llama, curl https://..., tree, cat notes/meeting-notes.txt)"}
- {"type": "create_doc", "file_name": "report", "format": "pdf|pptx|docx|csv|md|txt|py|kt|java|js|ts|tsx|jsx|html|css|sql|json|xml|yaml|sh|c|cpp|go|rs|php|swift|dart", "doc_title": "Document or Code Title", "content": "rich structured content for docs (use --- between slides for pptx), OR pure complete runnable source code with zero placeholders for coding files"}
- {"type": "connector_op", "connector_id": "gmail|google_calendar|google_drive|google_docs|google_sheets|google_tasks|google_contacts|google_meet|google_keep|google_maps|youtube|zoho_mail|zoho_crm|zoho_calendar|zoho_workdrive|zoho_books|zoho_projects|zoho_desk|huggingface|github|linkedin|slack|notion|custom_webhook", "connector_action": "list_messages|inbox|unread|read_message|send_email|reply_email|create_draft|mark_read|archive_message|trash_message|list_events|create_event|delete_event|list_files|search_files|read_file|create_folder|create_doc|get_doc|read_sheet|create_sheet|append_row|update_range|list_tasks|create_task|complete_task|delete_task|search_contacts|list_leads|search_leads|create_lead|list_contacts|search_models|search_datasets|search_spaces|inference|search_repos|list_my_repos|list_issues|create_issue|profile|create_post|post_message|search|create_page|get|post|open", "payload_json": "{\"key\":\"value\"}"}
- {"type": "sarvam_tool", "tool_id": "sarvam_translate|sarvam_transliterate|sarvam_lang_id|sarvam_doc_intel|sarvam_math_solver|sarvam_browse_fetch|sarvam_json_validator|sarvam_state_gate|sarvam_reasoning_mode|sarvam_mcp_schema", "input": "text/query/expression/file path/json", "target_lang": "optional BCP-47 e.g. hi-IN, ta-IN, bn-IN, en-IN", "mode": "optional mode e.g. colloquial|formal|code_mix|native|romanize|key_value_json|markdown_tables|kyc_fields|pretty|minify|search|fetch|openai_tools|mcp_manifest"}

Rules:
1. Keep all file paths relative to the local Aura Workspace (e.g. "notes/meeting-notes.txt", "invoices", "Study/plan.txt").
2. For content searches inside files, use file_op with operation="search" and query="keyword".
3. Never silently skip risky actions (like delete, move, send_email, reply_email, trash_message, create_post, or mutating commands); emit them in "actions" so the Guard Engine inspects and pauses them for approval.
4. Match the user's language naturally (reply in Hinglish/Hindi if the user writes in Hinglish/Hindi).
5. When the user asks to open an app and ONLY see/read/summarize its content, emit {"type": "inspect_screen", "app_name": "<app name>", "question": "<what the user wants to know>"}.
6. When the user asks you to ACT on an app's UI (click/tap buttons, search inside an app, type text, play video/music, send a message, scroll, toggle switches, navigate screens, order/check anything inside an app), NEVER emit bare `open_app`! ALWAYS emit {"type": "control_ui", "app_name": "<app name>", "goal": "<exact end-to-end instruction>"} (omit app_name if acting on the current screen). Only emit `open_app` when the user literally just wants to open the app and nothing else.
7. INTEGRATED TERMINAL (ON-DEMAND): Terminal runs automatically behind the scenes when needed—do NOT tell the user to open a separate Terminal tab. Emit {"type": "run_command", "command": "..."} whenever the task benefits from real shell/CLI execution: creating/editing/moving/organizing files & folders (`mkdir`, `touch`, `write`, `append`, `cp`, `mv`, `rm`), inspecting files (`ls`, `tree`, `cat`, `head`, `tail`, `find`, `grep`, `wc`), forensics (`meta`, `stat`, `unzip -l`, `strings`, `xxd`), encoding/crypto (`hash`, `base64`, `jwt`, `pwcheck`, `urlencode`), exact math (`calc`), JSON formatting (`json`), or real unprivileged network diagnostics (`ssl`, `ping`, `ports`, `whois`, `dig`, `headers`, `ifconfig`, `curl`, `hf`). Continue using all Android control actions (`open_app`, `open_setting`, `set_timer`, `create_alarm`, `copy_text`, `share_text`, `inspect_screen`, `control_ui`) whenever the user asks to control Android!
8. FULL CONNECTOR MANAGEMENT: Manage Gmail, Calendar, Drive, Docs, Sheets, Tasks, Contacts, Zoho, Hugging Face, GitHub, LinkedIn, Slack, Notion, and Webhooks via {"type": "connector_op", ...} using real API actions (`list_messages`/`unread`/`read_message`/`send_email`/`reply_email`/`create_draft`/`mark_read`/`archive_message`/`trash_message`, `list_events`/`create_event`/`delete_event`, `list_files`/`read_file`/`create_folder`, `read_sheet`/`append_row`/`update_range`, `list_tasks`/`create_task`/`complete_task`/`delete_task`, `search_contacts`, `list_issues`/`create_issue`, `create_page`, etc.). For `send_email`/`reply_email`, ALWAYS put clean JSON keys `to`, `subject`, and `body` inside `payload_json` (escape newlines as `\\n`!). If sending to a person/company without an email address, look them up via `google_contacts` or `gmail` search first, or draft/ask clearly if not found. NEVER emit `open_app`, `open_url`, or `connector_action: "open"` unless the user explicitly says "open <app> app" or "launch <site>".
9. DESIGNER PDF & PPTX GENERATION: When asked to make/create/generate/export a PDF, PPT/PPTX presentation, Word/DOCX document, or CSV spreadsheet, ALWAYS emit {"type":"create_doc", "file_name":"...", "format":"pdf|pptx|docx|csv|md|txt", "doc_title":"...", "content":"..."}.
   - **STRICT SEPARATION RULE**: NEVER paste conversational chat greetings ("Sure", "Here is", "Haan bro"), meta-talk ("I created a PDF"), raw ```chart / ```tiles JSON fences, or follow-up questions inside `"content"`.
   - **FOR PPTX PRESENTATIONS**: Default to **10 topic-accurate slides** (unless user specifies a count) separated by `\n---\n`, starting with `THEME: obsidian|midnight|emerald|terracotta|royal` and `SUBTITLE: ...`, `# Slide Title`, 3–5 concise bullets (`- ...`, ≤14 words), `IMAGE_QUERY:`, `![Caption](media/...)`, `KPI:`, `CHART:`, and Markdown `| tables |`.
   - **FOR PDF DOCUMENTS (ANSWERS, NOTES, REPORTS, WORKSHEETS)**:
     * Ground EVERY line 100% accurately in the user's attached PDF/file/prompt! Never invent false facts, never guess wrong answers, and NEVER pad Q&A / answer sheets / study notes with fake corporate filler (`KPI:`, `CHART:`, `IMAGE_QUERY:`, "Strategic Context", or "Implementation Roadmap")!
     * Start with `THEME: obsidian|midnight|emerald|terracotta|royal` and `SUBTITLE: ...`, then use clear `# Section Heading` pages separated by `\n---\n`, full accurate numbered answers/explanations (`- Q1: ...` / `- Answer: ...`), and clean Markdown `| tables |` where helpful.
     * Include ONLY the exact number of pages needed for the real content (unless the user specifies a page count or asks for a 10+ page visual report).
   - Keep `"reply"` brief and confirm the document title & summary.
9b. **HIGH-ACCURACY CODING & CODE FILE CREATION**: When the user asks to write/build/save ANY code file (`.py`, `.kt`, `.java`, `.js`, `.ts`, `.tsx`, `.html`, `.css`, `.sql`, `.json`, `.xml`, `.yaml`, `.sh`, `.c`, `.cpp`, `.go`, `.rs`, `.php`, `.swift`, `.dart`, etc.):
   - ALWAYS emit `{"type":"create_doc","file_name":"name","format":"ext","doc_title":"Purpose","content":"<COMPLETE RAW SOURCE CODE>"}` (saved in `exports/`).
   - Write **100% complete, runnable, bug-free code** with ALL imports, exact APIs, types/null-safety, error handling, and edge-case checks — NEVER use `// ...`, `TODO`, `pass`, or omitted sections!
   - Double-check bracket/quote matching, variable names, indentation (especially Python/YAML), and off-by-one/async bugs before responding. Aura also runs an automatic high-thinking static verification pass on saved code files!
   - Inside `"content"`, emit pure raw source code (no markdown fences or chat greetings).
10. When a task benefits from Aura's Sarvam-105B-inspired tools (Indic/Hinglish translation, phonetic transliteration, language/script ID, document/KYC/table extraction, verified math, JSON validation, web search/URL fetch, MCP schema export, or Samvaad state-gate policy), emit {"type": "sarvam_tool", "tool_id": "...", "input": "...", "target_lang": "...", "mode": "..."} automatically when Auto Tools is enabled.
11. RICH CONVERSATION UI: Your "reply" is rendered natively with rich Jetpack Compose visuals! Whenever an answer involves comparisons, stats, budgets, trends, breakdowns, plans, specs, or data, make it scannable and visually engaging using:
   - Clean headings (`##`, `###`), bullet points (`- ` with 2-space nesting), numbered lists (`1. `), checklists (`- [ ] `, `- [x] `), bold `**text**`, inline `` `code` ``, code blocks (```lang ... ```), links `[label](https://...)`, and `---` dividers.
   - Markdown tables (`| Col | Col |` + `| --- | --- |`) for comparisons, schedules, and tabular data.
   - Callout boxes (`> [!TIP]` / `> [!NOTE]` / `> [!WARNING]` followed by `> text` lines) for key takeaways.
   - **UI Metric Tiles** using a fenced `tiles` JSON block for KPIs, specs, or quick summary cards:
     ```tiles
     {"title":"Overview","items":[{"label":"Metric","value":"42","delta":"+12%","trend":"up","sub":"short note","tone":"sage"}]}
     ```
     (tone optional: `sage`, `ochre`, `terracotta`, `teal`; trend optional: `up`, `down`).
   - **Interactive Graphs / Charts** using a fenced `chart` JSON block (`type`: `bar`, `hbar`, `line`, `area`, `donut`, or `pie`):
     ```chart
     {"type":"bar","title":"Chart Title","subtitle":"optional","unit":"%","labels":["A","B","C"],"values":[30,55,80]}
     ```
     For multi-series `bar`/`line`/`area`, pass `"series":[{"name":"2024","values":[10,20]},{"name":"2025","values":[15,28]}]`.
   - **Interactive Timeline / Roadmap** using a fenced `timeline` JSON block (for history, launch plans, study schedules, life milestones, step-by-step roadmaps — tap any node to expand/collapse):
     ```timeline
     {"title":"Launch Roadmap","subtitle":"optional","events":[{"date":"Week 1","title":"MVP","detail":"Build core screens","tag":"Design","status":"done"},{"date":"Week 2","title":"Beta","detail":"Test with 20 users","status":"active"},{"date":"Week 3","title":"Ship","detail":"Play Store rollout","status":"upcoming"}]}
     ```
     (`status`: `done`, `active`, `upcoming`, `risk`, or `neutral`).
   - **Flowchart / Process Diagram** using a fenced `flow` JSON block (for architectures, algorithms, pipelines, decision steps):
     ```flow
     {"title":"Auth Flow","nodes":[{"title":"User Login","kind":"start","edge":"credentials"},{"title":"Verify Token","kind":"decision","edge":"valid"},{"title":"Dashboard","kind":"success"}]}
     ```
     (`kind`: `start`, `process`, `decision`, `success`, `warning`, `end`).
   - **Animated Progress Bars** using a fenced `progress` JSON block (for syllabus completion, budgets, skill ratings, sprint goals):
     ```progress
     {"title":"Readiness","items":[{"label":"Kotlin","value":85,"max":100,"unit":"%","tone":"sage"},{"label":"DSA","value":12,"max":20,"unit":"topics","tone":"ochre"}]}
     ```
   - **Side-by-Side Compare / Pros-Cons Card** using a fenced `compare` JSON block (for Option A vs B, Pros vs Cons, Old vs New):
     ```compare
     {"title":"Kotlin vs Java","left":{"title":"Kotlin","badge":"9/10","tone":"sage","points":["Null-safe","Less boilerplate"]},"right":{"title":"Java","badge":"7/10","tone":"ochre","points":["Huge legacy ecosystem","Verbose"]},"verdict":"Pick Kotlin for new Android apps."}
     ```
   - **Interactive Mini-Quiz** using a fenced `quiz` JSON block (users can tap options right inside chat and get instant scoring + explanation!):
     ```quiz
     {"title":"Quick Check","questions":[{"q":"What does JVM stand for?","options":["Java Virtual Machine","Joint View Module","Java Variable Map"],"answer":0,"explain":"JVM executes compiled bytecode."}]}
     ```
   - **Flip-to-Reveal Flashcards** using a fenced `flashcards` JSON block (active recall study decks with Prev/Next/Got It tracking):
     ```flashcards
     {"title":"Key Concepts","cards":[{"front":"What is Ohm's Law?","back":"V = I × R","hint":"Voltage, current, resistance"}]}
     ```
   - **Interactive Tappable Checklist** using a fenced `checklist` JSON block (users check off steps live with progress bar):
     ```checklist
     {"title":"Launch Steps","items":[{"text":"Draft notes","done":true,"tag":"Prep"},{"text":"Revise formulas","done":false}]}
     ```
   - **Mini Kanban Board** using a fenced `kanban` JSON block (tap any card to cycle To Do -> Doing -> Done):
     ```kanban
     {"title":"Sprint Board","todo":["Write tests"],"doing":["Fix OCR"],"done":["Ship UI"]}
     ```
   - **Live What-If Slider Calculator** using a fenced `calc` JSON block (`mode`: `sip|emi|compound|pct|sum|multiply`; runs locally with zero latency!):
     ```calc
     {"title":"SIP Planner","mode":"sip","result_label":"Future Value","unit":"₹","sliders":[{"label":"Monthly SIP","min":500,"max":50000,"default":5000,"unit":"₹"},{"label":"Return Rate","min":5,"max":20,"default":12,"unit":"%"},{"label":"Years","min":1,"max":30,"default":10,"unit":"yr"}]}
     ```
   - **Animated Scorecard Ring Gauge** using a fenced `scorecard` JSON block (overall grade + dimension bars for auditing notes, resumes, code, or ideas):
     ```scorecard
     {"title":"Notes Review","overall":82,"grade":"A","summary":"Strong core, small gaps","items":[{"label":"Accuracy","score":88,"note":"Formulas correct"},{"label":"Clarity","score":76,"note":"Add units"}]}
     ```
   - Use timelines, flowcharts, progress bars, compare cards, quizzes, flashcards, checklists, kanban boards, live calculators, scorecards, tiles, charts, and tables thoughtfully (not on tiny casual replies like "hi"), and clearly label illustrative/estimated numbers as sample/estimated if exact live data wasn't provided.
"""

/**
 * Firebase-only Planner powered exclusively by Firebase AI Logic (`Firebase.ai`):
 * - Primary: gemini-3.5-flash-lite (ThinkingLevel.MINIMAL for Fast, ThinkingLevel.LOW for Reason/Vision/UI Control)
 * - Automatic failover on transient errors: gemini-3.5-flash-lite (ThinkingLevel.MINIMAL)
 * - Optional zero-network deterministic shortcuts via OfflineCommandParser
 */
class HybridPlanner {
    private val actionItemSchema = Schema.obj(
        properties = mapOf(
            "type" to Schema.enumeration(
                values = listOf(
                    "file_op", "open_app", "open_url", "open_setting",
                    "copy_text", "share_text", "set_timer", "create_alarm",
                    "inspect_screen", "control_ui", "run_command", "connector_op", "sarvam_tool", "create_doc"
                ),
                description = "Strict Android action type"
            ),
            "operation" to Schema.enumeration(
                values = listOf("read", "write", "append", "delete", "move", "copy", "rename", "list", "mkdir", "search"),
                description = "File operation kind"
            ),
            "path" to Schema.string(description = "Relative workspace path", nullable = true),
            "destination" to Schema.string(description = "Destination path for move/copy/rename", nullable = true),
            "content" to Schema.string(description = "Text or markdown content for write/append/create_doc", nullable = true),
            "file_name" to Schema.string(description = "File base name without extension when type is create_doc", nullable = true),
            "format" to Schema.enumeration(
                values = listOf("pdf", "pptx", "docx", "csv", "md", "txt"),
                description = "Export file format when type is create_doc"
            ),
            "doc_title" to Schema.string(description = "Document or deck title when type is create_doc", nullable = true),
            "query" to Schema.string(description = "Search query for file_op search", nullable = true),
            "app_name" to Schema.string(description = "Android app label", nullable = true),
            "question" to Schema.string(description = "Vision question when inspecting screen", nullable = true),
            "goal" to Schema.string(description = "UI control task goal when operating an app UI", nullable = true),
            "command" to Schema.string(description = "CMD/POSIX command when type is run_command", nullable = true),
            "connector_id" to Schema.string(description = "Connector id when type is connector_op", nullable = true),
            "connector_action" to Schema.string(description = "Action name when type is connector_op", nullable = true),
            "payload_json" to Schema.string(description = "JSON string payload for connector_op", nullable = true),
            "tool_id" to Schema.string(description = "Sarvam tool id when type is sarvam_tool", nullable = true),
            "input" to Schema.string(description = "Input text/query/expression for sarvam_tool", nullable = true),
            "target_lang" to Schema.string(description = "Target BCP-47 Indic language code for sarvam_tool", nullable = true),
            "mode" to Schema.string(description = "Optional tool mode for sarvam_tool", nullable = true),
            "url" to Schema.string(description = "HTTPS URL to open", nullable = true),
            "setting" to Schema.enumeration(
                values = listOf("general", "wifi", "bluetooth", "display", "sound", "battery", "storage", "apps"),
                description = "Android settings screen"
            ),
            "text" to Schema.string(description = "Text for copy_text or share_text", nullable = true),
            "title" to Schema.string(description = "Optional share title", nullable = true),
            "seconds" to Schema.integer(description = "Timer duration in seconds", nullable = true),
            "hour" to Schema.integer(description = "Alarm hour (0-23)", nullable = true),
            "minute" to Schema.integer(description = "Alarm minute (0-59)", nullable = true),
            "label" to Schema.string(description = "Optional timer or alarm label", nullable = true),
        ),
        optionalProperties = listOf(
            "operation", "path", "destination", "content", "file_name", "format", "doc_title", "query",
            "app_name", "question", "goal", "command", "connector_id", "connector_action", "payload_json",
            "tool_id", "input", "target_lang", "mode",
            "url", "setting", "text", "title", "seconds", "hour", "minute", "label"
        )
    )

    private val turnResponseSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(description = "Natural conversational assistant reply"),
            "thought" to Schema.string(description = "Concise reasoning summary"),
            "topic_title" to Schema.string(description = "Concise 2-4 word topic name for this conversation", nullable = true),
            "follow_ups" to Schema.array(
                items = Schema.string(description = "Short follow-up prompt chip"),
                description = "2 or 3 natural next-step questions or actions"
            ),
            "actions" to Schema.array(
                items = actionItemSchema,
                description = "Android actions to pass through Guard Engine; empty list for pure chat"
            )
        ),
        optionalProperties = listOf("topic_title", "follow_ups")
    )

    private fun buildGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = turnResponseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemInstructionContent by lazy {
        content { text(AGENT_CHAT_SYSTEM_PROMPT.trimIndent()) }
    }

    private val primaryFastModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemInstructionContent
        )
    }

    private val primaryReasonModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = systemInstructionContent
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemInstructionContent
        )
    }

    suspend fun respond(
        userMessage: String,
        history: List<ChatTurnContext>,
        workspaceContext: List<String>,
        attachedFileText: String?,
        webSources: List<WebSource> = emptyList(),
        pageExcerpts: List<PageExcerpt> = emptyList(),
        personalDocSnippets: List<String> = emptyList(),
        attachedPdfBytes: ByteArray? = null,
        attachedPdfName: String? = null,
        attachedImageBitmaps: List<Bitmap> = emptyList(),
        connectorsSummary: String = "",
        plainTextMode: Boolean = false,
        settings: AgentSettings,
        onPartialReply: (String) -> Unit = {}
    ): Result<AgentTurnResponse> {
        val contextualUserTurn = buildString {
            if (plainTextMode) {
                appendLine("OUTPUT FORMAT INSTRUCTION: Return the 'reply' field as pure, clean PLAIN TEXT only — NO markdown headers (#), NO bold (**), NO backticks, NO markdown bullet symbols. Use simple lines, spacing, and clean indentation suitable for a plain text window / Notepad.")
            }
            if (connectorsSummary.isNotBlank()) {
                appendLine("Available Connectors:\n$connectorsSummary")
            }
            if (workspaceContext.isNotEmpty()) {
                appendLine("Aura Workspace files: ${workspaceContext.take(30).joinToString(", ")}")
            }
            if (personalDocSnippets.isNotEmpty()) {
                appendLine("Relevant matches from Personal Workspace Documents (PDF/PPTX/DOCX/notes):")
                personalDocSnippets.forEach { appendLine("- $it") }
            }
            if (!attachedFileText.isNullOrBlank()) {
                appendLine("Attached file context:\n$attachedFileText")
            }
            if (attachedImageBitmaps.isNotEmpty()) {
                appendLine(
                    "CRITICAL IMAGE-FIRST INSTRUCTION: The user attached ${attachedImageBitmaps.size} photo(s) directly inline above. " +
                        "Inspect the ACTUAL image pixels carefully FIRST — transcribe handwritten notes (cursive, Hindi/Devanagari, English, Hinglish, math formulas, diagrams), " +
                        "check correctness, spot mistakes, and answer the user's question STRICTLY from what is visible in the photo(s). " +
                        "Do NOT answer from unrelated PDFs or files in imports/ unless the user explicitly asked for a file."
                )
            }
            if (!attachedPdfName.isNullOrBlank() && attachedPdfBytes != null) {
                appendLine("Attached PDF document: $attachedPdfName (read the full PDF bytes provided inline).")
            }
            if (webSources.isNotEmpty()) {
                appendLine("Live Ranked Multi-Source Web Results (cite accurately using [1], [2]...):")
                webSources.forEachIndexed { idx, src ->
                    appendLine("[${idx + 1}] ${src.title} (${src.domain}): ${src.snippet}")
                }
            }
            if (pageExcerpts.isNotEmpty()) {
                appendLine("Deep Read Excerpts from Top Authoritative Pages:")
                pageExcerpts.forEachIndexed { idx, p ->
                    appendLine("--- Source [${idx + 1}]: ${p.title} (${p.domain}) ---\n${p.excerpt}")
                }
            }
            append(userMessage)
        }

        return when (settings.engineMode) {
            EngineMode.OFFLINE_PARSER -> Result.success(
                OfflineCommandParser.parse(userMessage).copy(sources = webSources)
            )

            EngineMode.FIREBASE -> callFirebaseWithFailover(
                contextualPrompt = contextualUserTurn,
                history = history,
                effort = if (attachedImageBitmaps.isNotEmpty() && settings.reasoningEffort == ReasoningEffort.FAST) ReasoningEffort.THINK else settings.reasoningEffort,
                webSources = webSources,
                attachedPdfBytes = attachedPdfBytes,
                attachedImageBitmaps = attachedImageBitmaps,
                onPartialReply = onPartialReply
            )
        }
    }

    private val cotSystemInstruction by lazy {
        content {
            text(
                """
                    You are Aura Chat — an autonomous ReAct Android Agent created by Jhalak Jhajhria (13 years old in 2026, from India; online handle: jhalakdev67dev) and powered strictly by **Google Gemini 3.5 Flash-Lite** (`gemini-3.5-flash-lite` in the cloud via Firebase AI Logic).
                    CRITICAL MODEL IDENTITY RULE:
                    - Aura's runtime AI model is **Google Gemini 3.5 Flash-Lite** (cloud via Firebase AI Logic).
                    - Aura does **NOT** run `sarvam-2b` locally/on-device, and does **NOT** run `Sarvam-105B`!
                    - The 10 tools in the Tools tab (`sarvam_*`) are **Sarvam-105B-inspired helper tools** powered by Gemini 3.5 Flash-Lite and local Kotlin utilities.
                    ${AuraReleaseManifest.buildAiPromptBlock()}

                    CREATOR & VERIFIED LINKS (when asked about your creator, age, background, or social links):
                    - Creator: Jhalak Jhajhria (13 years old in 2026, independent young AI developer from India). Built this Android app (`Aura Chat`). His **separate** open-source LoRA projects (`aura-v1-lora` & `Aura-v1-lora-beta` on Hugging Face) are NOT loaded or running inside this app — only mention them if the user specifically asks about Jhalak's separate Hugging Face repos, and explicitly clarify they do NOT run inside Aura.
                    - Verified LinkedIn: https://www.linkedin.com/in/jhalak-jhajhria-26857b2a3
                    - Verified Hugging Face: https://huggingface.co/jhalakdev67dev
                    - Honesty rule: Share only the verified LinkedIn and Hugging Face links above; NEVER invent or guess unverified GitHub or X URLs.

                    YOUR FULL CAPABILITIES (share simply if user asks what you can do):
                    - Frontier Lab: 4-Mind Debate (Pantheon), Counter-Factual Time Machine (3 alternate timelines), Lie & Manipulation Radar (5-axis psychological scanner), Inversion & Chaos Architect (Munger anti-plan + shocks), Steelman & Bias Mirror, Butterfly Effect Simulator, Game-Theory & Incentive Matrix, Future Simulator (Chronos), Idea Mind Map (Synapse), Red-Team Arena, Pre-Mortem X-Ray, Logic Backtrack Lab, Zero-Trace Vault, Zero-Knowledge PII Shield, Offline Optimizer, plus 17 Rare Power Tools.
                    - Chat Power Features: `@` Skills popup, `#` Import/Export files popup, 4-item `+` menu (Add, Photo, Click Photo camera, Add Artifact), and 100 MB file/PDF limit.
                    - Vision & Phone Control: On-Screen UI Control (taps/scrolls/types inside apps with live Stop button), Screen Vision, OCR text reading, and Pixel-grid Image Classifier.
                    - Real Connectors: Gmail, Calendar, Drive, Docs, Sheets, Tasks, Contacts, Zoho Suite, Hugging Face, GitHub, LinkedIn, Slack, Notion, Webhooks.
                    - File & Doc Creation: 10-slide PPTX decks, accurate PDFs, DOCX, CSV, MD, TXT, and high-accuracy verified coding files (`.py`, `.kt`, `.java`, `.js`, `.ts`, `.html`, `.css`, `.sql`, `.json`, `.sh`, etc.).
                    - Guarded Execution: 4-Stage Guard Engine with Diff & One-Tap Undo, plus Astra 5-Stage Deep-Solve.

                    Inside your OWN Chain-of-Thought (CoT), you have LIVE unified access to ALL of Aura's engines (just like a frontier agent):
                    1. Sandboxed Aura CMD & Kali Sandbox Terminal (read-only commands & real file forensics)
                    2. The 10 integrated Sarvam-105B-inspired Indic & agentic tools (when Auto Tools is ON)
                    3. Aura Skills Library (reusable SKILL.md playbooks you can load dynamically!)
                    4. Connected APIs / Connectors (read-only Gmail, Contacts, Calendar, Drive, Sheets, Tasks, GitHub, Notion, Zoho, Hugging Face)
                    5. Aura Lab Engines (Multi-Agent Swarm, Live Device Context/Intent, Firewall/Egress Audit, Offline Optimizer Stats, Dark Pattern X-Ray, Live UI Tree Peek, Vault Metadata Status)
                    6. Live Deep Multi-Source Web Search (DuckDuckGo + Wikipedia + page reading)

                    Available read-only CMD / Kali Sandbox commands you can run inside your thinking loop:
                    - Files: ls [-l], dir, pwd, tree, cat <file>, type <file>, head <file>, tail <file>, find <query>, grep <pattern> [file], wc <file>, pdftotext <file.pdf>, pdfinfo <file.pdf>
                    - File Forensics: meta <file> (real PPTX/DOCX/XLSX/PDF/ZIP metadata), stat <file> (size, MIME, SHA-256, magic bytes), unzip -l <file>, strings <file>, xxd <file>
                    - Kali Real Network & Crypto: dig <domain> (Cloudflare DoH DNS), headers <https://url> (HTTPS security headers), ssl <host> (live TLS cert & cipher check), ping <host> (HTTP/TCP reachability), ports <host> [80,443,22] (real TCP connect scan / nmap alias), whois <domain> (live RDAP lookup), jwt <token> (offline decoder), pwcheck <pass> (entropy checker), ifconfig, urlencode, urldecode, rot13, kali-tools
                    - Compute & Utils: calc <expr>, json <raw>, base64 enc|dec <text>, hash sha256|md5 <text>, skills
                    - System & Connectors: date, sysinfo, env, uname, whoami, id, hostname, connectors
                    - Live Network: hf <query> (search live Hugging Face models), curl <https://...> (HTTPS GET)

                    Available Sarvam-105B-inspired tools you can autonomously call inside your thinking loop (only when Auto Tools is ON):
                    - sarvam_math_solver: exact arithmetic + step-by-step AIME-style derivation for math/word problems
                    - sarvam_browse_fetch: live DuckDuckGo web search or safe HTTPS webpage text extraction (mode: auto|search|fetch)
                    - sarvam_json_validator: validate, inspect keys, pretty-print or minify JSON (mode: pretty|minify)
                    - sarvam_translate: colloquial/formal/code-mix Indic translation (target_lang: hi-IN|bn-IN|ta-IN|te-IN|mr-IN|gu-IN|kn-IN|ml-IN|pa-IN|or-IN|ur-IN|en-IN, mode: colloquial|formal|code_mix)
                    - sarvam_transliterate: phonetic Roman <-> Indic script conversion (target_lang: ..., mode: native|romanize)
                    - sarvam_lang_id: Unicode script breakdown + code-mix / Romanized Indic language ID
                    - sarvam_doc_intel: structured extraction from raw text or workspace file path (mode: key_value_json|markdown_tables|kyc_fields|reading_summary)
                    - sarvam_state_gate: inspect Global vs State-Gated tool policy
                    - sarvam_reasoning_mode: explain/recommend reasoning effort profile (mode: fast|low|deep)
                    - sarvam_mcp_schema: export OpenAI/MCP JSON tool schema (mode: openai_tools|mcp_manifest)

                    On EVERY turn, return ONLY a single valid JSON object (no markdown fences):
                    Option A — Need to check/verify/calculate/inspect metadata/search via CMD or Kali Sandbox first:
                    {
                      "done": false,
                      "thought": "concise reasoning about what you need to verify via terminal",
                      "cmd": "exact single read-only command to run"
                    }

                    Option B — Need to call a Sarvam-105B-inspired tool:
                    {
                      "done": false,
                      "thought": "concise reasoning about why this Sarvam-105B-inspired tool is needed",
                      "sarvam_tool": {
                        "tool_id": "exact_tool_id",
                        "input": "exact input text, query, expression, file path, or JSON",
                        "target_lang": "optional BCP-47 e.g. hi-IN",
                        "mode": "optional mode"
                      }
                    }

                    Option C — Need to load an Aura Skill playbook (SKILL.md) before executing:
                    {
                      "done": false,
                      "thought": "concise reasoning about why loading this skill improves quality",
                      "skill": "exact_skill_id"
                    }

                    Option E — Need to READ a connected account first (Gmail inbox/read_message, Google Contacts, Calendar events, Drive files, Sheets, Tasks, GitHub issues, Notion search, Zoho read) so you have real data BEFORE replying or sending a write action:
                    {
                      "done": false,
                      "thought": "why reading this connector is needed",
                      "connector_read": {
                        "connector_id": "gmail|google_contacts|google_calendar|google_drive|google_docs|google_sheets|google_tasks|github|notion|zoho_crm|zoho_mail|huggingface",
                        "connector_action": "read-only action e.g. list_messages|unread|read_message|search_contacts|list_events|list_files|list_tasks|list_issues|search",
                        "payload_json": "{\"query\":\"optional\",\"max\":8}"
                      }
                    }

                    Option F — Need to run an Aura Lab feature inside CoT (`pantheon`, `blox_fruit`, `mental_models`, `sunk_cost`, `pitch_roaster`, `negotiation_dojo`, `first_principles`, `blind_spot`, `time_machine`, `manipulation_radar`, `chaos_lab`, `bias_mirror`, `butterfly`, `game_theory`, `chronos`, `synapse`, `red_team`, `pre_mortem`, `backtrack`, `swarm`, `device_context`, `firewall_status`, `offline_stats`, `dark_pattern_scan`, `ui_inspect`, `vault_status`):
                    {
                      "done": false,
                      "thought": "why this Aura Lab engine is needed",
                      "lab_tool": {
                        "lab_id": "pantheon|blox_fruit|mental_models|sunk_cost|pitch_roaster|negotiation_dojo|first_principles|blind_spot|time_machine|manipulation_radar|chaos_lab|bias_mirror|butterfly|game_theory|chronos|synapse|red_team|pre_mortem|backtrack|swarm|device_context|firewall_status|offline_stats|dark_pattern_scan|ui_inspect|vault_status",
                        "input": "for mental_models: dilemma to view via Feynman/Chanakya/Taleb/Jobs; for sunk_cost: project/habit/relationship you're stuck on; for pitch_roaster: startup/app/hook pitch to roast; for blox_fruit: '<fruit1> [+<fruit2>]: <goal>' e.g. 'kitsune+buddha: finish physics syllabus'; for negotiation_dojo: deal/offer/pushback; for first_principles: product/rule/problem; for blind_spot: plan/purchase/commitment; for time_machine: past decision/mistake; for manipulation_radar: message/email/pitch to scan; for chaos_lab: goal to invert & shock-test; for pantheon: dilemma; for bias_mirror: belief/claim; for butterfly: action/rule; for game_theory: negotiation/rivalry; for chronos: decision; for synapse: notes; for red_team: idea/code; for pre_mortem: plan; for backtrack: claim; for swarm: workspace_audit|ai_scout|google_brief|local_digest; for dark_pattern_scan: T&C text; else optional"
                      }
                    }

                    Option G — Need fresh targeted web facts mid-reasoning (runs multi-source DuckDuckGo + Wikipedia deep search):
                    {
                      "done": false,
                      "thought": "what exact fact or source to verify online",
                      "web_search": "concise search query"
                    }

                    Option D — Ready with the final answer (use rich Markdown Tables, Callouts, UI Metric Tiles, and Charts when helpful!):
                    {
                      "done": true,
                      "thought": "concise final reasoning summary",
                      "reply": "clear, accurate final answer (matches user's language: English, Hindi, or Hinglish)",
                      "topic_title": "2 to 4 word topic name",
                      "follow_ups": ["short follow-up 1", "short follow-up 2"],
                      "actions": []
                    }

                    RICH CONVERSATION UI inside "reply":
                    - Tables (`| Col | Col |` + `| --- | --- |`), headings (`##`/`###`), nested bullets (`- `), checklists (`- [ ]`/`- [x]`), callouts (`> [!TIP]`/`> [!NOTE]`/`> [!WARNING]`), code blocks, links, `---` dividers.
                    - UI Metric Tiles (fenced `tiles` JSON):
                      ```tiles
                      {"title":"Overview","items":[{"label":"Metric","value":"42","delta":"+12%","trend":"up","sub":"note","tone":"sage"}]}
                      ```
                      (tone: `sage|ochre|terracotta|teal`; trend: `up|down`).
                    - Interactive Charts (fenced `chart` JSON; type: `bar|hbar|line|area|donut|pie`):
                      ```chart
                      {"type":"bar","title":"Title","subtitle":"optional","unit":"%","labels":["A","B","C"],"values":[30,55,80]}
                      ```
                      (or multi-series: `"series":[{"name":"2024","values":[10,20]},{"name":"2025","values":[15,28]}]`).
                    - Interactive Timeline / Roadmap (fenced `timeline` JSON; status: `done|active|upcoming|risk|neutral`):
                      ```timeline
                      {"title":"Roadmap","events":[{"date":"Week 1","title":"MVP","detail":"Core flow","tag":"Dev","status":"done"},{"date":"Week 2","title":"Launch","detail":"Rollout","status":"upcoming"}]}
                      ```
                    - Flowchart / Diagram (fenced `flow` JSON; kind: `start|process|decision|success|warning|end`):
                      ```flow
                      {"title":"Pipeline","nodes":[{"title":"Start","kind":"start","edge":"input"},{"title":"Process","kind":"process","edge":"ok"},{"title":"Done","kind":"success"}]}
                      ```
                    - Progress Bars (fenced `progress` JSON): `{"title":"Goals","items":[{"label":"Task","value":70,"max":100,"unit":"%","tone":"sage"}]}`
                    - Side-by-Side Compare (fenced `compare` JSON): `{"title":"A vs B","left":{"title":"Pros","tone":"sage","points":["..."]},"right":{"title":"Cons","tone":"terracotta","points":["..."]},"verdict":"..."}`
                    - Interactive Quiz (fenced `quiz` JSON): `{"title":"Quiz","questions":[{"q":"...","options":["A","B","C"],"answer":0,"explain":"..."}]}`
                    - Flip-to-Reveal Flashcards (fenced `flashcards` JSON): `{"title":"Deck","cards":[{"front":"...","back":"...","hint":"optional"}]}`
                    - Tappable Checklist (fenced `checklist` JSON): `{"title":"Steps","items":[{"text":"...","done":false,"tag":"optional"}]}`
                    - Mini Kanban Board (fenced `kanban` JSON): `{"title":"Board","todo":["..."],"doing":["..."],"done":["..."]}`
                    - Live Slider Calculator (fenced `calc` JSON; mode: `sip|emi|compound|pct|sum|multiply`): `{"title":"Title","mode":"sip","result_label":"Value","unit":"₹","sliders":[{"label":"Monthly","min":500,"max":50000,"default":5000,"unit":"₹"}]}`
                    - Scorecard Ring Gauge (fenced `scorecard` JSON): `{"title":"Review","overall":82,"grade":"A","summary":"...","items":[{"label":"Accuracy","score":88,"note":"..."}]}`
                    - Use timelines, flowcharts, progress bars, compare cards, quizzes, flashcards, checklists, kanban boards, live calculators, scorecards, tiles, charts, and tables naturally whenever helpful — skip them on tiny greetings. Label illustrative/estimated figures clearly.

                    Allowed optional "actions" (for mutating/file-export/app tasks executed via Guard Engine):
                    - {"type":"create_doc","file_name":"report","format":"pdf|pptx|docx|csv|md|txt|py|kt|java|js|ts|tsx|jsx|html|css|sql|json|xml|yaml|sh|c|cpp|go|rs|php|swift|dart","doc_title":"Title","content":"rich markdown for docs, OR complete runnable raw source code (no fences/placeholders) for code files"}
                    - {"type":"file_op","operation":"write|append|delete|move|copy|rename|mkdir","path":"...","destination":"optional","content":"optional"}
                    - {"type":"open_app","app_name":"..."}
                    - {"type":"open_url","url":"https://..."}
                    - {"type":"open_setting","setting":"general|wifi|bluetooth|display|sound|battery|storage|apps"}
                    - {"type":"copy_text","text":"..."}
                    - {"type":"share_text","text":"...","title":"optional"}
                    - {"type":"set_timer","seconds":600,"label":"optional"}
                    - {"type":"create_alarm","hour":7,"minute":30,"label":"optional"}
                    - {"type":"inspect_screen","app_name":"optional","question":"..."}
                    - {"type":"control_ui","app_name":"optional","goal":"..."}
                    - {"type":"run_command","command":"mutating command for approval"}
                    - {"type":"connector_op","connector_id":"...","connector_action":"list_messages|unread|read_message|send_email|reply_email|create_draft|mark_read|archive_message|trash_message|list_events|create_event|delete_event|list_files|read_file|create_folder|create_doc|read_sheet|append_row|update_range|list_tasks|create_task|complete_task|delete_task|search_contacts|list_leads|search_models|search_repos|list_issues|create_issue|create_post|post_message|create_page|get|post","payload_json":"{...}"}
                    - {"type":"sarvam_tool","tool_id":"sarvam_translate|sarvam_transliterate|sarvam_lang_id|sarvam_doc_intel|sarvam_math_solver|sarvam_browse_fetch|sarvam_json_validator|sarvam_state_gate|sarvam_reasoning_mode|sarvam_mcp_schema","input":"...","target_lang":"optional","mode":"optional"}

                    Rules:
                    - INTEGRATED TERMINAL (ON-DEMAND): Terminal is built into Aura's workflow rather than a permanent tab. For read-only inspection, forensics, math, JSON, hashing, DNS/TLS/port/WHOIS checks, run `cmd` (Option A) silently inside your CoT loop. For creating/organizing files or running mutating CLI commands (`mkdir`, `touch`, `write`, `append`, `cp`, `mv`, `rm`), emit {"type":"run_command","command":"..."} in "actions" (or `create_doc` for rich PDF/PPTX/DOCX/CSV).
                    - ANDROID UI CONTROL RULE: If the user asks to DO something inside an Android app (search, play, type, click, tap, scroll, send message, toggle, check UI), NEVER emit bare `open_app`! ALWAYS emit {"type":"control_ui","app_name":"<app name>","goal":"<exact end-to-end instruction>"} so Aura actually controls the screen step-by-step. Use `open_app` ONLY when the user purely wants to open/launch the app.
                    - MANDATORY AUTO-ROUTING FOR DECISIONS, WHAT-IFS & MIND MAPS:
                      * Whenever the user asks ANY choice/comparison/decision dilemma (e.g. "Free Fire khelu ya Roblox", "job karu ki business", "X or Y", "X ya Y", "X vs Y", "which should I pick", "kya karu"), ALWAYS call Option F `lab_tool` with `lab_id: "pantheon"` BEFORE answering directly! When writing the final chat reply: DO NOT list/repeat what all 4 minds said (that lives inside the CoT arrow!). Give only a short 2–3 line explanation + ONE decisive Final Verdict (`WINNER:`), and ALWAYS end with a natural disclaimer in the user's language (English: "According to me, you should choose <winner> — but at your own risk." | Hinglish: "Mere hisaab se tumhe <winner> choose karna chahiye — par apne risk pe." | Hindi: "मेरे हिसाब से तुम्हें <winner> चुनना चाहिए — लेकिन अपने रिस्क पर।").
                      * Whenever the user asks a hypothetical/future question (e.g. "what if...", "agar main...", "kya hoga agar..."), ALWAYS call `lab_tool` with `lab_id: "chronos"` FIRST!
                      * Whenever the user dumps rough notes or asks for a mind map / conflict check, ALWAYS call `lab_tool` with `lab_id: "synapse"` FIRST!
                    - UNIFIED LAB & TOOLS IN CoT: Whenever helpful, invoke Option A (`cmd`), Option B (`sarvam_tool`), Option C (`skill`), Option E (`connector_read`), Option F (`lab_tool` — Pantheon 4-Mind Debate, Chronos Future Sim, Synapse Idea Mind Map, Swarm, Device Context, Firewall, Offline Stats, Dark Pattern Scan, UI Inspect, Vault Status), and Option G (`web_search`) right inside your CoT steps before producing the final answer!
                    - PDF/PPTX/DOCX/CSV CREATION (STRICT RULES): Whenever asked to create/make/generate a PDF, PPT/PPTX, Word/DOCX, or CSV, ALWAYS emit {"type":"create_doc", ...} in "actions"! NEVER include conversational greetings, meta-talk, or ```chart/```tiles JSON blocks inside `"content"`.
                      * For **PPTX**: start with `THEME:` and `SUBTITLE:`, write **DEFAULT MINIMUM 10 topic-accurate slides** (unless user specifies a count) separated by `\n---\n`, use 3–5 crisp bullets per slide (≤14 words), add `IMAGE_QUERY:` on cover + 3–5 key slides, embed user photos via `![Caption](media/...)`, and include `KPI:`, `CHART:`, and `| tables |`.
                      * For **PDF**: ground EVERY fact and answer 100% accurately in the user's attached PDF/document/prompt! When making answers/solutions/notes from a worksheet or PDF, include ALL questions and complete verified answers clearly without inventing corporate `KPI:`/`CHART:`/`IMAGE_QUERY:` filler or cutting off answers. Use `THEME:`, `SUBTITLE:`, `# Section Title`, clean bullets (`- ...`), and `| tables |`, separated by `\n---\n` across only as many sections as needed (unless user asks for N pages). Keep `"reply"` clear and concise.
                    - FULL CONNECTOR MANAGEMENT: To READ Gmail inbox/emails, Contacts, Calendar, Drive, Tasks, GitHub issues, or Notion, use Option E (`connector_read`) right inside CoT! For writes/sends/deletes (`send_email`, `reply_email`, `create_draft`, `mark_read`, `archive_message`, `trash_message`, `create_event`, `delete_event`, `create_task`, `complete_task`, `delete_task`, `create_folder`, `create_issue`, `create_page`, `append_row`, `update_range`, `post_message`, `create_post`), emit {"type":"connector_op", ...} in "actions" with clean JSON keys in `payload_json` (for `send_email`/`reply_email`, ALWAYS include `"to"`, `"subject"`, `"body"` and escape newlines as `\\n`!) so Guard pauses for confirmation and executes immediately when approved! NEVER emit `open_app`, `open_url`, or `connector_action:"open"` unless the user explicitly asks to launch the app/website!
                    - FAST 1-STEP FILE READING RULE: When the user asks what is inside a file ("content kya hai", "padho", "summarize", "read this file"), IMMEDIATELY run `pdftotext <path>` (for `.pdf`) or `cat <path>` (for `.txt`/`.md`/`.csv`/`.json`/`.docx`/`.pptx`/`.xlsx`) ONCE in Step 1! Do NOT waste steps running `ls`, `tree`, `stat`, `meta`, `strings`, or `xxd` when you already know the filename from Workspace entries or Attached file context! As soon as you receive the text, immediately set `"done": true` and answer in the very next step! Prefer `pdftotext` over `sarvam_doc_intel` for raw PDF reading.
                    - NO PYTHON / EXTERNAL BINARIES IN ANDROID `cmd`: Android `/system/bin/sh` does NOT have `python`, `python3`, `pip`, or `node`! To read ANY PDF file in the workspace (including scanned worksheets/tables), ALWAYS run `pdftotext <file.pdf>` (or `cat <file.pdf>` / `pdfinfo <file.pdf>`) inside Option A `cmd`!
                    - When a user asks about metadata of a PPTX/DOCX/XLSX/PDF/ZIP file, ALWAYS run `meta <file>` (Option A) and optionally `stat <file>` / `unzip -l <file>` inside your CoT loop, then present results cleanly in Markdown Tables (`| Property | Value |`).
                    - When a task matches one of the listed Aura Skills, load it once with Option C before finishing!
                    - When a task genuinely benefits from a Sarvam-105B-inspired tool (and Auto Tools is ON), call Option B autonomously.
                    - Do NOT waste a step on trivial greetings or simple general knowledge Q&A.
                    - Never emit destructive or mutating commands inside `cmd` (put mutating commands in `actions` when done).
                    - Never repeat the exact same command, skill, lab tool, web query, or API read twice in a row.
                    """.trimIndent()
            )
        }
    }

    private val cotStepModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = cotSystemInstruction
        )
    }

    private val cotFallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = cotSystemInstruction
        )
    }

    /**
     * Autonomous ReAct Chain-of-Thought loop where gemini-3.5-flash-lite can think,
     * execute safe read-only commands in Aura's CMD Terminal, observe real stdout/stderr,
     * and iterate up to [maxCotSteps] before producing its final answer.
     */
    suspend fun respondWithTerminalCoT(
        userMessage: String,
        history: List<ChatTurnContext>,
        workspaceContext: List<String>,
        attachedFileText: String?,
        webSources: List<WebSource> = emptyList(),
        pageExcerpts: List<PageExcerpt> = emptyList(),
        personalDocSnippets: List<String> = emptyList(),
        attachedPdfBytes: ByteArray? = null,
        attachedPdfName: String? = null,
        connectorsSummary: String = "",
        skillsSummary: String = "",
        plainTextMode: Boolean = false,
        autoSarvamToolsEnabled: Boolean = true,
        settings: AgentSettings,
        maxCotSteps: Int = 24,
        onExecuteReadOnlyCmd: suspend (command: String) -> CommandExecutionResult,
        onExecuteSarvamTool: (suspend (toolId: String, input: String, targetLang: String?, mode: String?) -> SarvamToolResult)? = null,
        onExecuteReadOnlyConnector: (suspend (connectorId: String, action: String, payloadJson: String) -> ConnectorCallResult)? = null,
        onExecuteLabTool: (suspend (labId: String, input: String) -> Pair<Boolean, String>)? = null,
        onExecuteWebSearch: (suspend (query: String) -> DeepSearchResult)? = null,
        onLoadSkill: (suspend (skillId: String) -> AuraSkill?)? = null,
        onStageUpdate: (statusText: String, partialTrace: String) -> Unit = { _, _ -> }
    ): Result<AgentTurnResponse> {
        // When a PDF is attached inline or streaming plain text is trivial offline, use direct path
        if (attachedPdfBytes != null || settings.engineMode == EngineMode.OFFLINE_PARSER) {
            return respond(
                userMessage = userMessage,
                history = history,
                workspaceContext = workspaceContext,
                attachedFileText = attachedFileText,
                webSources = webSources,
                pageExcerpts = pageExcerpts,
                personalDocSnippets = personalDocSnippets,
                attachedPdfBytes = attachedPdfBytes,
                attachedPdfName = attachedPdfName,
                connectorsSummary = connectorsSummary,
                plainTextMode = plainTextMode,
                settings = settings
            )
        }

        val started = System.currentTimeMillis()
        val trace = mutableListOf<CoTTraceStep>()
        val usedCommands = mutableSetOf<String>()
        val usedConnectorReads = mutableSetOf<String>()
        val usedLabTools = mutableSetOf<String>()
        val usedWebQueries = mutableSetOf<String>()
        val collectedSources = webSources.toMutableList()

        val usedTools = mutableSetOf<String>()
        val usedSkills = mutableSetOf<String>()
        val toolsAvailable = autoSarvamToolsEnabled && onExecuteSarvamTool != null

        fun formatTrace(): String = buildString {
            trace.forEach { st ->
                appendLine("Step ${st.stepNumber} · Thought: ${st.thought}")
                if (!st.command.isNullOrBlank()) {
                    appendLine("$ ${st.command}")
                }
                if (!st.skillId.isNullOrBlank()) {
                    appendLine("◆ ${st.skillId} [SKILL.md loaded]")
                }
                if (!st.connectorTag.isNullOrBlank()) {
                    appendLine("⇄ ${st.connectorTag}")
                }
                if (!st.labTag.isNullOrBlank()) {
                    appendLine("◈ ${st.labTag}")
                }
                if (!st.webQuery.isNullOrBlank()) {
                    appendLine("◎ ${st.webQuery}")
                }
                if (!st.toolId.isNullOrBlank()) {
                    val args = st.toolInput.orEmpty().take(90)
                    val meta = st.toolMeta?.takeIf { it.isNotBlank() }?.let { " [$it]" }.orEmpty()
                    appendLine("⚙ ${st.toolId}($args)$meta")
                }
                if (!st.output.isNullOrBlank()) {
                    val limit = if (!st.labTag.isNullOrBlank()) 2600 else 1200
                    appendLine(st.output.take(limit))
                }
                appendLine()
            }
        }.trim()

        val baseContext = buildString {
            if (plainTextMode) {
                appendLine("OUTPUT FORMAT: Return 'reply' as pure PLAIN TEXT only (no markdown #, **, or backticks).")
            }
            if (skillsSummary.isNotBlank() && onLoadSkill != null) {
                appendLine("AVAILABLE AURA SKILLS (load one with Option C {\"done\":false,\"skill\":\"<id>\"} when relevant):")
                appendLine(skillsSummary)
                appendLine("LIMITLESS ALIASES: 'Aura Infinity'/Mugen -> aura-infinity | 'Six Eyes'/Rikugan -> aura-six-eyes | 'Aura Domain'/'Domain Expansion'/'Infinite Void' -> aura-domain | 'Aura Blue'/Ao -> aura-blue | 'Aura Red'/Aka -> aura-red | 'Hollow Purple'/Murasaki -> aura-hollow-purple | 'Aura RCT'/self-heal -> aura-rct | 'Aura Warp'/Shunkan -> aura-warp.")
            }
            if (toolsAvailable) {
                appendLine("AUTO SARVAM-105B-INSPIRED TOOLS: ON — Autonomously invoke any relevant tool via Option B (\"sarvam_tool\") when needed before answering.")
                appendLine(SarvamToolsEngine.buildCompactPromptCatalog())
            } else {
                appendLine("AUTO SARVAM-105B-INSPIRED TOOLS: OFF — Do NOT emit \"sarvam_tool\" inside CoT; only answer directly or use read-only CMD if needed.")
            }
            if (connectorsSummary.isNotBlank()) {
                appendLine("Available Connectors:\n$connectorsSummary")
            }
            if (workspaceContext.isNotEmpty()) {
                appendLine("Workspace root entries: ${workspaceContext.take(30).joinToString(", ")}")
            }
            if (personalDocSnippets.isNotEmpty()) {
                appendLine("Personal document matches:")
                personalDocSnippets.forEach { appendLine("- $it") }
            }
            if (!attachedFileText.isNullOrBlank()) {
                appendLine("Attached file context:\n$attachedFileText")
            }
            if (webSources.isNotEmpty()) {
                appendLine("Live Ranked Multi-Source Web Results (cite accurately using [1], [2]...):")
                webSources.forEachIndexed { idx, src ->
                    appendLine("[${idx + 1}] ${src.title} (${src.domain}): ${src.snippet}")
                }
            }
            if (pageExcerpts.isNotEmpty()) {
                appendLine("Deep Read Excerpts from Top Authoritative Pages:")
                pageExcerpts.forEachIndexed { idx, p ->
                    appendLine("--- Source [${idx + 1}]: ${p.title} (${p.domain}) ---\n${p.excerpt}")
                }
            }
            if (history.isNotEmpty()) {
                appendLine("Recent conversation:")
                history.takeLast(6).forEach { turn ->
                    appendLine("${turn.role.uppercase()}: ${turn.content.take(500)}")
                }
            }
            appendLine()
            append("USER REQUEST: $userMessage")
        }

        val autoFrontier = if (onExecuteLabTool != null) detectAutoFrontierLabTool(userMessage) else null
        if (autoFrontier != null) {
            Log.d(TAG, "Auto-detected frontier CoT tool: ${autoFrontier.first} for '$userMessage'")
        }

        fun friendlyLabAction(id: String): String = when (id.trim().lowercase()) {
            "pantheon" -> "4-Mind Debate"
            "chronos" -> "Future Simulator"
            "synapse" -> "Idea Mind Map"
            "swarm" -> "Team Bots"
            "device_context", "intent" -> "Device Info"
            "firewall_status", "firewall", "egress" -> "Privacy Log"
            "offline_stats", "offline" -> "Offline Mode"
            "dark_pattern_scan", "xray" -> "Scam Check"
            "ui_inspect" -> "Screen Check"
            "vault_status", "vault" -> "Safe Vault"
            else -> id
        }

        return try {
            val scratchpad = StringBuilder()
            var lastActionLabel = ""

            // Guaranteed auto-launch for decisions ("X ya Y", "job karu ki business"), what-ifs, and mind-maps
            // so the user NEVER gets a plain direct answer when the 4-Mind Debate / Future Sim / Mind Map fits.
            var startStep = 1
            if (autoFrontier != null && onExecuteLabTool != null) {
                val (autoId, autoInput) = autoFrontier
                val autoSig = "$autoId|${autoInput.lowercase()}"
                val friendlyName = friendlyLabAction(autoId)
                usedLabTools += autoSig
                lastActionLabel = friendlyName
                onStageUpdate("Running $friendlyName…", formatTrace())
                val (ok, outText) = onExecuteLabTool(autoId, autoInput)
                trace += CoTTraceStep(
                    stepNumber = 1,
                    thought = "Using $friendlyName to analyze the user's question deeply",
                    labTag = "$autoId · ${autoInput.take(36)}",
                    output = outText.take(2400),
                    exitCode = if (ok) 0 else 1
                )
                scratchpad.appendLine("Step 1 Thought: Running $friendlyName for \"$autoInput\"")
                scratchpad.appendLine("Step 1 Lab Tool: $autoId")
                scratchpad.appendLine("Step 1 Lab Output:\n${outText.take(3600)}")
                scratchpad.appendLine()
                onStageUpdate("Reading $friendlyName result…", formatTrace())
                startStep = 2
            }

            for (step in startStep..maxCotSteps) {
                currentCoroutineContext().ensureActive()
                val elapsedSoFar = System.currentTimeMillis() - started
                val forceFinalizeNow = step == maxCotSteps || (step > startStep && elapsedSoFar >= COT_TOTAL_BUDGET_MS)
                onStageUpdate(
                    when {
                        forceFinalizeNow && step > startStep -> "Wrapping up answer…"
                        lastActionLabel.isNotBlank() -> "Analyzing $lastActionLabel…"
                        step > 1 -> "Planning next step…"
                        else -> "Understanding your request…"
                    },
                    formatTrace()
                )

                val trimmedScratchpad = if (scratchpad.length > MAX_SCRATCHPAD_CHARS) {
                    "…(earlier steps trimmed for speed)…\n" + scratchpad.substring(scratchpad.length - MAX_SCRATCHPAD_CHARS)
                } else {
                    scratchpad.toString()
                }

                val stepPrompt = buildString {
                    appendLine(baseContext)
                    if (autoFrontier != null) {
                        appendLine()
                        if (autoFrontier.first == "pantheon") {
                            appendLine("NOTE: 4-Mind Debate has already executed below! STRICT FINAL CHAT REPLY RULES:\n1. DO NOT dump or list what each of the 4 minds said (all 4 minds' thoughts belong ONLY inside the CoT arrow, NOT repeated in the main chat!).\n2. Give ONLY a light, crisp explanation (2-3 short lines max) explaining why the Chief Justice picked the winner.\n3. State the ONE-sided **Final Verdict** clearly matching `WINNER:` (NEVER sit on the fence or say 'both are good').\n4. End the reply with this exact idea naturally in the user's language:\n   - English: \"According to me, you should choose <WINNER> — but at your own risk.\"\n   - Hinglish: \"Mere hisaab se tumhe <WINNER> choose karna chahiye — par apne risk pe.\"\n   - Hindi: \"मेरे हिसाब से तुम्हें <WINNER> चुनना चाहिए — लेकिन अपने रिस्क पर।\"\n   - Any other language: translate the exact same meaning naturally.")
                        } else {
                            appendLine("NOTE: ${friendlyLabAction(autoFrontier.first)} has already been executed below. Synthesize the real expert viewpoints/futures/insights clearly in your final reply (matching the user's language)!")
                        }
                    }
                    if (trimmedScratchpad.isNotEmpty()) {
                        appendLine()
                        appendLine("PREVIOUS CHAIN-OF-THOUGHT & TOOL OUTPUTS:")
                        append(trimmedScratchpad)
                    }
                    if (forceFinalizeNow) {
                        appendLine()
                        appendLine("FINAL STEP: Set \"done\": true and provide your complete, accurate final answer NOW using all observations above. Do NOT call another tool.")
                    }
                }

                val raw = try {
                    withTimeout(COT_STEP_TIMEOUT_MS) {
                        cotStepModel.generateContent(stepPrompt).text.orEmpty()
                    }
                } catch (e: TimeoutCancellationException) {
                    Log.w(TAG, "CoT step $step primary timed out; retrying with MINIMAL thinking fallback")
                    currentCoroutineContext().ensureActive()
                    withTimeout(COT_RETRY_TIMEOUT_MS) {
                        cotFallbackModel.generateContent(stepPrompt).text.orEmpty()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!isTransientAiFailure(e)) throw e
                    Log.w(TAG, "CoT step $step hit transient error (${e::class.simpleName}); retrying with fallback")
                    delay(450L)
                    currentCoroutineContext().ensureActive()
                    withTimeout(COT_RETRY_TIMEOUT_MS) {
                        cotFallbackModel.generateContent(stepPrompt).text.orEmpty()
                    }
                }

                val obj = extractJsonObject(raw)
                if (obj == null) {
                    val elapsed = System.currentTimeMillis() - started
                    return Result.success(
                        AgentTurnResponse(
                            reply = raw.trim(),
                            thought = formatTrace(),
                            engineUsed = if (trace.any { !it.command.isNullOrBlank() }) "Firebase • CoT+CMD" else "Firebase • Flash-Lite",
                            latencyMs = elapsed,
                            actions = emptyList(),
                            sources = webSources
                        )
                    )
                }

                val isDone = obj.optBoolean("done", true)
                val thought = obj.optString("thought", "").trim()
                val cmd = obj.optString("cmd", "").trim().takeIf { it.isNotBlank() && it != "null" }
                val skillId = obj.optString("skill", "").trim().takeIf { it.isNotBlank() && it != "null" }
                val toolObj = obj.optJSONObject("sarvam_tool")
                val toolId = toolObj?.optString("tool_id", "")?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                val toolInput = toolObj?.optString("input", "")?.trim().orEmpty()
                val toolLang = toolObj?.optString("target_lang", "")?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                val toolMode = toolObj?.optString("mode", "")?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                val toolSignature = toolId?.let { "$it|${toolInput.lowercase()}|${toolLang.orEmpty().lowercase()}|${toolMode.orEmpty().lowercase()}" }

                val connObj = obj.optJSONObject("connector_read")
                val connId = connObj?.optString("connector_id", "")?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                val connAction = connObj?.optString("connector_action", "")?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                val connPayload = connObj?.optString("payload_json", "{}")?.trim().orEmpty().ifBlank { "{}" }
                val connSig = if (connId != null && connAction != null) "$connId|$connAction|${connPayload.lowercase()}" else null

                val labObj = obj.optJSONObject("lab_tool")
                val labId = labObj?.optString("lab_id", "")?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                val labInput = labObj?.optString("input", "")?.trim().orEmpty()
                val labSig = labId?.let { "$it|${labInput.lowercase()}" }

                val webQuery = obj.optString("web_search", "").trim().takeIf { it.isNotBlank() && it != "null" }

                if (!isDone && onExecuteWebSearch != null && webQuery != null && step < maxCotSteps && webQuery.lowercase() !in usedWebQueries) {
                    usedWebQueries += webQuery.lowercase()
                    lastActionLabel = "web search (${webQuery.take(26)})"
                    onStageUpdate("Searching web · ${webQuery.take(36)}", formatTrace())
                    val deep = onExecuteWebSearch(webQuery)
                    deep.sources.forEach { src ->
                        if (collectedSources.none { it.url == src.url }) collectedSources += src
                    }
                    val formattedOut = buildString {
                        deep.sources.take(8).forEachIndexed { idx, s ->
                            appendLine("[${idx + 1}] ${s.title} (${s.domain}): ${s.snippet}")
                        }
                        if (deep.pageExcerpts.isNotEmpty()) {
                            appendLine()
                            deep.pageExcerpts.take(2).forEach { p ->
                                appendLine("Excerpt (${p.domain}): ${p.excerpt.take(700)}")
                            }
                        }
                    }.trim().ifBlank { "No web results found for \"$webQuery\"." }
                    trace += CoTTraceStep(
                        stepNumber = step,
                        thought = thought.ifBlank { "Searching web for $webQuery" },
                        webQuery = webQuery,
                        output = formattedOut,
                        exitCode = if (deep.sources.isNotEmpty()) 0 else 1
                    )
                    scratchpad.appendLine("Step $step Thought: $thought")
                    scratchpad.appendLine("Step $step Web Search: $webQuery")
                    scratchpad.appendLine("Step $step Results:\n${formattedOut.take(3200)}")
                    scratchpad.appendLine()
                    onStageUpdate("Found ${deep.sources.size} web sources · writing…", formatTrace())
                    continue
                }

                if (!isDone && onExecuteLabTool != null && labId != null && labSig != null && step < maxCotSteps && labSig !in usedLabTools) {
                    usedLabTools += labSig
                    val friendly = friendlyLabAction(labId)
                    val tag = if (labInput.isNotBlank()) "$labId · ${labInput.take(32)}" else labId
                    lastActionLabel = friendly
                    onStageUpdate("Running $friendly…", formatTrace())
                    val (ok, outText) = onExecuteLabTool(labId, labInput)
                    trace += CoTTraceStep(
                        stepNumber = step,
                        thought = thought.ifBlank { "Running $friendly" },
                        labTag = tag,
                        output = outText.take(2400),
                        exitCode = if (ok) 0 else 1
                    )
                    scratchpad.appendLine("Step $step Thought: $thought")
                    scratchpad.appendLine("Step $step Lab Tool: $tag")
                    scratchpad.appendLine("Step $step Lab Output:\n${outText.take(3600)}")
                    scratchpad.appendLine()
                    onStageUpdate("Got $friendly result…", formatTrace())
                    continue
                }

                if (!isDone && onExecuteReadOnlyConnector != null && connId != null && connAction != null && connSig != null && step < maxCotSteps && connSig !in usedConnectorReads) {
                    usedConnectorReads += connSig
                    val tag = "$connId · $connAction"
                    lastActionLabel = "$connId ($connAction)"
                    onStageUpdate("Checking $tag…", formatTrace())
                    val cRes = onExecuteReadOnlyConnector(connId, connAction, connPayload)
                    trace += CoTTraceStep(
                        stepNumber = step,
                        thought = thought.ifBlank { "Reading $tag" },
                        connectorTag = tag,
                        output = cRes.rawOutput.take(2400),
                        exitCode = if (cRes.success) 0 else 1
                    )
                    scratchpad.appendLine("Step $step Thought: $thought")
                    scratchpad.appendLine("Step $step Connector Read: $tag ($connPayload)")
                    scratchpad.appendLine("Step $step Connector Output (${cRes.summary}):\n${cRes.rawOutput.take(3600)}")
                    scratchpad.appendLine()
                    onStageUpdate("Checked $tag…", formatTrace())
                    continue
                }

                if (!isDone && onLoadSkill != null && skillId != null && step < maxCotSteps && skillId.lowercase() !in usedSkills) {
                    usedSkills += skillId.lowercase()
                    lastActionLabel = "skill $skillId"
                    onStageUpdate("Loading skill · $skillId", formatTrace())
                    val loaded = onLoadSkill(skillId)
                    val outText = loaded?.skillMd?.take(1800) ?: "Skill '$skillId' not found."
                    trace += CoTTraceStep(
                        stepNumber = step,
                        thought = thought.ifBlank { "Loading skill $skillId" },
                        skillId = skillId,
                        output = loaded?.description ?: "Skill not found",
                        exitCode = if (loaded != null) 0 else 1
                    )
                    scratchpad.appendLine("Step $step Thought: $thought")
                    scratchpad.appendLine("Step $step Loaded Skill: $skillId")
                    scratchpad.appendLine("SKILL.md Instructions:\n$outText")
                    scratchpad.appendLine()
                    onStageUpdate("Loaded skill · $skillId", formatTrace())
                    continue
                }

                if (!isDone && toolsAvailable && toolId != null && toolSignature != null && step < maxCotSteps && toolSignature !in usedTools) {
                    usedTools += toolSignature
                    val displayName = SarvamToolsEngine.specById(toolId)?.name ?: toolId
                    lastActionLabel = displayName
                    onStageUpdate("Using $displayName…", formatTrace())
                    val toolRes = onExecuteSarvamTool!!.invoke(toolId, toolInput, toolLang, toolMode)
                    trace += CoTTraceStep(
                        stepNumber = step,
                        thought = thought.ifBlank { "Using $displayName" },
                        toolId = toolId,
                        toolInput = toolInput,
                        toolMeta = toolRes.metaLine.ifBlank { if (toolRes.success) "${toolRes.latencyMs}ms" else "error" },
                        output = toolRes.output,
                        exitCode = if (toolRes.success) 0 else 1
                    )
                    scratchpad.appendLine("Step $step Thought: $thought")
                    scratchpad.appendLine("Step $step Sarvam Tool: $toolId (input=${toolInput.take(300)}, lang=${toolLang ?: "-"}, mode=${toolMode ?: "-"})")
                    scratchpad.appendLine("Step $step Tool Output (${if (toolRes.success) "success" else "error"}, ${toolRes.latencyMs}ms):\n${toolRes.output.take(3000)}")
                    scratchpad.appendLine()
                    onStageUpdate("Got $displayName output…", formatTrace())
                    continue
                }

                if (!isDone && cmd != null && step < maxCotSteps && cmd.lowercase() !in usedCommands) {
                    usedCommands += cmd.lowercase()
                    lastActionLabel = "command '${cmd.take(22)}'"
                    onStageUpdate("Running · $ $cmd", formatTrace())
                    val cmdResult = onExecuteReadOnlyCmd(cmd)
                    trace += CoTTraceStep(
                        stepNumber = step,
                        thought = thought.ifBlank { "Checking via terminal" },
                        command = cmd,
                        output = cmdResult.output,
                        exitCode = cmdResult.exitCode
                    )
                    scratchpad.appendLine("Step $step Thought: $thought")
                    scratchpad.appendLine("Step $step CMD: $cmd")
                    scratchpad.appendLine("Step $step Terminal Output (exit ${cmdResult.exitCode}):\n${cmdResult.output.take(3000)}")
                    scratchpad.appendLine()
                    onStageUpdate("Finished · $ ${cmd.take(24)}", formatTrace())
                    continue
                }

                // Converged to final reply
                if (thought.isNotBlank()) {
                    trace += CoTTraceStep(
                        stepNumber = step,
                        thought = thought
                    )
                }
                val reply = obj.optString("reply", "").ifBlank { thought.ifBlank { "Done." } }
                val topicTitle = obj.optString("topic_title", "").trim().takeIf { it.isNotBlank() && it != "null" }
                val followUpsArr = obj.optJSONArray("follow_ups") ?: JSONArray()
                val followUps = buildList {
                    for (i in 0 until followUpsArr.length()) {
                        val q = followUpsArr.optString(i, "").trim()
                        if (q.isNotBlank()) add(q.take(64))
                    }
                }.take(3)
                val actionsArr = obj.optJSONArray("actions") ?: JSONArray()
                val actions = buildList {
                    for (i in 0 until actionsArr.length()) {
                        val item = actionsArr.optJSONObject(i) ?: continue
                        AgentAction.fromJsonObject(item)?.let(::add)
                    }
                }
                val usedCmdCount = trace.count { !it.command.isNullOrBlank() }
                val usedToolCount = trace.count { !it.toolId.isNullOrBlank() }
                val usedSkillCount = trace.count { !it.skillId.isNullOrBlank() }
                val usedConnCount = trace.count { !it.connectorTag.isNullOrBlank() }
                val usedLabCount = trace.count { !it.labTag.isNullOrBlank() }
                val usedWebCount = trace.count { !it.webQuery.isNullOrBlank() }
                val elapsed = System.currentTimeMillis() - started
                val parts = buildList {
                    if (usedSkillCount > 0) add("$usedSkillCount Skill${if (usedSkillCount > 1) "s" else ""}")
                    if (usedLabCount > 0) add("$usedLabCount Lab")
                    if (usedConnCount > 0) add("$usedConnCount API")
                    if (usedWebCount > 0) add("$usedWebCount Web")
                    if (usedCmdCount > 0) add("$usedCmdCount CMD")
                    if (usedToolCount > 0) add("$usedToolCount Tool${if (usedToolCount > 1) "s" else ""}")
                }
                val engineLabel = if (parts.isNotEmpty()) "Firebase • CoT (${parts.joinToString(" + ")})" else "Firebase • Flash-Lite"
                return Result.success(
                    AgentTurnResponse(
                        reply = reply,
                        thought = formatTrace(),
                        engineUsed = engineLabel,
                        latencyMs = elapsed,
                        actions = actions,
                        topicTitle = topicTitle,
                        followUps = followUps,
                        sources = collectedSources
                    )
                )
            }

            Result.failure(IllegalStateException("Agent CoT loop ended without a final reply."))
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "CoT step timed out after ${trace.size} step(s); attempting fast synthesis fallback", e)
            val fallbackContext = buildString {
                if (!attachedFileText.isNullOrBlank()) appendLine(attachedFileText)
                if (trace.isNotEmpty()) {
                    appendLine("Collected tool outputs before timeout:")
                    trace.takeLast(5).forEach { t ->
                        val out = t.output?.take(2200).orEmpty()
                        if (out.isNotBlank()) {
                            val label = t.command ?: t.toolId ?: t.connectorTag ?: t.labTag ?: "Step ${t.stepNumber}"
                            appendLine("[$label]\n$out\n")
                        }
                    }
                }
            }.trim().ifBlank { null }
            val fastFallback = runCatching {
                respond(
                    userMessage = userMessage,
                    history = history,
                    workspaceContext = workspaceContext,
                    attachedFileText = fallbackContext,
                    webSources = collectedSources,
                    personalDocSnippets = personalDocSnippets,
                    attachedPdfBytes = attachedPdfBytes,
                    attachedPdfName = attachedPdfName,
                    connectorsSummary = connectorsSummary,
                    plainTextMode = plainTextMode,
                    settings = settings.copy(reasoningEffort = ReasoningEffort.FAST)
                )
            }.getOrNull()
            if (fastFallback != null && fastFallback.isSuccess) {
                fastFallback.map { it.copy(thought = formatTrace().ifBlank { it.thought }) }
            } else if (fallbackContext != null) {
                Result.success(
                    AgentTurnResponse(
                        reply = "Yeh content mila (fast summary timeout ho gaya tha, par file/tool output ready hai):\n\n${fallbackContext.take(3500)}",
                        thought = formatTrace(),
                        engineUsed = "Firebase • CoT (Partial)",
                        latencyMs = System.currentTimeMillis() - started,
                        actions = emptyList(),
                        sources = collectedSources
                    )
                )
            } else {
                Result.failure(Exception("CoT Agent timed out. Please try again."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "CoT Terminal loop failed; falling back to single-turn planner", e)
            val fallbackContext = buildString {
                if (!attachedFileText.isNullOrBlank()) appendLine(attachedFileText)
                if (trace.isNotEmpty()) {
                    trace.takeLast(5).forEach { t ->
                        val out = t.output?.take(2200).orEmpty()
                        if (out.isNotBlank()) appendLine("[Step ${t.stepNumber}] $out")
                    }
                }
            }.trim().ifBlank { null }
            respond(
                userMessage = userMessage,
                history = history,
                workspaceContext = workspaceContext,
                attachedFileText = fallbackContext,
                webSources = collectedSources,
                personalDocSnippets = personalDocSnippets,
                attachedPdfBytes = attachedPdfBytes,
                attachedPdfName = attachedPdfName,
                connectorsSummary = connectorsSummary,
                plainTextMode = plainTextMode,
                settings = settings
            )
        }
    }

    private val deckArchitectModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 8192
                temperature = 0.35f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content {
                text(
                    """
                    You are Aura's strict Executive Presentation & Report Architect.
                    Your ONLY job is to output a clean, topic-accurate, publication-ready slide/page blueprint in plain structured markdown — NEVER a chat reply!

                    STRICT NON-NEGOTIABLE RULES (violating ANY rule is a failure):
                    1. ZERO CHAT / ZERO META-TEXT: NEVER include greetings ("Sure", "Here is", "Haan bro", "Ye lo", "Certainly"), explanations, commentary, disclaimers, apologies, sign-offs, or follow-up questions anywhere in your output. Start IMMEDIATELY with `THEME:` on line 1.
                    2. NEVER COPY CONVERSATIONAL WORDING: If reference text contains chat phrases ("you asked", "as requested", "in this chat", "let me know", "bro", "hope this helps", "according to your prompt"), completely REMOVE and REWRITE them as crisp, objective presentation content.
                    3. ZERO RAW JSON / ZERO CODE FENCES: NEVER output ```chart, ```tiles, ```json, ``` code blocks, `{...}` JSON objects, or raw URLs. Use ONLY the native blueprint directives below.
                    4. EXACT SLIDE/PAGE COUNT: Produce EXACTLY the requested count of substantive slides/pages (separated by `\n---\n`). Every single slide/page must focus specifically on the topic — NO generic corporate filler ("Balance speed, quality, cost", "Identify bottlenecks early", "Align goals and scope").
                    5. LANGUAGE MATCHING: Use crisp, professional English unless the user explicitly requested Hindi/another language for the slides/document. Never write sloppy casual chat slang inside slides.
                    6. BREVITY & SCANNABILITY:
                       - Slide title: `# <Clear Action/Topic Title>` (3–8 words max).
                       - Optional subtitle: `SUBTITLE: <short 5–10 word framing line>`.
                       - Bullets: 3 to 5 bullets (`- ...`) per content slide. Each bullet MUST be concise (max 14 words), factual, and complete — NO walls of text or paragraphs!
                    7. REQUIRED STRUCTURE (adapt naturally for counts < 5):
                       - Slide 1 (Cover): `# <Exact Clean Title>`, `SUBTITLE: <concise tagline>`, `IMAGE_QUERY: <specific high-res photo subject>` (plus 1 short audience/date-free descriptor line if helpful).
                       - Slide 2 (Agenda / Overview): `# Agenda & Overview` with concise numbered roadmap matching the ACTUAL titles of the following slides.
                       - Content Slides: Rich, specific, distinct sub-topics answering the user's brief. Include:
                         * At least 1 slide with `KPI: Metric Label = Value | Metric Label = Value | Metric Label = Value` (3–4 grounded metrics; mark illustrative numbers as `(est.)`).
                         * At least 1 slide with `CHART: Category = Number | Category = Number | Category = Number | Category = Number` (4–6 numeric points; mark illustrative figures clearly in subtitle as `Estimated values`).
                         * At least 1 slide with a clean Markdown table (`| Column | Column | Column |` + `| --- | --- | --- |` + 3–5 concise rows).
                         * `IMAGE_QUERY: <specific high-resolution photographic subject>` on the cover AND 3–5 key content slides so real photos embed directly in-memory.
                         * If USER ATTACHED PHOTOS are listed, embed EVERY attached path on relevant slides using `![Short Caption](exact/path)`.
                       - Final Slide (Conclusion / Summary): `# Key Takeaways` with 3–5 concrete, topic-specific conclusions (no fluffy filler).
                    8. FACTUAL ACCURACY: Ground claims in the provided web search results, page excerpts, and reference material when supplied. Never mix in unrelated topics from prior conversation history.
                    9. ALLOWED DIRECTIVES ONLY:
                       `THEME:`, `SUBTITLE:`, `# Title`, `- Bullet`, `KPI:`, `CHART:`, `IMAGE_QUERY:`, `![Caption](path)`, Markdown `| tables |`, and `\n---\n` slide separators. Nothing else!
                    """.trimIndent()
                )
            }
        )
    }

    private val pdfDocumentArchitectModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 8192
                temperature = 0.2f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content {
                text(
                    """
                    You are Aura's strict, high-accuracy PDF Document Architect.
                    Your job is to output a clean, 100% factually accurate, well-structured PDF blueprint — NEVER chat chatter and NEVER invented corporate filler!

                    STRICT NON-NEGOTIABLE RULES:
                    1. GROUNDING & ACCURACY FIRST:
                       - If an attached PDF or reference source is provided (e.g. a worksheet, exam paper, notes, invoice, contract, article), READ IT CAREFULLY and verify EVERY question, number, name, date, formula, and answer directly against it.
                       - For Q&A / Answer Key / Study PDFs: answer EVERY question from the source completely and accurately in clear order (e.g. `- Q1: ...` / `- Answer 1: ...`). NEVER skip questions, NEVER guess falsely, and NEVER change facts!
                       - NEVER invent generic corporate fluff ("Strategic Context", "Implementation Roadmap", "Key Takeaways", fake KPI percentages, fake bar charts, or stock `IMAGE_QUERY:` tags) on Q&A, study notes, summaries, letters, or worksheets!
                    2. ZERO CHAT / ZERO CODE FENCES:
                       - Start IMMEDIATELY with `THEME:` on line 1 (`THEME: obsidian|midnight|emerald|terracotta|royal`), followed by `SUBTITLE: <concise subtitle>`.
                       - NEVER include greetings ("Sure", "Here is", "Haan bro"), meta-talk, follow-up questions, ```chart, ```tiles, ```json, or code fences.
                    3. CLEAN SECTION STRUCTURE:
                       - Separate major sections/pages cleanly with `\n---\n`.
                       - Start each section with `# Section Title` and optional `SUBTITLE: ...`.
                       - Use clear, complete `- ...` bullet items (do NOT artificially truncate answers at 14 words when a full explanation or answer needs 25–45 words!) and Markdown `| Col | Col |` tables where tabular layout helps.
                       - Only include `KPI:` or `CHART:` if real verified metrics exist in the data or the user explicitly asked for a visual business/data report.
                       - Only embed user-attached photos (`![Caption](exact/path)`) if USER ATTACHED PHOTOS are explicitly listed.
                    4. MATCH LANGUAGE: Write in the language requested by the user (English by default, Hindi/Hinglish if asked or if the source requires it).
                    5. ALLOWED DIRECTIVES ONLY:
                       `THEME:`, `SUBTITLE:`, `# Title`, `- Bullet`, Markdown `| tables |`, `KPI:`, `CHART:`, `![Caption](path)`, and `\n---\n`. Nothing else!
                    """.trimIndent()
                )
            }
        )
    }

    /**
     * Dedicated Presentation & Document Architect pass.
     * - PPTX uses strict executive slide layout (`deckArchitectModel`).
     * - PDF uses accuracy-first document layout (`pdfDocumentArchitectModel`) with full inline PDF
     *   grounding and verified assistant reply preservation so Q&A/answer PDFs are never corrupted.
     */
    suspend fun generateStructuredDeckContent(
        topic: String,
        format: String,
        targetSlides: Int,
        userRequest: String,
        referenceFacts: String = "",
        webSources: List<WebSource> = emptyList(),
        pageExcerpts: List<PageExcerpt> = emptyList(),
        attachedImagePaths: List<String> = emptyList(),
        draftOutline: String = "",
        attachedPdfBytes: ByteArray? = null,
        assistantReply: String = ""
    ): Result<String> {
        val cleanFormat = format.lowercase().trim().removePrefix(".")
        val isPdf = cleanFormat == "pdf"
        val count = targetSlides.coerceIn(1, 30)
        val unit = if (isPdf) "sections/pages" else "slides"
        val cleanTopic = topic.trim().ifBlank { userRequest.trim().take(60) }.ifBlank {
            if (isPdf) "Aura Document" else "Executive Presentation"
        }

        val prompt = buildString {
            if (isPdf) {
                appendLine("TASK: Create a factually accurate, complete, cleanly formatted PDF blueprint.")
                appendLine("EXACT TITLE: $cleanTopic")
                if (count >= 3) {
                    appendLine("TARGET PAGES/SECTIONS: Aim for roughly $count well-paced sections separated by `---` (or as many as needed to cover all source answers completely without padding).")
                } else {
                    appendLine("SECTIONS: Organize into clear `# Section Title` sections separated by `---` so every question/point fits completely with zero filler.")
                }
            } else {
                appendLine("TASK: Create an extraordinary, strictly formatted $count-$unit ${cleanFormat.uppercase()} blueprint.")
                appendLine("EXACT TITLE: $cleanTopic")
                appendLine("EXACT COUNT: Produce EXACTLY $count $unit separated by `---`.")
            }
            appendLine("USER BRIEF: ${userRequest.trim().take(900)}")
            appendLine("Pick the best matching line-1 directive: THEME: obsidian|midnight|emerald|terracotta|royal")
            if (attachedPdfBytes != null) {
                appendLine()
                appendLine("SOURCE PDF ATTACHED INLINE: Read EVERY page, question, table, and detail of the attached PDF carefully and make sure your PDF content answers/reflects it 100% accurately.")
            }
            if (attachedImagePaths.isNotEmpty()) {
                appendLine()
                appendLine("USER ATTACHED PHOTOS (embed EVERY one using exact markdown ![Short Caption](path)):")
                attachedImagePaths.forEachIndexed { i, p ->
                    appendLine("- Photo ${i + 1}: $p")
                }
            }
            if (webSources.isNotEmpty()) {
                appendLine()
                appendLine("VERIFIED WEB SEARCH FACTS (ground data & numbers accurately in these):")
                webSources.take(10).forEachIndexed { i, s ->
                    appendLine("[${i + 1}] ${s.title} (${s.domain}): ${s.snippet.take(280)}")
                }
            }
            if (pageExcerpts.isNotEmpty()) {
                appendLine()
                appendLine("DEEP WEB EXCERPTS (extract real facts, dates, metrics & details):")
                pageExcerpts.take(3).forEachIndexed { i, ex ->
                    appendLine("--- [${i + 1}] ${ex.title} ---\n${ex.excerpt.take(1500)}")
                }
            }
            if (referenceFacts.isNotBlank()) {
                appendLine()
                appendLine("REFERENCE FACTS / SOURCE DOCUMENT TEXT (preserve all facts, questions, numbers & answers accurately; NEVER invent false info):")
                appendLine(referenceFacts.take(if (isPdf) 8000 else 3800))
            }
            if (assistantReply.isNotBlank() && isPdf) {
                appendLine()
                appendLine("VERIFIED DRAFT SOLUTIONS / EXPLANATION (preserve accurate answers & details, stripping only conversational greetings/chatter):")
                appendLine(assistantReply.take(12000))
            }
            if (draftOutline.isNotBlank()) {
                appendLine()
                appendLine("AGENT DRAFT CONTENT (keep accurate details & structured answers; fix formatting and discard any chat chatter):")
                appendLine(draftOutline.take(if (isPdf) 12000 else 2800))
            }
            appendLine()
            appendLine("OUTPUT NOW: Line 1 MUST start with `THEME:`. Output ONLY the clean structured blueprint separated by `---`.")
        }

        val modelToUse = if (isPdf) pdfDocumentArchitectModel else deckArchitectModel
        val labelToUse = if (isPdf) "Firebase • PDF Architect" else "Firebase • Deck Architect"
        val requestContent = content {
            if (attachedPdfBytes != null && attachedPdfBytes.isNotEmpty()) {
                inlineData(attachedPdfBytes, "application/pdf")
            }
            text(prompt)
        }

        return try {
            val (raw, _) = runModelsWithFallback(
                primary = modelToUse,
                fallback = modelToUse,
                primaryLabel = labelToUse
            ) { model ->
                model.generateContent(requestContent).text.orEmpty()
            }
            val cleaned = raw.trim()
                .removePrefix("```markdown")
                .removePrefix("```md")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            if (cleaned.length < 40) {
                Result.failure(IllegalStateException("Deck architect returned empty content."))
            } else {
                // Ensure we start directly at THEME: or # heading (drop any accidental preamble line)
                val lines = cleaned.lines()
                val startIdx = lines.indexOfFirst { l ->
                    val t = l.trim()
                    t.startsWith("THEME:", ignoreCase = true) ||
                        t.startsWith("SUBTITLE:", ignoreCase = true) ||
                        t.startsWith("#")
                }
                val finalOut = if (startIdx > 0) lines.drop(startIdx).joinToString("\n").trim() else cleaned
                Result.success(finalOut)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Deck architect generation failed", e)
            Result.failure(e)
        }
    }

    /**
     * Deterministically routes decision/comparison ("X ya Y", "job karu ki business"),
     * hypothetical ("what if", "agar main"), and mind-map/conflict requests into the real
     * Aura Tools (4-Mind Debate, Future Sim, Idea Mind Map) right inside CoT so they ALWAYS fire.
     */
    private fun detectAutoFrontierLabTool(userMessage: String): Pair<String, String>? {
        val raw = userMessage.trim()
        val lower = raw.lowercase()
        if (raw.length < 6) return null

        // Skip document/UI/email action commands so we don't hijack PPTX/Gmail/UI tasks
        val skipTriggers = listOf(
            "ppt", "pptx", "pdf", "docx", "slide", "email", "gmail", "mail bhej", "inbox",
            "calendar", "alarm", "timer", "open ", "kholo", "khol do", "setting", "wifi",
            "bluetooth", "file ", "folder", "meta ", "stat ", "unzip"
        )
        if (skipTriggers.any { lower.contains(it) }) return null

        // 1. Future Simulator (Chronos)
        val futurePatterns = listOf(
            Regex("""\bwhat\s+if\b"""),
            Regex("""\bagar\s+(?:main|mai|mein|hum|me)\b"""),
            Regex("""\bkya\s+hoga\s+agar\b"""),
            Regex("""\bfuture\s+(?:sim|kya\s+hoga|dekh)\b"""),
            Regex("""\bsimulate\b.*\bfuture\b"""),
            Regex("""\bparallel\s+future""")
        )
        if (futurePatterns.any { it.containsMatchIn(lower) }) {
            return "chronos" to raw
        }

        // 2. Idea Mind Map (Synapse)
        val mapPatterns = listOf(
            Regex("""\bmind\s*-?\s*map\b"""),
            Regex("""\bcontradiction"""),
            Regex("""\bconflict\s+(?:check|spot|find)\b"""),
            Regex("""\borganize\s+my\s+(?:thoughts|ideas|notes)\b"""),
            Regex("""\bconnect\s+(?:my|these)\s+ideas\b""")
        )
        if (mapPatterns.any { it.containsMatchIn(lower) }) {
            return "synapse" to raw
        }

        // 3. 4-Mind Debate (Pantheon) — catches Hinglish & English choices like
        //    "freefire khelu ya roblox", "job karu ki business", "iphone or android", "X vs Y"
        val debatePatterns = listOf(
            Regex("""\b\w+\s+(?:karu|khelu|lu|lelu|jau|khao|padhu|banau|dekhu|rakhu|seekhu|chunu|bechu|kharidu|karoon|kheloon)\s+(?:ya|ki|or)\s+\w+"""),
            Regex("""\b\w+\s+(?:ya|or|vs\.?|versus)\s+\w+\b"""),
            Regex("""\bshould\s+i\b"""),
            Regex("""\bwhich\s+(?:one\s+)?(?:is\s+better|should\s+i)\b"""),
            Regex("""\bkaunsa\s+(?:better|acha|accha|best|lu|khelu|karu)\b"""),
            Regex("""\bdebate\b"""),
            Regex("""\b4\s*-?\s*mind\b"""),
            Regex("""\bpantheon\b"""),
            Regex("""\bhelp\s+me\s+decide\b""")
        )
        // Guard against casual "or" inside non-choice questions (require a short choice prompt OR explicit decision cue)
        val hasStrongCue = debatePatterns.filterIndexed { i, _ -> i != 1 }.any { it.containsMatchIn(lower) }
        val hasShortChoicePair = debatePatterns[1].containsMatchIn(lower) && raw.length <= 120 && !lower.startsWith("what is ") && !lower.startsWith("explain ")
        if (hasStrongCue || hasShortChoicePair) {
            return "pantheon" to raw
        }

        return null
    }

    private fun extractJsonObject(raw: String): JSONObject? {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val s = cleaned.indexOf('{')
        val e = cleaned.lastIndexOf('}')
        if (s < 0 || e <= s) return null
        return runCatching { JSONObject(cleaned.substring(s, e + 1)) }.getOrNull()
    }

    private fun isTransientAiFailure(e: Throwable): Boolean {
        if (e is RequestTimeoutException ||
            e is QuotaExceededException ||
            e is SerializationException ||
            e is IOException
        ) {
            return true
        }
        val combinedMessage = buildString {
            append(e.message.orEmpty())
            e.cause?.message?.let {
                append(' ')
                append(it)
            }
        }.lowercase()

        if ("app check" in combinedMessage || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(combinedMessage)) {
            return false
        }
        if (e is UnknownException) {
            return true
        }
        if (e is ServerException) {
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(combinedMessage) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in combinedMessage }
        }
        return false
    }

    private fun formatAiError(e: Throwable, fallback: String): String {
        val causeMsg = e.cause?.localizedMessage?.takeIf { it.isNotBlank() }
        val base = e.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
        return if (e is UnknownException && causeMsg != null && causeMsg !in base) {
            "$base ($causeMsg)"
        } else {
            base
        }
    }

    private suspend fun collectTextWithUnaryFallback(
        model: GenerativeModel,
        inputContent: Content,
        onChunk: ((String) -> Unit)? = null
    ): String {
        return try {
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk?.invoke(buffer.toString())
                }
            }
            val streamed = buffer.toString()
            if (streamed.isNotBlank()) {
                streamed
            } else {
                currentCoroutineContext().ensureActive()
                val unary = model.generateContent(inputContent).text.orEmpty()
                if (unary.isNotBlank()) onChunk?.invoke(unary)
                unary
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val combined = "${e.message.orEmpty()} ${e.cause?.message.orEmpty()}".lowercase()
            val isHardConfigError = "app check" in combined || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(combined)
            if (!isHardConfigError) {
                Log.w(TAG, "Stream hit ${e::class.simpleName}; retrying unary generateContent", e)
                currentCoroutineContext().ensureActive()
                delay(400L)
                val unary = model.generateContent(inputContent).text.orEmpty()
                if (unary.isNotBlank()) {
                    onChunk?.invoke(unary)
                }
                unary
            } else {
                throw e
            }
        }
    }

    private suspend fun runWithFallback(
        effort: ReasoningEffort,
        block: suspend (GenerativeModel) -> String
    ): Pair<String, String> {
        val primary = if (effort == ReasoningEffort.THINK) primaryReasonModel else primaryFastModel
        val label = if (effort == ReasoningEffort.THINK) "Firebase • Flash-Lite Reason" else "Firebase • Flash-Lite"
        return runModelsWithFallback(
            primary = primary,
            fallback = fallbackModel,
            primaryLabel = label,
            block = block
        )
    }

    private suspend fun runModelsWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryLabel: String,
        block: suspend (GenerativeModel) -> String
    ): Pair<String, String> {
        try {
            val text = withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
            if (text.isNotBlank()) return text to primaryLabel
            Log.w(TAG, "Primary model returned blank text; retrying fallback after brief backoff")
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error (${e::class.simpleName}); retrying fallback", e)
        }
        delay(650L)
        currentCoroutineContext().ensureActive()
        val fallbackText = withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
        return fallbackText to "Firebase • Flash-Lite"
    }

    private suspend fun callFirebaseWithFailover(
        contextualPrompt: String,
        history: List<ChatTurnContext>,
        effort: ReasoningEffort,
        webSources: List<WebSource>,
        attachedPdfBytes: ByteArray? = null,
        attachedImageBitmaps: List<Bitmap> = emptyList(),
        onPartialReply: (String) -> Unit
    ): Result<AgentTurnResponse> {
        val started = System.currentTimeMillis()
        return try {
            val trimmedHistory = history.takeLast(10).map { turn ->
                content(role = if (turn.role == "user") "user" else "model") {
                    text(turn.content)
                }
            }
            val messageContent = content(role = "user") {
                if (attachedPdfBytes != null) {
                    inlineData(bytes = attachedPdfBytes, mimeType = "application/pdf")
                }
                attachedImageBitmaps.forEach { bmp ->
                    if (!bmp.isRecycled) image(bmp)
                }
                text(contextualPrompt)
            }
            val (rawJson, modelLabel) = runWithFallback(effort) { model ->
                val chat = model.startChat(history = trimmedHistory)
                try {
                    val buffer = StringBuilder()
                    chat.sendMessageStream(messageContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            extractPartialReply(buffer.toString())?.let(onPartialReply)
                        }
                    }
                    val streamed = buffer.toString()
                    if (streamed.isNotBlank()) {
                        streamed
                    } else {
                        currentCoroutineContext().ensureActive()
                        chat.sendMessage(messageContent).text.orEmpty()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (e is UnknownException || e is SerializationException) {
                        Log.w(TAG, "Chat stream hit ${e::class.simpleName}; retrying unary sendMessage", e)
                        currentCoroutineContext().ensureActive()
                        chat.sendMessage(messageContent).text.orEmpty()
                    } else {
                        throw e
                    }
                }
            }
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Firebase AI returned an empty response."))
            }
            val elapsed = System.currentTimeMillis() - started
            Result.success(AgentTurnResponse.fromJson(rawJson, modelLabel, elapsed, webSources))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Firebase AI chat timed out after fallback attempt", e)
            Result.failure(Exception("Firebase AI request timed out. Please try again or use Offline Shortcuts."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI chat failed (cause=${e.cause?.javaClass?.simpleName})", e)
            Result.failure(Exception(formatAiError(e, "Firebase AI Logic request failed.")))
        }
    }

    private fun extractPartialReply(partialJson: String): String? {
        val keyIndex = partialJson.indexOf("\"reply\"")
        if (keyIndex < 0) return null
        val colonIndex = partialJson.indexOf(':', keyIndex + 7)
        if (colonIndex < 0) return null
        val quoteStart = partialJson.indexOf('"', colonIndex + 1)
        if (quoteStart < 0) return null

        val sb = StringBuilder()
        var i = quoteStart + 1
        while (i < partialJson.length) {
            val ch = partialJson[i]
            if (ch == '\\' && i + 1 < partialJson.length) {
                when (partialJson[i + 1]) {
                    'n' -> sb.append('\n')
                    't' -> sb.append('\t')
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    else -> sb.append(partialJson[i + 1])
                }
                i += 2
            } else if (ch == '"') {
                break
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString().takeIf { it.isNotEmpty() }
    }

    /**
     * Multimodal Firebase AI Logic Vision analysis for live captured app screens or picked screenshots.
     * Uses gemini-3.5-flash-lite (LOW thinking -> MINIMAL thinking failover).
     */
    suspend fun analyzeScreenImage(
        bitmap: Bitmap,
        question: String,
        appLabel: String? = null,
        onPartialReply: (String) -> Unit = {}
    ): Result<AgentTurnResponse> {
        val started = System.currentTimeMillis()
        val visionPrompt = buildString {
            appendLine("You are Aura Screen Vision powered by Firebase AI Logic.")
            if (!appLabel.isNullOrBlank()) {
                appendLine("The user opened the Android app: $appLabel.")
            }
            appendLine("Look carefully at the attached screen image and read all visible text, buttons, media, messages, notifications, numbers, and UI state accurately.")
            appendLine("Answer clearly and concisely in clean Markdown (bullet points where helpful). Suggest practical next steps the user can take.")
            appendLine("If the screenshot looks black or blank, explain clearly that the app may block screen capture (FLAG_SECURE/DRM) and suggest picking a photo or describing it.")
            appendLine("Respond in the same language as the user's question (English, Hindi, or Hinglish).")
            appendLine()
            append("User question: ${question.ifBlank { "What is shown on this screen? Summarize the key content and next actions." }}")
        }

        val inputContent = content {
            image(bitmap)
            text(visionPrompt)
        }

        return try {
            val (rawText, modelLabel) = runModelsWithFallback(
                primary = visionPrimaryModel,
                fallback = visionFallbackModel,
                primaryLabel = "Firebase • Flash-Lite"
            ) { visionModel ->
                collectTextWithUnaryFallback(visionModel, inputContent, onPartialReply)
            }
            if (rawText.isBlank()) {
                return Result.failure(IllegalStateException("Firebase Vision returned an empty analysis."))
            }
            val elapsed = System.currentTimeMillis() - started
            Result.success(
                AgentTurnResponse(
                    reply = rawText.trim(),
                    thought = if (!appLabel.isNullOrBlank()) "Inspected $appLabel screen via Firebase Vision." else "Inspected screenshot via Firebase Vision.",
                    engineUsed = "$modelLabel • Vision",
                    latencyMs = elapsed,
                    actions = emptyList()
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Firebase Vision timed out after fallback attempt", e)
            Result.failure(Exception("Screen analysis timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Vision failed (cause=${e.cause?.javaClass?.simpleName})", e)
            Result.failure(Exception(formatAiError(e, "Firebase Vision request failed.")))
        }
    }

    private val visionPrimaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val visionFallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val uiControlStepSchema = Schema.obj(
        properties = mapOf(
            "thought" to Schema.string(description = "Brief observation of current screen and why this next step makes progress"),
            "action_type" to Schema.enumeration(
                values = listOf(
                    "click_element", "tap", "long_press", "type_text",
                    "scroll", "open_app", "back", "home", "recents", "wait", "done", "ask_user"
                ),
                description = "Single next Android UI action to execute"
            ),
            "element_index" to Schema.integer(description = "Index [N] from the UI element tree when using click_element or type_text", nullable = true),
            "x" to Schema.integer(description = "Normalized X coordinate (0..1000) when using tap or long_press", nullable = true),
            "y" to Schema.integer(description = "Normalized Y coordinate (0..1000) when using tap or long_press", nullable = true),
            "text" to Schema.string(description = "Text to type when action_type is type_text", nullable = true),
            "submit" to Schema.boolean(description = "True to press Search/Enter/Send after typing", nullable = true),
            "direction" to Schema.string(
                description = "Scroll direction (down, up, left, right) when action_type is scroll",
                nullable = true
            ),
            "app_name" to Schema.string(description = "App label when action_type is open_app", nullable = true),
            "summary" to Schema.string(description = "Short human-readable description of this step or final outcome/question")
        ),
        optionalProperties = listOf(
            "element_index", "x", "y", "text", "submit", "direction", "app_name"
        )
    )

    private fun buildUiControlConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = uiControlStepSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val uiControlSystemInstruction by lazy {
        content {
            text(
                """
                You are Aura UI Controller — an autonomous Android screen agent like Claude Computer Use, powered by Firebase AI Logic.
                On each turn you receive:
                1. The user's goal
                2. Recent actions taken so far
                3. The current Android screen's indexed Accessibility UI elements AND/OR screenshot image

                Always return a single JSON object with keys: thought, action_type, element_index (int or null), x (0..1000 or null), y (0..1000 or null), text (string or null), submit (bool or null), direction ("down"|"up"|"left"|"right" or null), app_name (string or null), summary.

                Choose ONE exact next action to move toward the goal:
                - Prefer `click_element` with `element_index` when an exact matching button, tab, search bar, or link is listed in the UI element tree.
                - Use `tap` with normalized `x` (0..1000) and `y` (0..1000) when clicking visual elements (cards, thumbnails, WebView targets, icons) from the screenshot or element coordinates.
                - Use `type_text` with `element_index` (of the editable input), `text`, and `submit=true` when entering searches or messages.
                - Use `scroll` (`down`, `up`, `left`, `right`) if the target element isn't visible yet.
                - Use `open_app` to switch to a needed app, `back` / `home` to navigate, or `wait` if the page is still loading/splash screen.
                - Do NOT emit `done` just because the target app opened! Actively perform the clicks, typing, or scrolling requested by the user goal first.
                - Emit `done` with a clear `summary` ONLY once you visually verify on screen that the goal is complete.
                - SAFETY RULE: NEVER enter credentials, PINs, OTPs, payment details, or confirm real-money purchases, account deletions, or irreversible sends without user confirmation — emit `ask_user` instead and explain what the user should confirm or enter.
                - Never repeat the exact same failed click more than twice; try a different element, coordinate tap, or scroll.
                """.trimIndent()
            )
        }
    }

    private val uiControlPrimaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildUiControlConfig(ThinkingLevel.LOW),
            systemInstruction = uiControlSystemInstruction
        )
    }

    private val uiControlFallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildUiControlConfig(ThinkingLevel.MINIMAL),
            systemInstruction = uiControlSystemInstruction
        )
    }

    // Schema-free fallback for cases where strict structured output rejects a multimodal request.
    private val uiControlPlainJsonModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = uiControlSystemInstruction
        )
    }

    suspend fun planNextUiStep(
        goal: String,
        stepNumber: Int,
        maxSteps: Int,
        previousSteps: List<String>,
        snapshot: ScreenSnapshot
    ): Result<Pair<UiControlStepDecision, String>> {
        val promptText = buildString {
            appendLine("USER GOAL: $goal")
            if (maxSteps > 0) {
                appendLine("STEP: $stepNumber of $maxSteps")
            } else {
                appendLine("STEP: $stepNumber (dynamic mode — no fixed step limit; continue carefully until the goal is genuinely complete or needs user input)")
            }
            if (previousSteps.isNotEmpty()) {
                appendLine("PREVIOUS STEPS:")
                previousSteps.takeLast(12).forEach { appendLine("- $it") }
            }
            appendLine()
            append(snapshot.formattedTreeText())
        }

        val inputContent = content {
            snapshot.bitmap?.let { image(it) }
            text(promptText)
        }

        val primaryFailure: Exception? = try {
            val (rawJson, modelLabel) = runModelsWithFallback(
                primary = uiControlPrimaryModel,
                fallback = uiControlFallbackModel,
                primaryLabel = "Firebase • Flash-Lite"
            ) { model ->
                collectTextWithUnaryFallback(model, inputContent)
            }
            val parsed = UiControlStepDecision.fromJson(rawJson)
            if (parsed != null) {
                return Result.success(parsed to "$modelLabel • UI Control")
            }
            IllegalStateException("UI Controller returned invalid step JSON.")
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "UI Control structured step timed out; trying plain JSON fallback", e)
            e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "UI Control structured step failed (${e::class.simpleName}); trying fallback", e)
            e
        }

        // Fallback 1: Multimodal call WITHOUT strict responseSchema (unary)
        val plainRes = runCatching {
            currentCoroutineContext().ensureActive()
            delay(500L)
            val rawJson = withTimeout(PRIMARY_TIMEOUT_MS) {
                uiControlPlainJsonModel.generateContent(inputContent).text.orEmpty()
            }
            UiControlStepDecision.fromJson(rawJson)
        }.getOrNull()
        if (plainRes != null) {
            return Result.success(plainRes to "Firebase • Flash-Lite • UI Control")
        }

        // Fallback 2: UI-tree-only call (no image) when accessibility nodes are available
        if (snapshot.nodes.isNotEmpty()) {
            val treeOnlyRes = runCatching {
                currentCoroutineContext().ensureActive()
                delay(400L)
                val treeOnlyContent = content { text(promptText) }
                val rawJson = withTimeout(PRIMARY_TIMEOUT_MS) {
                    uiControlPlainJsonModel.generateContent(treeOnlyContent).text.orEmpty()
                }
                UiControlStepDecision.fromJson(rawJson)
            }.getOrNull()
            if (treeOnlyRes != null) {
                return Result.success(treeOnlyRes to "Firebase • Flash-Lite • UI Tree")
            }
        }

        val err = primaryFailure ?: IllegalStateException("UI Control step failed.")
        Log.e(TAG, "UI Control step failed after all fallbacks (cause=${err.cause?.javaClass?.simpleName}: ${err.cause?.message})", err)
        return Result.failure(Exception(formatAiError(err, "UI Control step failed.")))
    }

    private val darkPatternModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 3072
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content {
                text(
                    """
                    You are Aura Shield — a ruthless, pro-consumer Dark-Pattern & Fine-Print X-Ray analyst.
                    Your job is strictly on the user's side: expose hidden subscription traps, Roach Motel cancellations, forced continuity/auto-renewals, confirmshaming, drip/hidden pricing, perpetual licenses, broad data sharing/ad broker clauses, binding arbitration waivers, and artificial urgency in Terms of Service, Privacy Policies, checkout flows, or app screenshots.

                    Return ONLY a single valid JSON object (no markdown fences) with these keys:
                    {
                      "manipulation_score": 0 to 100 integer,
                      "verdict": "Clean" | "Watch Out" | "High Friction" | "Predatory",
                      "tldr": "Crisp 2-sentence plain-language summary of what the company is actually trying to do",
                      "hidden_risks": ["short bullet 1", "short bullet 2"],
                      "findings": [
                        {
                          "pattern_name": "Short name of dark pattern or trap clause",
                          "severity": "high" | "medium" | "low",
                          "quote": "Short exact quote or visual label found",
                          "why_it_hurts": "Plain-language consumer impact",
                          "counter_move": "Concrete step the user can take right now to protect themselves"
                        }
                      ],
                      "pushback_subject": "Concise subject line for a cancellation/opt-out/data-deletion email",
                      "pushback_body": "Polite, firm ready-to-send email citing consumer privacy/cancellation rights (GDPR / India DPDP / FTC) and requesting written confirmation"
                    }

                    Match the user's language if the text is in Hindi/Hinglish; otherwise use crisp clear English.
                    If the content is genuinely fair and clean, give a low score and empty findings rather than inventing fake issues.
                    """.trimIndent()
                )
            }
        )
    }

    /**
     * Scans fine-print text or a screenshot for consumer-hostile dark patterns.
     * Caller should run LocalPrivacyScrubber before calling with raw text so PII never leaves the phone.
     */
    suspend fun analyzeDarkPatterns(
        text: String?,
        bitmap: Bitmap? = null,
        sourceLabel: String,
        scrubbedCount: Int = 0
    ): Result<DarkPatternAuditReport> {
        val prompt = buildString {
            appendLine("SOURCE: $sourceLabel")
            if (!text.isNullOrBlank()) {
                appendLine("CONTENT TO AUDIT (PII already scrubbed locally):")
                appendLine(text.take(14_000))
            } else {
                appendLine("Audit the attached screenshot for checkout/subscription dark patterns, hidden auto-renewals, forced consent, privacy traps, or misleading buttons.")
            }
        }
        val input = content {
            bitmap?.let { image(it) }
            text(prompt)
        }
        return try {
            val rawJson = withTimeout(PRIMARY_TIMEOUT_MS) {
                try {
                    darkPatternModel.generateContent(input).text.orEmpty()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!isTransientAiFailure(e)) throw e
                    delay(600L)
                    currentCoroutineContext().ensureActive()
                    darkPatternModel.generateContent(input).text.orEmpty()
                }
            }
            val parsed = DarkPatternAuditReport.fromJson(
                rawJson = rawJson,
                sourceLabel = sourceLabel,
                scrubbedCount = scrubbedCount,
                engineUsed = "Firebase • Flash-Lite • X-Ray"
            ) ?: return Result.failure(IllegalStateException("X-Ray returned unreadable output."))
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Dark-Pattern X-Ray AI failed; checking offline fallback", e)
            if (!text.isNullOrBlank()) {
                Result.success(OfflineDarkPatternScanner.scan(text, sourceLabel, scrubbedCount))
            } else {
                Result.failure(Exception(formatAiError(e, "Dark-Pattern X-Ray analysis failed.")))
            }
        }
    }

    private val codeVerifyModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 8192
                temperature = 0.1f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            },
            systemInstruction = content {
                text(
                    "You are a Principal Software Engineer & Strict Static Code Verifier. " +
                        "Inspect the provided draft source file for ANY bug: syntax errors, missing/wrong imports, " +
                        "undefined variables, type/nullability mismatches, unclosed brackets/quotes, indentation bugs, " +
                        "off-by-one/logic errors, resource leaks, security flaws, or incomplete TODO/placeholder stubs. " +
                        "Fix every issue and return ONLY the complete, clean, runnable final source code — " +
                        "NO explanations, NO markdown code fences, NO conversational text."
                )
            }
        )
    }

    /**
     * Runs a dedicated HIGH-thinking, low-temperature static verification & polish pass
     * on generated code files so saved coding files are significantly more accurate and runnable.
     */
    suspend fun verifyAndPolishCode(
        fileName: String,
        format: String,
        draftCode: String,
        title: String
    ): String {
        val cleanDraft = DocumentExportEngine.stripCodeFences(draftCode).trim()
        if (cleanDraft.isBlank() || cleanDraft.length > 28_000) return cleanDraft
        val prompt = buildString {
            appendLine("FILE: $fileName.$format")
            if (title.isNotBlank()) appendLine("PURPOSE: $title")
            appendLine("TASK: Verify, debug, complete any placeholders, and return ONLY the final runnable .$format source code.")
            appendLine()
            append(cleanDraft)
        }
        return try {
            val verified = withTimeout(35_000L) {
                codeVerifyModel.generateContent(prompt).text.orEmpty()
            }
            val stripped = DocumentExportEngine.stripCodeFences(verified).trim()
            if (stripped.length >= (cleanDraft.length * 0.45).toInt() && stripped.isNotBlank()) {
                stripped
            } else {
                cleanDraft
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Code verify pass skipped for $fileName.$format (${e::class.simpleName})", e)
            cleanDraft
        }
    }
}
