package io.github.angusblance.learnjapanese.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.angusblance.learnjapanese.lesson.LessonOptions
import io.github.angusblance.learnjapanese.ui.progress.ProgressScreen

/**
 * The Profile tab (S-032): the learner's progress ([ProgressScreen], S-009), with a "Settings"
 * button at the top that opens [SettingsScreen] (voice, sound, back up / restore). Back returns
 * to the progress. [onRestored] runs after a backup is restored, so the Kana tab can pick up its script.
 */
@Composable
fun ProfileScreen(onRestored: () -> Unit, onStartLesson: (List<String>, LessonOptions) -> Unit) {
  var settings by rememberSaveable { mutableStateOf(false) }
  BackHandler(enabled = settings) { settings = false }
  if (settings) {
    SettingsScreen(onBack = { settings = false }, onRestored = onRestored)
  } else {
    ProgressScreen(onOpenSettings = { settings = true }, onStartLesson = onStartLesson)
  }
}
