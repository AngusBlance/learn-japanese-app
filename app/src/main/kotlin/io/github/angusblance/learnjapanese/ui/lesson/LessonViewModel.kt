package io.github.angusblance.learnjapanese.ui.lesson

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import io.github.angusblance.learnjapanese.data.Hiragana
import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Scoring
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.lesson.StrokeMatch

data class Feedback(val correct: Boolean, val title: String, val detail: String? = null)

class LessonViewModel(
  private val repo: ProgressRepository,
  chars: List<String>,
  length: Int,
  listeningAvailable: Boolean,
) : ViewModel() {
  private val builder = SessionBuilder(repo::get, listeningAvailable)

  val auto = chars.isEmpty()
  val pool: List<Kana> = if (auto) builder.autoPool(SessionBuilder.poolSizeFor(length)) else chars.map { Hiragana[it] }
  val exercises: List<Exercise> = builder.build(pool, length)

  /** Overall score for each pool kana when the session started, for the summary screen. */
  val before: Map<String, Float> = pool.associate { it.char to repo.get(it.char).overall }

  var index by mutableIntStateOf(0)
    private set
  var feedback by mutableStateOf<Feedback?>(null)
    private set
  var correctCount by mutableIntStateOf(0)
    private set

  val current: Exercise? get() = exercises.getOrNull(index)
  val finished: Boolean get() = index >= exercises.size

  fun record(kana: Kana, skill: Skill, correct: Boolean) = repo.record(kana.char, skill, correct)

  fun recordDrawing(kana: Kana, skill: Skill, match: StrokeMatch) =
    repo.record(kana.char, skill, match.passed, Scoring.drawingTarget(match.score))

  fun complete(feedback: Feedback) {
    if (this.feedback != null) return
    if (feedback.correct) correctCount++
    this.feedback = feedback
  }

  fun next() {
    feedback = null
    index++
  }

  fun overallNow(char: String): Float = repo.get(char).overall
}
