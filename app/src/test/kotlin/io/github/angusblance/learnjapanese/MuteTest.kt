package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.SkillStat
import io.github.angusblance.learnjapanese.lesson.ChoiceMode
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-022, no sound on a Samsung tablet: the mute button turns listening questions off, also in the middle of a lesson. */
class MuteTest {
  // Ten kana read well enough (50%+) to be asked by sound.
  private val map = Hiragana.items.take(10).associate { k ->
    k.char to KanaProgress(listOf(Skill.RECOGNIZE, Skill.RECALL, Skill.TYPE).associateWith { SkillStat(score = 0.55f, attempts = 4, correct = 3) })
  }
  private fun builder(seed: Int) = SessionBuilder(Hiragana, { map[it] ?: KanaProgress() }, listeningAvailable = true, random = Random(seed))
  private val Exercise.listening get() = this is Exercise.Choice && mode == ChoiceMode.SOUND_TO_KANA

  @Test fun `with sound on, mixed lessons ask listening questions`() {
    assertTrue((1..5).any { seed -> builder(seed).build(Hiragana.items.take(10), 50).any { it.listening } })
  }

  @Test fun `muted, no listening questions`() {
    (1..5).forEach { seed ->
      val b = builder(seed).apply { listeningNow = { false } }
      assertTrue(b.build(Hiragana.items.take(10), 50).none { it.listening })
      assertTrue(b.buildAuto(50).none { it.listening })
    }
  }

  @Test fun `muting mid-lesson stops listening questions from then on`() {
    var muted = false
    val b = builder(3).apply { listeningNow = { !muted } }
    val lesson = b.lesson(Hiragana.items.take(10), 50)
    val before = (1..25).map { lesson.next() }
    muted = true
    val after = generateSequence { lesson.next() }.take(25).toList()
    assertTrue(before.isNotEmpty())
    assertTrue(after.none { it.listening })
  }
}
