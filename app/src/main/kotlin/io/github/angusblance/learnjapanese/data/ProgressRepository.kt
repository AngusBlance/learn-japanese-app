package io.github.angusblance.learnjapanese.data

import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class SavedProgress(val version: Int = 1, val kana: Map<String, KanaProgress> = emptyMap())

/** Per-character progress, kept in memory and saved to a small JSON file after every answer. */
class ProgressRepository(
  private val file: File?,
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
  private val clock: () -> Long = System::currentTimeMillis,
) {
  private val json = Json { ignoreUnknownKeys = true }
  private val writeLock = Mutex()
  private val _progress = MutableStateFlow(load())

  /** Keyed by the kana character, e.g. "あ". Characters never practised are absent. */
  val progress: StateFlow<Map<String, KanaProgress>> = _progress.asStateFlow()

  fun get(char: String): KanaProgress = _progress.value[char] ?: KanaProgress()

  fun record(char: String, skill: Skill, correct: Boolean, quality: Float? = null) {
    _progress.update { it + (char to (it[char] ?: KanaProgress()).record(skill, correct, clock(), quality)) }
    save()
  }

  /** One answer on [kana]; past the choice line, typing/drawing also count as reading/recall (S-025). */
  fun record(kana: Kana, skill: Skill, correct: Boolean, quality: Float? = null) {
    _progress.update { it + (kana.char to (it[kana.char] ?: KanaProgress()).record(kana, skill, correct, clock(), quality)) }
    save()
  }

  /** A choice question on [target] was answered with [picked]: remember the mix-up on both (S-028). */
  fun noteMixUp(target: Kana, picked: Kana) {
    if (target == picked) return
    val now = clock()
    _progress.update {
      it + (target.char to (it[target.char] ?: KanaProgress()).mixedUpWith(picked.char, now)) +
        (picked.char to (it[picked.char] ?: KanaProgress()).mixedUpWith(target.char, now))
    }
    save()
  }

  /** Replaces all progress with [kana] (restoring a backup) and saves it. */
  fun replaceAll(kana: Map<String, KanaProgress>) {
    _progress.value = kana
    save()
  }

  private fun load(): Map<String, KanaProgress> =
    runCatching { file?.takeIf { it.exists() }?.readText()?.let { json.decodeFromString<SavedProgress>(it).kana } }
      .getOrNull() ?: emptyMap()

  private fun save() {
    val target = file ?: return
    scope.launch {
      writeLock.withLock {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(json.encodeToString(SavedProgress(kana = _progress.value)))
        tmp.renameTo(target)
      }
    }
  }
}
