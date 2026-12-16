package io.github.angusblance.learnjapanese.ui.kana

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import io.github.angusblance.learnjapanese.lesson.Stage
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

/** Pick which kinds of question lessons use, e.g. only writing. At least one stays picked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionTypesSheet(types: Set<Stage>, onChange: (Set<Stage>) -> Unit, onDismiss: () -> Unit) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = Garden.Rice,
  ) {
    Column(
      Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text("Practise", style = MaterialTheme.typography.headlineSmall)
      Text(
        "Pick the kinds of question your lessons use. Types a lesson can't do (like drawing きゃ) are skipped.",
        style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted,
      )
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        Chip("Everything", types == Stage.entries.toSet()) { onChange(Stage.entries.toSet()) }
        QuestionGroup.entries.forEach { g -> Chip("${g.title} only", types == g.types) { onChange(g.types) } }
      }
      QuestionGroup.entries.forEach { g ->
        Text(g.title, style = MaterialTheme.typography.titleSmall, color = Garden.Moss, modifier = Modifier.padding(top = 8.dp))
        g.types.forEach { t ->
          val on = t in types
          Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
              .clickable(role = Role.Checkbox, enabled = !on || types.size > 1) { onChange(if (on) types - t else types + t) },
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(
              checked = on, onCheckedChange = null, enabled = !on || types.size > 1,
              colors = CheckboxDefaults.colors(checkedColor = Garden.Moss, checkmarkColor = Garden.Rice),
            )
            Text(t.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 4.dp))
          }
        }
      }
      PrimaryButton("Done", onDismiss, Modifier.fillMaxWidth().padding(top = 12.dp))
    }
  }
}

@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
  Box(
    Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(if (on) Garden.Moss else Garden.Card)
      .clickable(role = Role.RadioButton, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) Garden.Rice else Garden.Moss, modifier = Modifier.padding(horizontal = 14.dp))
  }
}
