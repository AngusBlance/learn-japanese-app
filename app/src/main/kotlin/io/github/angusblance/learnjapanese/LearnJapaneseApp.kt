package io.github.angusblance.learnjapanese

import android.app.Application
import android.content.Context
import io.github.angusblance.learnjapanese.data.HandwritingReader
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.Speaker
import io.github.angusblance.learnjapanese.data.Stroke
import io.github.angusblance.learnjapanese.data.StrokeData
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import java.io.File

class LearnJapaneseApp : Application() {
  val progress: ProgressRepository by lazy { ProgressRepository(File(filesDir, "kana-progress.json")) }
  val speaker: Speaker by lazy { Speaker(this) }
  /** ML Kit handwriting reader for drawing exercises; its model starts downloading at launch. */
  val handwriting: HandwritingReader by lazy { HandwritingReader() }

  override fun onCreate() {
    super.onCreate()
    handwriting.prepare()
  }
  /** How many questions a session has, chosen on the Kana screen. */
  var sessionLength: Int
    get() = getSharedPreferences("settings", MODE_PRIVATE).getInt("sessionLength", SessionBuilder.DEFAULT_LENGTH)
    set(value) = getSharedPreferences("settings", MODE_PRIVATE).edit().putInt("sessionLength", value).apply()

  /** Whether lessons run as Stages (clear every question type) instead of a fixed mix. */
  var stagesMode: Boolean
    get() = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("stagesMode", false)
    set(value) = getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean("stagesMode", value).apply()

  /** Correct strokes for every drawable kana of the scripts the app shows, keyed by character. */
  val strokes: Map<String, List<Stroke>> by lazy {
    Scripts.shown.mapNotNull { it.strokeAsset }.fold(emptyMap()) { all, asset ->
      all + StrokeData.parse(assets.open(asset).bufferedReader().use { it.readText() })
    }
  }
}

val Context.app: LearnJapaneseApp get() = applicationContext as LearnJapaneseApp
