package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.Theory
import io.github.angusblance.learnjapanese.data.VoiceClips
import io.github.angusblance.learnjapanese.data.WordBook
import io.github.angusblance.learnjapanese.data.Words
import java.io.File
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bundled voice clips (S-022): tools/voice_texts.json lists what the app says (every kana, every
 * word, every book phrase), and every one of them must have a clip in assets/voice. Run tools/make_voice_clips.py
 * after changing the kana tables or word lists.
 */
class VoiceClipsTest {
  /** One per sound: katakana kana use the hiragana clip, so only hiragana kana are listed. */
  private val texts: List<String> =
    (Scripts.hiragana.items.map { it.char } + Words.hiragana.map { it.kana } + Words.katakana.map { it.kana } +
      WordBook.sections.flatMap { s -> s.phrases.map { it.spoken } } + Theory.spoken).distinct()

  @Test fun `tools voice texts list is up to date`() {
    val file = File("../tools/voice_texts.json")
    val text = JsonArray(texts.map(::JsonPrimitive)).toString().replace("\",\"", "\",\n\"") + "\n"
    val before = file.takeIf { it.exists() }?.readText()
    file.writeText(text)
    assertEquals("tools/voice_texts.json was out of date and has been regenerated: run tools/make_voice_clips.py and commit", before, text)
  }

  private val index by lazy { VoiceClips.parse(File("src/main/assets/${VoiceClips.INDEX}").readText()) }

  @Test fun `every kana and word has a clip file`() {
    val missing = texts.filter { index.pathFor(it) == null }
    assertTrue("no clip for $missing", missing.isEmpty())
    texts.forEach { t -> assertTrue("missing file for $t", File("src/main/assets/${index.pathFor(t)}").length() > 500) }
  }

  @Test fun `katakana kana use their hiragana clip, katakana words their own`() {
    assertEquals(index.pathFor("あ"), index.pathFor("ア"))
    assertEquals(index.pathFor("きゃ"), index.pathFor("キャ"))
    assertTrue(index.pathFor("カメラ") != null && index.pathFor("カメラ") != index.pathFor("かめら"))
  }

  @Test fun `whole clips stay small`() {
    val total = File("src/main/assets/${VoiceClips.DIR}").listFiles()!!.sumOf { it.length() }
    assertTrue("clips are ${total / 1024} KB", total < 2_000_000)
  }
}
