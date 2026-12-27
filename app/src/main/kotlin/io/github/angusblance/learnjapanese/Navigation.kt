package io.github.angusblance.learnjapanese

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.angusblance.learnjapanese.lesson.CharType
import io.github.angusblance.learnjapanese.lesson.LessonOptions
import io.github.angusblance.learnjapanese.ui.HomeScreen
import io.github.angusblance.learnjapanese.ui.kana.CharSection
import io.github.angusblance.learnjapanese.ui.kana.KanjiLessonScreen
import io.github.angusblance.learnjapanese.ui.lesson.LessonScreen
import io.github.angusblance.learnjapanese.ui.theory.TheoryQuizScreen
import io.github.angusblance.learnjapanese.ui.theory.TheoryReadScreen
import io.github.angusblance.learnjapanese.ui.words.PhraseLessonScreen
import io.github.angusblance.learnjapanese.ui.words.SectionReadScreen
import kotlinx.serialization.Serializable

@Serializable data object Home : NavKey

/**
 * A study session. Empty [chars] means automatic mode (the app picks your weakest kana).
 * [session] keeps each run distinct so "Keep going" gets a fresh ViewModel.
 */
@Serializable data class Lesson(val chars: List<String>, val options: LessonOptions, val session: Long = System.nanoTime()) : NavKey

/** A Words section's Read page (S-007). */
@Serializable data class WordReading(val sectionId: String) : NavKey

/** A Words practice lesson for one section (S-007), or with [review] the Words review of every section (S-010). */
@Serializable data class WordLesson(val sectionId: String, val length: Int, val session: Long = System.nanoTime(), val review: Boolean = false) : NavKey

/**
 * A radicals or kanji practice lesson (S-033): studied in isolation on the leftmost tab. Empty
 * [chars] is Auto; else the ones the learner chose. [types] and [stages] come from Customise (S-037).
 */
@Serializable data class CharLesson(
  val radicals: Boolean,
  val length: Int,
  val session: Long = System.nanoTime(),
  val chars: List<String> = emptyList(),
  val types: Set<CharType> = CharType.ALL,
  val stages: Boolean = false,
) : NavKey

/** A theory lesson's page (S-016). */
@Serializable data class TheoryReading(val lessonId: String) : NavKey

/** A theory lesson's "Check yourself" quiz (S-016). */
@Serializable data class TheoryCheck(val lessonId: String, val session: Long = System.nanoTime()) : NavKey

@Composable
fun MainNavigation() {
  val app = androidx.compose.ui.platform.LocalContext.current.app
  val backStack = rememberNavBackStack(Home)
  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
    entryProvider = entryProvider {
      entry<Home> {
        HomeScreen(
          onStartLesson = { chars, options -> backStack.add(Lesson(chars, options)) },
          onReadWords = { backStack.add(WordReading(it)) },
          onPractiseWords = { backStack.add(WordLesson(it, app.sessionLength)) },
          onReviewWords = { backStack.add(WordLesson("", app.sessionLength, review = true)) },
          onOpenTheory = { backStack.add(TheoryReading(it)) },
          onPractiseChars = { section, chars ->
            backStack.add(CharLesson(section == CharSection.RADICALS, app.sessionLength, chars = chars, types = app.charTypes, stages = app.charStagesMode))
          },
        )
      }
      entry<CharLesson> { key ->
        KanjiLessonScreen(
          radicals = key.radicals, length = key.length, chars = key.chars, types = key.types, stages = key.stages,
          onClose = { backStack.removeLastOrNull() },
          onRestart = { backStack.removeLastOrNull(); backStack.add(key.copy(session = System.nanoTime())) },
        )
      }
      entry<WordReading> { key ->
        SectionReadScreen(key.sectionId, onClose = { backStack.removeLastOrNull() }, onPractise = {
          backStack.removeLastOrNull(); backStack.add(WordLesson(key.sectionId, app.sessionLength))
        })
      }
      entry<TheoryReading> { key ->
        TheoryReadScreen(key.lessonId, onClose = { backStack.removeLastOrNull() }, onQuiz = { backStack.add(TheoryCheck(key.lessonId)) })
      }
      entry<TheoryCheck> { key ->
        TheoryQuizScreen(key.lessonId, onClose = { backStack.removeLastOrNull() }, onNextLesson = { next ->
          backStack.removeLastOrNull(); backStack.removeLastOrNull(); backStack.add(TheoryReading(next))
        })
      }
      entry<WordLesson> { key ->
        PhraseLessonScreen(
          key.sectionId, key.length,
          onClose = { backStack.removeLastOrNull() },
          onRestart = { backStack.removeLastOrNull(); backStack.add(WordLesson(key.sectionId, key.length, review = key.review)) },
          review = key.review,
        )
      }
      entry<Lesson> { key ->
        LessonScreen(
          chars = key.chars,
          options = key.options,
          onClose = { backStack.removeLastOrNull() },
          onRestart = { backStack.removeLastOrNull(); backStack.add(Lesson(key.chars, key.options)) },
        )
      }
    },
  )
}
