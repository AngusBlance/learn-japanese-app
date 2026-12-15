package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.KanaGroup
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
    val stages = Stage.forLesson(5, true, drawable = katakana.hasStrokes, hasWords = katakana.words.isNotEmpty())
    assertTrue(Stage.TRACE !in stages && Stage.DRAW !in stages && Stage.WORDS !in stages)
    val b = SessionBuilder(katakana, { io.github.angusblance.learnjapanese.data.KanaProgress() }, true)
    val pool = b.autoPool()
    assertEquals("ア", pool.first().char)
    stages.forEach { b.stageExercise(it, pool) }
  }
}
