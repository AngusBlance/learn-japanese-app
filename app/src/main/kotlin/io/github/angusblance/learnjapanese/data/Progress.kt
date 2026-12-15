package io.github.angusblance.learnjapanese.data

import kotlinx.serialization.Serializable

/**
 * Each way of knowing a character. The overall "% known" is the weighted average of all of them,
 * so a character is only 100% when every skill is strong.
 */
enum class Skill(val label: String, val description: String, val weight: Float) {
  RECOGNIZE("Reading", "See the kana, pick the sound", 2f),
  RECALL("Recall", "See the sound, pick the kana", 2f),
  TYPE("Typing", "See the kana, type the romaji", 1.5f),
  LISTEN("Listening", "Hear it, pick the kana", 1f),
  DRAW_GUIDED("Tracing", "Draw over a ghost guide", 0.5f),
  DRAW("Writing", "Draw it from memory", 1.5f),
}

@Serializable
data class SkillStat(
  /** 0..1, exponential moving average of recent results. */
  val score: Float = 0f,
  val attempts: Int = 0,
  val correct: Int = 0,
  val lastPracticed: Long = 0,
)

@Serializable
data class KanaProgress(val skills: Map<Skill, SkillStat> = emptyMap()) {
  fun stat(skill: Skill): SkillStat = skills[skill] ?: SkillStat()

  fun score(skill: Skill): Float = stat(skill).score

  val attempts: Int get() = skills.values.sumOf { it.attempts }

  val isNew: Boolean get() = attempts == 0

  /** Weighted average across every skill, 0..1. Skills never practised count as 0. */
  val overall: Float get() = overall(Skill.entries)

  /** Weighted average across [skills] only (combinations like きゃ have no writing skills). */
  fun overall(skills: Collection<Skill>): Float =
    skills.sumOf { (it.weight * score(it)).toDouble() }.toFloat() / skills.sumOf { it.weight.toDouble() }.toFloat()

  /** "% known" for [kana]: the weighted average of the skills it has. */
  fun overallFor(kana: Kana): Float = overall(kana.skills)

  /** [quality] (0..1) replaces the plain right/wrong target for graded answers like drawings. */
  fun record(skill: Skill, correct: Boolean, now: Long, quality: Float? = null): KanaProgress {
    val old = stat(skill)
    val updated = SkillStat(
      score = Scoring.next(old.score, quality ?: if (correct) 1f else 0f),
      attempts = old.attempts + 1,
      correct = old.correct + if (correct) 1 else 0,
      lastPracticed = now,
    )
    return copy(skills = skills + (skill to updated))
  }
}

object Scoring {
  /** How far each answer moves the score towards 1 (right) or 0 (wrong). */
  const val LEARNING_RATE = 0.3f

  fun next(score: Float, target: Float): Float =
    (score + LEARNING_RATE * (target - score)).coerceIn(0f, 1f)

  /**
   * Turns a drawing's similarity into a learning target. Handwriting rarely matches the reference
   * exactly, so 80%+ counts as perfect and 30% or less as a miss; in between scales linearly.
   */
  fun drawingTarget(similarity: Float): Float = ((similarity - 0.3f) / 0.5f).coerceIn(0f, 1f)
}
