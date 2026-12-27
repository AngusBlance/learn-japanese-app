package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Scripts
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
    val j = DrawingJudge.judge(match(0.4f, issues = listOf("Stroke 1 is off")), Hiragana["き"], listOf("き", "さ"))
    assertTrue(j.passed)
    assertTrue("shown score sits at or above the pass mark", j.score >= 0.6f)
    assertTrue("no contradicting 'off' notes on a pass", j.issues.isEmpty())
  }

  @Test fun `ML Kit reading a different kana fails and says which`() {
    val j = DrawingJudge.judge(match(0.85f), Hiragana["れ"], listOf("ね", "れ"))
    assertFalse(j.passed)
    assertEquals("This looks more like ね", j.issues.first())
  }

  @Test fun `non-kana guesses are skipped when looking for the kana it reads as`() {
    assertTrue(DrawingJudge.judge(match(0.5f), Hiragana["け"], listOf("H", "け")).passed)
    assertEquals("This is hard to read", DrawingJudge.judge(match(0.7f), Hiragana["る"], listOf("s", "5")).issues.first())
  }

  @Test fun `readable but a wrong count still fails, a wrong order or direction does not`() {
    val outOfOrder = DrawingJudge.judge(match(0.9f, order = false), Hiragana["け"], listOf("け"))
    assertTrue(outOfOrder.passed)
    assertEquals(0.9f, outOfOrder.score)
    assertEquals(listOf("Stroke order may be wrong, but the shape is good"), outOfOrder.issues)
    val misread = DrawingJudge.judge(match(0.9f, order = false), Hiragana["け"], listOf("は"))
    assertFalse(misread.passed)
    assertEquals(listOf("This looks more like は", "Stroke order may be wrong"), misread.issues)
    assertTrue(DrawingJudge.judge(match(0.9f, dir = false), Hiragana["い"], listOf("い")).passed)
    assertFalse(DrawingJudge.judge(match(0.5f, count = false), Hiragana["あ"], listOf("あ")).passed)
  }

  @Test fun `without ML Kit the stroke matcher's own pass mark decides`() {
    assertTrue(DrawingJudge.judge(match(0.7f), Hiragana["あ"], null).passed)
    assertFalse(DrawingJudge.judge(match(0.5f), Hiragana["あ"], null).passed)
    assertFalse("out of order needs 70%", DrawingJudge.judge(match(0.65f, order = false), Hiragana["あ"], null).passed)
    assertTrue(DrawingJudge.judge(match(0.72f, order = false), Hiragana["あ"], null).passed)
  }

  @Test fun `voiced kana pass when ML Kit reads the plain kana, as the stroke count checks the marks`() {
    assertTrue(DrawingJudge.judge(match(0.7f), Hiragana["ぷ"], listOf("ふ", "ぷ")).passed)
    // Marks left off: ML Kit reads か, but the stroke count is wrong, so it fails.
    assertFalse(DrawingJudge.judge(match(0.5f, count = false), Hiragana["が"], listOf("か")).passed)
    // ば for ぱ is a different kana, not the plain one.
    assertEquals("This looks more like ば", DrawingJudge.judge(match(0.8f), Hiragana["ぱ"], listOf("ば")).issues.first())
  }

  @Test fun `only the target's script counts as a reading`() {
    // ML Kit sometimes reads へ as katakana ヘ: skip it rather than say "looks more like ヘ".
    assertTrue(DrawingJudge.judge(match(0.7f), Hiragana["へ"], listOf("ヘ", "へ")).passed)
  }

  @Test fun `ヲ is judged on its strokes, because ML Kit can't read it`() {
    val wo = Scripts.katakana.items.first { it.char == "ヲ" }
    assertTrue(DrawingJudge.judge(match(0.9f), wo, listOf("テ", "チ", "ラ")).passed)
    assertFalse(DrawingJudge.judge(match(0.65f), wo, listOf("テ")).passed) // its own, higher pass mark
    assertTrue("order only warns", DrawingJudge.judge(match(0.9f, order = false), wo, listOf("テ")).passed)
  }

  @Test fun `り read as い first and り next passes, い alone does not`() {
    assertTrue(DrawingJudge.judge(match(0.9f), Hiragana["り"], listOf("\"", "い", "り")).passed)
    assertFalse(DrawingJudge.judge(match(0.9f), Hiragana["り"], listOf("い", "け")).passed)
    assertFalse("only for り", DrawingJudge.judge(match(0.9f), Hiragana["こ"], listOf("い", "こ")).passed)
  }
}
