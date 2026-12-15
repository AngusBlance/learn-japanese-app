package io.github.angusblance.learnjapanese

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.angusblance.learnjapanese.ui.HomeScreen
import io.github.angusblance.learnjapanese.ui.lesson.LessonScreen
import kotlinx.serialization.Serializable

@Serializable data object Home : NavKey

/**
 * A study session. Empty [chars] means automatic mode (the app picks your weakest kana).
 * [session] keeps each run distinct so "Keep going" gets a fresh ViewModel.
 */
@Serializable data class Lesson(val chars: List<String>, val length: Int, val session: Long = System.nanoTime()) : NavKey

@Composable
fun MainNavigation() {
  val backStack = rememberNavBackStack(Home)
  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
    entryProvider = entryProvider {
      entry<Home> { HomeScreen(onStartLesson = { chars, length -> backStack.add(Lesson(chars, length)) }) }
      entry<Lesson> { key ->
        LessonScreen(
          chars = key.chars,
          length = key.length,
          onClose = { backStack.removeLastOrNull() },
          onRestart = { backStack.removeLastOrNull(); backStack.add(Lesson(key.chars, key.length)) },
        )
      }
    },
  )
}
