package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.LessonOptions
import io.github.angusblance.learnjapanese.lesson.RunLength
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.ui.kana.LessonStyle
import io.github.angusblance.learnjapanese.ui.kana.describeSettings
import io.github.angusblance.learnjapanese.ui.lesson.LessonViewModel
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-026: reading runs. */
class ReadingRunTest {
  /** あ…こ started: あ-お well known, か-こ weak. */
  private fun repo() = ProgressRepository(file = null).apply {
    listOf("あ", "い", "う", "え", "お").forEach { c -> repeat(12) { Skill.entries.forEach { s -> record(c, s, true) } } }
    listOf("か", "き", "く", "け", "こ").forEach { c -> Skill.entries.forEach { s -> record(c, s, true) } }
  }

  private fun stream(b: SessionBuilder, pool: List<io.github.angusblance.learnjapanese.data.Kana>, n: Int): List<List<String>> {
    var last: io.github.angusblance.learnjapanese.data.Kana? = null
    return List(n) { b.runToken(pool, last).also { last = it.last() }.map { it.char } }
  }

  @Test fun `a run uses the kana you've started`() {
    val r = repo()
    val pool = SessionBuilder(Hiragana, r::get, false, Random(1)).runPool()
    assertEquals("あいうえおかきくけこ".map { it.toString() }, pool.map { it.char })
  }

  @Test fun `with few kana started a run tops up with the next new ones`() {
    val r = ProgressRepository(file = null).apply { record("あ", Skill.RECOGNIZE, true) }
    val pool = SessionBuilder(Hiragana, r::get, false, Random(1)).runPool()
    assertEquals("あ", pool.first().char)
    assertTrue("adds the next new kana: $pool", pool.any { it.char == "い" } && pool.size > 1)
  }

  @Test fun `weak kana come up more, but every kana gets some turns, never twice in a row`() {
    val r = repo()
    val b = SessionBuilder(Hiragana, r::get, false, Random(2))
    val pool = b.runPool()
    val tokens = stream(b, pool, 1000)
    val singles = tokens.filter { it.size == 1 }.map { it.single() }
    val weak = singles.count { it in "かきくけこ" }
    val strong = singles.count { it in "あいうえお" }
    assertTrue("weak $weak vs strong $strong", weak > 2 * strong)
    assertTrue("a bit of everything", pool.all { k -> k.char in singles })
    assertTrue(tokens.zipWithNext().none { (a, b) -> a.size == 1 && a == b })
  }

  @Test fun `a kana missed in a run comes back soon`() {
    val r = repo()
    val b = SessionBuilder(Hiragana, r::get, false, Random(3))
    val pool = b.runPool()
    b.runToken(pool, null)
    b.noteAnswer(Hiragana["あ"], correct = false) // a well-known kana, rarely picked otherwise
    val next = stream(b, pool, 6).flatten()
    assertTrue("あ came back: $next", "あ" in next)
  }

  @Test fun `words in a run use only kana from the run`() {
    val r = ProgressRepository(file = null)
    Hiragana.items.take(46).forEach { k -> r.record(k.char, Skill.RECOGNIZE, true) }
    val b = SessionBuilder(Hiragana, r::get, false, Random(4))
    val pool = b.runPool()
    val words = stream(b, pool, 200).filter { it.size > 1 }
    assertTrue("some words appear", words.isNotEmpty())
    assertTrue(words.flatten().all { c -> pool.any { it.char == c } })
  }

  @Test fun `a run lesson is one Run after any new-kana cards`() {
    val r = repo()
    val vm = LessonViewModel(r, emptyList(), LessonOptions(20, stages = false, run = RunLength(kana = 50)), false, SessionBuilder(Hiragana, r::get, false, Random(5)))
    assertEquals(listOf(Exercise.Run(RunLength(kana = 50))), vm.exercises.toList())
    assertEquals(null, vm.stages)
  }

  @Test fun `run lengths save and read back, and the settings line describes them`() {
    RunLength.CHOICES.forEach { assertEquals(it, RunLength.parse(it.code)) }
    assertEquals("Reading run · 2 min", describeSettings(LessonStyle.RUN, 20, emptySet(), RunLength(minutes = 2)))
    assertEquals("Reading run · 100 kana", describeSettings(LessonStyle.RUN, 20, emptySet(), RunLength.DEFAULT))
  }
}
