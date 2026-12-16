package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.Tuning
import kotlin.random.Random

/**
 * The few kana a Mixed lesson is working on right now, with learning steps (S-028 §2). It isn't saved.
 *
 * - A kana joins when there's room and is asked within a question or two.
 * - After each answer it's due again [steps] questions later (2, then 4, then 8, ± [jitter]);
 *   a wrong answer starts its steps again and boosts it.
 * - After [rightsToSettle] right in a row it leaves (settles), making room for another. A kana
 *   missed this lesson gets one follow-up from outside the set at the last step (8 questions on):
 *   wrong, and it wants back in.
 *
 * Questions are numbered by the lesson (1, 2, 3…); a kana due at question n can be asked at n or later.
 */
class WorkingSet(
  val capacity: Int = Tuning.WORKING_SET,
  private val steps: List<Int> = Tuning.LEARNING_STEPS,
  private val jitter: Int = Tuning.STEP_JITTER,
  private val rightsToSettle: Int = Tuning.RIGHTS_TO_SETTLE,
  private val random: Random = Random.Default,
) {
  private class Member(var step: Int, var dueAt: Int, var rights: Int = 0, var missed: Boolean = false)

  private val members = linkedMapOf<String, Member>()
  private val followUps = linkedMapOf<String, Int>()
  private val settledChars = mutableSetOf<String>()

  /** Kana in the set, in the order they joined. */
  val chars: List<String> get() = members.keys.toList()
  val hasRoom: Boolean get() = members.size < capacity
  /** Kana that settled (left the set) this lesson. */
  val settled: Set<String> get() = settledChars
  operator fun contains(char: String): Boolean = char in members

  /** [char] joins and is first due at question [dueAt] (kana joining together are spread out by the picker). */
  fun join(char: String, dueAt: Int) {
    if (char in members) return
    followUps -= char
    members[char] = Member(step = 0, dueAt = dueAt)
  }

  /** How much likelier [char] is to be picked inside the set: boosted after a miss until it settles. */
  fun boost(char: String): Float = if (members[char]?.missed == true) Tuning.MISSED_BOOST else 1f

  /**
   * An answer to [char] in question [question]. [counts] is false for kana that were only part of a
   * Pairs/word/typing run question: those misses still count, but their rights don't move the steps.
   * Returns true if a kana outside the set should join (missed outside, or failed its follow-up).
   */
  fun onAnswer(char: String, correct: Boolean, question: Int, counts: Boolean = true): Boolean {
    val m = members[char]
    if (m == null) {
      if (counts || !correct) followUps -= char
      return !correct
    }
    if (!correct) {
      m.step = 0; m.rights = 0; m.missed = true
      m.dueAt = question + gap(0)
      return false
    }
    if (!counts) return false
    m.rights++
    if (m.rights >= rightsToSettle) {
      members -= char
      settledChars += char
      if (m.missed) followUps[char] = question + gap(steps.lastIndex)
    } else {
      m.step = (m.step + 1).coerceAtMost(steps.lastIndex)
      m.dueAt = question + gap(m.step)
    }
    return false
  }

  /** The kana due by question [question] (members first, then follow-ups), never [avoid]; the longest-waiting first. */
  fun due(question: Int, avoid: String?): String? =
    members.entries.filter { it.value.dueAt <= question && it.key != avoid }.minByOrNull { it.value.dueAt }?.key
      ?: followUps.entries.filter { it.value <= question && it.key != avoid }.minByOrNull { it.value }?.key

  /** When [char] is next due, if it's in the set. */
  fun dueAt(char: String): Int? = members[char]?.dueAt

  private fun gap(step: Int): Int = (steps[step] + random.nextInt(-jitter, jitter + 1)).coerceAtLeast(2)
}
