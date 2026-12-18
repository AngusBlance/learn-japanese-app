package io.github.angusblance.learnjapanese.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The voices the learner can pick (S-030), each a folder of clips in `assets/voice/<id>/` made by
 * `tools/make_voice_clips.py --voice <id>` (its `VOICES` table gives the VOICEVOX style). Every
 * voice's terms (the engine's `GET /speaker_info` policy) allow use with the credit "VOICEVOX:<name>",
 * which the kana sheet shows. [RYUSEI] is the default, so anyone who never picks keeps today's voice.
 */
enum class VoiceChoice(val id: String, val label: String, val speaker: String, val about: String) {
  RYUSEI("ryusei", "Man", "青山龍星", "Calm and clear"),
  SORA("sora", "Woman", "九州そら", "A clear, grown-up voice"),
  TAKEHIRO("takehiro", "Lively", "玄野武宏", "Upbeat and anime-style"),
  ;

  val credit: String get() = "VOICEVOX:$speaker"

  val dir: String get() = "${VoiceClips.DIR}/$id"
  val index: String get() = "$dir/index.json"

  companion object {
    val DEFAULT = RYUSEI

    /** The saved id; anything missing or unknown is [DEFAULT]. */
    fun fromId(id: String?): VoiceChoice = entries.firstOrNull { it.id == id } ?: DEFAULT

    /** The key in the settings prefs and in a backup's settings. */
    const val SETTING = "voice"

    /** A backup's voice, or null (missing or unknown) to keep the one in use. */
    fun fromSettings(settings: Map<String, String>): VoiceChoice? = settings[SETTING]?.let { id -> entries.firstOrNull { it.id == id } }

    /** What the ▶ next to each voice in Settings (Profile tab) says. */
    const val SAMPLE = "こんにちは"

    /** Shown with the other credits: every bundled voice's terms require its credit. */
    val CREDITS: String get() = "Voices: " + entries.joinToString(", ") { it.credit }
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
