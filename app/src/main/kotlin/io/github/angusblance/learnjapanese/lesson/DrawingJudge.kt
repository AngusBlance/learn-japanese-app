package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaScript
import io.github.angusblance.learnjapanese.data.Scripts
import kotlin.math.max
import kotlin.math.min

/**
 * Decides whether a drawing passes, combining two markers (chosen by comparing seven of them on
 * ~2,000 dummy drawings plus the owner's real ones; see agent-notes/research/handwriting-marking.md):
 *
 * - **Readable?** ML Kit's best guess among the target's script must be the target kana. It reads
 *   real handwriting far better than any stroke matcher and never mistakes look-alikes, but ignores
 *   order/direction. For が-style kana, reading the plain kana (か) also counts: ML Kit often misses
 *   the small marks, and StrokeMatcher's stroke count already checks they were drawn.
 * - **Written right?** [StrokeMatcher] must find the right stroke count. A wrong order or direction is
 *   only a message in the issues, and never changes the result (S-037).
 *
 * When ML Kit isn't available yet (model still downloading), or the kana is one it can't read
 * ([UNREADABLE]), StrokeMatcher's own pass mark decides.
 * The score shown is StrokeMatcher's, nudged to sit on the right side of the pass mark.
 */
object DrawingJudge {
  /**
   * Kana ML Kit never reads, however well drawn: it has no ヲ at all (a clean ヲ comes back テ, チ or
   * シ, with no ヲ among its guesses), so every ヲ scored 59% and failed. These are judged by
   * StrokeMatcher alone. [DrawingJudgeTest] checks each kana's clean drawings against ML Kit's
   * recorded answers, so a new one shows up there.
   */
  val UNREADABLE = setOf("ヲ")

  /**
   * Pass mark for [UNREADABLE] kana, above StrokeMatcher's usual [StrokeMatcher.PASS]: with no
   * ML Kit check, a hiragana を drawn for ヲ scored 61% on the emulator. Good ヲ drawings on the
   * bench score 71–97%.
   */
  const val UNREADABLE_PASS = 0.7f

  /**
   * Kana ML Kit reads as a look-alike first even when drawn perfectly: a perfect り comes back
   * い first and り second two times in three. Accepted when that look-alike is the first kana
   * guess and the target the very next one (a drawn い for り isn't read that way, and
   * StrokeMatcher still checks the strokes). [PerfectKanaTest] finds any others.
   */
  val READ_FIRST_AS = mapOf("り" to "い")

  /**
   * First guess that is a single kana of [script] (basic or が-style), or null if none. Only the
   * target's own script counts, so へ read as katakana ヘ is skipped, not "looks more like ヘ".
   */
  fun topKana(candidates: List<String>, script: KanaScript): String? = kanaGuesses(candidates, script).firstOrNull()

  /** ML Kit's guesses that are single kana of [script], best first. */
  private fun kanaGuesses(candidates: List<String>, script: KanaScript): List<String> {
    val singles = script.items.filter { it.drawable }.map { it.char }.toSet()
    return candidates.filter { it in singles }
  }

  /** [candidates]: ML Kit's guesses, best first, or null if ML Kit wasn't available. */
  fun judge(match: StrokeMatch, target: Kana, candidates: List<String>?): StrokeMatch {
    val script = Scripts[target.script]
    val issues = match.issues.toMutableList()
    val readable = if (target.char in UNREADABLE) {
      match.score >= UNREADABLE_PASS
    } else if (candidates == null) {
      match.score >= unreadPass(match)
    } else {
      val guesses = kanaGuesses(candidates, script)
      val read = guesses.firstOrNull()
      when {
        read == null -> { issues.add(0, "This is hard to read"); false }
        read == target.char || read == script.base(target)?.char -> true
        READ_FIRST_AS[target.char] == read && guesses.getOrNull(1) == target.char -> true
        else -> { issues.add(0, "This looks more like $read"); false }
      }
    }
    return decide(match, readable, issues)
  }

  /**
   * Characters that look the same as a kanji, so ML Kit may give them instead of it (S-037). Not
   * recorded on a device yet: chosen by eye. Add any others that turn up.
   */
  val KANJI_TWINS = mapOf("一" to "ー－-—―‐_", "二" to "ニ=＝", "八" to "ハ", "千" to "チ", "十" to "+＋", "日" to "曰")

  /** How well the strokes must match for a kanji to pass when ML Kit's first guess is another one, or no kanji at all. */
  const val KANJI_STRONG = 0.8f

  /**
   * A drawn kanji (S-037), like [judge]: ML Kit's first kanji guess must be [char] or one of its
   * [KANJI_TWINS]. If ML Kit ranks another kanji first but does list [char], or reads no kanji, a
   * drawing whose strokes match closely ([KANJI_STRONG]) passes too: ML Kit's kanji answers haven't
   * been measured the way its kana ones have, and a good drawing must never fail for its sake.
   */
  fun judgeKanji(match: StrokeMatch, char: String, candidates: List<String>?): StrokeMatch {
    val issues = match.issues.toMutableList()
    val twins = KANJI_TWINS[char].orEmpty()
    val guesses = candidates?.map { if (it.length == 1 && it in twins) char else it }?.filter(::isKanji)
    val readable = when {
      guesses == null -> match.score >= unreadPass(match)
      guesses.firstOrNull() == char -> true
      (guesses.isEmpty() || char in guesses) && match.score >= KANJI_STRONG -> true
      guesses.isEmpty() -> { issues.add(0, "This is hard to read"); false }
      else -> { issues.add(0, "This looks more like ${guesses.first()}"); false }
    }
    return decide(match, readable, issues)
  }

  private fun isKanji(s: String): Boolean = s.length == 1 && s[0] in '\u4e00'..'\u9fff'

  /**
   * The pass mark when ML Kit isn't ready. Matching strokes in any order or direction makes it easier
   * for another character to fit, so those drawings need 70%. On the bench 253 of 254 good ones drawn
   * out of order reach it.
   */
  private fun unreadPass(match: StrokeMatch): Float = if (match.strokesOk) StrokeMatcher.PASS else UNREADABLE_PASS

  /** Pass if it's [readable] and written right, with the score nudged to sit on that side of the pass mark. */
  private fun decide(match: StrokeMatch, readable: Boolean, issues: List<String>): StrokeMatch {
    val passed = readable && match.countOk
    return if (passed) {
      match.copy(score = max(match.score, StrokeMatcher.PASS), issues = orderMessage(match, true) + issues.filterNot { it.endsWith(" is off") })
    } else {
      match.copy(score = min(match.score, if (match.countOk) StrokeMatcher.PASS - 0.01f else StrokeMatcher.STRUCTURE_CAP), issues = issues + orderMessage(match, false))
    }
  }

  /** The owner's wording (S-037). The strokes that don't fit where they were drawn show in brown. */
  private fun orderMessage(match: StrokeMatch, passed: Boolean): List<String> {
    if (match.orderOk) return emptyList()
    return listOf(if (passed) "Stroke order may be wrong, but the shape is good" else "Stroke order may be wrong")
  }
}
