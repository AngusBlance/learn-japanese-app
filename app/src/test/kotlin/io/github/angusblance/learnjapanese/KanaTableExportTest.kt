package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Scripts
import java.io.File
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Writes tools/kana_table.json from the app's tables, so the Python tools (lesson bot, KanjiVG
 * converter, handwriting bench) read the same kana instead of keeping their own copies.
 * The file is rewritten on every run; the test fails if that changed it, so commit the new file.
 */
class KanaTableExportTest {
  @Test fun `tools kana table is up to date`() {
    val file = File("../tools/kana_table.json")
    val lines = Scripts.all.flatMap { script ->
      script.items.map { k ->
        buildJsonObject {
          put("script", script.id.name.lowercase())
          put("char", k.char)
          put("romaji", k.romaji)
          put("alts", JsonArray(k.alts.map(::JsonPrimitive)))
          put("group", k.group.name.lowercase())
          put("row", k.row.name)
          put("column", k.column)
          put("drawable", k.drawable && script.hasStrokes)
          put("base", script.base(k)?.char)
          put("needs", JsonArray(script.prerequisites(k).map { JsonPrimitive(it.char) }))
        }.toString()
      }
    }
    val text = "[\n" + lines.joinToString(",\n") + "\n]\n"
    val before = file.takeIf { it.exists() }?.readText()
    file.writeText(text)
    assertEquals("tools/kana_table.json was out of date and has been regenerated: commit it", before, text)
  }
}
