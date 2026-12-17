package io.github.angusblance.learnjapanese.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Japanese text-to-speech (S-022, no sound on a Samsung tablet). Picks the first engine on the phone that has a Japanese
 * voice: Google's if it's installed, then the phone's default (Samsung's on Galaxy phones), then any
 * other. [available] is false until one is found, and stays false if none has Japanese ([voice] is
 * then [Voice.MISSING] and the Kana screen offers the voice settings).
 *
 * [speak] is for sound the app plays by itself and stays quiet while [muted]; [play] is for a
 * speaker button the learner tapped, which plays even when muted.
 */
class Speaker(context: Context, mutedAtStart: Boolean = false, private val saveMuted: (Boolean) -> Unit = {}) {
  enum class Voice { STARTING, READY, MISSING }

  private val app = context.applicationContext
  private val main = Handler(Looper.getMainLooper())

  private val _voice = MutableStateFlow(Voice.STARTING)
  val voice: StateFlow<Voice> = _voice.asStateFlow()
  private val _available = MutableStateFlow(false)
  val available: StateFlow<Boolean> = _available.asStateFlow()
  private val _muted = MutableStateFlow(mutedAtStart)
  val muted: StateFlow<Boolean> = _muted.asStateFlow()

  /** Whether lessons should ask listening questions: there's a voice and sound isn't muted. */
  val listening: Boolean get() = _available.value && !_muted.value

  private var tts: TextToSpeech? = null
  /** Engines still to try; null means "the phone's default engine". */
  private val queue = ArrayDeque<String?>()
  private val tried = mutableSetOf<String?>()

  init { retry() }

  /** Looks for a Japanese voice again, e.g. after the learner installed one in the settings. */
  fun retry() {
    if (_voice.value == Voice.READY) return
    tts?.shutdown(); tts = null
    queue.clear(); tried.clear()
    queue += GOOGLE_TTS
    queue += null
    _voice.value = Voice.STARTING
    tryNext()
  }

  private fun tryNext() {
    if (queue.isEmpty()) { _voice.value = Voice.MISSING; return }
    val wanted = queue.removeFirst()
    tried += wanted
    var started: TextToSpeech? = null
    // onInit can run inside the constructor (when the engine can't be bound), so it hands the
    // result to the main thread and looks the instance up there.
    started = TextToSpeech(app, { status -> main.post { onInit(started, status) } }, wanted)
    tts = started
  }

  private fun onInit(t: TextToSpeech?, status: Int) {
    if (t == null || t !== tts) return
    if (status == TextToSpeech.SUCCESS) {
      // Every installed engine is a candidate once we know what's there.
      runCatching { t.engines }.getOrNull()?.map { it.name }?.forEach { if (it !in tried && it !in queue) queue += it }
      if (japanese(t)) {
        t.setSpeechRate(0.85f)
        _available.value = true
        _voice.value = Voice.READY
        return
      }
    }
    t.shutdown()
    tts = null
    tryNext()
  }

  fun setMuted(value: Boolean) {
    _muted.value = value
    if (value) tts?.stop()
    saveMuted(value)
  }

  /** Sound the app plays by itself (after an answer, on a new kana): quiet while muted. */
  fun speak(text: String) {
    if (!_muted.value) play(text)
  }

  /** A speaker button the learner tapped: plays even while muted. */
  fun play(text: String) {
    if (_available.value) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
  }

  companion object {
    const val GOOGLE_TTS = "com.google.android.tts"

    /** Samsung's engine wants ja_JP; some others only answer to plain ja. */
    private fun japanese(t: TextToSpeech): Boolean = listOf(Locale.JAPAN, Locale.JAPANESE).any { locale ->
      runCatching { t.setLanguage(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE
    }
  }
}
