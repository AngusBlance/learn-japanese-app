package io.github.angusblance.learnjapanese.data

import io.github.angusblance.learnjapanese.Tuning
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

  /**
   * See the character, know what it means (S-033). Only kanji and radicals use it; kana never do, so
   * it is left out of [Kana.skills] and of the kana Progress tab. A character "knows" its meaning
   * when this is strong.
   */
  MEANING("Meaning", "See the character, pick what it means", 2f),
}

@Serializable
data class SkillStat(
  /** 0..1, how well this skill is known; moved by [MasteryEngine.update]. */
  val score: Float = 0f,
  val attempts: Int = 0,
  val correct: Int = 0,
  val lastPracticed: Long = 0,
  /** Right answers in a row (S-024). New fields have defaults so older progress files load. */
  val streak: Int = 0,
  /** Wrong answers in a row: each one costs more than the last. */
  val misses: Int = 0,
  /** Times the score fell from known (≥ 80%): for spaced review later (S-010). */
  val lapses: Int = 0,
  /** When the score last fell from known (0 if never): such a kana comes up more for a couple of days (S-028). */
  val lastLapse: Long = 0,
)

@Serializable
data class KanaProgress(
  val skills: Map<Skill, SkillStat> = emptyMap(),
  /** Kana this one was mixed up with in a choice question (picked instead, or picked for it), and when (S-028). */
  val mixUps: Map<String, Long> = emptyMap(),
) {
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

  /** When any skill was last practised (0 if never). */
  val lastPracticed: Long get() = skills.values.maxOfOrNull { it.lastPracticed } ?: 0L

  /** Remembers that this kana was confused with [other] at [now]. Doesn't touch any score. */
  fun mixedUpWith(other: String, now: Long): KanaProgress = copy(mixUps = mixUps + (other to now))

  /** One answer, scored by [MasteryEngine]. [quality] (0..1) grades answers like drawings. */
  fun record(skill: Skill, correct: Boolean, now: Long, quality: Float? = null): KanaProgress =
    copy(skills = skills + (skill to MasteryEngine.update(stat(skill), correct, now, quality)))

  /**
   * One answer on [kana] (S-025). Once it's past [Tuning.CHOICE_UNTIL] it no longer gets the easy
   * Reading/Recall questions, so typing it also counts as reading it and drawing it from memory as
   * recalling it; otherwise those scores would freeze and its % could never reach 100.
   */
  fun record(kana: Kana, skill: Skill, correct: Boolean, now: Long, quality: Float? = null): KanaProgress {
    val also = HARDER_FORM_OF[skill]?.takeIf { overallFor(kana) >= Tuning.CHOICE_UNTIL && it in kana.skills }
    val once = record(skill, correct, now, quality)
    return if (also == null) once else once.record(also, correct, now, quality)
  }

  companion object {
    /** Typing is harder reading; drawing from memory is harder recall. */
    val HARDER_FORM_OF = mapOf(Skill.TYPE to Skill.RECOGNIZE, Skill.DRAW to Skill.RECALL)
  }
}

object Scoring {
  /**
   * Turns a drawing's similarity into a learning target. Handwriting rarely matches the reference
   * exactly, so 80%+ counts as perfect and 30% or less as a miss; in between scales linearly.
   */
  fun drawingTarget(similarity: Float): Float = ((similarity - 0.3f) / 0.5f).coerceIn(0f, 1f)
}
