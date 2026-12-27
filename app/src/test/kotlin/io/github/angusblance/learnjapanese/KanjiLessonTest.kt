package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Characters
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.SkillStat
import io.github.angusblance.learnjapanese.lesson.CharExercise
import io.github.angusblance.learnjapanese.lesson.CharItem
import io.github.angusblance.learnjapanese.lesson.CharMode
import io.github.angusblance.learnjapanese.lesson.KanjiLesson
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-033 Round 2: N5 kanji (and the radical subset) studied by meaning on the kana mastery engine. */
class KanjiLessonTest {
  private val kanji = CharItem.kanji
  private val radicals = CharItem.radicals

  /** Plays a whole lesson, answering every question [right], and returns the questions asked. */
  private fun play(items: List<CharItem>, right: Boolean, seed: Int = 1): List<CharExercise.Choice> {
    val repo = ProgressRepository(file = null)
    val lesson = KanjiLesson(items, repo::get, length = 40, random = Random(seed))
    val choices = mutableListOf<CharExercise.Choice>()
    var guard = 0
    while (true) {
      val ex = lesson.next()
      if (ex is CharExercise.Choice) {
        choices += ex
        repo.record(ex.target.key, ex.mode.skill, right)
        lesson.onAnswer(ex.target, right)
      }
      if (ex is CharExercise.Draw) {
        repo.record(ex.target.key, ex.skill, right)
        lesson.onAnswer(ex.target, right)
      }
      if (lesson.done) break
      if (guard++ > 1000) error("lesson never finished")
    }
    return choices
  }

  @Test fun `the full N5 set and the radical subset are study items`() {
    assertEquals(80, kanji.size)
    assertEquals(Characters.radicalChars.size, radicals.size)
    assertTrue("every item has a meaning", (kanji + radicals).all { it.meaning.isNotBlank() })
    assertTrue("every item carries a reading to play", (kanji + radicals).all { it.reading.isNotBlank() })
    assertTrue("radicals are a subset of the kanji", radicals.all { r -> kanji.any { it.char == r.char } })
    assertTrue("kanji and radicals share the kanji: progress key", (kanji + radicals).all { it.key.startsWith("kanji:") })
  }

  @Test fun `a new character is studied by meaning and recall first, with no listening`() {
    assertEquals(listOf(Skill.RECOGNIZE, Skill.RECALL), KanjiLesson.skills(KanaProgress()))
    assertFalse("no sound questions on the meaning tab", Skill.LISTEN in KanjiLesson.skills(KanaProgress()))
  }

  @Test fun `known counts the character's meaning and writing skills`() {
    val item = kanji.first()
    val full = KanaProgress(mapOf(
      Skill.RECOGNIZE to SkillStat(1f, 1), Skill.RECALL to SkillStat(1f, 1),
      Skill.DRAW_GUIDED to SkillStat(1f, 1), Skill.DRAW to SkillStat(1f, 1),
    ))
    assertEquals(1f, KanjiLesson.known(full, item), 1e-4f)
  }

  @Test fun `a kanji lesson asks both meaning facets and only items in the set`() {
    val choices = play(kanji, right = true)
    assertTrue("the lesson ran", choices.size >= 30)
    assertTrue("every target is an N5 kanji", choices.all { it.target in kanji })
    val modes = choices.map { it.mode }.toSet()
    assertTrue("see->meaning is asked", CharMode.MEANING in modes)
    assertTrue("meaning->shape is asked", CharMode.RECALL in modes)
  }

  @Test fun `options never repeat the target's character or meaning`() {
    (play(kanji, right = true) + play(radicals, right = true)).forEach { ex ->
      val opts = ex.options
      assertTrue("target is an option", ex.target in opts)
      assertEquals("no duplicate characters", opts.size, opts.map { it.char }.toSet().size)
      assertEquals("no duplicate meanings", opts.size, opts.map { it.meaning }.toSet().size)
    }
  }

  @Test fun `an old progress file loads - kanji start fresh and kana are untouched`() {
    val f = File.createTempFile("progress", ".json").apply {
      writeText("""{"version":1,"kana":{"あ":{"skills":{"RECOGNIZE":{"score":0.9,"attempts":3,"correct":3}}}}}""")
      deleteOnExit()
    }
    val repo = ProgressRepository(file = f)
    assertEquals("existing kana progress is kept", 0.9f, repo.get("あ").score(Skill.RECOGNIZE), 1e-3f)
    assertTrue("a kanji with no saved key starts fresh", repo.get("kanji:水").isNew)
    repo.record("kanji:水", Skill.RECOGNIZE, true)
    assertFalse(repo.get("kanji:水").isNew)
    assertEquals(0.9f, repo.get("あ").score(Skill.RECOGNIZE), 1e-3f)
  }

  @Test fun `answering lifts a character's percent known`() {
    val repo = ProgressRepository(file = null)
    val k = kanji.first()
    val before = KanjiLesson.known(repo.get(k.key), k)
    repeat(4) { k.allSkills.forEach { repo.record(k.key, it, true) } }
    assertTrue("known rose from $before", KanjiLesson.known(repo.get(k.key), k) > before + 0.3f)
  }
}
