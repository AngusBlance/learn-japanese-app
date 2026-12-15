package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.data.Pt
import io.github.angusblance.learnjapanese.data.Stroke
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class StrokeMatch(
  /** 0..1 similarity to the correct character. */
  val score: Float,
  /** Score of each correct stroke, in stroke order (0 if it was missing). */
  val strokeScores: List<Float>,
  /** Plain-language problems, e.g. "Stroke 2 is drawn backwards". */
  val issues: List<String>,
) {
  val passed: Boolean get() = score >= StrokeMatcher.PASS
}

/**
 * Scores a drawn character against the correct strokes, without ML.
 *
 * Both drawings are centred and scaled to the same size (so position and size on the grid don't
 * matter, but the strokes' layout relative to each other does). Each stroke is resampled to evenly
 * spaced points and compared point by point with the stroke at the same position in stroke order.
 * Comparing in order means drawing direction and stroke order count. Overall score blends the
 * average stroke with the worst one, so one badly wrong stroke can't hide behind good ones.
 *
 * Constants were tuned on simulated handwriting (the correct strokes with random skew, scaling and
 * wobble): careful drawings pass ~98%, sloppy ones ~50%, and no drawing of a different kana passes.
 */
object StrokeMatcher {
  const val PASS = 0.6f
  /** Highest score for a wrong stroke count, direction or order: always just under a pass. */
  private const val STRUCTURE_CAP = 0.55f
  /** Average point distance (as a fraction of character size) at which a stroke scores 0. */
  private const val ZERO_AT = 0.25f
  private const val POINTS = 24

  fun match(user: List<Stroke>, reference: List<Stroke>): StrokeMatch {
    val drawn = user.filter { it.isNotEmpty() }
    if (drawn.isEmpty()) return StrokeMatch(0f, reference.map { 0f }, listOf("Nothing drawn"))
    val u = normalize(drawn).map { resample(it) }
    val r = normalize(reference).map { resample(it) }
    return if (u.size == r.size) sameCount(u, r) else differentCount(u, r)
  }

  private fun sameCount(u: List<Stroke>, r: List<Stroke>): StrokeMatch {
    val issues = mutableListOf<String>()
    var scores = u.indices.map { i ->
      val forward = sim(distance(u[i], r[i]))
      val backward = sim(distance(u[i].reversed(), r[i]))
      if (backward - forward > 0.25f) {
        issues += "Stroke ${i + 1} is drawn backwards"
        backward * 0.5f
      } else {
        forward
      }
    }

    if (u.size in 2..5) {
      val best = bestOrder(u, r)
      if (best.average() - scores.average() > 0.2f) {
        issues.clear()
        issues += "Right shape, but the strokes are in the wrong order"
        scores = best.map { it * 0.7f }
      }
    }
    scores.forEachIndexed { i, s ->
      if (s < 0.4f && issues.none { it.startsWith("Stroke ${i + 1} ") } && issues.none { "order" in it }) {
        issues += "Stroke ${i + 1} is off"
      }
    }
    var score = 0.6f * scores.average().toFloat() + 0.4f * scores.min()
    // A good-looking character with a backwards stroke or the wrong order is still a miss.
    if (issues.any { "backwards" in it || "order" in it }) score = min(score, STRUCTURE_CAP)
    return StrokeMatch(score, scores, issues)
  }

  private fun differentCount(u: List<Stroke>, r: List<Stroke>): StrokeMatch {
    val used = mutableSetOf<Int>()
    val scores = r.map { ref ->
      val best = u.indices.filter { it !in used }.maxByOrNull { sim(distance(u[it], ref)) }
      if (best == null) 0f else { used += best; sim(distance(u[best], ref)) }
    }
    val score = min(scores.sum() / max(u.size, r.size) * 0.8f, STRUCTURE_CAP)
    val plural = if (r.size == 1) "stroke" else "strokes"
    return StrokeMatch(score, scores, listOf("This kana has ${r.size} $plural, you drew ${u.size}"))
  }

  /** Per-stroke scores under the best pairing of drawn strokes to correct strokes. */
  private fun bestOrder(u: List<Stroke>, r: List<Stroke>): List<Float> =
    permutations(u.indices.toList())
      .map { perm -> r.indices.map { i -> sim(distance(u[perm[i]], r[i])) } }
      .maxBy { it.sum() }

  private fun permutations(items: List<Int>): List<List<Int>> =
    if (items.size <= 1) listOf(items)
    else items.flatMap { first -> permutations(items - first).map { listOf(first) + it } }

  private fun sim(d: Float) = (1f - d / ZERO_AT).coerceIn(0f, 1f)

  private fun distance(a: Stroke, b: Stroke): Float =
    a.indices.map { hypot(a[it].x - b[it].x, a[it].y - b[it].y) }.average().toFloat()

  /** Centre the whole character on (0,0) and scale its larger side to 1. */
  fun normalize(strokes: List<Stroke>): List<Stroke> {
    val all = strokes.flatten()
    val minX = all.minOf { it.x }; val maxX = all.maxOf { it.x }
    val minY = all.minOf { it.y }; val maxY = all.maxOf { it.y }
    val cx = (minX + maxX) / 2; val cy = (minY + maxY) / 2
    val scale = max(max(maxX - minX, maxY - minY), 1e-3f)
    return strokes.map { s -> s.map { Pt((it.x - cx) / scale, (it.y - cy) / scale) } }
  }

  /** [POINTS] points evenly spaced along the stroke's length. */
  fun resample(stroke: Stroke, n: Int = POINTS): Stroke {
    if (stroke.size == 1) return List(n) { stroke[0] }
    val seg = stroke.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }
    val total = seg.sum()
    if (total == 0f) return List(n) { stroke[0] }
    val out = mutableListOf(stroke.first())
    var acc = 0f
    var i = 0
    for (k in 1 until n - 1) {
      val target = total * k / (n - 1)
      while (i < seg.size - 1 && acc + seg[i] < target) { acc += seg[i]; i++ }
      val t = if (seg[i] > 0f) min(1f, (target - acc) / seg[i]) else 0f
      val a = stroke[i]; val b = stroke[i + 1]
      out += Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
    }
    out += stroke.last()
    return out
  }
}
