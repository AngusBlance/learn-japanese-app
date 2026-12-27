package io.github.angusblance.learnjapanese.ui.kana

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Scoring
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.lesson.CharExercise
import io.github.angusblance.learnjapanese.lesson.CharItem
import io.github.angusblance.learnjapanese.lesson.CharSession
import io.github.angusblance.learnjapanese.lesson.CharType
import io.github.angusblance.learnjapanese.lesson.KanjiLesson
import io.github.angusblance.learnjapanese.lesson.KanjiStages
import io.github.angusblance.learnjapanese.lesson.StrokeMatch
import io.github.angusblance.learnjapanese.ui.lesson.Feedback
import kotlin.random.Random

/** A radicals or kanji practice lesson (S-033): made a question at a time, scored like kana/words. */
class KanjiLessonViewModel(
  private val repo: ProgressRepository,
  radicals: Boolean,
  length: Int,
  random: Random = Random.Default,
  now: () -> Long = System::currentTimeMillis,
  /** The ones the learner chose, or empty for Auto. */
  chars: List<String> = emptyList(),
  types: Set<CharType> = CharType.ALL,
  stagesMode: Boolean = false,
) : ViewModel() {
  private val section: List<CharItem> = if (radicals) CharItem.radicals else CharItem.kanji
  private val chosen: List<CharItem> = section.filter { it.char in chars }
  private val items: List<CharItem> = chosen.ifEmpty { section }
  private val stagesLesson: KanjiStages? =
    if (stagesMode) KanjiStages(chosen.ifEmpty { KanjiStages.autoPool(section, repo::get) }, repo::get, types, section, random, now) else null
  private val lesson: CharSession = stagesLesson
    ?: KanjiLesson(items, repo::get, length, random, now, types, chosen = chosen.isNotEmpty(), optionPool = section)

  /** Stages mode (S-037): the picked question types in order, or null in a Mixed lesson. */
  val stages: List<CharType>? = stagesLesson?.stages
  /** The current stage and its points, for the header: read after every answer and question. */
  var stageIndex by mutableIntStateOf(0)
    private set
  var stagePoints by mutableIntStateOf(0)
    private set
  private var stagesProgress by mutableFloatStateOf(0f)

  private fun readStage() {
    val s = stagesLesson ?: return
    stageIndex = s.index; stagePoints = s.stagePoints[s.index]; stagesProgress = s.progress
  }

  val exercises = mutableStateListOf<CharExercise>().apply { add(lesson.next()) }
  var index by mutableIntStateOf(0)
    private set
  var feedback by mutableStateOf<Feedback?>(null)
    private set
  var correctCount by mutableIntStateOf(0)
    private set
  var answeredCount by mutableIntStateOf(0)
    private set

  val asked = mutableStateListOf<CharItem>()
  val before: Map<String, Float> = items.associate { it.char to known(it) }

  val current: CharExercise? get() = exercises.getOrNull(index)
  val finished: Boolean get() = index >= exercises.size
  val total: Int get() = lesson.total
  val progress: Float get() = if (stages != null) stagesProgress else index / total.toFloat()

  fun known(item: CharItem): Float = KanjiLesson.known(repo.get(item.key), item)

  /** One answer: saved under "kanji:<char>" / "radical:<char>" and fed to the lesson's working set. */
  fun record(item: CharItem, skill: Skill, correct: Boolean) {
    if (item !in asked) asked += item
    repo.record(item.key, skill, correct)
    lesson.onAnswer(item, correct)
    readStage()
  }

  /** A drawing (S-037), graded by how close it was, like a kana's. */
  fun recordDrawing(item: CharItem, skill: Skill, match: StrokeMatch) {
    if (item !in asked) asked += item
    repo.record(item.key, skill, match.passed, Scoring.drawingTarget(match.score))
    lesson.onAnswer(item, match.passed)
    readStage()
  }

  fun complete(f: Feedback) {
    if (feedback != null) return
    answeredCount++
    if (f.correct) correctCount++
    val s = stagesLesson
    feedback = if (s == null || !s.stageCleared) f else {
      val note = "Stage cleared: ${s.stages[s.index].title}" + (s.stages.getOrNull(s.index + 1)?.let { " · next: ${it.title}" } ?: " · that was the last one!")
      f.copy(detail = listOfNotNull(f.detail, note).joinToString("\n"))
    }
  }

  fun next() {
    feedback = null
    if (index == exercises.lastIndex && !lesson.done) exercises += lesson.next()
    readStage()
    index++
  }
}
