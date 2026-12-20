package io.github.angusblance.learnjapanese.ui.kana

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.lesson.CharExercise
import io.github.angusblance.learnjapanese.lesson.CharItem
import io.github.angusblance.learnjapanese.lesson.KanjiLesson
import io.github.angusblance.learnjapanese.ui.lesson.Feedback
import kotlin.random.Random

/** A radicals or kanji practice lesson (S-033): made a question at a time, scored like kana/words. */
class KanjiLessonViewModel(
  private val repo: ProgressRepository,
  radicals: Boolean,
  length: Int,
  listening: Boolean,
  random: Random = Random.Default,
  now: () -> Long = System::currentTimeMillis,
  listeningNow: () -> Boolean = { listening },
) : ViewModel() {
  private val items: List<CharItem> = if (radicals) CharItem.radicals else CharItem.kanji
  private val lesson = KanjiLesson(items, repo::get, listening, length, random, now, listeningNow)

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
  val progress: Float get() = index / total.toFloat()

  fun known(item: CharItem): Float = KanjiLesson.known(repo.get(item.key), item)

  /** One answer: saved under "kanji:<char>" / "radical:<char>" and fed to the lesson's working set. */
  fun record(item: CharItem, skill: Skill, correct: Boolean) {
    if (item !in asked) asked += item
    repo.record(item.key, skill, correct)
    lesson.onAnswer(item, correct)
  }

  fun complete(f: Feedback) {
    if (feedback != null) return
    answeredCount++
    if (f.correct) correctCount++
    feedback = f
  }

  fun next() {
    feedback = null
    if (index == exercises.lastIndex && !lesson.done) exercises += lesson.next()
    index++
  }
}
