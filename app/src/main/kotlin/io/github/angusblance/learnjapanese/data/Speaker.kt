package io.github.angusblance.learnjapanese.data

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.speech.tts.TextToSpeech
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The app's Japanese voice (S-022, no sound on a Samsung tablet).
 *
 * First choice is a recorded clip bundled with the app ([VoiceClips]) in the learner's chosen voice
 * ([VoiceChoice], S-030; [setVoice]): every kana and word has one in every voice, so they sound the
 * same on every device. Anything without a clip (book phrases, for now) goes to
 * the phone's text-to-speech: the first engine with a Japanese voice, Google's if it's installed,
 * then the phone's default (Samsung's on Galaxy phones), then any other.
 *
 * [available] is true when there are clips or an engine with Japanese; [voice] is [Voice.MISSING]
 * only when there's neither (the Kana screen then offers the voice settings).
 *
 * [speak] is for sound the app plays by itself and stays quiet while [muted]; [play] is for a
 * speaker button the learner tapped, which plays even when muted. [playSample] says a short sample
 * in any voice, for choosing one.
 *
 * To see which clip plays: `adb shell setprop log.tag.Speaker D`, then `adb logcat -s Speaker`.
 */
class Speaker(
  context: Context,
  mutedAtStart: Boolean = false,
  private val saveMuted: (Boolean) -> Unit = {},
  voiceAtStart: VoiceChoice = VoiceChoice.DEFAULT,
  private val saveVoice: (VoiceChoice) -> Unit = {},
) {
  enum class Voice { STARTING, READY, MISSING }

  private val app = context.applicationContext
  private val main = Handler(Looper.getMainLooper())

  private val _voice = MutableStateFlow(Voice.STARTING)
  val voice: StateFlow<Voice> = _voice.asStateFlow()
  private val _available = MutableStateFlow(false)
  val available: StateFlow<Boolean> = _available.asStateFlow()
  private val _muted = MutableStateFlow(mutedAtStart)
  val muted: StateFlow<Boolean> = _muted.asStateFlow()
  private val _choice = MutableStateFlow(voiceAtStart)
  /** Whose voice the clips are in. */
  val choice: StateFlow<VoiceChoice> = _choice.asStateFlow()
  /** Each voice's index, read from the assets the first time it's needed. */
  private val loaded = mutableMapOf<VoiceChoice, VoiceClips>()

  /** Whether lessons should ask listening questions: there's a voice and sound isn't muted. */
  val listening: Boolean get() = _available.value && !_muted.value

  private var tts: TextToSpeech? = null
  private var ttsReady = false
  private var player: MediaPlayer? = null
  /** Engines still to try; null means "the phone's default engine". */
  private val queue = ArrayDeque<String?>()
  private val tried = mutableSetOf<String?>()

  init {
    if (clipsFor(voiceAtStart).size > 0) { _available.value = true; _voice.value = Voice.READY }
    startEngine()
  }

  private fun startEngine() {
    tts?.shutdown(); tts = null
    queue.clear(); tried.clear()
    queue += GOOGLE_TTS
    queue += null
    tryNext()
  }

  /** Looks for a Japanese voice again, e.g. after the learner installed one in the settings. */
  fun retry() {
    if (_voice.value == Voice.READY) return
    _voice.value = Voice.STARTING
    startEngine()
  }

  private fun tryNext() {
    if (queue.isEmpty()) { if (!_available.value) _voice.value = Voice.MISSING; return }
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
        ttsReady = true
        _available.value = true
        _voice.value = Voice.READY
        return
      }
    }
    t.shutdown()
    tts = null
    tryNext()
  }

  /** Switches every clip to [choice]'s voice and saves it. */
  fun setVoice(choice: VoiceChoice) {
    if (choice == _choice.value) return
    stopAll()
    _choice.value = choice
    saveVoice(choice)
  }

  /** Says the sample after picking a voice: the app's own sound, so quiet while [muted]. */
  fun speakSample(choice: VoiceChoice) {
    if (!_muted.value) playSample(choice)
  }

  /** Says [VoiceChoice.SAMPLE] in [choice]'s voice: a tapped speaker button, so it plays even while muted. */
  fun playSample(choice: VoiceChoice) {
    stopAll()
    clipsFor(choice).pathFor(VoiceChoice.SAMPLE)?.let(::playClip)
  }

  private fun clipsFor(choice: VoiceChoice): VoiceClips = loaded.getOrPut(choice) { loadClips(app, choice) }

  fun setMuted(value: Boolean) {
    _muted.value = value
    if (value) stopAll()
    saveMuted(value)
  }

  /** Sound the app plays by itself (after an answer, on a new kana): quiet while muted. */
  fun speak(text: String) {
    if (!_muted.value) play(text)
  }

  /** A speaker button the learner tapped: plays even while muted. */
  fun play(text: String) {
    stopAll()
    val clip = clipsFor(_choice.value).pathFor(text)
    if (clip != null && playClip(clip)) return
    if (ttsReady) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
  }

  private fun playClip(path: String): Boolean = runCatching {
    app.assets.openFd(path).use { fd ->
      val p = MediaPlayer()
      p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
      p.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
      p.setOnCompletionListener { done -> done.release(); if (player === done) player = null }
      p.prepare()
      p.start()
      player = p
    }
    if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "clip $path")
    true
  }.getOrDefault(false)

  private fun stopAll() {
    player?.let { runCatching { it.stop() }; it.release() }
    player = null
    tts?.stop()
  }

  companion object {
    const val GOOGLE_TTS = "com.google.android.tts"
    private const val TAG = "Speaker"

    private fun loadClips(context: Context, choice: VoiceChoice): VoiceClips = runCatching {
      VoiceClips.parse(context.assets.open(choice.index).bufferedReader().use { it.readText() }, choice.dir)
    }.getOrDefault(VoiceClips.EMPTY)

    /** Samsung's engine wants ja_JP; some others only answer to plain ja. */
    private fun japanese(t: TextToSpeech): Boolean = listOf(Locale.JAPAN, Locale.JAPANESE).any { locale ->
      runCatching { t.setLanguage(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE
    }
  }
}
