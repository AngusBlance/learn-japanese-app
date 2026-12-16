package io.github.angusblance.learnjapanese.lesson

/**
 * Within one lesson, brings back the kana you get wrong (S-024): a missed kana is due again a few
 * questions later, in between the others, and stays boosted until you get it right [RIGHTS_TO_CLEAR]
 * times. Nothing is saved: long-term scores live in [io.github.angusblance.learnjapanese.data.MasteryEngine].
 */
class LessonFocus {
  private class Miss(var dueAt: Int, var rightsLeft: Int)

  private val missed = mutableMapOf<String, Miss>()
  private var lastReAskAt = -REASK_SPACING

  /** Kana missed this lesson and not yet cleared. */
  val struggling: Set<String> get() = missed.keys

  /**
   * Records an answer to [char] in question number [question]. A wrong one makes it due again
   * after [gap] more questions (2–4 is a good spread).
   */
  fun onAnswer(char: String, correct: Boolean, question: Int, gap: Int) {
    val miss = missed[char]
    when {
      !correct -> missed[char] = Miss(dueAt = question + gap, rightsLeft = RIGHTS_TO_CLEAR)
      miss != null -> if (--miss.rightsLeft <= 0) missed -= char else miss.dueAt = question + gap
    }
  }

  /** How much more likely [char] is to be asked than its scores alone say. */
  fun boost(char: String): Float = if (char in missed) MISSED_BOOST else 1f

  /**
   * The missed kana to ask now in question [question], if one is due and among [candidates]
   * (never [avoid], the one just asked). At most one re-ask every [REASK_SPACING] questions,
   * so one hard kana can't take over the lesson.
   */
  fun due(candidates: Collection<String>, avoid: String?, question: Int): String? {
    if (question - lastReAskAt < REASK_SPACING) return null
    val pick = missed.entries
      .filter { (c, m) -> m.dueAt <= question && c != avoid && c in candidates }
      .minByOrNull { it.value.dueAt }?.key ?: return null
    lastReAskAt = question
    return pick
  }

  companion object {
    /** Right answers in this lesson that stop a missed kana being pushed. */
    const val RIGHTS_TO_CLEAR = 2
    const val MISSED_BOOST = 4f
    /** Re-asks are at least this many questions apart (about 1 in 3 at most). */
    const val REASK_SPACING = 3
    val GAP = 2..4
  }
}
