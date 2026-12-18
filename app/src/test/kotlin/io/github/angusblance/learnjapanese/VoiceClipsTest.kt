package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.ProgressBackup
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.VoiceChoice
import io.github.angusblance.learnjapanese.data.VoiceClips
import io.github.angusblance.learnjapanese.data.WordBook
import io.github.angusblance.learnjapanese.data.Words
import java.io.File
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
      WordBook.sections.flatMap { s -> s.phrases.map { it.spoken } }).distinct()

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
    for (v in VoiceChoice.entries) {
      val index = index(v)
      for (t in texts) {
        val path = index.pathFor(t)!!
        assertTrue("${v.id}: $t is $path", path.startsWith("voice/${v.id}/") && File("src/main/assets/$path").isFile)
      }
      assertEquals(v.id, index.pathFor("あ"), index.pathFor("ア"))
    }
    // Different recordings of the same text, not one voice's files under another name.
    val a = VoiceChoice.entries.map { File("src/main/assets/${index(it).pathFor("こんにちは")}").readBytes().toList() }
    assertEquals(VoiceChoice.entries.size, a.distinct().size)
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

  /** tools/make_voice_clips.py's VOICES rows, e.g. `"sora": (16, 1.18, "九州そら"),`: folder -> the speaker it records. */
  private val scriptVoices: Map<String, String> by lazy {
    Regex("""^\s*"(\w+)": \(\d+, [\d.]+, "([^"]+)"\),""", RegexOption.MULTILINE)
      .findAll(File("../tools/make_voice_clips.py").readText()).associate { it.groupValues[1] to it.groupValues[2] }
  }

  @Test fun `every voice is credited with the speaker it was recorded with, in the kana sheet`() {
    // The clip script and the app agree on every voice and who it is, so the credit names the real speaker.
    assertEquals(VoiceChoice.entries.associate { it.id to it.speaker }, scriptVoices)
    VoiceChoice.entries.forEach { v ->
      assertEquals("VOICEVOX:${v.speaker}", v.credit)
      assertTrue(v.id, v.credit in VoiceChoice.CREDITS)
    }
    // The kana sheet shows that line (the terms require the credit).
    val sheet = File("src/main/kotlin/io/github/angusblance/learnjapanese/ui/kana/KanaDetailSheet.kt").readText()
    assertTrue("KanaDetailSheet doesn't show VoiceChoice.CREDITS", "VoiceChoice.CREDITS" in sheet)
  }

  @Test fun `the voice goes into a backup and comes back`() {
    for (v in VoiceChoice.entries) {
      val text = ProgressBackup.encode(ProgressBackup(kana = emptyMap(), settings = mapOf(VoiceChoice.SETTING to v.id)))
      assertEquals(v, VoiceChoice.fromSettings(ProgressBackup.decode(text)!!.settings))
    }
    // Older backups have no voice, and a newer app's voice may be unknown here: both keep the voice in use.
    assertNull(VoiceChoice.fromSettings(mapOf("script" to "HIRAGANA")))
    assertNull(VoiceChoice.fromSettings(mapOf(VoiceChoice.SETTING to "someone-new")))
    // The app writes and reads the same key.
    val app = File("src/main/kotlin/io/github/angusblance/learnjapanese/LearnJapaneseApp.kt").readText()
    assertTrue("VoiceChoice.SETTING to speaker.choice.value.id" in app && "VoiceChoice.fromSettings(settings)" in app)
  }

  @Test fun `clips stay small, per voice and in all`() {
    val sizes = VoiceChoice.entries.associate { v -> v.id to File("src/main/assets/${v.dir}").listFiles()!!.sumOf { it.length() } }
    sizes.forEach { (id, size) -> assertTrue("$id clips are ${size / 1024} KB", size < 700_000) }
    assertTrue("clips are ${sizes.values.sum() / 1024} KB", sizes.values.sum() < 2_000_000)
  }
}
