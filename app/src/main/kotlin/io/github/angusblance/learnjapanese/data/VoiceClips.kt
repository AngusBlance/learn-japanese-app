package io.github.angusblance.learnjapanese.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The voices the learner can pick (S-030; S-035 moved them to Microsoft Azure's native ja-JP neural
 * voices), each a folder of clips in `assets/voice/<id>/` made by `tools/make_voice_clips.py --voice
 * <id>` (its `VOICES` table gives the Azure voice). The voices are Azure's newest "DragonHD" tier;
 * the kana sheet credits them. [NANAMI] is the default. A saved id from an older version (ryusei,
 * sora, takehiro) is unknown now and falls back to [DEFAULT], so nobody is left without a voice.
 */
enum class VoiceChoice(val id: String, val label: String, val speaker: String, val about: String) {
  NANAMI("nanami", "Woman", "七海 Nanami", "Clear and natural"),
  MASARU("masaru", "Man", "勝 Masaru", "Warm and natural"),
  ;

  val dir: String get() = "${VoiceClips.DIR}/$id"
  val index: String get() = "$dir/index.json"

  companion object {
    val DEFAULT = NANAMI

    /** The saved id; anything missing or unknown is [DEFAULT]. */
    fun fromId(id: String?): VoiceChoice = entries.firstOrNull { it.id == id } ?: DEFAULT

    /** The key in the settings prefs and in a backup's settings. */
    const val SETTING = "voice"

    /** A backup's voice, or null (missing or unknown) to keep the one in use. */
    fun fromSettings(settings: Map<String, String>): VoiceChoice? = settings[SETTING]?.let { id -> entries.firstOrNull { it.id == id } }

    /** What the ▶ next to each voice in Settings (Profile tab) says. */
    const val SAMPLE = "こんにちは"

    /** Shown with the other credits: the bundled voices are Microsoft Azure's ja-JP neural voices. */
    val CREDITS: String get() = "Voices: Microsoft Azure Neural (" + entries.joinToString(", ") { it.speaker } + ")"
  }
}

/**
 * Recorded Japanese clips bundled with the app (`assets/voice/<voice>/`), so every kana and word sounds the
 * same on every device, with or without a text-to-speech voice. Made by `tools/make_voice_clips.py`
 * from the texts in `tools/voice_texts.json` (written by `VoiceClipsTest`).
 *
 * The index maps the spoken text to a file name in [dir]. A single katakana kana uses its hiragana's clip
 * (ア sounds like あ); words have their own clip.
 */
class VoiceClips(private val files: Map<String, String>, private val dir: String = VoiceChoice.DEFAULT.dir) {
  /** The asset path of the clip for [text], or null if there's no recording (then the speech engine says it). */
  fun pathFor(text: String): String? {
    val clean = text.trim()
    files[clean]?.let { return "$dir/$it" }
    val hira = Scripts.toHiragana(clean)
    return files[hira]?.let { "$dir/$it" }
  }

  val size: Int get() = files.size

  companion object {
    const val DIR = "voice"

    fun parse(json: String, dir: String = VoiceChoice.DEFAULT.dir): VoiceClips =
      VoiceClips((Json.parseToJsonElement(json) as JsonObject).mapValues { it.value.jsonPrimitive.content }, dir)

    val EMPTY = VoiceClips(emptyMap())
  }
}
