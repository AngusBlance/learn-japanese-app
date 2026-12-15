package io.github.angusblance.learnjapanese.data

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Japanese text-to-speech. [available] is false if the phone has no Japanese voice installed. */
class Speaker(context: Context) : TextToSpeech.OnInitListener {
  private val _available = MutableStateFlow(false)
  val available: StateFlow<Boolean> = _available.asStateFlow()

  private val tts = TextToSpeech(context.applicationContext, this)

  override fun onInit(status: Int) {
    if (status != TextToSpeech.SUCCESS) return
    val result = tts.setLanguage(Locale.JAPANESE)
    _available.value = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
    tts.setSpeechRate(0.85f)
  }

  fun speak(text: String) {
    if (_available.value) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
  }
}
