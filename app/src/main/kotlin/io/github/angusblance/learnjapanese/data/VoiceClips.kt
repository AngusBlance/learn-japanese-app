package io.github.angusblance.learnjapanese.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Recorded Japanese clips bundled with the app (`assets/voice/`), so every kana and word sounds the
 * same on every device, with or without a text-to-speech voice. Made by `tools/make_voice_clips.py`
 * from the texts in `tools/voice_texts.json` (written by `VoiceTextsExportTest`).
 *
 * The index maps the spoken text to a file name. A single katakana kana uses its hiragana's clip
 * (ア sounds like あ); words have their own clip.
 */
class VoiceClips(private val files: Map<String, String>) {
  /** The asset path of the clip for [text], or null if there's no recording (then the speech engine says it). */
  fun pathFor(text: String): String? {
    val clean = text.trim()
    files[clean]?.let { return "$DIR/$it" }
    val hira = Scripts.toHiragana(clean)
    return files[hira]?.let { "$DIR/$it" }
  }

  val size: Int get() = files.size

  companion object {
    const val DIR = "voice"
    const val INDEX = "$DIR/index.json"

    /** Shown with the other credits: the voice's terms require it. */
    const val CREDIT = "Voice: VOICEVOX:青山龍星"

    fun parse(json: String): VoiceClips =
      VoiceClips((Json.parseToJsonElement(json) as JsonObject).mapValues { it.value.jsonPrimitive.content })

    val EMPTY = VoiceClips(emptyMap())
  }
}
