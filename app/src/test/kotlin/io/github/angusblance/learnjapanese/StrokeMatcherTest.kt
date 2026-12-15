package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Hiragana
import io.github.angusblance.learnjapanese.data.Pt
import io.github.angusblance.learnjapanese.data.Stroke
import io.github.angusblance.learnjapanese.data.StrokeData
import io.github.angusblance.learnjapanese.lesson.StrokeMatcher
import java.io.File
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeMatcherTest {
  private val ref = StrokeData.parse(File("src/main/assets/${StrokeData.ASSET}").readText())

  /** Like a learner's drawing: skewed, rescaled, moved to a different spot, slightly wobbly. */
  private fun handwritten(strokes: List<Stroke>, seed: Int, amount: Float = 1f): List<Stroke> {
    val r = Random(seed)
    fun j() = (r.nextFloat() - 0.5f) * 0.3f * amount
    val a = 1 + j(); val b = j(); val c = j(); val d = 1 + j()
    return strokes.map { s ->
      val phase = r.nextFloat() * 6f
      s.mapIndexed { i, p ->
        Pt(
          3f * (a * p.x + b * p.y) + 40f + 2f * amount * sin(phase + i / 4f),
          3f * (c * p.x + d * p.y) + 90f + 2f * amount * cos(phase + i / 5f),
        )
      }
    }
  }

  @Test fun `stroke data covers every hiragana`() {
    Hiragana.all.filter { it.drawable }.forEach { assertTrue(it.char, ref[it.char].orEmpty().isNotEmpty()) }
    assertEquals(3, ref.getValue("あ").size)
    assertEquals(1, ref.getValue("し").size)
  }

  @Test fun `the correct strokes score 100 percent`() {
    Hiragana.all.filter { it.drawable }.forEach { k ->
      val m = StrokeMatcher.match(ref.getValue(k.char), ref.getValue(k.char))
      assertEquals(k.char, 1f, m.score, 0.001f)
      assertTrue(m.issues.isEmpty())
    }
  }

  @Test fun `careful handwriting passes, wherever and however big it is drawn`() {
    val scores = Hiragana.all.filter { it.drawable }.flatMap { k -> (1..4).map { StrokeMatcher.match(handwritten(ref.getValue(k.char), it), ref.getValue(k.char)).score } }
    assertTrue("pass rate ${scores.count { it >= StrokeMatcher.PASS }} / ${scores.size}", scores.count { it >= StrokeMatcher.PASS } >= scores.size * 0.95)
  }

  @Test fun `drawing a different kana almost always fails`() {
    // StrokeMatcher alone lets ~3.8% through: look-alikes (ね/れ/わ, る/ろ) and simple one-stroke kana
    // (く/し/ん/て), where there's no layout to compare. In the app DrawingJudge also asks ML Kit to
    // read the drawing, which catches those (DrawingJudgeTest, HandwritingRegressionTest). Don't let it get worse.
    // Measured on the basic 46; が-style kana are covered by CompleteHiraganaTest.
    val pairs = Hiragana.basic.flatMap { a -> Hiragana.basic.filter { it != a }.map { b -> a to b } }
    val passed = pairs.filter { (a, b) -> StrokeMatcher.match(ref.getValue(b.char), ref.getValue(a.char)).passed }
    assertTrue("${passed.size} / ${pairs.size} passed: ${passed.take(20)}", passed.size <= pairs.size * 0.04)
  }

  @Test fun `a stroke drawn backwards is called out and fails`() {
    val strokes = ref.getValue("い").toMutableList()
    strokes[1] = strokes[1].reversed()
    val m = StrokeMatcher.match(strokes, ref.getValue("い"))
    assertFalse(m.passed)
    assertFalse(m.directionOk)
    assertTrue(m.issues.toString(), m.issues.any { "Stroke 2 is drawn backwards" in it })
  }

  @Test fun `right shape in the wrong stroke order is called out and fails`() {
    val correct = ref.getValue("け")
    val m = StrokeMatcher.match(listOf(correct[1], correct[0], correct[2]), correct)
    assertFalse(m.passed)
    assertFalse(m.orderOk)
    assertTrue(m.issues.toString(), m.issues.any { "wrong order" in it })
  }

  @Test fun `missing a stroke is called out and fails`() {
    val correct = ref.getValue("あ")
    val m = StrokeMatcher.match(correct.take(2), correct)
    assertFalse(m.passed)
    assertTrue(m.issues.toString(), m.issues.any { "has 3 strokes, you drew 2" in it })
  }

  @Test fun `nothing drawn scores zero`() {
    assertEquals(0f, StrokeMatcher.match(emptyList(), ref.getValue("あ")).score)
  }
}
