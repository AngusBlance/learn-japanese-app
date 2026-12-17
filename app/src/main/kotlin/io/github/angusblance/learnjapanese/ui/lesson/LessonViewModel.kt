package io.github.angusblance.learnjapanese.ui.lesson

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableFloatStateOf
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
  /** Asked before each new Mixed question, so muting mid-lesson stops listening questions. */
  listeningNow: (() -> Boolean)? = null,
) : ViewModel() {
  private val builder = builder.also { b -> listeningNow?.let { b.listeningNow = it } }

  /** The kana script this lesson is in (hiragana today; katakana with S-005). */
  val script = Scripts[options.script]

  val auto = chars.isEmpty()
  /** A reading run (S-026): one continuous stream of kana instead of separate questions. */
  val run = options.run
  /** The daily review (S-010): the cards due today. With nothing due it's an Auto practice lesson instead. */
  private val reviewLesson: SessionBuilder.Lesson? = if (options.review && run == null) builder.reviewLesson(options.length) else null
  val review: Boolean get() = reviewLesson != null
  /** Mixed Auto (S-028): the question picker chooses from every started kana as the lesson goes. */
  private val autoMixed = auto && run == null && !options.stages && !options.custom && reviewLesson == null
  val pool: List<Kana> =
    if (reviewLesson != null) builder.dueCards().map { it.item }.distinct()
    else if (auto && run != null) builder.runPool()
    else if (autoMixed) builder.autoCandidates(options.length)
    else if (auto) builder.autoPool(if (options.stages) SessionBuilder.TARGET_POOL else SessionBuilder.poolSizeFor(options.length)) { !options.drawingOnly || it.drawable }
    else chars.map { script[it] }

  /** Stages mode only: the stages to clear, in order, and the points earned in each. */
  /**
   * The picked question types this lesson can actually use. If none work (only listening but no
   * Japanese voice, only drawing for きゃ-style kana), every type that works is used instead.
   */
  private val types: Set<Stage> = builder.possibleTypes(pool).filter { it in options.types }.ifEmpty { builder.possibleTypes(pool) }.toSet()

  val stages: List<Stage>? = if (options.stages && run == null && reviewLesson == null) builder.possibleTypes(pool).filter { it in types } else null
  val stagePoints = mutableStateListOf<Int>().apply { stages?.forEach { _ -> add(0) } }
  var stageIndex by mutableIntStateOf(0)
    private set
  val stage: Stage? get() = stages?.getOrNull(stageIndex)

  /** Mixed and custom lessons: made one question at a time, so missed kana can come back (S-024). */
  private val lesson: SessionBuilder.Lesson? =
    if (reviewLesson != null) reviewLesson
    else if (stages != null || run != null) null
    else if (options.custom) builder.customLesson(pool, options.length, types)
    else if (autoMixed) builder.autoLesson(pool, options.length)
    else builder.lesson(pool, options.length)

  /** Grows one question at a time in every mode: the next one is made when you move on to it. */
  val exercises = mutableStateListOf<Exercise>().apply {
    if (lesson != null) { addAll(lesson.intros); add(lesson.next()) }
    else if (run != null) { addAll(builder.intros(pool)); add(Exercise.Run(run)) }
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

  /** The next piece of a reading run: a kana or a short word (S-026). */
  fun runToken(last: Kana?): List<Kana> = builder.runToken(pool, last)

  /** Kana answered and answered right, across the lesson (a reading run's summary counts these). */
  var kanaAnswered by mutableIntStateOf(0)
    private set
  var kanaRight by mutableIntStateOf(0)
    private set
  /** Kana asked so far, for the summary. */
  val asked = mutableStateListOf<String>()

  /** 0..1 through a reading run and "37 / 100" or "1:23", reported by its screen. */
  var runProgress by mutableFloatStateOf(0f)
  var runCounter by mutableStateOf("")

  fun record(kana: Kana, skill: Skill, correct: Boolean) {
    kanaAnswered++; if (correct) kanaRight++
    if (kana.char !in asked) asked += kana.char
    repo.record(kana, skill, correct)
    builder.noteAnswer(kana, correct)
    score(correct)
  }

  /** A choice question on [target] was answered with [picked]: they're remembered as a mix-up (S-028). */
  fun noteMixUp(target: Kana, picked: Kana) = repo.noteMixUp(target, picked)

  fun recordDrawing(kana: Kana, skill: Skill, match: StrokeMatch) {
    if (kana.char !in asked) asked += kana.char
    repo.record(kana, skill, match.passed, Scoring.drawingTarget(match.score))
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
      } else if (stages != null) {
        if (stageCleared) stageIndex++
        stage?.let { exercises += builder.stageExercise(it, pool) }
      }
    }
    index++
  }

  /** 0..1 progress for the top bar. */
  val progress: Float
    get() = if (run != null) (if (finished) 1f else if (current is Exercise.Run) runProgress else 0f)
    else if (lesson != null) index / lesson.total.toFloat()
    else stagePoints.sum() / (stages!!.size * StagePoints.TARGET).toFloat()

  fun overallNow(char: String): Float = repo.get(char).overallFor(script[char])
}
