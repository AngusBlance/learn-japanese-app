package io.github.angusblance.learnjapanese.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * A progress file the learner saves and restores from Settings on the Profile tab (S-017, S-032): every kana's
 * progress plus the lesson settings and the day log, as one JSON file they keep wherever they like.
 */
@Serializable
data class ProgressBackup(
  val app: String = APP,
  val version: Int = 1,
  val kana: Map<String, KanaProgress> = emptyMap(),
  /** Lesson settings by name, as strings (see LearnJapaneseApp.settingsSnapshot). */
  val settings: Map<String, String> = emptyMap(),
  /** Answers per local day (epoch day → count) for the streak (S-009). Older backups have none. */
  val days: Map<Long, Int> = emptyMap(),
) {
  companion object {
    const val APP = "learn-japanese"
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    fun encode(backup: ProgressBackup): String = json.encodeToString(backup)

    /** The backup in [text], or null if it isn't one of this app's progress files. */
    fun decode(text: String): ProgressBackup? = runCatching {
      // The file must say it's ours: any other JSON (even {}) would otherwise restore as "no progress".
      val marker = (json.parseToJsonElement(text) as? JsonObject)?.get("app") as? JsonPrimitive
      if (marker?.content == APP) json.decodeFromString<ProgressBackup>(text) else null
    }.getOrNull()
  }
}
