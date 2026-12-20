package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Characters
import java.io.File
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Writes tools/kanji_table.json from [Characters] (S-033), so the Python tools (stroke generation
 * from KanjiVG, future bots) read the same kanji and radicals instead of keeping their own copies.
 * Rewritten every run; fails if that changed it, so commit the new file.
 */
class KanjiTableExportTest {
  @Test fun `tools kanji table is up to date`() {
    val file = File("../tools/kanji_table.json")
    val radicals = Characters.radicals.map { r ->
      buildJsonObject {
        put("char", r.char)
        put("name", r.name)
        put("altNames", JsonArray(r.altNames.map(::JsonPrimitive)))
      }.toString()
    }
    val kanji = Characters.kanji.map { k ->
      buildJsonObject {
        put("char", k.char)
        put("meanings", JsonArray(k.meanings.map(::JsonPrimitive)))
        put("taughtReading", k.taughtReading)
        put("onYomi", JsonArray(k.onYomi.map(::JsonPrimitive)))
        put("kunYomi", JsonArray(k.kunYomi.map(::JsonPrimitive)))
        put("radicals", JsonArray(k.radicals.map(::JsonPrimitive)))
      }.toString()
    }
    val text = "{\n\"radicals\": [\n" + radicals.joinToString(",\n") + "\n],\n" +
      "\"kanji\": [\n" + kanji.joinToString(",\n") + "\n]\n}\n"
    val before = file.takeIf { it.exists() }?.readText()
    file.writeText(text)
    assertEquals("tools/kanji_table.json was out of date and has been regenerated: commit it", before, text)
  }
}
