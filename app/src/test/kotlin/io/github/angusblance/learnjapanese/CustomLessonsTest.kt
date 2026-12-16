package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.ScriptId
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.lesson.ChoiceMode
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.LessonOptions
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.lesson.Stage
import io.github.angusblance.learnjapanese.ui.kana.describeTypes
import io.github.angusblance.learnjapanese.ui.lesson.Feedback
import io.github.angusblance.learnjapanese.ui.lesson.LessonViewModel
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-020: lessons with only the question types the learner picked. */
class CustomLessonsTest {
  /** Mixed lessons are made one question at a time (S-024), so this plays them through (no answers recorded). */
  private fun vm(chars: List<String>, options: LessonOptions, listening: Boolean = true): LessonViewModel {
    val repo = ProgressRepository(file = null)
    val v = LessonViewModel(repo, chars, options, listening, SessionBuilder(Scripts[options.script], repo::get, listening, Random(3)))
    if (!options.stages) while (!v.finished) { v.complete(Feedback(true, "")); v.next() }
    return v
  }

  private val Exercise.isDrawing get() = this is Exercise.Draw
  private val Exercise.isIntro get() = this is Exercise.Choice && intro

  @Test fun `writing only gives only drawing after the new-kana cards`() {
    val v = vm(listOf("か", "き", "く"), LessonOptions(20, stages = false, types = setOf(Stage.TRACE, Stage.DRAW)))
    // The 3 new kana are introduced on top of the 20 drawings.
    assertEquals(3, v.exercises.count { it.isIntro })
    assertEquals(20, v.exercises.count { it.isDrawing })
    assertTrue(v.exercises.filterNot { it.isIntro }.all { it.isDrawing })
    // New kana are traced first (with the ghost), like normal lessons.
    assertTrue(v.exercises.filterIsInstance<Exercise.Draw>().first().ghost)
  }

  @Test fun `draw from memory only never shows the ghost`() {
    val v = vm(listOf("か", "き"), LessonOptions(10, stages = false, types = setOf(Stage.DRAW)))
    assertTrue(v.exercises.filterIsInstance<Exercise.Draw>().all { !it.ghost })
  }

  @Test fun `listening only, and falling back when there is no voice`() {
    val v = vm(listOf("さ", "し", "す"), LessonOptions(10, stages = false, types = setOf(Stage.LISTEN)))
    assertTrue(v.exercises.filterNot { it.isIntro }.all { it is Exercise.Choice && it.mode == ChoiceMode.SOUND_TO_KANA })
    val noVoice = vm(listOf("さ", "し", "す"), LessonOptions(10, stages = false, types = setOf(Stage.LISTEN)), listening = false)
    assertEquals(10, noVoice.exercises.count { !it.isIntro })
    assertFalse(noVoice.exercises.any { it is Exercise.Choice && it.mode == ChoiceMode.SOUND_TO_KANA })
  }

  @Test fun `every type on its own builds a lesson, in Mixed and Stages`() {
    Stage.entries.forEach { t ->
      val mixed = vm(listOf("な", "に", "ぬ", "ね", "の"), LessonOptions(10, stages = false, types = setOf(t)))
      assertEquals(t.name, 10, mixed.exercises.count { !it.isIntro })
      val stages = vm(listOf("な", "に", "ぬ", "ね", "の"), LessonOptions(10, stages = true, types = setOf(t)))
      assertEquals(t.name, listOf(t), stages.stages)
    }
  }

  @Test fun `Auto writing-only lessons only pick kana that can be drawn`() {
    val v = vm(emptyList(), LessonOptions(30, stages = false, types = setOf(Stage.DRAW)))
    assertTrue(v.pool.all { it.drawable })
  }

  @Test fun `combinations with drawing only fall back to the types that work`() {
    val v = vm(listOf("きゃ", "きゅ"), LessonOptions(10, stages = false, types = setOf(Stage.DRAW)))
    assertEquals(10, v.exercises.count { !it.isIntro })
    assertFalse(v.exercises.any { it.isDrawing })
  }

  @Test fun `custom lessons work in katakana`() {
    val v = vm(listOf("カ", "キ", "ク"), LessonOptions(10, stages = false, script = ScriptId.KATAKANA, types = setOf(Stage.DRAW, Stage.TYPE)))
    assertTrue(v.exercises.filterNot { it.isIntro }.all { it.isDrawing || it is Exercise.TypeSequence })
    assertTrue(v.pool.all { it.char in "カキク" })
  }

  @Test fun `the picker describes the choice`() {
    assertEquals("Everything", describeTypes(Stage.entries.toSet()))
    assertEquals("Writing only", describeTypes(setOf(Stage.TRACE, Stage.DRAW)))
    assertEquals("Listening + Writing", describeTypes(setOf(Stage.LISTEN, Stage.TRACE, Stage.DRAW)))
    assertEquals("Draw from memory", describeTypes(setOf(Stage.DRAW)))
    assertEquals("2 types", describeTypes(setOf(Stage.DRAW, Stage.PAIRS)))
  }
}
