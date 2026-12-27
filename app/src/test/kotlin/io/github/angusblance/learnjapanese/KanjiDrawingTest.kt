package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Characters
import io.github.angusblance.learnjapanese.data.Pt
import io.github.angusblance.learnjapanese.data.Stroke
import io.github.angusblance.learnjapanese.data.StrokeData
import io.github.angusblance.learnjapanese.lesson.DrawingJudge
import io.github.angusblance.learnjapanese.lesson.StrokeMatch
import io.github.angusblance.learnjapanese.lesson.StrokeMatcher
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Marking drawn kanji (S-037): stroke data for every one, and count, order and direction checked
 * whatever the number of strokes. ML Kit only runs on a device and its answers for kanji haven't
 * been recorded, so its guesses here are made up.
 */
class KanjiDrawingTest {
  private val chars = Characters.kanji.map { it.char }
  private val reference: Map<String, List<Stroke>> by lazy { StrokeData.parse(File("src/main/assets/${Characters.STROKE_ASSET}").readText()) }

  private fun match(char: String, strokes: List<Stroke>) = StrokeMatcher.match(strokes, reference.getValue(char), kanji = true)

  private fun swapped(ref: List<Stroke>, i: Int) = ref.toMutableList().apply { this[i] = ref[i + 1]; this[i + 1] = ref[i] }

  /** Every stroke nudged and resized a little, as a hand would. */
  private fun handDrawn(ref: List<Stroke>, random: Random): List<Stroke> = ref.map { s ->
    val dx = random.nextFloat() * 5 - 2.5f; val dy = random.nextFloat() * 5 - 2.5f; val scale = 0.92f + random.nextFloat() * 0.16f
    val cx = s.map { it.x }.average().toFloat(); val cy = s.map { it.y }.average().toFloat()
    s.map { Pt(cx + (it.x - cx) * scale + dx, cy + (it.y - cy) * scale + dy) }
  }

  @Test fun `every kanji has stroke data`() {
    assertEquals("make it with tools/kanjivg_to_json.py <svg dir> <out> kanji", emptyList<String>(), chars.filter { reference[it].isNullOrEmpty() })
  }

  @Test fun `a perfect drawing of every kanji passes`() {
    val bad = chars.filterNot { c -> DrawingJudge.judgeKanji(match(c, reference.getValue(c)), c, listOf(c)).let { it.passed && it.score > 0.99f } }
    assertEquals(emptyList<String>(), bad)
  }

  @Test fun `a hand-drawn kanji in the right order passes`() {
    val random = Random(1)
    val bad = chars.flatMap { c -> List(5) { c to match(c, handDrawn(reference.getValue(c), random)) } }.filterNot { (_, m) -> m.orderOk && m.passed }
    assertEquals(emptyList<String>(), bad.map { "${it.first} ${it.second.score} ${it.second.issues}" })
  }

  @Test fun `swapping any two neighbouring strokes of any kanji is the wrong order`() {
    val swaps = chars.flatMap { c -> (0 until reference.getValue(c).lastIndex).map { c to it } }
    assertTrue("${swaps.size} swaps", swaps.size > 350)
    val missed = swaps.filter { (c, i) -> DrawingJudge.judgeKanji(match(c, swapped(reference.getValue(c), i)), c, listOf(c)).passed }
    assertEquals(emptyList<String>(), missed.map { (c, i) -> "$c ${i + 1}↔${i + 2}" })
  }

  @Test fun `a stroke missing or drawn backwards fails`() {
    chars.forEach { c ->
      val ref = reference.getValue(c)
      if (ref.size > 1) assertFalse("$c without its last stroke", match(c, ref.dropLast(1)).passed)
      assertFalse("$c with its first stroke backwards", match(c, listOf(ref[0].reversed()) + ref.drop(1)).passed)
    }
  }

  @Test fun `the message says kanji, not kana`() {
    assertTrue(match("日", reference.getValue("日").dropLast(1)).issues.single().startsWith("This kanji has 4 strokes, you drew 3"))
  }

  @Test fun `the best pairing is found, checked against trying every order`() {
    val random = Random(3)
    fun orders(n: Int): List<List<Int>> = if (n == 0) listOf(emptyList()) else orders(n - 1).flatMap { p -> (0..p.size).map { p.toMutableList().apply { add(it, n - 1) } } }
    repeat(100) {
      val n = 1 + it % 6
      val cost = Array(n) { FloatArray(n) { random.nextFloat() * 2 - 1 } }
      val best = orders(n).minOf { p -> p.indices.map { i -> cost[i][p[i]] }.sum() }
      val found = StrokeMatcher.assign(cost)
      assertEquals("each column once", n, found.toSet().size)
      assertEquals(best, found.indices.map { i -> cost[i][found[i]] }.sum(), 1e-4f)
    }
  }

  private fun drawn(score: Float) = StrokeMatch(score, listOf(score), emptyList())
  private fun passes(char: String, score: Float, vararg read: String) = DrawingJudge.judgeKanji(drawn(score), char, read.toList()).passed

  @Test fun `ML Kit's reading decides, with look-alikes and other scripts allowed for`() {
    assertTrue("read right", passes("日", 0.65f, "日", "目"))
    assertTrue("the katakana twin", passes("二", 0.65f, "ニ", "こ"))
    assertTrue("kana guesses are skipped", passes("木", 0.65f, "ホ", "木"))
    assertFalse("read as another kanji", passes("日", 0.65f, "目", "日"))
    assertTrue("another first, but drawn closely", passes("日", 0.85f, "目", "日"))
    assertFalse("never read as it, however close", passes("日", 0.85f, "目", "白"))
    assertFalse("unreadable", passes("日", 0.65f, "B"))
    assertTrue("no ML Kit yet: the strokes decide", DrawingJudge.judgeKanji(drawn(0.65f), "日", null).passed)
  }

  @Test fun `wrong order fails however well it reads`() {
    val m = StrokeMatch(0.9f, listOf(0.9f), listOf("order"), orderOk = false)
    assertFalse(DrawingJudge.judgeKanji(m, "日", listOf("日")).passed)
  }
}
