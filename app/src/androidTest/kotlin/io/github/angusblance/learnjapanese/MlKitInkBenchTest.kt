package io.github.angusblance.learnjapanese

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import com.google.mlkit.vision.digitalink.recognition.RecognitionContext
import com.google.mlkit.vision.digitalink.recognition.WritingArea
import java.io.File
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Handwriting bench: runs Google ML Kit Digital Ink Recognition (Japanese) over the dummy
 * handwriting. Push the dataset first, then pull the results:
 *
 *   ./gradlew installDebug installDebugAndroidTest
 *   adb push tools/handwriting_bench/data/dataset.json /sdcard/Android/data/io.github.angusblance.learnjapanese/files/
 *   adb shell am instrument -w -e class io.github.angusblance.learnjapanese.MlKitInkBenchTest \
 *     io.github.angusblance.learnjapanese.test/androidx.test.runner.AndroidJUnitRunner
 *   adb pull /sdcard/Android/data/io.github.angusblance.learnjapanese/files/mlkit.json app/build/handwriting-bench/
 *
 * (Not connectedDebugAndroidTest: it uninstalls the app afterwards, deleting the pushed dataset.)
 * ML Kit is a debugImplementation dependency so it can register itself in the debug app.
 *
 * Skipped when no dataset has been pushed. Needs internet once to download the ~20 MB model.
 */
@RunWith(AndroidJUnit4::class)
class MlKitInkBenchTest {
  @Test fun markDataset() {
    val dir = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)!!
    val inputs = dir.listFiles { f -> f.name == "dataset.json" || f.name.startsWith("holdout_") || f.name.startsWith("voiced_") || f.name.startsWith("katakana_") }.orEmpty()
    assumeTrue("no dataset pushed", inputs.isNotEmpty())

    val model = DigitalInkRecognitionModel.builder(DigitalInkRecognitionModelIdentifier.fromLanguageTag("ja")!!).build()
    Tasks.await(RemoteModelManager.getInstance().download(model, DownloadConditions.Builder().build()), 5, TimeUnit.MINUTES)
    val recognizer = DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(model).build())

    val scale = 4f // 109-unit canvas -> 436 px, about the size of the app's drawing area
    val context = RecognitionContext.builder().setPreContext("").setWritingArea(WritingArea(109 * scale, 109 * scale)).build()
    for (input in inputs) {
    val samples = JSONObject(input.readText()).getJSONArray("samples")
    val out = JSONArray()
    for (i in 0 until samples.length()) {
      val s = samples.getJSONObject(i)
      val ink = Ink.builder()
      var t = 0L
      val strokes = s.getJSONArray("strokes")
      for (k in 0 until strokes.length()) {
        val stroke = Ink.Stroke.builder()
        val pts = strokes.getJSONArray(k)
        for (j in 0 until pts.length()) {
          val p = pts.getJSONArray(j)
          stroke.addPoint(Ink.Point.create(p.getDouble(0).toFloat() * scale, p.getDouble(1).toFloat() * scale, t))
          t += 12 // ~80 Hz touch sampling
        }
        ink.addStroke(stroke.build())
        t += 250 // pen lifted between strokes
      }
      val started = System.nanoTime()
      val result = Tasks.await(recognizer.recognize(ink.build(), context), 30, TimeUnit.SECONDS)
      val ms = (System.nanoTime() - started) / 1e6
      out.put(JSONObject().apply {
        put("id", s.getString("id"))
        put("candidates", JSONArray(result.candidates.map { it.text }))
        put("scores", JSONArray(result.candidates.map { it.score ?: JSONObject.NULL }))
        put("ms", ms)
      })
    }
    File(dir, if (input.name == "dataset.json") "mlkit.json" else "mlkit.${input.nameWithoutExtension}.json").writeText(out.toString())
    }
    recognizer.close()
  }
}
