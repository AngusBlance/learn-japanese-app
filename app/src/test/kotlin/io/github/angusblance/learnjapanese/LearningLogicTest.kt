package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.KanaGroup
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.Words
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.RomajiInput
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.lesson.kana
import io.github.angusblance.learnjapanese.lesson.TypedResult
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.random.Random
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LearningLogicTest {
  @Test fun `hiragana table has the 46 basic kana in a 5-wide grid`() {
    assertEquals(46, Hiragana.basic.size)
    assertEquals(104, Hiragana.items.map { it.char }.toSet().size)
    assertTrue(Hiragana.grid(KanaGroup.BASIC).all { it.second.size == 5 })
    assertEquals("shi", Hiragana["し"].romaji)
  }

  @Test fun `overall score needs every skill`() {
    var p = KanaProgress()
    repeat(20) { p = p.record(Skill.RECOGNIZE, correct = true, now = 0) }
    assertTrue(p.score(Skill.RECOGNIZE) > 0.99f)
    assertTrue("one skill alone stays well under 100%", p.overall < 0.25f)
    Skill.entries.forEach { s -> repeat(20) { p = p.record(s, true, 0) } }
    assertTrue(p.overall > 0.99f)
  }

  @Test fun `wrong answers pull the score down and are counted`() {
    var p = KanaProgress()
    repeat(5) { p = p.record(Skill.RECALL, true, 0) }
    val high = p.score(Skill.RECALL)
    p = p.record(Skill.RECALL, false, 0)
    assertTrue(p.score(Skill.RECALL) < high)
    assertEquals(6, p.stat(Skill.RECALL).attempts)
    assertEquals(5, p.stat(Skill.RECALL).correct)
  }

  @Test fun `romaji is checked as you type, with alternative spellings`() {
    val shi = Hiragana["し"]
    assertEquals(TypedResult.INCOMPLETE, RomajiInput.check("s", shi))
    assertEquals(TypedResult.INCOMPLETE, RomajiInput.check("sh", shi))
    assertEquals(TypedResult.CORRECT, RomajiInput.check("shi", shi))
    assertEquals(TypedResult.CORRECT, RomajiInput.check("si", shi))
    assertEquals(TypedResult.WRONG, RomajiInput.check("su", shi))
    assertEquals(TypedResult.CORRECT, RomajiInput.check("o", Hiragana["を"]))
  }

  @Test fun `auto mode starts with the first new kana and keeps sessions small`() {
    val builder = SessionBuilder(Hiragana, { KanaProgress() }, listeningAvailable = false, Random(1))
    val pool = builder.autoPool()
    assertEquals(listOf("あ", "い", "う"), pool.map { it.char })
  }

  @Test fun `auto mode targets the weakest kana you've started`() {
    val repo = ProgressRepository(file = null)
    Hiragana.items.take(10).forEach { k -> repeat(10) { Skill.entries.forEach { s -> repo.record(k.char, s, true) } } }
    repo.record("か", Skill.RECOGNIZE, false)
    repeat(10) { Skill.entries.forEach { s -> repo.record("か", s, false) } }
    val pool = SessionBuilder(Hiragana, repo::get, false, Random(1)).autoPool()
    assertEquals("か", pool.first().char)
    assertTrue("adds new kana in order", pool.any { it.char == "さ" })
  }

  @Test fun `sessions introduce new kana first and only use kana from the pool as targets`() {
    val builder = SessionBuilder(Hiragana, { KanaProgress() }, listeningAvailable = false, Random(7))
    val pool = Hiragana.row(io.github.angusblance.learnjapanese.data.KanaRow.KA)
    val session = builder.build(pool)
    assertTrue(session.take(5).all { it is Exercise.Choice && it.intro })
    session.filterIsInstance<Exercise.Choice>().forEach {
      assertTrue(it.target in pool)
      assertEquals(4, it.options.size)
      assertTrue(it.target in it.options)
    }
    assertTrue(session.any { it is Exercise.Pairs })
    assertFalse("no listening without a voice", session.any { it is Exercise.Choice && it.mode.name == "SOUND_TO_KANA" })
  }

  @Test fun `single-kana sessions still build`() {
    val session = SessionBuilder(Hiragana, { KanaProgress() }, false, Random(3)).build(listOf(Hiragana["ぬ"]))
    assertTrue(session.isNotEmpty())
    assertFalse(session.any { it is Exercise.Pairs })
  }

  @Test fun `word list only uses basic hiragana`() {
    Words.hiragana.forEach { w -> assertTrue(w.kana, Hiragana.split(w.kana)?.all { it.group == KanaGroup.BASIC } == true) }
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test fun `progress survives a reload`() {
    val dir = createTempDirectory().toFile()
    val file = File(dir, "p.json")
    val scope = TestScope(StandardTestDispatcher())
    ProgressRepository(file, scope).record("あ", Skill.TYPE, true)
    scope.advanceUntilIdle()
    val reloaded = ProgressRepository(file)
    assertEquals(1, reloaded.get("あ").stat(Skill.TYPE).correct)
    dir.deleteRecursively()
  }

  @Test fun `a brand new learner traces in their very first session`() {
    val builder = SessionBuilder(Hiragana, { KanaProgress() }, listeningAvailable = false, Random(5))
    val session = builder.build(builder.autoPool())
    val draws = session.filterIsInstance<Exercise.Draw>()
    assertTrue("got ${draws.size} drawings", draws.size >= 3)
    assertTrue("starts with the ghost guide", draws.all { it.ghost })
  }

  @Test fun `drawing from memory takes over once tracing is solid`() {
    val strong = KanaProgress().let { p -> (1..10).fold(p) { acc, _ -> acc.record(Skill.DRAW_GUIDED, true, 0) } }
    val session = SessionBuilder(Hiragana, { strong }, false, Random(5)).build(Hiragana.row(io.github.angusblance.learnjapanese.data.KanaRow.A))
    assertTrue(session.filterIsInstance<Exercise.Draw>().none { it.ghost })
  }

  @Test fun `sessions have exactly the chosen number of questions, plus a card per new kana`() {
    val isIntro = { e: Exercise -> e is Exercise.Choice && e.intro }
    SessionBuilder.LENGTHS.forEach { n ->
      val session = SessionBuilder(Hiragana, { KanaProgress() }, true, Random(n)).buildAuto(n)
      assertEquals(n, session.count { !isIntro(it) })
      assertEquals("at most MAX_NEW new kana", SessionBuilder.maxNewFor(n), session.count(isIntro))
    }
    // Choosing 16 new kana for 20 questions used to leave 4 real questions (S-015). Now they join the
    // working set a few at a time (S-028): 20 questions, and a card for each new kana that came in.
    val all = SessionBuilder(Hiragana, { KanaProgress() }, true, Random(1)).build(Hiragana.items.take(16), 20)
    assertEquals(20, all.count { !isIntro(it) })
    val introduced = all.filter(isIntro).map { (it as Exercise.Choice).target }.toSet()
    assertTrue("${introduced.size} introduced", introduced.size >= 5)
    assertTrue(all.filterNot(isIntro).all { ex -> ex.kana().all { it in introduced } })
  }
}
