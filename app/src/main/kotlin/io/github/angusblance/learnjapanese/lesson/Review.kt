package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.Tuning
import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.Phrase
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.SkillStat
import java.util.Calendar
import java.util.TimeZone
import kotlin.random.Random

/** One item (a kana or a phrase) in one skill, due for review. */
data class ReviewCard<T>(val item: T, val skill: Skill)

/**
 * The daily review (S-010). It reads the schedule S-028 already keeps ([CardWeights.rest]: a card with
 * score s rests 15^s days after it was last asked) rather than running a second one: a card is due
 * once its rest has run out, and "due today" means due by the end of today.
 */
object Review {
  /** When [stat]'s rest runs out: last asked + rest(score) days. Never asked: never due (it's new, not review). */
  fun dueAt(stat: SkillStat): Long =
    if (stat.attempts == 0 || stat.lastPracticed <= 0L) Long.MAX_VALUE
    else stat.lastPracticed + (CardWeights.rest(stat.score) * CardWeights.DAY_MS).toLong()

  /**
   * Whether [stat] is due by [by] (the end of today), checked at [now]: its rest runs out by then, and
   * it was last asked at least [Tuning.REVIEW_MIN_GAP_HOURS] ago, so a card missed at 23:30 isn't
   * "to review today" at 00:05.
   */
  fun isDue(stat: SkillStat, by: Long, now: Long): Boolean =
    dueAt(stat) <= by && now - stat.lastPracticed >= Tuning.REVIEW_MIN_GAP_HOURS * CardWeights.DAY_MS / 24

  /** How late [stat] is at [now], in rests: 1 = exactly due, 2 = a whole rest late. */
  fun lateness(stat: SkillStat, now: Long): Float = CardWeights.daysSince(stat, now) / CardWeights.rest(stat.score)

  /**
   * The cards among [items] that are due by [by], most overdue first (in rests at [now], so a weak
   * card a day late and a known one a week late compare fairly), then the weaker first.
   */
  fun <T> dueCards(items: List<T>, skillsOf: (T) -> List<Skill>, statOf: (T, Skill) -> SkillStat, by: Long, now: Long): List<ReviewCard<T>> =
    items.flatMap { item -> skillsOf(item).filter { isDue(statOf(item, it), by, now) }.map { ReviewCard(item, it) } }
      .sortedWith(
        compareByDescending<ReviewCard<T>> { lateness(statOf(it.item, it.skill), now) }
          .thenBy { statOf(it.item, it.skill).score },
      )

  /** [items]' kana cards due by [by]: the cards each started kana has now ([CardWeights.skills]). */
  fun kanaCards(items: List<Kana>, progressOf: (String) -> KanaProgress, listening: Boolean, by: Long, now: Long): List<ReviewCard<Kana>> =
    dueCards(
      items.filter { !progressOf(it.char).isNew },
      { CardWeights.skills(it, progressOf(it.char), listening) },
      { k, skill -> progressOf(k.char).stat(skill) },
      by, now,
    )

  /** [phrases]' cards due by [by] (Words, S-007): the cards each started phrase has now ([PhraseLesson.skills]). */
  fun phraseCards(phrases: List<Phrase>, progressOf: (String) -> KanaProgress, listening: Boolean, by: Long, now: Long): List<ReviewCard<Phrase>> =
    dueCards(
      phrases.filter { !progressOf(it.key).isNew },
      { PhraseLesson.skills(progressOf(it.key), listening) },
      { ph, skill -> progressOf(ph.key).stat(skill) },
      by, now,
    )

  /** The end of the local day [now] is in (the next midnight): cards due before then are due today. */
  fun endOfDay(now: Long, zone: TimeZone = TimeZone.getDefault()): Long =
    Calendar.getInstance(zone).run {
      timeInMillis = now
      set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
      add(Calendar.DAY_OF_MONTH, 1)
      timeInMillis
    }
}

/**
 * Plays a review: the first [length] of [cards] (most overdue first), never the same item twice
 * running if another card can go first. A missed card comes back [Tuning.REVIEW_RETRIES] time(s), [Tuning.REASK_GAP]
 * questions later, so you see it again while the answer is fresh. Re-asks add to [total].
 */
class ReviewQueue<T>(cards: List<ReviewCard<T>>, length: Int, private val random: Random) {
  private val waiting = ArrayDeque(cards.take(length))
  /** Re-asks, each with the question number it's due at. */
  private val retries = mutableListOf<Pair<Int, ReviewCard<T>>>()
  private val retried = mutableMapOf<ReviewCard<T>, Int>()
  private var asked = 0
  private var last: ReviewCard<T>? = null
  private var extra = 0
  private var answered = 0

  /** The cards the review started with. */
  val size: Int = waiting.size
  val total: Int get() = size + extra
  val done: Boolean get() = waiting.isEmpty() && retries.isEmpty()
  val isEmpty: Boolean get() = size == 0

  fun next(): ReviewCard<T> {
    check(!done)
    asked++
    val retry = retries.filter { it.first <= asked }.minByOrNull { it.first }
      ?.takeIf { it.second.item != last?.item || waiting.isEmpty() }
      ?: retries.takeIf { waiting.isEmpty() }?.minByOrNull { it.first }
    val card = if (retry != null) {
      retries.remove(retry); retry.second
    } else {
      // The item with the most cards left goes next (never the last one if another can), so a kana
      // with several due cards is spread through the review instead of bunching up at the end.
      val left = waiting.groupingBy { it.item }.eachCount()
      val pick = waiting.filter { it.item != last?.item }.ifEmpty { waiting }.maxBy { left.getValue(it.item) }
      waiting.remove(pick); pick
    }
    last = card
    return card
  }

  /** How the latest card went: a miss brings it back a few questions later (once). */
  fun onAnswer(correct: Boolean) {
    val card = last ?: return
    if (answered == asked) return // one answer per question
    answered = asked
    if (correct || (retried[card] ?: 0) >= Tuning.REVIEW_RETRIES) return
    retried[card] = (retried[card] ?: 0) + 1
    retries += (asked + Tuning.REASK_GAP.random(random)) to card
    extra++
  }
}
