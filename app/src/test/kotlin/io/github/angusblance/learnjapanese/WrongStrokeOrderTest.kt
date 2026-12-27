package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.Stroke
import io.github.angusblance.learnjapanese.data.StrokeData
import io.github.angusblance.learnjapanese.lesson.DrawingJudge
import io.github.angusblance.learnjapanese.lesson.StrokeMatcher
import io.github.angusblance.learnjapanese.data.Pt
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A kana drawn perfectly but with two strokes swapped must be called out, for every kana in every
 * script (S-031). Since S-037 that's a message: the score is the same as in the right order. Bug: StrokeMatcher only compared stroke *shapes* when checking order, so swapping two
 * look-alike strokes (ニ's two lines, ミ, ヨ, シ's dots, き's across strokes…) went unnoticed: 35 of the 237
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
      val m = StrokeMatcher.match(strokes, reference.getValue(k.char), k.dakutenTicks)
      "$label ${(m.score * 100).toInt()}%".takeIf { m.orderOk }
    }
    assertTrue("${missed.size} of ${swaps.size} swaps not flagged:\n" + missed.joinToString("\n"), missed.isEmpty())
  }

  @Test fun `a perfect kana with two strokes swapped scores full marks, with a warning`() {
    swaps.forEach { (label, k, strokes) ->
      val judged = DrawingJudge.judge(StrokeMatcher.match(strokes, reference.getValue(k.char), k.dakutenTicks), k, listOf(k.char))
      assertTrue("$label failed at ${(judged.score * 100).toInt()}% ${judged.issues}", judged.passed && judged.score > 0.99f)
      assertEquals(label, listOf("Stroke order may be wrong, but the shape is good"), judged.issues)
    }
  }

  @Test fun `ニ with its bottom line drawn first is called out, and passes (the owner's example)`() {
    val ni = Scripts.katakana.items.first { it.char == "ニ" }
    val ref = reference.getValue("ニ")
    val m = StrokeMatcher.match(ref.reversed(), ref)
    assertFalse(m.orderOk)
    assertTrue(DrawingJudge.judge(m, ni, listOf("ニ", "二")).passed)
  }

  /**
   * The order of the two dakuten ticks isn't marked, so a natural or messy drawing with only its ticks
   * swapped must not be called out of order. Review of S-031 found the shape + layout check flagged
   * 3.3% of them (ぞ じ で び べ ビ ブ ベ ぐ づ) before the ticks were left out of it. Uses the bench's
   * seed-7 drawings (tools/handwriting_bench), every が-style kana in both scripts.
   */
  @Test fun `swapping only the two dakuten ticks of a natural drawing is not called out of order`() {
    val data = File("../tools/handwriting_bench/data")
    val swapped = listOf("voiced_seed7.json", "katakana_seed7.json").flatMap { name ->
      Json.parseToJsonElement(data.resolve(name).readText()).jsonObject.getValue("samples").jsonArray.map { it.jsonObject }
        .filter { it.getValue("category").jsonPrimitive.content in setOf("natural", "messy") }
        .mapNotNull { o ->
          val k = drawable.firstOrNull { it.char == o.getValue("target").jsonPrimitive.content && marks(it) == 2 } ?: return@mapNotNull null
          val strokes = o.getValue("strokes").jsonArray.map { s -> s.jsonArray.map { p -> p.jsonArray.let { Pt(it[0].jsonPrimitive.float, it[1].jsonPrimitive.float) } } }
          val n = strokes.size
          Triple(o.getValue("id").jsonPrimitive.content, k, strokes.toMutableList().apply { this[n - 2] = strokes[n - 1]; this[n - 1] = strokes[n - 2] })
        }
    }
    val flagged = swapped.filter { (_, k, strokes) -> !StrokeMatcher.match(strokes, reference.getValue(k.char), ticks = k.dakutenTicks).orderOk }.map { it.first }
    assertTrue("${swapped.size} drawings", swapped.size > 300)
    assertTrue("${flagged.size} of ${swapped.size} called out of order: $flagged", flagged.isEmpty())
  }
}
