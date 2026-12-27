package io.github.angusblance.learnjapanese.ui.kana

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.angusblance.learnjapanese.lesson.CharType
import io.github.angusblance.learnjapanese.lesson.RunLength
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.lesson.Stage
import io.github.angusblance.learnjapanese.lesson.StagePoints
import io.github.angusblance.learnjapanese.ui.PrimaryButton
import io.github.angusblance.learnjapanese.ui.theme.Garden

/** The question types grouped the way the picker shows them (S-020). */
enum class QuestionGroup(val title: String, val types: Set<Stage>) {
  READING("Reading", setOf(Stage.KANA_TO_ROMAJI, Stage.ROMAJI_TO_KANA, Stage.PAIRS)),
  TYPING("Typing", setOf(Stage.TYPE, Stage.WORDS, Stage.LONG_RUN)),
  LISTENING("Listening", setOf(Stage.LISTEN)),
  WRITING("Writing", setOf(Stage.TRACE, Stage.DRAW)),
}

/** "Everything", "Writing only", "Reading + Writing" or "4 types": what the Kana screen shows. */
fun describeTypes(types: Set<Stage>): String {
  if (types == Stage.entries.toSet()) return "Everything"
  val whole = QuestionGroup.entries.filter { types.containsAll(it.types) }
  return when {
    whole.isNotEmpty() && whole.flatMap { it.types }.toSet() == types ->
      if (whole.size == 1) "${whole[0].title} only" else whole.joinToString(" + ") { it.title }
    types.size == 1 -> types.first().title
    else -> "${types.size} types"
  }
}

/** [describeTypes] for kanji and radicals lessons (S-037). */
fun describeCharTypes(types: Set<CharType>): String = when {
  types == CharType.ALL -> "Everything"
  else -> CHAR_GROUPS.firstOrNull { it.second == types }?.let { "${it.first} only" }
    ?: if (types.size == 1) types.first().title else "${types.size} types"
}

/** The kanji question types, grouped for the picker. */
private val CHAR_GROUPS: List<Pair<String, Set<CharType>>> = listOf(
  "Reading" to setOf(CharType.MEANING, CharType.RECALL),
  "Writing" to setOf(CharType.TRACE, CharType.DRAW),
)

/** "Mixed · Everything · 20 questions", for kanji and radicals. */
fun describeCharSettings(stages: Boolean, length: Int, types: Set<CharType>): String =
  if (stages) "Stages · ${describeCharTypes(types)}" else "Mixed · ${describeCharTypes(types)} · $length questions"

/** How lessons run: saved as the app's stagesMode / readingRun settings. */
enum class LessonStyle(val title: String) { MIXED("Mixed"), STAGES("Stages"), RUN("Reading run") }

/** "Mixed · Everything · 20 questions": the one line the Kana screen shows for the settings (S-023). */
fun describeSettings(style: LessonStyle, length: Int, types: Set<Stage>, run: RunLength = RunLength.DEFAULT): String = when (style) {
  LessonStyle.STAGES -> "Stages · ${describeTypes(types)}"
  LessonStyle.RUN -> "Reading run · ${run.label}"
  LessonStyle.MIXED -> "Mixed · ${describeTypes(types)} · $length questions"
}

/**
 * Every lesson setting in one sheet (S-023): style, length and which kinds of question to use
 * (S-020; at least one type stays picked). Each change is applied and saved straight away.
 * App-wide settings (voice, sound, backup) are on the Profile tab's Settings page (S-032).
 */
@Composable
fun LessonSettingsSheet(
  style: LessonStyle,
  onStyleChange: (LessonStyle) -> Unit,
  runLength: RunLength,
  onRunLengthChange: (RunLength) -> Unit,
  length: Int,
  onLengthChange: (Int) -> Unit,
  types: Set<Stage>,
  onTypesChange: (Set<Stage>) -> Unit,
  onDismiss: () -> Unit,
) {
  SettingsSheet("kana", LessonStyle.entries, style, onStyleChange, onDismiss) {
    if (style == LessonStyle.RUN) {
      Heading("Length")
      Chips { RunLength.CHOICES.forEach { r -> Chip(r.label, r == runLength) { onRunLengthChange(r) } } }
    } else {
      QuestionSettings(
        style, length, onLengthChange, types, onTypesChange, Stage.entries.toSet(),
        QuestionGroup.entries.map { it.title to it.types }, { it.title },
        "The kinds of question to use. Ones a lesson can't do (like drawing きゃ) are skipped.",
      )
    }
  }
}

/** The same sheet for kanji and radicals (S-037): no reading runs, typing or listening. */
@Composable
fun CharSettingsSheet(
  noun: String,
  stages: Boolean,
  onStagesChange: (Boolean) -> Unit,
  length: Int,
  onLengthChange: (Int) -> Unit,
  types: Set<CharType>,
  onTypesChange: (Set<CharType>) -> Unit,
  onDismiss: () -> Unit,
) {
  val style = if (stages) LessonStyle.STAGES else LessonStyle.MIXED
  SettingsSheet(noun, listOf(LessonStyle.MIXED, LessonStyle.STAGES), style, { onStagesChange(it == LessonStyle.STAGES) }, onDismiss) {
    QuestionSettings(
      style, length, onLengthChange, types, onTypesChange, CharType.ALL, CHAR_GROUPS, { it.title },
      "The kinds of question to use. With both kinds of writing, you trace a kanji until you know it, then draw it from memory.",
    )
  }
}

/** What both sheets share: the intro, the style and Done. [noun] is what's studied ("kana"). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
  noun: String,
  styles: List<LessonStyle>,
  style: LessonStyle,
  onStyleChange: (LessonStyle) -> Unit,
  onDismiss: () -> Unit,
  content: @Composable () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = Garden.Rice,
  ) {
    Column(
      Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text("Customise lessons", style = MaterialTheme.typography.headlineSmall)
      Text(
        "How your lessons run. Auto practice picks the $noun you know least; Choose $noun lets you pick them.",
        style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted,
      )

      Heading("Style")
      Chips { styles.forEach { s -> Chip(s.title, s == style) { onStyleChange(s) } } }
      Text(
        when (style) {
          LessonStyle.STAGES -> "One stage per question type: +${StagePoints.RIGHT} right, −${StagePoints.WRONG} wrong, ${StagePoints.TARGET} to clear. Ends when all are cleared."
          LessonStyle.RUN -> "Kana after kana to read and type, with no stops: the ones you know least come up most, with a few real words."
          LessonStyle.MIXED -> "Question types mixed together, for a set number of questions."
        },
        style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted,
      )

      content()

      PrimaryButton("Done", onDismiss, Modifier.fillMaxWidth().padding(top = 12.dp))
    }
  }
}

/** Length (Mixed only) and the question types ([all] of them, in [groups]), for Mixed and Stages. */
@Composable
private fun <T> QuestionSettings(
  style: LessonStyle,
  length: Int,
  onLengthChange: (Int) -> Unit,
  types: Set<T>,
  onTypesChange: (Set<T>) -> Unit,
  all: Set<T>,
  groups: List<Pair<String, Set<T>>>,
  title: (T) -> String,
  note: String,
) {
  if (style == LessonStyle.MIXED) {
    Heading("Questions")
    Chips { SessionBuilder.LENGTHS.forEach { n -> Chip("$n", n == length) { onLengthChange(n) } } }
  }

  Heading("Practise")
  Text(
    note,
    style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted,
  )
  Chips {
    Chip("Everything", types == all) { onTypesChange(all) }
    groups.forEach { (name, group) -> Chip("$name only", types == group) { onTypesChange(group) } }
  }
  groups.forEach { (name, group) ->
    Text(name, style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted, modifier = Modifier.padding(top = 4.dp))
    Chips {
      group.forEach { t ->
        val on = t in types
        Chip(if (on) "✓ ${title(t)}" else title(t), on, enabled = !on || types.size > 1, role = Role.Checkbox) {
          onTypesChange(if (on) types - t else types + t)
        }
      }
    }
  }
}

@Composable
private fun Heading(text: String) {
  Text(text, style = MaterialTheme.typography.titleSmall, color = Garden.Moss, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun Chips(content: @Composable () -> Unit) {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

@Composable
private fun Chip(label: String, on: Boolean, enabled: Boolean = true, role: Role = Role.RadioButton, onClick: () -> Unit) {
  Box(
    Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(18.dp)).background(if (on) Garden.Moss else Garden.Card)
      .clickable(enabled = enabled, role = role, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      label, style = MaterialTheme.typography.labelLarge, color = if (on) Garden.Rice else Garden.Moss,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
    )
  }
}
