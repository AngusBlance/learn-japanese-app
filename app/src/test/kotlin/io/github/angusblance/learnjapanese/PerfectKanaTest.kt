package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.Pt
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.Stroke
import io.github.angusblance.learnjapanese.data.StrokeData
import io.github.angusblance.learnjapanese.lesson.DrawingJudge
import io.github.angusblance.learnjapanese.lesson.StrokeMatcher
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A perfectly drawn kana must pass, for every kana in every script (bug: a perfect ヲ always
 * scored 59% and failed, because ML Kit can't read ヲ; the whole-script rates in
 * [HandwritingRegressionTest] still read 95%, so nothing caught it).
 *
 * "Perfect" is the kana's own reference strokes, drawn with a tiny wobble: the bench's "clean"
 * drawings (tools/handwriting_bench). ML Kit only runs on a device, so its answers for them were
 * recorded on the emulator (recorded_mlkit_*.json) and the whole [DrawingJudge] runs here on the JVM.
 * A kana added later fails [every kana has ML Kit's answers for a perfect drawing] until it's
 * recorded (see tools/handwriting_bench/README.md). Runs in CI on every PR.
 */
class PerfectKanaTest {
  private val data = File("../tools/handwriting_bench/data")
  private val datasets = listOf(
    "dataset.json" to "recorded_mlkit_seed7.json",
    "voiced_seed7.json" to "recorded_mlkit_voiced_seed7.json",
    "katakana_seed7.json" to "recorded_mlkit_katakana_seed7.json",
  )

  /** Every kana with drawing questions, in every script the app shows. */
  private val drawable: List<Kana> = Scripts.shown.flatMap { sc -> sc.items.filter { it.drawable } }

  private val reference: Map<Kana, List<Stroke>> by lazy {
    Scripts.shown.flatMap { sc ->
      val strokes = StrokeData.parse(File("src/main/assets/${sc.strokeAsset}").readText())
      sc.items.filter { it.drawable }.map { it to strokes.getValue(it.char) }
    }.toMap()
  }

  private class Perfect(val id: String, val target: String, val strokes: List<Stroke>, val read: List<String>)

  /** The clean drawings with ML Kit's recorded answers, by target character. */
  private val perfect: Map<String, List<Perfect>> by lazy {
    datasets.flatMap { (dataset, recorded) ->
      val read = Json.parseToJsonElement(data.resolve(recorded).readText()).jsonArray.associate {
        it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("candidates").jsonArray.map { c -> c.jsonPrimitive.content }
      }
      Json.parseToJsonElement(data.resolve(dataset).readText()).jsonObject.getValue("samples").jsonArray
        .map { it.jsonObject }
        .filter { it.getValue("category").jsonPrimitive.content == "clean" }
        .mapNotNull { o ->
          val id = o.getValue("id").jsonPrimitive.content
          val strokes = o.getValue("strokes").jsonArray.map { s -> s.jsonArray.map { p -> p.jsonArray.let { Pt(it[0].jsonPrimitive.float, it[1].jsonPrimitive.float) } } }
          read[id]?.let { Perfect(id, o.getValue("target").jsonPrimitive.content, strokes, it) }
        }
    }.groupBy { it.target }
  }

  @Test fun `every kana's strokes match themselves exactly`() {
    val bad = drawable.mapNotNull { k ->
      val m = StrokeMatcher.match(reference.getValue(k), reference.getValue(k), k.dakutenTicks)
      "${k.char} ${(m.score * 100).toInt()}% ${m.issues}".takeIf { !(m.countOk && m.strokesOk) || m.score < 0.99f }
    }
    assertTrue("reference strokes that don't match themselves: $bad", bad.isEmpty())
  }

  @Test fun `every kana has ML Kit's answers for a perfect drawing`() {
    val missing = drawable.filter { perfect[it.char].isNullOrEmpty() }.map { it.char }
    assertTrue("no recorded ML Kit answers for a perfect drawing of $missing: record them with tools/handwriting_bench", missing.isEmpty())
  }

  @Test fun `a perfect drawing of every kana passes`() {
    val failed = drawable.flatMap { k ->
      perfect[k.char].orEmpty().mapNotNull { p ->
        val judged = DrawingJudge.judge(StrokeMatcher.match(p.strokes, reference.getValue(k), k.dakutenTicks), k, p.read)
        "${p.id}: ${(judged.score * 100).toInt()}% ${judged.issues.firstOrNull() ?: ""} (ML Kit read ${p.read.take(3)})".takeIf { !judged.passed }
      }
    }
    assertTrue("perfect drawings that fail:\n" + failed.joinToString("\n"), failed.isEmpty())
  }

  @Test fun `a perfect drawing scores at least 90 percent`() {
    val low = drawable.flatMap { k ->
      perfect[k.char].orEmpty().mapNotNull { p ->
        val score = StrokeMatcher.match(p.strokes, reference.getValue(k), k.dakutenTicks).score
        "${p.id}: ${(score * 100).toInt()}%".takeIf { score < 0.9f }
      }
    }
    assertTrue("perfect drawings scored under 90%:\n" + low.joinToString("\n"), low.isEmpty())
  }
}
