package io.github.angusblance.learnjapanese.ui.words

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import io.github.angusblance.learnjapanese.data.Phrase
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.WordBook
import io.github.angusblance.learnjapanese.lesson.PhraseExercise
import io.github.angusblance.learnjapanese.lesson.PhraseLesson
import io.github.angusblance.learnjapanese.ui.lesson.Feedback
import kotlin.random.Random

/** A Words practice lesson for one section (S-007): made a question at a time, scored like kana. */
class PhraseLessonViewModel(
  private val repo: ProgressRepository,
  sectionId: String,
  length: Int,
  listening: Boolean,
  random: Random = Random.Default,
  now: () -> Long = System::currentTimeMillis,
  listeningNow: () -> Boolean = { listening },
) : ViewModel() {
  val section = WordBook.section(sectionId)
  private val lesson = PhraseLesson(section.phrases, repo::get, listening, length, random, now, listeningNow)

  val exercises = mutableStateListOf<PhraseExercise>().apply { add(lesson.next()) }
  var index by mutableIntStateOf(0)
    private set
  var feedback by mutableStateOf<Feedback?>(null)
    private set
  var correctCount by mutableIntStateOf(0)
    private set
  var answeredCount by mutableIntStateOf(0)
    private set

  /** Phrases asked so far, with their % known when the lesson started, for the summary. */
  val asked = mutableStateListOf<Phrase>()
  val before: Map<String, Float> = section.phrases.associate { it.id to known(it) }

  val current: PhraseExercise? get() = exercises.getOrNull(index)
  val finished: Boolean get() = index >= exercises.size
  /** Questions in the lesson, "New phrase" cards included. */
  val total: Int get() = lesson.total
  val progress: Float get() = index / total.toFloat()

  fun known(ph: Phrase): Float = PhraseLesson.known(repo.get(ph.key))

  /** One answer: saved like a kana answer (under "word:<id>") and fed to the lesson's working set. */
  fun record(ph: Phrase, skill: Skill, correct: Boolean) {
    if (ph !in asked) asked += ph
    repo.record(ph.key, skill, correct)
    lesson.onAnswer(ph, correct)
  }

  fun complete(f: Feedback) {
    if (feedback != null) return
    answeredCount++
    if (f.correct) correctCount++
    feedback = f
  }

  /** "New phrase" cards have nothing to answer: just move on. */
  fun next() {
    feedback = null
    if (index == exercises.lastIndex && !lesson.done) exercises += lesson.next()
    index++
  }
}
