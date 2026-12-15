package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.data.Hiragana
import kotlin.math.max
import kotlin.math.min

/**
 * Decides whether a drawing passes, combining two markers (chosen by comparing seven of them on
 * ~2,000 dummy drawings plus the owner's real ones; see agent-notes/research/handwriting-marking.md):
 *
 * - **Readable?** ML Kit's best hiragana guess must be the target kana. It reads real handwriting
 *   far better than any stroke matcher and never mistakes look-alikes, but ignores order/direction.
 * - **Written right?** [StrokeMatcher] must find the right stroke count, order and direction.
 *
 * When ML Kit isn't available yet (model still downloading), StrokeMatcher's own pass mark decides.
 * The score shown is StrokeMatcher's, nudged to sit on the right side of the pass mark.
 */
object DrawingJudge {
  private val singles = Hiragana.all.filter { it.drawable }.map { it.char }.toSet()

  /** First guess that is a single hiragana (basic or が-style), or null if none. */
  fun topKana(candidates: List<String>): String? = candidates.firstOrNull { it in singles }

  /** [candidates]: ML Kit's guesses, best first, or null if ML Kit wasn't available. */
  fun judge(match: StrokeMatch, target: String, candidates: List<String>?): StrokeMatch {
    val issues = match.issues.toMutableList()
    val readable = if (candidates == null) {
      match.score >= StrokeMatcher.PASS
    } else {
      val read = topKana(candidates)
      when {
        read == target -> true
        read != null -> { issues.add(0, "This looks more like $read"); false }
        else -> { issues.add(0, "This is hard to read"); false }
      }
    }
    val passed = readable && match.structureOk
    return if (passed) {
      match.copy(score = max(match.score, StrokeMatcher.PASS), issues = issues.filterNot { it.endsWith(" is off") })
    } else {
      match.copy(score = min(match.score, if (match.structureOk) StrokeMatcher.PASS - 0.01f else StrokeMatcher.STRUCTURE_CAP), issues = issues)
    }
  }
}
