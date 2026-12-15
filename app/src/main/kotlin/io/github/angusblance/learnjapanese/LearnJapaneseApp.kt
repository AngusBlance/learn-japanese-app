package io.github.angusblance.learnjapanese

import android.app.Application
import android.content.Context
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Speaker
import java.io.File

class LearnJapaneseApp : Application() {
  val progress: ProgressRepository by lazy { ProgressRepository(File(filesDir, "kana-progress.json")) }
  val speaker: Speaker by lazy { Speaker(this) }
}

val Context.app: LearnJapaneseApp get() = applicationContext as LearnJapaneseApp
