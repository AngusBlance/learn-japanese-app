package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.KanaGroup
import io.github.angusblance.learnjapanese.data.KanaScript
import io.github.angusblance.learnjapanese.data.ScriptId
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.StrokeData
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.lesson.Stage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Scripts are built from one shared table (S-018), so katakana needs no code of its own. */
class ScriptsTest {
  private val katakana = Scripts.katakana

  @Test fun `katakana is the same table in katakana characters`() {
    val expected = "アイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホマミムメモヤユヨラリルレロワヲン" +
      "ガギグゲゴザジズゼゾダヂヅデドバビブベボパピプペポ"
    assertEquals(expected, katakana.items.filter { it.group != KanaGroup.COMBO }.joinToString("") { it.char })
    assertEquals(
      "キャ キュ キョ シャ シュ ショ チャ チュ チョ ニャ ニュ ニョ ヒャ ヒュ ヒョ ミャ ミュ ミョ リャ リュ リョ ギャ ギュ ギョ ジャ ジュ ジョ ビャ ビュ ビョ ピャ ピュ ピョ",
      katakana.items.filter { it.group == KanaGroup.COMBO }.joinToString(" ") { it.char },
    )
    assertEquals(Hiragana.items.map { it.romaji to it.alts }, katakana.items.map { it.romaji to it.alts })
    assertTrue(katakana.items.all { it.script == ScriptId.KATAKANA })
  }

  @Test fun `relationships come from table positions, so katakana gets them for free`() {
    assertEquals("カ", katakana.base(katakana["ガ"])?.char)
    assertEquals("ハ", katakana.base(katakana["パ"])?.char)
    assertEquals(listOf("キ", "ヤ"), katakana.prerequisites(katakana["キャ"]).map { it.char })
    assertEquals(listOf("ジ", "ヨ"), katakana.prerequisites(katakana["ジョ"]).map { it.char })
    assertNull(Hiragana.base(Hiragana["か"]))
  }

  @Test fun `words split into items, longest first`() {
    assertEquals(listOf("きゃ", "く"), Hiragana.split("きゃく")?.map { it.char })
    assertEquals(listOf("お", "か", "あ", "さ", "ん"), Hiragana.split("おかあさん")?.map { it.char })
    assertNull("katakana word in the hiragana script", Hiragana.split("カメラ"))
  }

  @Test fun `every drawable item of every shown script has stroke data`() {
    Scripts.shown.forEach { script ->
      val strokes = StrokeData.parse(File("src/main/assets/${script.strokeAsset}").readText())
      script.items.filter { it.drawable }.forEach { assertTrue("${it.char} has no strokes", strokes[it.char].orEmpty().isNotEmpty()) }
    }
  }

  @Test fun `a script without strokes or words skips those stages, and lessons still build`() {
    val bare = KanaScript(ScriptId.KATAKANA, "カタカナ", null, emptyList(), Scripts::toKatakana)
    val stages = Stage.forLesson(5, true, drawable = bare.hasStrokes, hasWords = bare.words.isNotEmpty())
    assertTrue(Stage.TRACE !in stages && Stage.DRAW !in stages && Stage.WORDS !in stages)
    val b = SessionBuilder(bare, { io.github.angusblance.learnjapanese.data.KanaProgress() }, true)
    val pool = b.autoPool()
    assertEquals("ア", pool.first().char)
    stages.forEach { b.stageExercise(it, pool) }
  }

  @Test fun `katakana is shown, with its own strokes and words`() {
    assertTrue(katakana in Scripts.shown)
    val strokes = StrokeData.parse(File("src/main/assets/${katakana.strokeAsset}").readText())
    // Counts from the standard stroke order, including the classic look-alikes.
    mapOf("シ" to 3, "ツ" to 3, "ソ" to 2, "ン" to 2, "ネ" to 4, "ホ" to 4, "ロ" to 3, "ヲ" to 3, "セ" to 2, "ガ" to 4, "パ" to 3)
      .forEach { (c, n) -> assertEquals(c, n, strokes.getValue(c).size) }
    // Every word splits into katakana items (no ー), and a lesson on the か row can type カメラ-style words.
    katakana.words.forEach { assertTrue(it.kana, katakana.split(it.kana) != null) }
    assertEquals(listOf("シャ", "ツ"), katakana.split("シャツ")?.map { it.char })
  }

  @Test fun `katakana judging only counts katakana readings`() {
    // ML Kit's Japanese model also knows kanji: ロ often comes back as 口 (mouth), カ as 力 (power).
    assertEquals("ロ", io.github.angusblance.learnjapanese.lesson.DrawingJudge.topKana(listOf("口", "ロ", "ろ"), katakana))
    assertEquals("カ", io.github.angusblance.learnjapanese.lesson.DrawingJudge.topKana(listOf("力", "か", "カ"), katakana))
  }
}
