package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.Stroke
import io.github.angusblance.learnjapanese.data.StrokeData
import io.github.angusblance.learnjapanese.lesson.DrawingJudge
import io.github.angusblance.learnjapanese.lesson.StrokeMatcher
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A kana drawn perfectly but with two strokes swapped must fail, for every kana in every script
 * (S-031). Bug: StrokeMatcher only compared stroke *shapes* when checking order, so swapping two
 * look-alike strokes (ニ's two lines, ミ, ヨ, シ's dots, き's across strokes…) passed: 35 of the 237
 * swaps here weren't flagged before the fix. ML Kit ignores stroke order, so nothing else caught it.
 *
 * Swapping only the dakuten ticks of a が-style kana isn't counted: the app doesn't teach their order
 * (and the handwriting bench never swaps them either).
 */
class WrongStrokeOrderTest {
  private val drawable: List<Kana> = Scripts.shown.flatMap { sc -> sc.items.filter { it.drawable } }

  private val reference: Map<String, List<Stroke>> by lazy {
    Scripts.shown.fold(emptyMap()) { all, sc -> all + StrokeData.parse(File("src/main/assets/${sc.strokeAsset}").readText()) }
  }

  /** Strokes after the plain kana's: the dakuten/handakuten marks (0 for a plain kana). */
  private fun marks(k: Kana): Int = Scripts[k.script].base(k)?.let { reference.getValue(k.char).size - reference.getValue(it.char).size } ?: 0

  /** Every kana's perfect strokes with one pair of neighbouring strokes swapped, labelled e.g. "ニ 1↔2". */
  private val swaps: List<Triple<String, Kana, List<Stroke>>> by lazy {
    drawable.flatMap { k ->
      val ref = reference.getValue(k.char)
      val lastSwap = minOf(ref.size - 1, ref.size - marks(k))
      (0 until lastSwap).map { i ->
        val swapped = ref.toMutableList().apply { this[i] = ref[i + 1]; this[i + 1] = ref[i] }
        Triple("${k.char} ${i + 1}↔${i + 2}", k, swapped)
      }
    }
  }

  @Test fun `swapping two strokes of any perfect kana is called out as the wrong order`() {
    val missed = swaps.mapNotNull { (label, k, strokes) ->
      val m = StrokeMatcher.match(strokes, reference.getValue(k.char))
      "$label ${(m.score * 100).toInt()}%".takeIf { m.orderOk }
    }
    assertTrue("${missed.size} of ${swaps.size} swaps not flagged:\n" + missed.joinToString("\n"), missed.isEmpty())
  }

  @Test fun `a perfect kana with two strokes swapped fails, even when ML Kit reads it right`() {
    swaps.forEach { (label, k, strokes) ->
      val judged = DrawingJudge.judge(StrokeMatcher.match(strokes, reference.getValue(k.char)), k, listOf(k.char))
      assertFalse("$label passed at ${(judged.score * 100).toInt()}%", judged.passed)
      assertTrue("$label: ${judged.issues}", judged.issues.any { "wrong order" in it })
    }
  }

  @Test fun `ニ with its bottom line drawn first fails (the owner's example)`() {
    val ni = Scripts.katakana.items.first { it.char == "ニ" }
    val ref = reference.getValue("ニ")
    val m = StrokeMatcher.match(ref.reversed(), ref)
    assertFalse(m.orderOk)
    assertFalse(DrawingJudge.judge(m, ni, listOf("ニ", "二")).passed)
  }
}
