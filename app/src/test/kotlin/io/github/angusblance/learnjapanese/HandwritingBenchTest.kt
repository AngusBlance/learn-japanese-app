package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Pt
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.StrokeData
import io.github.angusblance.learnjapanese.lesson.StrokeMatcher
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Runs the old matcher ([LegacyStrokeMatcher], "ours_v1") and the app's [StrokeMatcher] (v2) over the
 * dummy handwriting in tools/handwriting_bench and writes their marks to
 * app/build/handwriting-bench/ours_v1*.json for tools/handwriting_bench/run_bench.py.
 * No assertions: this measures; HandwritingRegressionTest guards the results.
 */
class HandwritingBenchTest {
  @Test fun `mark the handwriting bench dataset`() {
    val datasets = File("../tools/handwriting_bench/data").listFiles { f -> f.name == "dataset.json" || f.name.startsWith("holdout_") || f.name.startsWith("voiced_") || f.name.startsWith("katakana_") }
    assumeTrue("no dataset", !datasets.isNullOrEmpty())
    datasets!!.forEach { mark(it) }
  }

  private fun mark(dataset: File) {
    val ref = Scripts.shown.fold(emptyMap<String, List<io.github.angusblance.learnjapanese.data.Stroke>>()) { all, s -> all + StrokeData.parse(File("src/main/assets/${s.strokeAsset!!}").readText()) }
    val samples = Json.parseToJsonElement(dataset.readText()).jsonObject.getValue("samples").jsonArray
    val out = buildJsonArray {
      samples.forEach { el ->
        val s = el.jsonObject
        val strokes = s.getValue("strokes").jsonArray.map { st ->
          st.jsonArray.map { p -> p.jsonArray.let { Pt(it[0].jsonPrimitive.float, it[1].jsonPrimitive.float) } }
        }
        val char = s.getValue("target").jsonPrimitive.content
        val target = ref.getValue(char)
        val ticks = Scripts.shown.firstNotNullOf { sc -> sc.items.firstOrNull { it.char == char } }.dakutenTicks
        val m = LegacyStrokeMatcher.match(strokes, target)
        val v2 = StrokeMatcher.match(strokes, target, ticks)
        add(buildJsonObject {
          put("id", s.getValue("id").jsonPrimitive.content)
          put("score", m.score)
          put("pass", m.passed)
          put("issues", JsonArray(m.issues.map { kotlinx.serialization.json.JsonPrimitive(it) }))
          // The app's StrokeMatcher (v2), to check it agrees with the Python twin `ours_v2`.
          put("v2_score", v2.score)
          put("v2_pass", v2.passed)
          put("v2_structure_ok", (v2.countOk && v2.strokesOk))
        })
      }
    }
    File("build/handwriting-bench").apply { mkdirs() }.resolve(if (dataset.name == "dataset.json") "ours_v1.json" else "ours_v1.${dataset.nameWithoutExtension}.json").writeText(out.toString())
  }
}
