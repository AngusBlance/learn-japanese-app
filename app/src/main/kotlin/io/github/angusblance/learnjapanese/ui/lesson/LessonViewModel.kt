package io.github.angusblance.learnjapanese.ui.lesson

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Scoring
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.LessonOptions
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.lesson.Stage
import io.github.angusblance.learnjapanese.lesson.StagePoints
import io.github.angusblance.learnjapanese.lesson.StrokeMatch

data class Feedback(val correct: Boolean, val title: String, val detail: String? = null)

class LessonViewModel(
  private val repo: ProgressRepository,
  chars: List<String>,
  val options: LessonOptions,
  listeningAvailable: Boolean,
  builder: SessionBuilder = SessionBuilder(Scripts[options.script], repo::get, listeningAvailable),
) : ViewModel() {
  private val builder = builder

  /** The kana script this lesson is in (hiragana today; katakana with S-005). */
  val script = Scripts[options.script]

  val auto = chars.isEmpty()
  val pool: List<Kana> =
    if (auto) builder.autoPool(if (options.stages) SessionBuilder.TARGET_POOL else SessionBuilder.poolSizeFor(options.length)) { !options.drawingOnly || it.drawable }
    else chars.map { script[it] }

  /** Stages mode only: the stages to clear, in order, and the points earned in each. */
  /**
   * The picked question types this lesson can actually use. If none work (only listening but no
   * Japanese voice, only drawing for きゃ-style kana), every type that works is used instead.
   */
  private val types: Set<Stage> = builder.possibleTypes(pool).filter { it in options.types }.ifEmpty { builder.possibleTypes(pool) }.toSet()

  val stages: List<Stage>? = if (options.stages) builder.possibleTypes(pool).filter { it in types } else null
  val stagePoints = mutableStateListOf<Int>().apply { stages?.forEach { _ -> add(0) } }
  var stageIndex by mutableIntStateOf(0)
    private set
  val stage: Stage? get() = stages?.getOrNull(stageIndex)

  /** Mixed and custom lessons: made one question at a time, so missed kana can come back (S-024). */
  private val lesson: SessionBuilder.Lesson? =
    if (stages != null) null
    else if (options.custom) builder.customLesson(pool, options.length, types) else builder.lesson(pool, options.length)

  /** Grows one question at a time in every mode: the next one is made when you move on to it. */
  val exercises = mutableStateListOf<Exercise>().apply {
    if (lesson != null) { addAll(lesson.intros); add(lesson.next()) }
    else { addAll(builder.intros(pool)); add(builder.stageExercise(stages!!.first(), pool)) }
  }

  /** Overall score for each pool kana when the session started, for the summary screen. */
  val before: Map<String, Float> = pool.associate { it.char to repo.get(it.char).overallFor(it) }

  var index by mutableIntStateOf(0)
    private set
  var feedback by mutableStateOf<Feedback?>(null)
    private set
  var correctCount by mutableIntStateOf(0)
    private set

  /** How many questions this lesson has (Stages: as many as it's taken so far). */
  val total: Int get() = lesson?.total ?: exercises.size

  val current: Exercise? get() = exercises.getOrNull(index)
  val finished: Boolean get() = index >= exercises.size

  fun record(kana: Kana, skill: Skill, correct: Boolean) {
    repo.record(kana.char, skill, correct)
    builder.noteAnswer(kana, correct)
    score(correct)
  }

  fun recordDrawing(kana: Kana, skill: Skill, match: StrokeMatch) {
    repo.record(kana.char, skill, match.passed, Scoring.drawingTarget(match.score))
    builder.noteAnswer(kana, match.passed)
    score(match.passed)
  }

  private fun score(correct: Boolean) {
    if (stages == null || stageIndex >= stages.size) return
    stagePoints[stageIndex] = StagePoints.apply(stagePoints[stageIndex], correct)
  }

  private val stageCleared: Boolean
    get() = stages != null && stageIndex < stages.size && stagePoints[stageIndex] >= StagePoints.TARGET

  fun complete(feedback: Feedback) {
    if (this.feedback != null) return
    if (feedback.correct) correctCount++
    this.feedback = if (!stageCleared) feedback else {
      val following = stages!!.getOrNull(stageIndex + 1)
      val note = "Stage cleared: ${stages[stageIndex].title}" + (following?.let { " · next: ${it.title}" } ?: " · that was the last one!")
      feedback.copy(detail = listOfNotNull(feedback.detail, note).joinToString("\n"))
    }
  }

  fun next() {
    feedback = null
    if (index == exercises.lastIndex) {
      if (lesson != null) {
        if (!lesson.done) exercises += lesson.next()
      } else {
        if (stageCleared) stageIndex++
        stage?.let { exercises += builder.stageExercise(it, pool) }
      }
    }
    index++
  }

  /** 0..1 progress for the top bar. */
  val progress: Float
    get() = if (lesson != null) index / lesson.total.toFloat()
    else stagePoints.sum() / (stages!!.size * StagePoints.TARGET).toFloat()

  fun overallNow(char: String): Float = repo.get(char).overallFor(script[char])
}
