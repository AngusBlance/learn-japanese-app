package io.github.angusblance.learnjapanese.data

import kotlinx.serialization.json.Json

data class Pt(val x: Float, val y: Float)

typealias Stroke = List<Pt>

/**
 * Correct strokes for each kana, in stroke order, on KanjiVG's 109×109 canvas. One asset per
 * script ([KanaScript.strokeAsset]).
 * Source: KanjiVG (CC BY-SA 3.0, Ulrich Apel), converted by tools/kanjivg_to_json.py.
 */
object StrokeData {
  const val CANVAS = 109f
  const val CREDIT = "Stroke order data: KanjiVG by Ulrich Apel, CC BY-SA 3.0"

  fun parse(json: String): Map<String, List<Stroke>> =
    Json.decodeFromString<Map<String, List<List<Float>>>>(json).mapValues { (_, strokes) ->
      strokes.map { flat -> flat.chunked(2) { (x, y) -> Pt(x, y) } }
    }
}
