package io.github.angusblance.learnjapanese.data

import io.github.angusblance.learnjapanese.Tuning
import io.github.angusblance.learnjapanese.lesson.PhraseLesson
import java.util.TimeZone

/** How many items are known (≥ [Tuning.KNOWN]), being learned, and never practised; [averageKnown] is the mean % known. */
data class Counts(val known: Int, val learning: Int, val new: Int, val averageKnown: Float) {
  val total: Int get() = known + learning + new
}

/** A kana to work on: its % known and the skill it's weakest in. */
data class WeakKana(val kana: Kana, val known: Float, val weakestSkill: Skill, val weakestScore: Float)

/** One Words section's counts. */
data class SectionSummary(val section: WordSection, val counts: Counts)

/**
 * The sums behind the Progress tab (S-009). Everything is read from a script's items or the Word
 * book, never by walking the progress map, so other keys in it (`theory:…`, anything newer) are
 * never counted as kana or words.
 */
object ProgressSummary {
  const val DAY_MS = 24 * 60 * 60 * 1000L

  /** Most kana shown under "Work on these". */
  const val WEAKEST_SHOWN = 8

  /** The local calendar day (days since 1970-01-01) that [millis] falls on. */
  fun dayOf(millis: Long, zone: TimeZone = TimeZone.getDefault()): Long =
    Math.floorDiv(millis + zone.getOffset(millis), DAY_MS)

  private fun counts(scores: List<Pair<Boolean, Float>>): Counts = Counts(
    known = scores.count { (new, s) -> !new && s >= Tuning.KNOWN },
    learning = scores.count { (new, s) -> !new && s < Tuning.KNOWN },
    new = scores.count { (new, _) -> new },
    averageKnown = if (scores.isEmpty()) 0f else scores.map { it.second }.average().toFloat(),
  )

  /** Known / learning / new kana in [script]; [Counts.averageKnown] is the Kana tab's "% known". */
  fun kana(script: KanaScript, progress: Map<String, KanaProgress>): Counts =
    counts(script.items.map { k -> (progress[k.char] ?: KanaProgress()).let { it.isNew to it.overallFor(k) } })

  /**
   * Each skill's average score over the started kana in [script] that have it (combinations aren't
   * drawn), or null if none have been started.
   */
  fun skillStrengths(script: KanaScript, progress: Map<String, KanaProgress>): Map<Skill, Float?> {
    val started = script.items.filter { progress[it.char]?.isNew == false }
    return Skill.entries.associateWith { skill ->
      started.filter { skill in it.skills }.map { progress.getValue(it.char).score(skill) }
        .takeIf { it.isNotEmpty() }?.average()?.toFloat()
    }
  }

  /** Started kana under [Tuning.KNOWN], weakest first (ties in table order), at most [n]. */
  fun weakest(script: KanaScript, progress: Map<String, KanaProgress>, n: Int = WEAKEST_SHOWN): List<WeakKana> =
    script.items.mapNotNull { k ->
      val p = progress[k.char]?.takeIf { !it.isNew } ?: return@mapNotNull null
      val known = p.overallFor(k)
      if (known >= Tuning.KNOWN) return@mapNotNull null
      val skill = k.skills.minBy { p.score(it) }
      WeakKana(k, known, skill, p.score(skill))
    }.sortedBy { it.known }.take(n)

  /** Every Words section's counts. */
  fun words(progress: Map<String, KanaProgress>, sections: List<WordSection> = WordBook.sections): List<SectionSummary> =
    sections.map { s ->
      SectionSummary(s, counts(s.phrases.map { ph -> (progress[ph.key] ?: KanaProgress()).let { it.isNew to PhraseLesson.known(it) } }))
    }

  /**
   * Days with any practice: those in the day log, plus the day of every skill's last practice
   * (so practice from before the log existed still shows; those days certainly had practice).
   */
  fun activeDays(progress: Map<String, KanaProgress>, days: Map<Long, Int>, zone: TimeZone = TimeZone.getDefault()): Set<Long> =
    days.filterValues { it > 0 }.keys + progress.values.flatMap { p -> p.skills.values.mapNotNull { s -> s.lastPracticed.takeIf { it > 0 }?.let { dayOf(it, zone) } } }

  /**
   * Days in a row with practice, up to [today]. If today hasn't been practised yet the streak
   * still counts up to yesterday (it isn't broken until a whole day is missed).
   */
  fun streak(active: Set<Long>, today: Long): Int {
    var day = if (today in active) today else today - 1
    var n = 0
    while (day in active) { n++; day-- }
    return n
  }

  /** The longest run of days in a row in [active]. */
  fun bestStreak(active: Set<Long>): Int {
    var best = 0
    for (d in active) {
      if (d - 1 in active) continue
      var n = 0
      while (d + n in active) n++
      best = maxOf(best, n)
    }
    return best
  }
}
