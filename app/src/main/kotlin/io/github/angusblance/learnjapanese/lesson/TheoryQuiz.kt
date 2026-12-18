package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.TheoryLesson
import io.github.angusblance.learnjapanese.data.TheoryQuestion
import kotlin.random.Random

/** A theory question as asked: its options in a shuffled order. */
data class TheoryAsk(val question: TheoryQuestion, val options: List<String>)

/**
 * A theory lesson's "Check yourself" quiz (S-016): every question once, weakest first (never-asked
 * ones count as 0%), options shuffled, and a missed question asked once more at the end. Listening
 * questions are left out while there's no voice or sound is muted.
 */
class TheoryQuiz(
  val lesson: TheoryLesson,
  private val progressOf: (String) -> KanaProgress,
  listening: Boolean,
  private val random: Random = Random.Default,
) {
  private val queue = ArrayDeque<TheoryQuestion>()
  private val retried = mutableSetOf<String>()

  init {
    lesson.questions.filter { listening || it.hear == null }.shuffled(random)
      .sortedBy { progressOf(lesson.key(it)).score(it.skill) }
      .forEach { queue += it }
  }

  /** Questions still to come, retries included. */
  val left: Int get() = queue.size

  fun next(): TheoryAsk? = queue.removeFirstOrNull()?.let { TheoryAsk(it, it.options.shuffled(random)) }

  /** A miss brings the question back at the end, once. */
  fun onAnswer(q: TheoryQuestion, correct: Boolean) {
    if (!correct && retried.add(q.id)) queue += q
  }
}
