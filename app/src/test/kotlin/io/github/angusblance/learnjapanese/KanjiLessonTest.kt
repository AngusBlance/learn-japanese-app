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

/** S-033: radicals and kanji studied in isolation, on the kana mastery engine. */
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

  @Test fun `kanji seed batch and radicals are well-formed study items`() {
    assertEquals(Characters.kanji.size, kanji.size)
    assertEquals(Characters.radicals.size, radicals.size)
    assertTrue("every kanji voices a reading", kanji.all { it.isKanji && !it.reading.isNullOrBlank() })
    assertTrue("radicals are known by name, no reading", radicals.all { !it.isKanji && it.reading == null })
    assertTrue("keys are namespaced so they never clash with kana", kanji.all { it.key.startsWith("kanji:") } && radicals.all { it.key.startsWith("radical:") })
  }

  @Test fun `a radical only has Meaning and Recall skills - a kanji adds Reading, then Listening`() {
    val rad = radicals.first()
    assertEquals(listOf(Skill.MEANING, Skill.RECALL), KanjiLesson.skills(rad, KanaProgress(), listening = true))

    val k = kanji.first()
    assertEquals(listOf(Skill.RECOGNIZE, Skill.MEANING, Skill.RECALL), KanjiLesson.skills(k, KanaProgress(), listening = true))
    // Listening unlocks once the reading (RECOGNIZE) is 30%, and only with a voice.
    val reading30 = KanaProgress(mapOf(Skill.RECOGNIZE to SkillStat(0.4f, 1)))
    assertTrue(Skill.LISTEN in KanjiLesson.skills(k, reading30, listening = true))
    assertFalse("no voice, no listening", Skill.LISTEN in KanjiLesson.skills(k, reading30, listening = false))
  }

  @Test fun `known counts only the item's own skills`() {
    val rad = radicals.first()
    val full = KanaProgress(mapOf(Skill.MEANING to SkillStat(1f, 1), Skill.RECALL to SkillStat(1f, 1)))
    assertEquals(1f, KanjiLesson.known(full, rad), 1e-4f)
    // Meaning alone is half of a radical's two equal-weighted skills.
    val half = KanaProgress(mapOf(Skill.MEANING to SkillStat(1f, 1)))
    assertEquals(0.5f, KanjiLesson.known(half, rad), 1e-4f)
  }

  @Test fun `a kanji lesson introduces new kanji, asks every facet, and only asks items in the set`() {
    val choices = play(kanji, right = true)
    assertTrue("the lesson ran", choices.size >= 30)
    assertTrue("every target is a kanji in the batch", choices.all { it.target in kanji })
    val modes = choices.map { it.mode }.toSet()
    assertTrue("reading is asked", CharMode.READING in modes)
    assertTrue("meaning is asked", CharMode.MEANING in modes)
    assertTrue("recall is asked", CharMode.RECALL in modes)
    assertTrue("listening unlocks once readings are known", CharMode.LISTEN in modes)
  }

  @Test fun `radical lessons never ask reading or listening`() {
    val modes = play(radicals, right = true).map { it.mode }.toSet()
    assertTrue(modes.isNotEmpty())
    assertTrue("only meaning and recall", modes.all { it == CharMode.MEANING || it == CharMode.RECALL })
  }

  @Test fun `options never repeat the target's character, meaning or reading`() {
    (play(kanji, right = true) + play(radicals, right = true)).forEach { ex ->
      val opts = ex.options
      assertTrue("target is an option", ex.target in opts)
      assertEquals("no duplicate characters", opts.size, opts.map { it.char }.toSet().size)
      assertEquals("no duplicate meanings", opts.size, opts.map { it.meaning }.toSet().size)
      val readings = opts.mapNotNull { it.reading }
      assertEquals("no duplicate readings", readings.size, readings.toSet().size)
    }
  }

  @Test fun `an old progress file loads - kanji start fresh and kana are untouched`() {
    // A file written before kanji existed: only kana keys, no "kanji:"/"radical:" keys, no MEANING skill.
    val f = File.createTempFile("progress", ".json").apply {
      writeText("""{"version":1,"kana":{"あ":{"skills":{"RECOGNIZE":{"score":0.9,"attempts":3,"correct":3}}}}}""")
      deleteOnExit()
    }
    val repo = ProgressRepository(file = f)
    assertEquals("existing kana progress is kept", 0.9f, repo.get("あ").score(Skill.RECOGNIZE), 1e-3f)
    assertTrue("a kanji with no saved key starts fresh", repo.get("kanji:水").isNew)
    assertTrue("a radical starts fresh", repo.get("radical:木").isNew)
    // Recording a kanji doesn't disturb the kana progress alongside it in the same file.
    repo.record("kanji:水", Skill.MEANING, true)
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
