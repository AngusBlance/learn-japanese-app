package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Characters
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The kanji/radical data is well-formed (S-033), so adding a character can't silently ship with a
 * missing reading, an unknown radical or a duplicate. Voice-clip coverage is checked by VoiceClipsTest
 * (Characters.spoken is in its list); stroke coverage is added when drawing is wired.
 */
class KanjiDataTest {
  private fun isHiragana(s: String) = s.isNotEmpty() && s.all { it in '\u3041'..'\u3096' || it == 'ー' }
  private fun isKatakana(s: String) = s.isNotEmpty() && s.all { it in '\u30a1'..'\u30fa' || it == 'ー' }
  private fun toHiragana(kata: String) = kata.map { if (it in '\u30a1'..'\u30f6') it - 0x60 else it }.joinToString("")

  @Test fun `kanji are unique`() {
    val chars = Characters.kanji.map { it.char }
    assertTrue("duplicate kanji", chars.size == chars.toSet().size)
  }

  @Test fun `radicals are unique`() {
    val chars = Characters.radicals.map { it.char }
    assertTrue("duplicate radicals", chars.size == chars.toSet().size)
  }

  @Test fun `every kanji has a meaning and well-formed readings`() {
    for (k in Characters.kanji) {
      assertTrue("${k.char}: no meaning", k.meanings.isNotEmpty() && k.meanings.all { it.isNotBlank() })
      assertTrue("${k.char}: taughtReading '${k.taughtReading}' is not hiragana", isHiragana(k.taughtReading))
      assertTrue("${k.char}: on'yomi must be katakana", k.onYomi.all(::isKatakana))
      assertTrue("${k.char}: kun'yomi must be hiragana", k.kunYomi.all(::isHiragana))
    }
  }

  @Test fun `the taught reading is one of the kanji's readings`() {
    for (k in Characters.kanji) {
      val kun = k.kunYomi.any { k.taughtReading.startsWith(it) }  // kun may carry okurigana (大 -> おおきい)
      val on = k.onYomi.any { toHiragana(it) == k.taughtReading }
      assertTrue("${k.char}: taughtReading '${k.taughtReading}' is neither a kun nor on reading", kun || on)
    }
  }

  @Test fun `every kanji's radicals exist`() {
    for (k in Characters.kanji) {
      assertFalse("${k.char}: no radicals listed", k.radicals.isEmpty())
      for (r in k.radicals) {
        assertTrue("${k.char}: unknown radical '$r'", Characters.radical(r) != null)
      }
    }
  }

  @Test fun `every radical is used by a kanji`() {
    val used = Characters.kanji.flatMap { it.radicals }.toSet()
    val unused = Characters.radicals.map { it.char }.filter { it !in used }
    assertTrue("radicals not used by any kanji: $unused", unused.isEmpty())
  }
}
