package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.lesson.DrawingJudge
import io.github.angusblance.learnjapanese.lesson.StrokeMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingJudgeTest {
  private fun match(score: Float, order: Boolean = true, dir: Boolean = true, count: Boolean = true, issues: List<String> = emptyList()) =
    StrokeMatch(score, listOf(score), issues, countOk = count, orderOk = order, directionOk = dir)

  @Test fun `readable and written right passes, even with odd proportions`() {
    val j = DrawingJudge.judge(match(0.4f, issues = listOf("Stroke 1 is off")), "き", listOf("き", "さ"))
    assertTrue(j.passed)
    assertTrue("shown score sits at or above the pass mark", j.score >= 0.6f)
    assertTrue("no contradicting 'off' notes on a pass", j.issues.isEmpty())
  }

  @Test fun `ML Kit reading a different kana fails and says which`() {
    val j = DrawingJudge.judge(match(0.85f), "れ", listOf("ね", "れ"))
    assertFalse(j.passed)
    assertEquals("This looks more like ね", j.issues.first())
  }

  @Test fun `non-kana guesses are skipped when looking for the kana it reads as`() {
    assertTrue(DrawingJudge.judge(match(0.5f), "け", listOf("H", "け")).passed)
    assertEquals("This is hard to read", DrawingJudge.judge(match(0.7f), "る", listOf("s", "5")).issues.first())
  }

  @Test fun `readable but wrong stroke order or direction still fails`() {
    assertFalse(DrawingJudge.judge(match(0.9f, order = false), "け", listOf("け")).passed)
    assertFalse(DrawingJudge.judge(match(0.9f, dir = false), "い", listOf("い")).passed)
    assertFalse(DrawingJudge.judge(match(0.5f, count = false), "あ", listOf("あ")).passed)
  }

  @Test fun `without ML Kit the stroke matcher's own pass mark decides`() {
    assertTrue(DrawingJudge.judge(match(0.7f), "あ", null).passed)
    assertFalse(DrawingJudge.judge(match(0.5f), "あ", null).passed)
  }
}
