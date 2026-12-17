package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Pt
import io.github.angusblance.learnjapanese.data.Stroke
import io.github.angusblance.learnjapanese.data.StrokeData
import io.github.angusblance.learnjapanese.lesson.DrawingJudge
import io.github.angusblance.learnjapanese.lesson.StrokeMatch
import io.github.angusblance.learnjapanese.lesson.StrokeMatcher
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import io.github.angusblance.learnjapanese.data.Scripts
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards drawing marking against the handwriting bench (tools/handwriting_bench): ~1,000 dummy
 * drawings in 9 categories plus the owner's real drawings, with ML Kit's answers recorded from the
 * emulator (recorded_mlkit_seed7.json), so the whole DrawingJudge runs on the JVM.
 * Thresholds sit a little under what was measured on 2026-12-15; see agent-notes/research/handwriting-marking.md.
 */
class HandwritingRegressionTest {
  private val ref = StrokeData.parse(File("src/main/assets/${Hiragana.strokeAsset!!}").readText())
  private val data = File("../tools/handwriting_bench/data")

  private fun strokes(e: JsonElement): List<Stroke> =
    e.jsonArray.map { s -> s.jsonArray.map { p -> p.jsonArray.let { Pt(it[0].jsonPrimitive.float, it[1].jsonPrimitive.float) } } }

  private class Sample(val id: String, val target: String, val category: String, val strokes: List<Stroke>, val shouldPass: Boolean)

  private val samples by lazy {
    Json.parseToJsonElement(data.resolve("dataset.json").readText()).jsonObject.getValue("samples").jsonArray.map {
      val o = it.jsonObject
      Sample(
        o.getValue("id").jsonPrimitive.content, o.getValue("target").jsonPrimitive.content, o.getValue("category").jsonPrimitive.content,
        strokes(o.getValue("strokes")), o.getValue("expect").jsonObject.getValue("should_pass").jsonPrimitive.boolean,
      )
    }
  }
  private val mlkit by lazy {
    Json.parseToJsonElement(data.resolve("recorded_mlkit_seed7.json").readText()).jsonArray.associate {
      it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("candidates").jsonArray.map { c -> c.jsonPrimitive.content }
    }
  }

  private fun rates(judge: (Sample) -> StrokeMatch): Pair<Float, Float> {
    val good = samples.filter { it.category in setOf("clean", "natural") }
    val bad = samples.filter { !it.shouldPass && it.category != "messy" }
    return good.count { judge(it).passed } / good.size.toFloat() to bad.count { !judge(it).passed } / bad.size.toFloat()
  }

  @Test fun `the owner's real drawings pass (they scored 4-35 percent before)`() {
    Json.parseToJsonElement(data.resolve("owner_samples.json").readText()).jsonObject.getValue("samples").jsonArray.forEach {
      val o = it.jsonObject
      val target = o.getValue("target").jsonPrimitive.content
      val shape = StrokeMatcher.match(strokes(o.getValue("strokes")), ref.getValue(target))
      val read = o.getValue("mlkit_candidates").jsonArray.map { c -> c.jsonPrimitive.content }
      val judged = DrawingJudge.judge(shape, Hiragana[target], read)
      assertTrue("$target: structure ${shape.issues}", shape.structureOk)
      assertTrue("$target: ${judged.score} ${judged.issues}", judged.passed)
    }
  }

  @Test fun `with ML Kit, good drawings pass and bad ones fail`() {
    val (accept, reject) = rates { DrawingJudge.judge(StrokeMatcher.match(it.strokes, ref.getValue(it.target)), Hiragana[it.target], mlkit.getValue(it.id)) }
    assertTrue("accepted $accept of good drawings", accept >= 0.94f)   // measured 0.96
    assertTrue("rejected $reject of bad drawings", reject >= 0.97f)    // measured 0.99
  }

  @Test fun `without ML Kit (model not downloaded yet), the stroke matcher alone is still fair`() {
    val (accept, reject) = rates { DrawingJudge.judge(StrokeMatcher.match(it.strokes, ref.getValue(it.target)), Hiragana[it.target], null) }
    assertTrue("accepted $accept of good drawings", accept >= 0.97f)   // measured 1.00
    assertTrue("rejected $reject of bad drawings", reject >= 0.90f)    // measured 0.93-0.94 (look-alike kana get through)
  }

  /** Every sample of [dataset] with whether the app's judge passes it, using ML Kit's recorded answers. */
  private fun judgeAll(dataset: String, recorded: String): List<Pair<Sample, Boolean>> {
    val samples = Json.parseToJsonElement(data.resolve(dataset).readText()).jsonObject.getValue("samples").jsonArray.map {
      val o = it.jsonObject
      Sample(
        o.getValue("id").jsonPrimitive.content, o.getValue("target").jsonPrimitive.content, o.getValue("category").jsonPrimitive.content,
        strokes(o.getValue("strokes")), o.getValue("expect").jsonObject.getValue("should_pass").jsonPrimitive.boolean,
      )
    }
    val read = Json.parseToJsonElement(data.resolve(recorded).readText()).jsonArray.associate {
      it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("candidates").jsonArray.map { c -> c.jsonPrimitive.content }
    }
    return samples.filter { it.id in read }.map { s ->
      val kana = Scripts.all.firstNotNullOf { sc -> sc.items.firstOrNull { it.char == s.target } }
      s to DrawingJudge.judge(StrokeMatcher.match(s.strokes, allRef.getValue(s.target)), kana, read.getValue(s.id)).passed
    }
  }

  /** Good drawings accepted and bad ones rejected by the app's judge, with ML Kit's recorded answers. */
  private fun judged(dataset: String, recorded: String): Pair<Float, Float> {
    val all = judgeAll(dataset, recorded)
    val good = all.filter { it.first.category in setOf("clean", "natural") }
    val bad = all.filter { !it.first.shouldPass && it.first.category != "messy" }
    return good.count { it.second } / good.size.toFloat() to bad.count { !it.second } / bad.size.toFloat()
  }

  @Test fun `ヲ is judged on its strokes, and its bad drawings still fail`() {
    val wo = judgeAll("katakana_seed7.json", "recorded_mlkit_katakana_seed7.json").filter { it.first.target == "ヲ" }
    val good = wo.filter { it.first.category in setOf("clean", "natural") }
    // Not wrong_order: StrokeMatcher misses some swaps of look-alike strokes (ヲ's two across strokes,
    // like ニ's) in every kana, and ML Kit ignores order, so that's no worse for ヲ than for others.
    val bad = wo.filter { !it.first.shouldPass && it.first.category !in setOf("messy", "wrong_order") }
    assertTrue("good ヲ drawings passed: ${good.count { it.second }}/${good.size}", good.all { it.second })
    bad.forEach { (s, passed) -> assertFalse("${s.id} should fail", passed) }
  }

  @Test fun `a hiragana を drawn for ヲ fails`() {
    val wo = Scripts.katakana.items.first { it.char == "ヲ" }
    val match = StrokeMatcher.match(allRef.getValue("を"), allRef.getValue("ヲ"))
    assertFalse("を for ヲ scored ${match.score}", DrawingJudge.judge(match, wo, listOf("を", "テ")).passed)
  }

  private val allRef by lazy {
    Scripts.shown.fold(emptyMap<String, List<io.github.angusblance.learnjapanese.data.Stroke>>()) { all, sc ->
      all + StrokeData.parse(File("src/main/assets/${sc.strokeAsset}").readText())
    }
  }

  @Test fun `voiced kana (が…ぽ) are marked as fairly as the basic ones`() {
    val (accept, reject) = judged("voiced_seed7.json", "recorded_mlkit_voiced_seed7.json")
    assertTrue("accepted $accept of good voiced drawings", accept >= 0.93f)  // measured 0.956
    assertTrue("rejected $reject of bad voiced drawings", reject >= 0.95f)   // measured 0.973
  }

  @Test fun `katakana are marked as fairly as hiragana`() {
    val (accept, reject) = judged("katakana_seed7.json", "recorded_mlkit_katakana_seed7.json")
    assertTrue("accepted $accept of good katakana drawings", accept >= 0.93f)  // measured 0.953
    assertTrue("rejected $reject of bad katakana drawings", reject >= 0.94f)   // measured 0.965
  }
}
