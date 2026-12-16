package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.SkillStat
import io.github.angusblance.learnjapanese.lesson.ChoiceMode
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.lesson.Stage
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-025: kana past the choice line (60%) skip the easy multiple-choice questions. */
class QuestionsByMasteryTest {
  private fun kana(c: String): Kana = Hiragana.items.first { it.char == c }

  private fun progress(vararg scores: Pair<Skill, Float>) =
    KanaProgress(scores.associate { (s, v) -> s to SkillStat(score = v, attempts = 3, correct = 3) })

  /** The story's worked example: Reading 90, Recall 90, Typing 80, Listening 70, Tracing 60, Writing 50. */
  private val knownKa = progress(
    Skill.RECOGNIZE to 0.9f, Skill.RECALL to 0.9f, Skill.TYPE to 0.8f,
    Skill.LISTEN to 0.7f, Skill.DRAW_GUIDED to 0.6f, Skill.DRAW to 0.5f,
  )
  private val learning = progress(Skill.RECOGNIZE to 0.4f, Skill.RECALL to 0.3f)

  private fun builder(map: Map<String, KanaProgress>, listening: Boolean = true, seed: Int = 1) =
    SessionBuilder(Hiragana, { map[it] ?: KanaProgress() }, listening, Random(seed))

  private val Exercise.isEasy: Boolean
    get() = (this is Exercise.Choice && !intro && mode != ChoiceMode.SOUND_TO_KANA) || this is Exercise.Pairs

  /** Which kana an exercise asks about (Pairs: all of them). */
  private val Exercise.kana: List<Kana>
    get() = when (this) {
      is Exercise.Choice -> listOf(target)
      is Exercise.Pairs -> this.kana
      is Exercise.TypeSequence -> chars
      is Exercise.Draw -> listOf(target)
      else -> emptyList()
    }

  @Test fun `the worked example is 77 percent known`() {
    assertEquals(0.77f, knownKa.overallFor(kana("か")), 0.005f)
  }

  @Test fun `a known kana never gets kana-romaji, romaji-kana or Pairs in a Mixed lesson`() {
    val pool = listOf("か", "き", "く", "け").map(::kana)
    val map = mapOf("か" to knownKa) + listOf("き", "く", "け").associateWith { learning }
    repeat(5) { seed ->
      val lesson = builder(map, seed = seed).build(pool, 50)
      val easyOnKa = lesson.filter { it.isEasy && kana("か") in it.kana }
      assertTrue("か got $easyOnKa", easyOnKa.isEmpty())
      assertTrue("か is still asked", lesson.any { kana("か") in it.kana })
      assertTrue("weaker kana still get choice questions", lesson.any { it is Exercise.Choice && it.mode == ChoiceMode.KANA_TO_ROMAJI })
    }
  }

  @Test fun `a known kana is typed, heard and drawn instead`() {
    val pool = listOf("か", "き", "く", "け").map(::kana)
    val map = mapOf("か" to knownKa) + listOf("き", "く", "け").associateWith { learning }
    val onKa = (0 until 10).flatMap { builder(map, seed = it).build(pool, 50) }.filter { kana("か") in it.kana }
    assertTrue(onKa.any { it is Exercise.TypeSequence })
    assertTrue(onKa.any { it is Exercise.Choice && it.mode == ChoiceMode.SOUND_TO_KANA })
    assertTrue(onKa.any { it is Exercise.Draw })
  }

  @Test fun `kana under the line still get the easy questions`() {
    val pool = listOf("か", "き", "く", "け").map(::kana)
    val lesson = builder(pool.associate { it.char to learning }).build(pool, 50)
    assertTrue(lesson.count { it.isEasy } >= 10)
  }

  @Test fun `with every kana known, Pairs slots become typing runs`() {
    val pool = listOf("か", "き", "く", "け").map(::kana)
    val lesson = builder(pool.associate { it.char to knownKa }).build(pool, 50)
    assertTrue(lesson.none { it.isEasy })
    assertTrue(lesson.any { it is Exercise.TypeSequence && it.chars.size > 1 })
  }

  @Test fun `past the line, typing also counts as reading and drawing from memory as recall`() {
    val ka = kana("か")
    val typed = knownKa.record(ka, Skill.TYPE, true, now = 1)
    assertTrue(typed.score(Skill.RECOGNIZE) > 0.9f)
    val drawn = knownKa.record(ka, Skill.DRAW, true, now = 1)
    assertTrue(drawn.score(Skill.RECALL) > 0.9f)
    // Tracing (with the ghost) isn't recall.
    assertEquals(0.9f, knownKa.record(ka, Skill.DRAW_GUIDED, true, now = 1).score(Skill.RECALL), 0f)
  }

  @Test fun `under the line, typing only moves typing`() {
    val ka = kana("か")
    val typed = learning.record(ka, Skill.TYPE, true, now = 1)
    assertEquals(0.4f, typed.score(Skill.RECOGNIZE), 0f)
  }

  @Test fun `two wrong typings take a known kana back under the line, and the easy questions come back`() {
    val ka = kana("か")
    var p = knownKa
    repeat(2) { p = p.record(ka, Skill.TYPE, false, now = 1) }
    // Typing 80 → 60 → 36; Reading (credited) 90 → 67.5 → 40.5: % = 4.9 / 8.5 ≈ 57.6%.
    assertEquals(0.576f, p.overallFor(ka), 0.005f)
    val pool = listOf("か", "き", "く").map(::kana)
    val map = mapOf("か" to p, "き" to learning, "く" to learning)
    val onKa = (0 until 5).flatMap { builder(map, seed = it).build(pool, 50) }.filter { ka in it.kana }
    assertTrue(onKa.any { it is Exercise.Choice && it.mode != ChoiceMode.SOUND_TO_KANA })
  }

  @Test fun `combinations past the line get typing and listening`() {
    val kya = kana("きゃ")
    val p = progress(Skill.RECOGNIZE to 0.9f, Skill.RECALL to 0.9f, Skill.TYPE to 0.8f, Skill.LISTEN to 0.7f)
    val pool = listOf(kya, kana("か"), kana("き"))
    val map = mapOf("きゃ" to p, "か" to learning, "き" to learning)
    val onKya = (0 until 5).flatMap { builder(map, seed = it).build(pool, 30) }.filter { kya in it.kana }
    assertTrue(onKya.isNotEmpty())
    assertFalse(onKya.any { it.isEasy })
  }

  @Test fun `custom lesson with only kana-romaji still asks known kana`() {
    val pool = listOf("か", "き").map(::kana)
    val lesson = builder(pool.associate { it.char to knownKa }).buildCustom(pool, 20, setOf(Stage.KANA_TO_ROMAJI))
    assertEquals(20, lesson.size)
    assertTrue(lesson.all { it is Exercise.Choice && it.mode == ChoiceMode.KANA_TO_ROMAJI })
  }

  @Test fun `custom lesson with easy and hard types keeps known kana off the easy ones`() {
    val pool = listOf("か", "き", "く", "け").map(::kana)
    val map = mapOf("か" to knownKa) + listOf("き", "く", "け").associateWith { learning }
    val types = setOf(Stage.KANA_TO_ROMAJI, Stage.ROMAJI_TO_KANA, Stage.TYPE)
    repeat(5) { seed ->
      val lesson = builder(map, seed = seed).buildCustom(pool, 30, types)
      assertTrue(lesson.none { it.isEasy && kana("か") in it.kana })
      assertTrue(lesson.any { it.isEasy })
    }
    // Everything known: only the typing questions are left.
    val allKnown = builder(pool.associate { it.char to knownKa }).buildCustom(pool, 20, types)
    assertTrue(allKnown.all { it is Exercise.TypeSequence })
  }

  @Test fun `Stages mode is unchanged and still asks known kana every type`() {
    val pool = listOf("か", "き").map(::kana)
    val ex = builder(pool.associate { it.char to knownKa }).stageExercise(Stage.KANA_TO_ROMAJI, pool)
    assertTrue(ex is Exercise.Choice && ex.mode == ChoiceMode.KANA_TO_ROMAJI)
  }
}
