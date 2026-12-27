package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.SkillStat
import io.github.angusblance.learnjapanese.lesson.CharExercise
import io.github.angusblance.learnjapanese.lesson.CharItem
import io.github.angusblance.learnjapanese.lesson.CharSession
import io.github.angusblance.learnjapanese.lesson.CharType
import io.github.angusblance.learnjapanese.lesson.KanjiLesson
import io.github.angusblance.learnjapanese.lesson.KanjiStages
import io.github.angusblance.learnjapanese.lesson.StagePoints
import io.github.angusblance.learnjapanese.lesson.StrokeMatch
import io.github.angusblance.learnjapanese.ui.kana.KanjiLessonViewModel
import io.github.angusblance.learnjapanese.ui.kana.describeCharSettings
import io.github.angusblance.learnjapanese.ui.lesson.Feedback
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Writing practice and the Customise settings in kanji and radicals lessons (S-037). */
class KanjiWritingLessonTest {
  private val kanji = CharItem.kanji
  private val writing = setOf(CharType.TRACE, CharType.DRAW)

  private fun item(ex: CharExercise) = when (ex) {
    is CharExercise.Intro -> ex.item
    is CharExercise.Choice -> ex.target
    is CharExercise.Draw -> ex.target
  }
  private fun type(ex: CharExercise): CharType? = when (ex) {
    is CharExercise.Intro -> null
    is CharExercise.Choice -> CharType.entries.first { it.skill == ex.mode.skill }
    is CharExercise.Draw -> if (ex.ghost) CharType.TRACE else CharType.DRAW
  }

  /** Plays [lesson] to the end; [right] says how each question goes. Returns every exercise. */
  private fun play(repo: ProgressRepository, lesson: CharSession, right: (Int) -> Boolean = { true }): List<CharExercise> {
    val all = mutableListOf<CharExercise>()
    while (!lesson.done) {
      val ex = lesson.next(); all += ex
      type(ex)?.let { t -> val ok = right(all.size); repo.record(item(ex).key, t.skill, ok); lesson.onAnswer(item(ex), ok) }
      check(all.size < 2000) { "never finished" }
    }
    return all
  }

  private fun studied(vararg skills: Pair<Skill, Float>) = KanaProgress(skills.associate { (s, v) -> s to SkillStat(v, attempts = 5) })

  /** A repository where the first [n] kanji have been studied by meaning but never written. */
  private fun meaningOnly(n: Int, times: Int = 6) = ProgressRepository(file = null).also { repo ->
    kanji.take(n).forEach { k -> repeat(times) { repo.record(k.key, Skill.RECOGNIZE, true); repo.record(k.key, Skill.RECALL, true) } }
  }

  @Test fun `an Everything lesson mixes in writing, spaced like kana`() {
    repeat(20) { seed ->
      val repo = meaningOnly(10)
      val asked = play(repo, KanjiLesson(kanji, repo::get, 50, Random(seed))).mapNotNull(::type)
      assertEquals("seed $seed", 50, asked.size)
      val drawnAt = asked.indices.filter { asked[it].drawing }.map { it + 1 }
      assertTrue("seed $seed: first drawing at ${drawnAt.first()}", drawnAt.first() in Tuning.DRAW_MAX_EVERY..Tuning.DRAW_MIN_EVERY)
      drawnAt.zipWithNext { a, b -> assertTrue("seed $seed: drawings at $a and $b", b - a in Tuning.DRAW_MAX_EVERY..Tuning.DRAW_MIN_EVERY) }
    }
  }

  @Test fun `a new kanji is asked by meaning before it's drawn`() {
    repeat(20) { seed ->
      val repo = ProgressRepository(file = null)
      val met = mutableSetOf<CharItem>()
      play(repo, KanjiLesson(kanji, repo::get, 50, Random(seed))).forEach { ex ->
        if (ex is CharExercise.Choice) met += ex.target
        if (ex is CharExercise.Draw) assertTrue("seed $seed: ${ex.target.char} drawn before any meaning question", ex.target in met)
      }
    }
  }

  @Test fun `writing is traced until Tracing is half known, then from memory`() {
    assertEquals(listOf(Skill.RECOGNIZE, Skill.RECALL, Skill.DRAW_GUIDED), KanjiLesson.skills(studied(Skill.RECOGNIZE to 0.5f)))
    assertEquals(listOf(Skill.RECOGNIZE, Skill.RECALL, Skill.DRAW), KanjiLesson.skills(studied(Skill.RECOGNIZE to 0.5f, Skill.DRAW_GUIDED to Tuning.GHOST_UNTIL)))
    val memoryOnly = setOf(CharType.DRAW)
    assertEquals("only Draw picked: never traced", listOf(Skill.DRAW), KanjiLesson.skills(KanaProgress(), memoryOnly))
  }

  @Test fun `every choice of types plays a whole lesson with only those types`() {
    val some = (1 until 16).map { bits -> CharType.entries.filterIndexed { i, _ -> bits shr i and 1 == 1 }.toSet() }
    some.forEach { types ->
      val fresh = ProgressRepository(file = null)
      val asked = play(fresh, KanjiLesson(kanji, fresh::get, 30, Random(5), types = types)).mapNotNull(::type)
      assertEquals("$types", 30, asked.size)
      assertTrue("$types asked ${asked.toSet()}", types.containsAll(asked.toSet()))
    }
    val repo = ProgressRepository(file = null)
    assertEquals("writing only traces, then draws", writing, play(repo, KanjiLesson(kanji, repo::get, 50, Random(5), types = writing)).mapNotNull(::type).toSet())
  }

  @Test fun `new kanji still come in for someone who knows meanings but has never written`() {
    val repo = meaningOnly(20)
    val intros = play(repo, KanjiLesson(kanji, repo::get, 20, Random(2))).filterIsInstance<CharExercise.Intro>()
    assertTrue("no new kanji came in", intros.isNotEmpty())
  }

  @Test fun `chosen kanji all come up, even new ones, with options from the whole section`() {
    val chosen = kanji.takeLast(4)
    val repo = ProgressRepository(file = null)
    val all = play(repo, KanjiLesson(chosen, repo::get, 30, Random(4), chosen = true, optionPool = kanji))
    assertEquals(chosen.toSet(), all.map(::item).toSet())
    all.filterIsInstance<CharExercise.Choice>().forEach { assertEquals(4, it.options.size) }
    val one = play(repo, KanjiLesson(chosen.take(1), repo::get, 10, Random(4), chosen = true, optionPool = kanji))
    assertEquals("one kanji alone works", 10, one.mapNotNull(::type).size)
  }

  @Test fun `percent known counts writing, and old scores are kept`() {
    val file = File.createTempFile("progress", ".json").apply {
      writeText("""{"version":1,"kana":{"kanji:日":{"skills":{"RECOGNIZE":{"score":0.8,"attempts":9},"RECALL":{"score":0.8,"attempts":9}}}}}""")
      deleteOnExit()
    }
    val p = ProgressRepository(file).get("kanji:日")
    assertEquals(0.8f, p.score(Skill.RECALL), 1e-4f)
    assertEquals("80% by meaning, never written", 0.533f, KanjiLesson.known(p, kanji.first { it.char == "日" }), 1e-3f)
    assertEquals(0.8f, KanjiLesson.meaningKnown(p), 1e-4f)
  }

  @Test fun `Stages runs the picked types in order and ends when all are cleared`() {
    val repo = ProgressRepository(file = null)
    val stages = KanjiStages(KanjiStages.autoPool(kanji, repo::get), repo::get, CharType.ALL, kanji, Random(1))
    val all = play(repo, stages)
    assertEquals("new ones are shown first", Tuning.MAX_NEW, all.takeWhile { it is CharExercise.Intro }.size)
    val asked = all.mapNotNull(::type)
    assertEquals(CharType.entries.toList(), asked.distinct())
    assertEquals("20 right answers clear a stage", 4 * StagePoints.TARGET / StagePoints.RIGHT, asked.size)
    assertEquals(1f, stages.progress, 1e-4f)
  }

  @Test fun `Stages gives a group of the weakest started kanji and a few new ones`() {
    val repo = meaningOnly(6, times = 1)
    val pool = KanjiStages.autoPool(kanji, repo::get)
    assertTrue(pool.containsAll(kanji.take(6)))
    assertEquals(2, pool.count { repo.get(it.key).isNew })
    val known = meaningOnly(80, times = 30)
    assertEquals("everything known: a review", Tuning.IN_PROGRESS, KanjiStages.autoPool(kanji, known::get).size)
  }

  @Test fun `the lesson model saves drawings and says when a stage is cleared`() {
    val repo = ProgressRepository(file = null)
    val vm = KanjiLessonViewModel(repo, radicals = false, length = 10, random = Random(1), chars = listOf("日", "本"), types = writing, stagesMode = true)
    val notes = mutableListOf<String>()
    var steps = 0
    while (!vm.finished) {
      (vm.current as? CharExercise.Draw)?.let { ex ->
        vm.recordDrawing(ex.target, ex.skill, StrokeMatch(0.95f, emptyList(), emptyList()))
        vm.complete(Feedback(true, "ok"))
        vm.feedback?.detail?.let { notes += it }
      }
      vm.next()
      check(steps++ < 200)
    }
    assertEquals(listOf("Stage cleared: Trace · next: Draw from memory", "Stage cleared: Draw from memory · that was the last one!"), notes)
    assertEquals(setOf("日", "本"), vm.asked.map { it.char }.toSet())
    assertTrue(repo.get("kanji:日").score(Skill.DRAW) > 0.5f)
    assertEquals(1f, vm.progress, 1e-4f)
  }

  @Test fun `question types survive saving, and bad values are ignored`() {
    CharType.entries.forEach { assertEquals(setOf(it), CharType.parse(CharType.code(setOf(it)))) }
    assertEquals(CharType.ALL, CharType.parse(CharType.code(CharType.ALL)))
    assertNull(CharType.parse(null)); assertNull(CharType.parse("")); assertNull(CharType.parse("LISTEN"))
    assertEquals(setOf(CharType.DRAW), CharType.parse("DRAW,NOPE"))
  }

  @Test fun `the settings line reads like kana's`() {
    assertEquals("Mixed · Everything · 20 questions", describeCharSettings(false, 20, CharType.ALL))
    assertEquals("Mixed · Writing only · 10 questions", describeCharSettings(false, 10, writing))
    assertEquals("Stages · Trace", describeCharSettings(true, 10, setOf(CharType.TRACE)))
    assertEquals("Stages · 3 types", describeCharSettings(true, 10, CharType.ALL - CharType.DRAW))
    assertFalse(CharType.MEANING.drawing)
  }
}
