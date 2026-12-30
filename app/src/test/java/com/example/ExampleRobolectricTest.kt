package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun richBlocks_parsesTimelineFlowProgressCompareAndQuiz() {
    val sample = """
      ```timeline
      {"title":"Launch","events":[{"date":"W1","title":"Build","detail":"MVP","status":"done"}]}
      ```
      ```flow
      {"title":"Pipe","nodes":[{"title":"Start","kind":"start","edge":"ok"},{"title":"End","kind":"success"}]}
      ```
      ```progress
      {"title":"Goals","items":[{"label":"Kotlin","value":80,"max":100,"unit":"%"}]}
      ```
      ```compare
      {"title":"A vs B","left":{"title":"A","points":["Fast"]},"right":{"title":"B","points":["Safe"]},"verdict":"Depends"}
      ```
      ```quiz
      {"title":"Check","questions":[{"q":"2+2?","options":["3","4"],"answer":1}]}
      ```
    """.trimIndent()
    val blocks = com.example.ui.components.parseRichBlocks(sample)
    assertTrue(blocks.any { it is com.example.ui.components.RichBlock.Timeline })
    assertTrue(blocks.any { it is com.example.ui.components.RichBlock.Flow })
    assertTrue(blocks.any { it is com.example.ui.components.RichBlock.Progress })
    assertTrue(blocks.any { it is com.example.ui.components.RichBlock.Compare })
    assertTrue(blocks.any { it is com.example.ui.components.RichBlock.Quiz })
  }

  @Test
  fun richBlocks_parsesFlashcardsChecklistKanbanCalcAndScorecard() {
    val sample = """
      ```flashcards
      {"title":"Physics","cards":[{"front":"F = ?","back":"m × a","hint":"Newton 2nd"}]}
      ```
      ```checklist
      {"title":"Prep","items":[{"text":"Read notes","done":true,"tag":"Study"},{"text":"Revise"}]}
      ```
      ```kanban
      {"title":"Board","todo":["Plan"],"doing":["Build"],"done":["Ship"]}
      ```
      ```calc
      {"title":"SIP","mode":"sip","result_label":"Future Value","unit":"₹","sliders":[{"label":"Monthly","min":500,"max":50000,"default":5000,"unit":"₹"},{"label":"Rate","min":5,"max":20,"default":12,"unit":"%"},{"label":"Years","min":1,"max":30,"default":10,"unit":"yr"}]}
      ```
      ```scorecard
      {"title":"Notes Audit","overall":84,"grade":"A","summary":"Good","items":[{"label":"Clarity","score":80,"note":"Clear"}]}
      ```
    """.trimIndent()
    val blocks = com.example.ui.components.parseRichBlocks(sample)
    assertTrue(blocks.any { it is com.example.ui.components.RichBlock.Flashcards })
    assertTrue(blocks.any { it is com.example.ui.components.RichBlock.Checklist })
    assertTrue(blocks.any { it is com.example.ui.components.RichBlock.Kanban })
    assertTrue(blocks.any { it is com.example.ui.components.RichBlock.Calc })
    assertTrue(blocks.any { it is com.example.ui.components.RichBlock.Scorecard })
  }
}
