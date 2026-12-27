package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Pt
import io.github.angusblance.learnjapanese.data.Stroke
import io.github.angusblance.learnjapanese.data.StrokeData
import io.github.angusblance.learnjapanese.lesson.DrawingJudge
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
  private val ref = StrokeData.parse(File("src/main/assets/${Hiragana.strokeAsset!!}").readText())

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
    Hiragana.items.filter { it.drawable }.forEach { assertTrue(it.char, ref[it.char].orEmpty().isNotEmpty()) }
    assertEquals(3, ref.getValue("あ").size)
    assertEquals(1, ref.getValue("し").size)
  }

  @Test fun `the correct strokes score 100 percent`() {
    Hiragana.items.filter { it.drawable }.forEach { k ->
      val m = StrokeMatcher.match(ref.getValue(k.char), ref.getValue(k.char))
      assertEquals(k.char, 1f, m.score, 0.001f)
      assertTrue(m.issues.isEmpty())
    }
  }

  @Test fun `careful handwriting passes, wherever and however big it is drawn`() {
    val scores = Hiragana.items.filter { it.drawable }.flatMap { k -> (1..4).map { StrokeMatcher.match(handwritten(ref.getValue(k.char), it), ref.getValue(k.char)).score } }
    assertTrue("pass rate ${scores.count { it >= StrokeMatcher.PASS }} / ${scores.size}", scores.count { it >= StrokeMatcher.PASS } >= scores.size * 0.95)
  }

  @Test fun `drawing a different kana almost always fails`() {
    // StrokeMatcher alone lets ~3.8% through: look-alikes (ね/れ/わ, る/ろ) and simple one-stroke kana
    // (く/し/ん/て), where there's no layout to compare. In the app DrawingJudge also asks ML Kit to
    // read the drawing, which catches those (DrawingJudgeTest, HandwritingRegressionTest). Don't let it get worse.
    // Measured on the basic 46; が-style kana are covered by CompleteHiraganaTest.
    val pairs = Hiragana.basic.flatMap { a -> Hiragana.basic.filter { it != a }.map { b -> a to b } }
    val passed = pairs.filter { (a, b) -> DrawingJudge.judge(StrokeMatcher.match(ref.getValue(b.char), ref.getValue(a.char)), a, null).passed }
    assertTrue("${passed.size} / ${pairs.size} passed: ${passed.take(20)}", passed.size <= pairs.size * 0.04)
  }

  @Test fun `a stroke drawn backwards is called out but scores the same`() {
    val strokes = ref.getValue("い").toMutableList()
    strokes[1] = strokes[1].reversed()
    val m = StrokeMatcher.match(strokes, ref.getValue("い"))
    assertFalse(m.directionOk)
    assertEquals(1f, m.score, 0.02f)
    assertEquals(listOf("Stroke 2 may be backwards"), m.issues)
  }

  @Test fun `right shape in the wrong stroke order is called out but scores the same`() {
    val correct = ref.getValue("け")
    val m = StrokeMatcher.match(listOf(correct[1], correct[0], correct[2]), correct)
    assertFalse(m.orderOk)
    assertEquals(StrokeMatcher.match(correct, correct).score, m.score, 1e-4f)
    assertTrue("shown in brown: ${m.strokeScores}", m.strokeScores[0] < 0.5f || m.strokeScores[1] < 0.5f)
  }

  @Test fun `strokes are put in the right order for ML Kit, with times that still go forwards`() {
    val correct = ref.getValue("け")
    val drawn = listOf(correct[2], correct[0], correct[1])
    val times = drawn.mapIndexed { i, s -> s.indices.map { 1000L * (i + 1) + 10 * it } }
    val (strokes, retimed) = StrokeMatcher.inOrder(StrokeMatcher.match(drawn, correct), drawn, times)
    assertEquals(correct, strokes)
    assertEquals(correct.map { it.size }, retimed.map { it.size })
    val all = retimed.flatten()
    assertEquals("strictly later each time", all.distinct().sorted(), all)
    assertEquals(1000L, all.first())
    val right = StrokeMatcher.match(correct, correct)
    assertEquals("left alone when the order is right", correct to times, StrokeMatcher.inOrder(right, correct, times))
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
