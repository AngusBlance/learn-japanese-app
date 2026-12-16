package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.LessonOptions
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.lesson.Stage
import io.github.angusblance.learnjapanese.lesson.StagePoints
import io.github.angusblance.learnjapanese.ui.lesson.Feedback
import io.github.angusblance.learnjapanese.ui.lesson.LessonViewModel
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StagesTest {
  private fun lesson(chars: List<String> = emptyList(), listening: Boolean = true): LessonViewModel {
    val repo = ProgressRepository(file = null)
    return LessonViewModel(repo, chars, LessonOptions(20, stages = true), listening, SessionBuilder(Hiragana, repo::get, listening, Random(4)))
  }

  /** Answers the current question as if the user got [correct] items right/wrong, then moves on. */
  private fun LessonViewModel.answer(correct: Boolean) {
    val ex = current!!
    if (ex !is Exercise.Choice || !ex.intro) record(Hiragana["あ"], Skill.RECOGNIZE, correct)
    complete(Feedback(correct, ""))
    next()
  }

  @Test fun `points go up 5 and down 15, never below 0 or above 100`() {
    assertEquals(5, StagePoints.apply(0, true))
    assertEquals(0, StagePoints.apply(10, false))
    assertEquals(25, StagePoints.apply(40, false))
    assertEquals(100, StagePoints.apply(100, true))
  }

  @Test fun `stages run in order and the lesson ends only when all are cleared`() {
    val vm = lesson()
    assertEquals(Stage.entries, vm.stages)
    while (vm.current.let { it is Exercise.Choice && it.intro }) vm.answer(true)
    val seen = mutableListOf<Stage>()
    var answered = 0
    while (!vm.finished) {
      vm.stage?.let { if (seen.lastOrNull() != it) seen += it }
      vm.answer(true)
      answered++
      assertTrue("runaway lesson", answered < 1000)
    }
    assertEquals(Stage.entries, seen)
    assertEquals(Stage.entries.size * StagePoints.TARGET / StagePoints.RIGHT, answered)
    assertEquals(1f, vm.progress)
  }

  @Test fun `a wrong answer costs 15 points and keeps you on the stage`() {
    val vm = lesson(chars = listOf("か", "き"))
    repeat(4) { vm.answer(true) } // 2 intros, then 2 scored
    assertEquals(10, vm.stagePoints[0])
    vm.answer(false)
    assertEquals(0, vm.stagePoints[0])
    assertEquals(Stage.KANA_TO_ROMAJI, vm.stage)
  }

  @Test fun `each stage serves its own kind of question`() {
    val builder = SessionBuilder(Hiragana, { io.github.angusblance.learnjapanese.data.KanaProgress() }, true, Random(1))
    val pool = Hiragana.row(io.github.angusblance.learnjapanese.data.KanaRow.A)
    assertTrue(builder.stageExercise(Stage.PAIRS, pool) is Exercise.Pairs)
    assertTrue((builder.stageExercise(Stage.TRACE, pool) as Exercise.Draw).ghost)
    assertFalse((builder.stageExercise(Stage.DRAW, pool) as Exercise.Draw).ghost)
    assertEquals(1, (builder.stageExercise(Stage.TYPE, pool) as Exercise.TypeSequence).chars.size)
  }

  @Test fun `single kana or no voice skips stages that can't work`() {
    assertFalse(Stage.PAIRS in Stage.forLesson(poolSize = 1, listeningAvailable = true))
    assertFalse(Stage.LISTEN in Stage.forLesson(poolSize = 5, listeningAvailable = false))
  }

  @Test fun `the words stage doesn't repeat one word over and over`() {
    // Only な and つ started: なつ is the only word, so it takes turns with short typing runs.
    val onlyNatsu = mapOf("な" to started, "つ" to started)
    val b = SessionBuilder(Hiragana, { onlyNatsu[it] ?: io.github.angusblance.learnjapanese.data.KanaProgress() }, false, kotlin.random.Random(1))
    val pool = listOf(Hiragana["な"], Hiragana["つ"])
    val asked = List(10) { (b.stageExercise(Stage.WORDS, pool) as Exercise.TypeSequence).meaning }
    assertTrue("$asked", asked.zipWithNext().none { (a, c) -> a != null && a == c })
    assertTrue("$asked", asked.count { it == "summer" } in 4..6)
    // With more kana started, words can use them too, and none comes back within 5.
    val many = Hiragana.basic.associate { it.char to started }
    val b2 = SessionBuilder(Hiragana, { many[it] ?: io.github.angusblance.learnjapanese.data.KanaProgress() }, false, kotlin.random.Random(2))
    val words = List(30) { (b2.stageExercise(Stage.WORDS, pool) as Exercise.TypeSequence).chars.joinToString("") { it.char } }
    words.windowed(6).forEach { w -> assertEquals("$w", 6, w.toSet().size) }
  }

  private val started = io.github.angusblance.learnjapanese.data.KanaProgress(
    mapOf(io.github.angusblance.learnjapanese.data.Skill.RECOGNIZE to io.github.angusblance.learnjapanese.data.SkillStat(0.5f, 3, 2)),
  )
}
