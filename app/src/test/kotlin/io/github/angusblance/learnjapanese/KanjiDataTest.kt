package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Characters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The N5 kanji data is well-formed (S-033; Round 2 adds meanings), so adding a character can't
 * silently ship with a bad reading, a missing meaning or a radical that isn't in the set. Voice-clip
 * coverage is VoiceClipsTest's job (Characters.spoken is in its list); stroke coverage is added when
 * drawing is wired.
 */
class KanjiDataTest {
  private fun isHiragana(s: String) = s.isNotEmpty() && s.all { it in '\u3041'..'\u3096' || it == 'ー' }
  private fun isKatakana(s: String) = s.isNotEmpty() && s.all { it in '\u30a1'..'\u30fa' || it == 'ー' }
  private fun toHiragana(kata: String) = kata.map { if (it in '\u30a1'..'\u30f6') it - 0x60 else it }.joinToString("")

  @Test fun `the full N5 set is present and unique`() {
    val chars = Characters.kanji.map { it.char }
    assertEquals("the N5 curriculum is 80 kanji", 80, chars.size)
    assertEquals("duplicate kanji", chars.size, chars.toSet().size)
  }

  @Test fun `every kanji has well-formed readings`() {
    for (k in Characters.kanji) {
      assertTrue("${k.char}: taughtReading '${k.taughtReading}' is not hiragana", isHiragana(k.taughtReading))
      assertTrue("${k.char}: on'yomi must be katakana", k.onYomi.all(::isKatakana))
      assertTrue("${k.char}: kun'yomi must be hiragana", k.kunYomi.all(::isHiragana))
      assertTrue("${k.char}: needs at least one reading", k.onYomi.isNotEmpty() || k.kunYomi.isNotEmpty())
    }
  }

  @Test fun `every kanji has at least one meaning, each non-blank and unique within the kanji`() {
    for (k in Characters.kanji) {
      assertTrue("${k.char}: needs at least one meaning", k.meanings.isNotEmpty())
      assertTrue("${k.char}: a meaning is blank", k.meanings.all { it.isNotBlank() })
      assertEquals("${k.char}: duplicate meaning", k.meanings.size, k.meanings.toSet().size)
    }
  }

  @Test fun `no two kanji share the exact meaning text, so a meaning question is never ambiguous`() {
    val joined = Characters.kanji.map { it.meanings.joinToString(", ") }
    val dupes = joined.groupingBy { it }.eachCount().filter { it.value > 1 }.keys
    assertTrue("kanji share a meaning string: $dupes", dupes.isEmpty())
  }

  @Test fun `the taught reading is one of the kanji's own readings`() {
    for (k in Characters.kanji) {
      val kun = k.kunYomi.any { it == k.taughtReading }
      val on = k.onYomi.any { toHiragana(it) == k.taughtReading }
      assertTrue("${k.char}: taughtReading '${k.taughtReading}' is neither a kun nor on reading", kun || on)
    }
  }

  @Test fun `radicals are a unique subset of the N5 kanji`() {
    assertEquals("duplicate radicals", Characters.radicalChars.size, Characters.radicalChars.toSet().size)
    val kanjiChars = Characters.kanji.map { it.char }.toSet()
    val notN5 = Characters.radicalChars.filter { it !in kanjiChars }
    assertTrue("radicals must all be N5 kanji: $notN5", notN5.isEmpty())
    assertEquals("Characters.radicals should resolve every radical char", Characters.radicalChars.size, Characters.radicals.size)
  }
}
