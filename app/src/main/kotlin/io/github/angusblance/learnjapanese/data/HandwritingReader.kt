package io.github.angusblance.learnjapanese.data

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import com.google.mlkit.vision.digitalink.recognition.RecognitionContext
import com.google.mlkit.vision.digitalink.recognition.WritingArea
import kotlin.coroutines.resume
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reads handwritten Japanese with Google ML Kit Digital Ink Recognition, on the device.
 * The Japanese model (~20 MB) downloads once, in the background, from [prepare]; until it's
 * there [read] returns null and drawings are judged by [io.github.angusblance.learnjapanese.lesson.StrokeMatcher] alone.
 */
class HandwritingReader {
  private val model = DigitalInkRecognitionModel.builder(DigitalInkRecognitionModelIdentifier.fromLanguageTag("ja")!!).build()
  private var recognizer: DigitalInkRecognizer? = null
  private val _ready = MutableStateFlow(false)
  val ready: StateFlow<Boolean> = _ready.asStateFlow()

  fun prepare() {
    if (recognizer != null) return
    RemoteModelManager.getInstance().download(model, DownloadConditions.Builder().build())
      .addOnSuccessListener {
        recognizer = DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(model).build())
        _ready.value = true
      }
  }

  /**
   * Best guesses for the drawing, most likely first (any characters, sometimes several),
   * or null if the model isn't ready or reading fails.
   */
  suspend fun read(strokes: List<Stroke>, times: List<List<Long>>, width: Float, height: Float): List<String>? {
    val r = recognizer ?: return null
    if (strokes.isEmpty()) return emptyList()
    val ink = Ink.builder()
    strokes.forEachIndexed { i, s ->
      val stroke = Ink.Stroke.builder()
      s.forEachIndexed { j, p ->
        val t = times.getOrNull(i)?.getOrNull(j)
        stroke.addPoint(if (t != null && t > 0) Ink.Point.create(p.x, p.y, t) else Ink.Point.create(p.x, p.y))
      }
      ink.addStroke(stroke.build())
    }
    val context = RecognitionContext.builder().setPreContext("").setWritingArea(WritingArea(width, height)).build()
    return withTimeoutOrNull(3000) {
      suspendCancellableCoroutine { cont ->
        r.recognize(ink.build(), context)
          .addOnSuccessListener { res -> cont.resume(res.candidates.map { it.text }) }
          .addOnFailureListener { cont.resume(null) }
      }
    }
  }
}
