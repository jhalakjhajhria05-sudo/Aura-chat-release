package com.example

import com.example.core.AgentAction
import com.example.core.AgentSettings
import com.example.core.ApprovalStatus
import com.example.core.AuraReleaseManifest
import com.example.core.AuraTerminalEngine
import com.example.core.DocumentExportEngine
import com.example.core.FileOperation
import com.example.core.GuardEngine
import com.example.core.OfflineCommandParser
import com.example.core.RiskLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun offlineCreatorResponse_includesVerifiedLinkedInAndHuggingFace() {
        val res = OfflineCommandParser.parse("Who created you? Give LinkedIn and Hugging Face links")
        assertTrue(res.reply.contains("Jhalak Jhajhria"))
        assertTrue(res.reply.contains("https://www.linkedin.com/in/jhalak-jhajhria-26857b2a3"))
        assertTrue(res.reply.contains("https://huggingface.co/jhalakdev67dev"))
        assertFalse(res.reply.contains("No public LinkedIn", ignoreCase = true))
    }

    @Test
    fun offlineModelResponse_clarifiesGeminiFlashLiteVsSarvamInspiredTools() {
        val res = OfflineCommandParser.parse("Are you running sarvam-2b locally or Sarvam 105B?")
        assertTrue(res.reply.contains("Gemini 3.5 Flash-Lite"))
        assertTrue(res.reply.contains("Sarvam-105B-inspired"))
        assertTrue(res.reply.contains("NOT** run Sarvam-2B locally", ignoreCase = true))
        assertTrue(res.reply.contains("NOT** running Sarvam-105B", ignoreCase = true))
    }

    @Test
    fun guardEngine_autoApprovesPdfCreationWithoutPermission() {
        val settings = AgentSettings(autoApproveLow = false, autoApproveMedium = false)
        val verdict = GuardEngine.evaluate(
            AgentAction.CreateDocument(
                fileName = "answers",
                format = "PDF",
                title = "Worksheet Answers",
                content = "# Q1\n- Answer"
            ),
            settings
        )
        assertFalse(verdict.blocked)
        assertEquals(RiskLevel.LOW, verdict.riskLevel)
        assertEquals(ApprovalStatus.AUTO_APPROVED, verdict.status)
    }

    @Test
    fun guardEngine_allowsPdfReadOnlyTerminalCommandsAndBlocksTraversal() {
        val settings = AgentSettings(autoApproveLow = true, customBlockedKeywords = "secret_token")
        val pdfCmd = GuardEngine.evaluate(AgentAction.RunCommand("pdftotext imports/test.pdf"), settings)
        assertFalse(pdfCmd.blocked)
        assertEquals(RiskLevel.LOW, pdfCmd.riskLevel)
        assertEquals(ApprovalStatus.AUTO_APPROVED, pdfCmd.status)

        val traversal = GuardEngine.evaluate(
            AgentAction.FileOp(FileOperation.READ, "../secret.txt"),
            settings
        )
        assertTrue(traversal.blocked)
        assertEquals(ApprovalStatus.POLICY_BLOCKED, traversal.status)

        val customKeyword = GuardEngine.evaluate(
            AgentAction.FileOp(FileOperation.WRITE, "exports/out.txt", content = "my secret_token here"),
            settings
        )
        assertTrue(customKeyword.blocked)
        assertEquals(ApprovalStatus.POLICY_BLOCKED, customKeyword.status)
    }

    @Test
    fun documentExportEngine_detectsCodeFormatsAndStripsMarkdownFences() {
        assertTrue(DocumentExportEngine.isCodeFormat("py"))
        assertTrue(DocumentExportEngine.isCodeFormat(".kt"))
        assertTrue(DocumentExportEngine.isCodeFormat("html"))
        assertFalse(DocumentExportEngine.isCodeFormat("pdf"))
        assertFalse(DocumentExportEngine.isCodeFormat("pptx"))

        val fenced = "```python\ndef add(a, b):\n    return a + b\n```"
        assertEquals("def add(a, b):\n    return a + b", DocumentExportEngine.stripCodeFences(fenced))

        val raw = "fun main() = println(\"hi\")"
        assertEquals(raw, DocumentExportEngine.stripCodeFences(raw))
    }

    @Test
    fun guardEngine_autoApprovesCodeFileCreationInExports() {
        val settings = AgentSettings(autoApproveLow = false, autoApproveMedium = false)
        val verdict = GuardEngine.evaluate(
            AgentAction.CreateDocument(
                fileName = "script",
                format = "py",
                title = "Test Script",
                content = "print(1)"
            ),
            settings
        )
        assertFalse(verdict.blocked)
        assertEquals(RiskLevel.LOW, verdict.riskLevel)
        assertEquals(ApprovalStatus.AUTO_APPROVED, verdict.status)
    }

    @Test
    fun releaseManifest_keepsPromptBlockAndOfflineNotesSynced() {
        assertEquals("2.13.0", AuraReleaseManifest.CURRENT_VERSION)
        val block = AuraReleaseManifest.buildAiPromptBlock()
        assertTrue(block.contains("v${AuraReleaseManifest.CURRENT_VERSION}"))
        assertTrue(block.contains("Mental Model Switchboard (4 Lenses)"))
        assertTrue(block.contains("Sunk-Cost Breaker & Regret Test"))
        assertTrue(block.contains("Tough Panel Pitch Roaster"))
        assertTrue(block.contains("6 Rare Anti-Slop Skills"))
        assertTrue(block.contains("Blox Fruits–Inspired Power Lab"))
        assertTrue(block.contains("Negotiation Dojo & Deal Simulator"))
        assertTrue(AuraReleaseManifest.matchesReleaseQuery("what's new in the latest update?"))
        assertTrue(AuraReleaseManifest.matchesReleaseQuery("kya naya hai is update me?"))
        assertFalse(AuraReleaseManifest.matchesReleaseQuery("calculate 25 * 4"))

        val offline = OfflineCommandParser.parse("What's new in the latest update?")
        assertTrue(offline.reply.contains("v${AuraReleaseManifest.CURRENT_VERSION}"))
        assertTrue(offline.reply.contains("Mental Model Switchboard"))
        assertTrue(offline.reply.contains("Sunk-Cost Breaker"))
        assertTrue(offline.reply.contains("Pitch Roaster"))
        assertTrue(offline.reply.contains("Blox Fruits"))
        assertEquals(12, com.example.core.BloxFruitCatalog.fruits.size)
    }

    @Test
    fun terminalEngine_evaluatesScientificMathAndMatchesKaliCommands() {
        assertEquals(12.0, AuraTerminalEngine.evaluateMathExpression("sqrt(144)").getOrThrow(), 0.001)
        assertEquals(2.0, AuraTerminalEngine.evaluateMathExpression("log(100)").getOrThrow(), 0.001)
        assertEquals(0.5, AuraTerminalEngine.evaluateMathExpression("sin(30)").getOrThrow(), 0.001)
        assertEquals(1.0, AuraTerminalEngine.evaluateMathExpression("ln(e)").getOrThrow(), 0.001)
    }
}
