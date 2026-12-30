package com.example.core

/**
 * Single source of truth for Aura Chat's release history and "What's New" self-awareness.
 *
 * Whenever a new update ships, add a new [AuraReleaseEntry] at index 0 of [releases] and bump
 * [CURRENT_VERSION] / [CURRENT_RELEASE_DATE]. Both the AI system prompts (online + CoT),
 * [OfflineCommandParser], and the in-app What's New UI read directly from this manifest so
 * Aura always knows accurately what changed in every update.
 */
data class AuraReleaseFeature(
    val title: String,
    val detail: String,
    val tag: String
)

data class AuraReleaseEntry(
    val version: String,
    val date: String,
    val headline: String,
    val features: List<AuraReleaseFeature>
)

object AuraReleaseManifest {
    const val CURRENT_VERSION = "2.13.0"
    const val CURRENT_RELEASE_DATE = "Dec 2026"

    val releases: List<AuraReleaseEntry> = listOf(
        AuraReleaseEntry(
            version = "2.13.0",
            date = "Dec 2026",
            headline = "3 Engines Big AI Apps Miss + 6 Rare Decision & Focus Skills",
            features = listOf(
                AuraReleaseFeature(
                    title = "Mental Model Switchboard (4 Lenses)",
                    detail = "View one dilemma through Feynman, Chanakya, Taleb & Jobs side-by-side with conviction bars, biggest clash & golden intersection move.",
                    tag = "NEW"
                ),
                AuraReleaseFeature(
                    title = "Sunk-Cost Breaker & Regret Test",
                    detail = "Runs Bezos 80-Year Regret Test + Sunk-Cost Guillotine with an animated Quit vs Double-Down tug-of-war bar and direct exit script.",
                    tag = "LAB"
                ),
                AuraReleaseFeature(
                    title = "Tough Panel Pitch Roaster",
                    detail = "A Skeptical VC, Bored User & Strict Reviewer brutally score Hook/Clarity/Proof/Moat, rewrite your weakest line & fire 3 kill-shot questions.",
                    tag = "AGENT"
                ),
                AuraReleaseFeature(
                    title = "6 Rare Anti-Slop Skills (@ Menu)",
                    detail = "Added chanakya-strategy-lens, feynman-zero-jargon, sunk-cost-guillotine, vc-pitch-roaster, decision-memo-amazon & anti-dopamine-reset.",
                    tag = "SKILLS"
                )
            )
        ),
        AuraReleaseEntry(
            version = "2.12.0",
            date = "Dec 2026",
            headline = "Blox Fruits Power Lab, 2-Fruit Fusion & 12 Fruit-Inspired Skills",
            features = listOf(
                AuraReleaseFeature(
                    title = "Blox Fruits–Inspired Power Lab",
                    detail = "12 iconic fruit powers (Kitsune, Dragon, Leopard, Dough, Control, Venom, Portal, Buddha, Rumble, Phoenix, Light, Magma) generating real-world [Z]/[X]/[C]/[V] moves, Mastery /600 & animated stat bars.",
                    tag = "NEW"
                ),
                AuraReleaseFeature(
                    title = "2-Fruit Awakening Fusion Mode",
                    detail = "Fuse any two fruits (e.g. Kitsune × Buddha or Control × Venom) into one synergistic hybrid moveset with Synergy % scoring.",
                    tag = "LAB"
                ),
                AuraReleaseFeature(
                    title = "12 New Fruit Power Skills (@ Menu)",
                    detail = "Invoke fruit-kitsune-speed-combo, fruit-buddha-giant-simplify, fruit-venom-bug-hunter, fruit-portal-instant-router & 8 more straight inside chat using @.",
                    tag = "SKILLS"
                )
            )
        ),
        AuraReleaseEntry(
            version = "2.11.0",
            date = "Dec 2026",
            headline = "Dynamic Welcome Screen & 3 New Apex Agentic Lab Engines",
            features = listOf(
                AuraReleaseFeature(
                    title = "Negotiation Dojo & Deal Simulator",
                    detail = "Exposes opponent's hidden BATNA, scores your leverage, flags concession traps, and generates 3 copy-ready scripts (Soft, Firm Anchor, Walk-Away).",
                    tag = "NEW"
                ),
                AuraReleaseFeature(
                    title = "First-Principles Decomposer",
                    detail = "Strips fake habits into atomic truths, rates DELETE/INVERT/CHALLENGE assumptions, and plots 3 10x rebuilds on a Feasibility × Moat matrix.",
                    tag = "LAB"
                ),
                AuraReleaseFeature(
                    title = "Blind-Spot Interrogator",
                    detail = "Finds the unknown questions you forgot to ask before committing money, time, or trust — with a Deal-Breaker Risk ring gauge & 15-min check.",
                    tag = "AGENT"
                ),
                AuraReleaseFeature(
                    title = "Auto-Rotating Dynamic Welcome Screen",
                    detail = "Cycles through 6 themed welcome scenes (Think, Study, Widgets, Strategy, Radar, Build) with animated orb/backdrop colors and matched starter cards.",
                    tag = "UI"
                )
            )
        ),
        AuraReleaseEntry(
            version = "2.10.0",
            date = "Dec 2026",
            headline = "Handwritten Notes Vision Fix & 5 Interactive In-Chat Widgets",
            features = listOf(
                AuraReleaseFeature(
                    title = "Handwritten Notes & Photo-First Vision Fix",
                    detail = "Attached photos now send full-res upright pixels (1920px ARGB_8888 + EXIF rotation) directly to Gemini Vision with handwriting-tuned OCR — no more reading unrelated PDFs from imports/.",
                    tag = "FIX"
                ),
                AuraReleaseFeature(
                    title = "Flip Flashcards & Tappable Checklists",
                    detail = "Study with active-recall flip decks (Prev/Next/Got It mastery counter) and live tappable checklists with animated completion bars right inside chat.",
                    tag = "CHAT"
                ),
                AuraReleaseFeature(
                    title = "Mini Kanban Board Inside Chat",
                    detail = "Turn plans into interactive 3-column boards (To Do / Doing / Done) where tapping any task card moves it forward.",
                    tag = "NEW"
                ),
                AuraReleaseFeature(
                    title = "Live Slider Calculators & Scorecard Ring Gauges",
                    detail = "Drag sliders for instant local SIP/EMI/compound/what-if math, and review notes, code, or ideas with animated circular grade gauges and dimension bars.",
                    tag = "UI"
                )
            )
        ),
        AuraReleaseEntry(
            version = "2.9.0",
            date = "Dec 2026",
            headline = "Native In-Chat Timelines, Flowcharts, Quizzes & Visual Cards",
            features = listOf(
                AuraReleaseFeature(
                    title = "Interactive Timelines & Roadmaps in Chat",
                    detail = "Aura now draws vertical glowing timelines with dates, status dots (done/active/upcoming/risk), tag pills, and tap-to-expand details right inside chat replies.",
                    tag = "CHAT"
                ),
                AuraReleaseFeature(
                    title = "Flowcharts & Process Diagrams",
                    detail = "Renders connected step/decision nodes with directional arrows and edge labels natively in chat.",
                    tag = "NEW"
                ),
                AuraReleaseFeature(
                    title = "Animated Progress Bars & Side-by-Side Compare",
                    detail = "Shows live animated goal/budget progress bars plus clean Pros-vs-Cons / Option A-vs-B comparison cards with a final verdict.",
                    tag = "UI"
                ),
                AuraReleaseFeature(
                    title = "Interactive Tappable Mini-Quizzes",
                    detail = "Ask for a quiz and tap MCQ options right inside the chat bubble for instant color feedback, explanations, and live score tracking.",
                    tag = "STUDY"
                )
            )
        ),
        AuraReleaseEntry(
            version = "2.8.0",
            date = "Dec 2026",
            headline = "Time Machine, Manipulation Radar, Chaos Lab & 17 Power Tools",
            features = listOf(
                AuraReleaseFeature(
                    title = "Counter-Factual Time Machine",
                    detail = "Forks 3 alternate timelines of any past choice on a divergence tree, exposes hidden costs to defeat hindsight bias, and turns regret into today's move.",
                    tag = "NEW"
                ),
                AuraReleaseFeature(
                    title = "Lie & Manipulation Radar",
                    detail = "Scans DMs, emails, pitches & forwards on a 5-axis spider chart (Urgency, Guilt/Fear, Bait, Vague Proof, Hidden Ask) and drafts 3 ready-to-send replies.",
                    tag = "NEW"
                ),
                AuraReleaseFeature(
                    title = "Inversion & Chaos Architect",
                    detail = "Uses Charlie Munger inversion to build the exact sabotage recipe that destroys your goal, flips it into hard rules, and runs 4 chaos shock stress tests.",
                    tag = "LAB"
                ),
                AuraReleaseFeature(
                    title = "3 New Extreme Skills & 17 Power Tools",
                    detail = "Added counterfactual-time-machine, manipulation-radar & munger-inversion-chaos (accessible via @ and Lab Power Tools).",
                    tag = "TOOLS"
                )
            )
        ),
        AuraReleaseEntry(
            version = "2.7.0",
            date = "Dec 2026",
            headline = "3 Radical Cognition Engines, 6 New Skills & 14 Power Tools",
            features = listOf(
                AuraReleaseFeature(
                    title = "Steelman & Bias Mirror",
                    detail = "Anti-sycophancy engine that lints cognitive biases, builds the strongest counter-argument against you, sets a calibrated confidence band, and gives a falsification test.",
                    tag = "NEW"
                ),
                AuraReleaseFeature(
                    title = "Butterfly Effect Simulator",
                    detail = "Maps 1st, 2nd & 3rd-order ripple waves over Day 1–30, Month 2–6, and Year 1–3 on concentric wave visuals, exposes Goodhart's Law traps, and recommends an anti-fragile pivot.",
                    tag = "LAB"
                ),
                AuraReleaseFeature(
                    title = "Game-Theory & Incentive Matrix",
                    detail = "Decodes hidden incentives (says vs wants), spots bluffs, scores leverage %, renders a 2×2 Nash Equilibrium payoff grid, and picks the dominant strategy.",
                    tag = "LAB"
                ),
                AuraReleaseFeature(
                    title = "6 New Radical Skills & 14 Power Tools",
                    detail = "Added epistemic-humility-auditor, steelman-opponent, cognitive-bias-linter, game-theory-nash-mapper, butterfly-second-order & fermi-back-of-envelope (available via @ and Lab Power Tools).",
                    tag = "TOOLS"
                )
            )
        ),
        AuraReleaseEntry(
            version = "2.6.0",
            date = "Dec 2026",
            headline = "Live Update Memory + 3 Rare Frontier Lab Engines",
            features = listOf(
                AuraReleaseFeature(
                    title = "Live Update Memory",
                    detail = "Aura now reads a single built-in release manifest so it always knows the exact version and every new feature in every update.",
                    tag = "NEW"
                ),
                AuraReleaseFeature(
                    title = "Red-Team Arena",
                    detail = "Instead of agreeing politely, an Attacker AI hunts loopholes in your idea/code/contract, a Defender patches them, and a Judge scores robustness before vs after.",
                    tag = "LAB"
                ),
                AuraReleaseFeature(
                    title = "Pre-Mortem X-Ray",
                    detail = "Assumes your plan already failed in the future, maps the cause→effect failure chain on a visual graph, and gives early-warning tripwires & kill-switches.",
                    tag = "LAB"
                ),
                AuraReleaseFeature(
                    title = "Logic Backtrack Lab",
                    detail = "Scores every reasoning step (0–100%), spots the exact step where logic breaks, exposes hidden assumptions, and rebuilds a verified path.",
                    tag = "LAB"
                )
            )
        ),
        AuraReleaseEntry(
            version = "2.5.0",
            date = "Dec 2026",
            headline = "Smart Debate Experts, @/# Popups & Verified Coding Exports",
            features = listOf(
                AuraReleaseFeature(
                    title = "Auto AI Experts in 4-Mind Debate",
                    detail = "Dynamically invents 4 domain-specific experts matching your exact question (switchable to Manual anytime).",
                    tag = "DEBATE"
                ),
                AuraReleaseFeature(
                    title = "@ Skills & # Files Popups",
                    detail = "Type @ above the chat box to pick any Aura Skill, or # to attach any Import/Export file instantly.",
                    tag = "CHAT"
                ),
                AuraReleaseFeature(
                    title = "Simplified + Menu with Camera & Artifact",
                    detail = "Clean 4-item menu: Add file, Photo picker, Click Photo (camera), and Add Artifact.",
                    tag = "UI"
                ),
                AuraReleaseFeature(
                    title = "Coding File Creation + High-Accuracy Verify Pass",
                    detail = "Exports real .py, .kt, .java, .js, .ts, .html, .css, .sql, .json, .sh & more with an automatic high-thinking review pass.",
                    tag = "CODE"
                ),
                AuraReleaseFeature(
                    title = "100 MB File & PDF Limit",
                    detail = "Raised file & PDF import/processing limit up to 100 MB.",
                    tag = "FILES"
                )
            )
        ),
        AuraReleaseEntry(
            version = "2.4.0",
            date = "Dec 2026",
            headline = "Reliability Fixes, 8 Power Tools & Model Clarity",
            features = listOf(
                AuraReleaseFeature(
                    title = "8 Real-World Power Tools in Lab",
                    detail = "Salary & Deal Negotiator, Contract Trap Checker, Scam/Fake Screenshot Check, Website Safety, Refund Help, In-Hand Salary & Tax, Idea Reality Check, and Privacy Cleaner.",
                    tag = "TOOLS"
                ),
                AuraReleaseFeature(
                    title = "Creator & Runtime Clarity",
                    detail = "Built by Jhalak Jhajhria (13, 2026) powered by Google Gemini 3.5 Flash-Lite via Firebase AI Logic (Tools tab items are Sarvam-105B-inspired helpers, not Sarvam-2B local).",
                    tag = "CORE"
                ),
                AuraReleaseFeature(
                    title = "Email, PDF & CoT Timeout Fixes",
                    detail = "Reliable Gmail send/fallback handling, accurate grounded PDF answers with zero permission blocker, and faster CoT file reading.",
                    tag = "FIX"
                )
            )
        )
    )

    val latest: AuraReleaseEntry
        get() = releases.first()

    /**
     * Compact, structured release-memory block injected directly into Gemini system prompts
     * so Aura always answers accurately when asked "what's new", "latest update", or "version".
     */
    fun buildAiPromptBlock(): String = buildString {
        appendLine("LIVE APP RELEASE MEMORY (Current version: v$CURRENT_VERSION · $CURRENT_RELEASE_DATE):")
        appendLine("- Whenever asked what is new, what changed in the latest update, your version, or your changelog, answer strictly from this live manifest (never hallucinate fake updates or claim old features are still missing):")
        releases.take(3).forEach { rel ->
            appendLine("  • v${rel.version} (${rel.date}) — ${rel.headline}:")
            rel.features.forEach { f ->
                appendLine("    - [${f.tag}] ${f.title}: ${f.detail}")
            }
        }
    }.trim()

    fun matchesReleaseQuery(lowerPrompt: String): Boolean {
        val keywords = listOf(
            "what's new", "whats new", "what is new", "latest update", "new update",
            "recent update", "changelog", "release note", "app version", "which version",
            "kya new", "kya naya", "naye feature", "naye update", "latest feature",
            "har update", "update history"
        )
        return keywords.any { it in lowerPrompt } || lowerPrompt.trim() == "version"
    }

    fun buildOfflineReply(): String = buildString {
        appendLine("**Aura Chat v$CURRENT_VERSION** ($CURRENT_RELEASE_DATE) — Live Update Memory")
        appendLine()
        releases.take(2).forEach { rel ->
            appendLine("### v${rel.version} · ${rel.headline}")
            rel.features.forEach { f ->
                appendLine("- **${f.title}** (`${f.tag}`): ${f.detail}")
            }
            appendLine()
        }
        appendLine("_Ask online anytime for deep walkthroughs or open **Lab** to launch Time Machine, Manipulation Radar, Chaos Lab, Bias Mirror, Butterfly Effect, Game-Theory Matrix, Red-Team, Pre-Mortem, Logic Check, or 4-Mind Debate._")
    }.trim()
}
