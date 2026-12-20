package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Characters
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.Theory
import io.github.angusblance.learnjapanese.data.VoiceChoice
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
 * word, every book phrase), and every one of them must have a clip in assets/voice/<voice>/ for every
 * voice the learner can pick (S-030). Run `tools/make_voice_clips.py --all` after changing the kana
 * tables or word lists.
 */
class VoiceClipsTest {
  /** One per sound: katakana kana use the hiragana clip, so only hiragana kana are listed. */
  private val texts: List<String> =
    (Scripts.hiragana.items.map { it.char } + Words.hiragana.map { it.kana } + Words.katakana.map { it.kana } +
      WordBook.sections.flatMap { s -> s.phrases.map { it.spoken } } + Theory.spoken +
      Characters.spoken).distinct()

  @Test fun `tools voice texts list is up to date`() {
    val file = File("../tools/voice_texts.json")
    val text = JsonArray(texts.map(::JsonPrimitive)).toString().replace("\",\"", "\",\n\"") + "\n"
    val before = file.takeIf { it.exists() }?.readText()
    file.writeText(text)
    assertEquals("tools/voice_texts.json was out of date and has been regenerated: run tools/make_voice_clips.py and commit", before, text)
  }

  private fun index(v: VoiceChoice) = VoiceClips.parse(File("src/main/assets/${v.index}").readText(), v.dir)
  private val ryusei by lazy { index(VoiceChoice.RYUSEI) }

  @Test fun `every kana and word has a clip file, in every voice`() {
    for (v in VoiceChoice.entries) {
      val index = index(v)
      val missing = texts.filter { index.pathFor(it) == null }
      assertTrue("${v.id}: no clip for $missing", missing.isEmpty())
      texts.forEach { t -> assertTrue("${v.id}: missing file for $t", File("src/main/assets/${index.pathFor(t)}").length() > 500) }
      assertTrue("${v.id}: no clip for the sample", index.pathFor(VoiceChoice.SAMPLE) != null)
    }
  }

  @Test fun `every voice has a folder and every folder is a voice`() {
    val folders = File("src/main/assets/${VoiceClips.DIR}").listFiles()!!.map { it.name }.toSet()
    assertEquals(VoiceChoice.entries.map { it.id }.toSet(), folders)
  }

  @Test fun `each voice's clips come from its own folder`() {
    assertEquals("voice/ryusei/${File(ryusei.pathFor("あ")!!).name}", ryusei.pathFor("あ"))
    val sora = index(VoiceChoice.SORA)
    assertEquals("voice/sora/${File(ryusei.pathFor("あ")!!).name}", sora.pathFor("あ"))
    assertEquals(sora.pathFor("あ"), sora.pathFor("ア"))
  }

  @Test fun `katakana kana use their hiragana clip, katakana words their own`() {
    assertEquals(ryusei.pathFor("あ"), ryusei.pathFor("ア"))
    assertEquals(ryusei.pathFor("きゃ"), ryusei.pathFor("キャ"))
    assertTrue(ryusei.pathFor("カメラ") != null && ryusei.pathFor("カメラ") != ryusei.pathFor("かめら"))
  }

  @Test fun `the saved voice defaults to 青山龍星`() {
    assertEquals(VoiceChoice.RYUSEI, VoiceChoice.DEFAULT)
    assertEquals(VoiceChoice.RYUSEI, VoiceChoice.fromId(null))
    assertEquals(VoiceChoice.RYUSEI, VoiceChoice.fromId("a voice from a newer version"))
    VoiceChoice.entries.forEach { assertEquals(it, VoiceChoice.fromId(it.id)) }
  }

  @Test fun `every voice is credited`() {
    VoiceChoice.entries.forEach { assertTrue(it.id, "VOICEVOX:${it.speaker}" in VoiceChoice.CREDITS) }
  }

  @Test fun `clips stay small, per voice and in all`() {
    val sizes = VoiceChoice.entries.associate { v -> v.id to File("src/main/assets/${v.dir}").listFiles()!!.sumOf { it.length() } }
    // Headroom for the full N5 kanji set (S-033); the breathy 九州そら clips are the largest.
    sizes.forEach { (id, size) -> assertTrue("$id clips are ${size / 1024} KB", size < 1_100_000) }
    assertTrue("clips are ${sizes.values.sum() / 1024} KB", sizes.values.sum() < 3_000_000)
  }
}
