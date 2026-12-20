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

/** S-033: N5 kanji (and the radical subset) studied by sound on the kana mastery engine. */
class KanjiLessonTest {
  private val kanji = CharItem.kanji
  private val radicals = CharItem.radicals

  /** Plays a whole lesson, answering every question [right], and returns the questions asked. */
  private fun play(items: List<CharItem>, right: Boolean, listening: Boolean = true, seed: Int = 1): List<CharExercise.Choice> {
    val repo = ProgressRepository(file = null)
    val lesson = KanjiLesson(items, repo::get, listening, length = 40, random = Random(seed))
    val choices = mutableListOf<CharExercise.Choice>()
    var guard = 0
    while (true) {
      val ex = lesson.next()
      if (ex is CharExercise.Choice) {
        choices += ex
        repo.record(ex.target.key, ex.mode.skill, right)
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
    assertTrue("every item voices a reading", (kanji + radicals).all { it.reading.isNotBlank() })
    assertTrue("radicals are a subset of the kanji", radicals.all { r -> kanji.any { it.char == r.char } })
    assertTrue("kanji and radicals share the kanji: progress key", (kanji + radicals).all { it.key.startsWith("kanji:") })
  }

  @Test fun `a character has Reading and Recall, then Listening once the reading is known`() {
    assertEquals(listOf(Skill.RECOGNIZE, Skill.RECALL), KanjiLesson.skills(KanaProgress(), listening = true))
    val reading30 = KanaProgress(mapOf(Skill.RECOGNIZE to SkillStat(0.4f, 1)))
    assertTrue(Skill.LISTEN in KanjiLesson.skills(reading30, listening = true))
    assertFalse("no voice, no listening", Skill.LISTEN in KanjiLesson.skills(reading30, listening = false))
  }

  @Test fun `known counts the character's three sound skills`() {
    val item = kanji.first()
    val full = KanaProgress(mapOf(
      Skill.RECOGNIZE to SkillStat(1f, 1), Skill.RECALL to SkillStat(1f, 1), Skill.LISTEN to SkillStat(1f, 1),
    ))
    assertEquals(1f, KanjiLesson.known(full, item), 1e-4f)
  }

  @Test fun `a kanji lesson asks every sound facet and only items in the set`() {
    val choices = play(kanji, right = true)
    assertTrue("the lesson ran", choices.size >= 30)
    assertTrue("every target is an N5 kanji", choices.all { it.target in kanji })
    val modes = choices.map { it.mode }.toSet()
    assertTrue("reading is asked", CharMode.READING in modes)
    assertTrue("recall is asked", CharMode.RECALL in modes)
    assertTrue("listening unlocks once readings are known", CharMode.LISTEN in modes)
  }

  @Test fun `options never repeat the target's character or reading`() {
    (play(kanji, right = true) + play(radicals, right = true)).forEach { ex ->
      val opts = ex.options
      assertTrue("target is an option", ex.target in opts)
      assertEquals("no duplicate characters", opts.size, opts.map { it.char }.toSet().size)
      assertEquals("no duplicate readings", opts.size, opts.map { it.reading }.toSet().size)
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
