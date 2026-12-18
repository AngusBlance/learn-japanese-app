package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.Tuning
import io.github.angusblance.learnjapanese.data.ScriptId
import io.github.angusblance.learnjapanese.data.Skill
import kotlinx.serialization.Serializable

/**
 * Stages mode: one stage per question type, in order of difficulty. Each stage needs
 * [StagePoints.TARGET] points; every answered item scores +[StagePoints.RIGHT] or
 * −[StagePoints.WRONG] (never below 0). The lesson ends when every stage is cleared.
 */
enum class Stage(val title: String, val skill: Skill) {
  KANA_TO_ROMAJI("Kana → romaji", Skill.RECOGNIZE),
  ROMAJI_TO_KANA("Romaji → kana", Skill.RECALL),
  PAIRS("Pairs", Skill.RECOGNIZE),
  TYPE("Type the romaji", Skill.TYPE),
  WORDS("Type words", Skill.TYPE),
  LONG_RUN("Type long runs", Skill.TYPE),
  LISTEN("Sound → kana", Skill.LISTEN),
  TRACE("Trace", Skill.DRAW_GUIDED),
  DRAW("Draw from memory", Skill.DRAW);

  val drawing: Boolean get() = this == TRACE || this == DRAW

  companion object {
    /**
     * Pairs, words and long runs need several kana; words need a word list; listening needs a
     * Japanese voice; tracing and drawing need at least one single kana with stroke data
     * (combinations like きゃ aren't drawn).
     */
    fun forLesson(poolSize: Int, listeningAvailable: Boolean, drawable: Boolean = true, hasWords: Boolean = true): List<Stage> = entries.filter {
      when (it) {
        PAIRS, LONG_RUN -> poolSize >= 2
        WORDS -> poolSize >= 2 && hasWords
        LISTEN -> listeningAvailable
        TRACE, DRAW -> drawable
        else -> true
      }
    }
  }
}

object StagePoints {
  const val TARGET = Tuning.STAGE_TARGET
  const val RIGHT = Tuning.STAGE_RIGHT
  const val WRONG = Tuning.STAGE_WRONG

  fun apply(points: Int, correct: Boolean): Int =
    if (correct) minOf(TARGET, points + RIGHT) else maxOf(0, points - WRONG)
}

/** How long a reading run lasts (S-026): a number of kana, or minutes. */
@Serializable
data class RunLength(val kana: Int = 0, val minutes: Int = 0) {
  val timed: Boolean get() = minutes > 0
  val label: String get() = if (timed) "$minutes min" else "$kana kana"
  /** For SharedPreferences: "100" or "2m". */
  val code: String get() = if (timed) "${minutes}m" else "$kana"

  companion object {
    val CHOICES = listOf(RunLength(kana = 50), RunLength(kana = 100), RunLength(kana = 200), RunLength(minutes = 1), RunLength(minutes = 2), RunLength(minutes = 5))
    val DEFAULT = RunLength(kana = 100)
    fun parse(code: String?): RunLength? = CHOICES.firstOrNull { it.code == code }
  }
}

/**
 * How a lesson runs: a fixed number of mixed questions, stages until all are cleared, or a reading
 * run ([run], S-026), in [script], using only the question [types] the learner picked (all by default; S-020).
 */
@Serializable
data class LessonOptions(
  val length: Int,
  val stages: Boolean,
  val script: ScriptId = ScriptId.HIRAGANA,
  val types: Set<Stage> = Stage.entries.toSet(),
  val run: RunLength? = null,
  /** The daily review (S-010): the cards due today instead of a normal lesson. Default false, so older saved state loads. */
  val review: Boolean = false,
) {
  val custom: Boolean get() = types != Stage.entries.toSet()

  /** Only drawing questions: lessons then use kana that can be drawn (not きゃ-style). */
  val drawingOnly: Boolean get() = run == null && types.isNotEmpty() && types.all { it.drawing }
}
