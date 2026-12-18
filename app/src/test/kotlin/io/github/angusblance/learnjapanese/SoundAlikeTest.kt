package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.VoiceChoice
import io.github.angusblance.learnjapanese.data.VoiceClips
import io.github.angusblance.learnjapanese.lesson.ExerciseFactory
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Kana that sound the same must never be two options in one question, or it has two right answers.
 * The bug: お and を were both offered in listening questions (by romaji they're "o" and "wo", but the
 * voice says お for both), so picking the "wrong" one of two identical sounds cost the learner.
 */
class SoundAlikeTest {
  private fun clips(v: VoiceChoice) = VoiceClips.parse(File("src/main/assets/${v.index}").readText(), v.dir)

  @Test fun `the sound-alike kana are exactly じぢ, ずづ and おを, in both scripts`() {
    for (script in Scripts.shown) {
      val alike = script.items.flatMap { a -> script.items.filter { b -> a.char < b.char && a.soundsLike(b) }.map { b -> setOf(a.char, b.char) } }.toSet()
      val expected = listOf("じぢ", "ずづ", "おを").map { p -> p.map { c -> if (script == Scripts.katakana) Scripts.toKatakana(c.toString()) else c.toString() }.toSet() }.toSet()
      assertEquals(script.id.name, expected, alike)
    }
  }

  @Test fun `kana with identical voice clips count as sound-alikes, in every voice`() {
    for (voice in VoiceChoice.entries) for (script in Scripts.shown) {
      val clips = clips(voice)
      val bytes = script.items.associateWith { k -> File("src/main/assets/${clips.pathFor(k.char)!!}").readBytes() }
      for (a in script.items) for (b in script.items) {
        if (a != b && bytes.getValue(a).contentEquals(bytes.getValue(b))) assertTrue("${voice.id}: ${a.char} and ${b.char} share a sound", a.soundsLike(b))
      }
    }
  }

  @Test fun `no choice question or Pairs set, for any kana, offers two that sound the same`() {
    for (script in Scripts.shown) for (target in script.items) for (seed in 0 until 10) {
      val alike = script.items.filter { it != target && it.soundsLike(target) }
      // Worst case: its sound-alikes were just mixed up with it, so they're first in line as options.
      val mixedUp = KanaProgress(mixUps = (alike + script.items).associate { it.char to 0L })
      val small = listOf(target) + alike + script.items.shuffled(Random(seed)).take(3)
      for ((progress, pool) in listOf(mixedUp to script.items, KanaProgress() to small)) {
        val f = ExerciseFactory(script, { progress }, Random(seed), now = { 0L })
        for (byRomaji in listOf(true, false)) {
          val opts = f.options(target, pool, byRomaji)
          assertTrue("${target.char} is an option", target in opts)
          assertEquals(4, opts.size)
          for (a in opts) for (b in opts) if (a != b) assertTrue("${target.char}: ${a.char} and ${b.char} both offered", !a.soundsLike(b))
        }
        val pairs = f.pairs(small).kana
        for (a in pairs) for (b in pairs) if (a != b) assertTrue("Pairs: ${a.char} and ${b.char}", !a.soundsLike(b))
      }
    }
  }
}
