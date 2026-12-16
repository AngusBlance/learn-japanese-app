package io.github.angusblance.learnjapanese.ui.kana

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.angusblance.learnjapanese.app
import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.KanaRow
import io.github.angusblance.learnjapanese.data.KanaGroup
import io.github.angusblance.learnjapanese.data.KanaScript
import io.github.angusblance.learnjapanese.data.ScriptId
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.lesson.LessonOptions
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.lesson.StagePoints
import io.github.angusblance.learnjapanese.ui.PrimaryButton
import io.github.angusblance.learnjapanese.ui.ScoreBar
import io.github.angusblance.learnjapanese.ui.SecondaryButton
import io.github.angusblance.learnjapanese.ui.asPercent
import io.github.angusblance.learnjapanese.ui.theme.Garden

/** The grid and lesson buttons for one kana [script]. */
@Composable
fun KanaScreen(script: KanaScript, onScriptChange: (ScriptId) -> Unit, onStartLesson: (List<String>, LessonOptions) -> Unit) {
  val app = LocalContext.current.app
  var length by rememberSaveable { mutableStateOf(app.sessionLength) }
  var stagesMode by rememberSaveable { mutableStateOf(app.stagesMode) }
  var types by remember { mutableStateOf(app.lessonTypes) }
  var pickingTypes by rememberSaveable { mutableStateOf(false) }
  val options = LessonOptions(length, stagesMode, script.id, types)
  val progress by app.progress.progress.collectAsStateWithLifecycle()
  var selecting by rememberSaveable { mutableStateOf(false) }
  var selected by rememberSaveable { mutableStateOf(listOf<String>()) }
  var detail by rememberSaveable { mutableStateOf<String?>(null) }
  val known = script.items.map { (progress[it.char] ?: KanaProgress()).overallFor(it) }.average().toFloat()

  fun toggle(chars: List<String>) {
    val allIn = chars.all { it in selected }
    selected = if (allIn) selected - chars.toSet() else (selected + chars).distinct()
  }

  Column(Modifier.fillMaxSize()) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Kana", style = MaterialTheme.typography.headlineLarge)
        Scripts.shown.forEach { s ->
          Text(
            s.nativeTitle,
            style = MaterialTheme.typography.titleLarge,
            color = if (s == script) Garden.Matcha else Garden.Sand,
            modifier = Modifier.padding(bottom = 4.dp).clip(RoundedCornerShape(8.dp))
              .clickable(role = Role.Tab, onClickLabel = "Show ${s.nativeTitle}") { if (s != script) onScriptChange(s.id) },
          )
        }
        Spacer(Modifier.weight(1f))
        Text("${known.asPercent()} known", style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted, modifier = Modifier.padding(bottom = 6.dp))
      }
      if (selecting) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          SecondaryButton("Cancel", { selecting = false; selected = emptyList() }, Modifier.weight(1f))
          // Writing-only lessons need something drawable: きゃ-style combinations aren't drawn.
          val nothingToDraw = options.drawingOnly && selected.isNotEmpty() && selected.none { script[it].drawable }
          PrimaryButton(
            when {
              selected.isEmpty() -> "Pick kana"
              nothingToDraw -> "Can't draw these"
              else -> "Study ${selected.size}"
            },
            { onStartLesson(script.items.map { it.char }.filter { it in selected }, options); selecting = false; selected = emptyList() },
            Modifier.weight(1f),
            enabled = selected.isNotEmpty() && !nothingToDraw,
          )
        }
        Text("Tap kana, or a row letter to take the whole row", style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted)
      } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PrimaryButton("Auto practice", { onStartLesson(emptyList(), options) }, Modifier.weight(1f))
          SecondaryButton("Choose kana", { selecting = true }, Modifier.weight(1f))
        }
        Text("Auto works on what you know least. Tap any kana for its stats.", style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted)
      }
      Pills("Style", listOf("Mixed", "Stages"), if (stagesMode) "Stages" else "Mixed") {
        stagesMode = it == "Stages"; app.stagesMode = stagesMode
      }
      Pills("Practise", listOf("${describeTypes(types)}  ▾"), if (options.custom) "${describeTypes(types)}  ▾" else "") { pickingTypes = true }
      if (stagesMode) {
        Text(
          "Every question type is a stage: +${StagePoints.RIGHT} right, −${StagePoints.WRONG} wrong, ${StagePoints.TARGET} to clear. Ends when all are cleared.",
          style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted,
        )
      } else {
        Pills("Questions", SessionBuilder.LENGTHS.map { "$it" }, "$length") { length = it.toInt(); app.sessionLength = length }
      }
    }

    Column(
      Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 8.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      KanaGroup.entries.forEach { set ->
        if (set != KanaGroup.BASIC) {
          Text(set.title, style = MaterialTheme.typography.titleSmall, color = Garden.Moss, modifier = Modifier.padding(start = 12.dp, top = 14.dp))
        }
        script.grid(set).forEach { (row, cells) ->
          val rowChars = cells.filterNotNull().map { it.char }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            RowLabel(row, active = selecting, allSelected = rowChars.all { it in selected }) { toggle(rowChars) }
            cells.forEach { kana ->
              Box(Modifier.weight(1f)) {
                if (kana != null) {
                  KanaCell(kana, progress[kana.char] ?: KanaProgress(), isSelected = kana.char in selected, selecting = selecting) {
                    if (selecting) toggle(listOf(kana.char)) else detail = kana.char
                  }
                }
              }
            }
          }
        }
      }
      // S-017: so it's always clear which build is installed.
      Text(
        "Learn Japanese ${app.versionName}",
        style = MaterialTheme.typography.labelSmall, color = Garden.MossMuted,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp), textAlign = TextAlign.Center,
      )
    }
  }

  if (pickingTypes) {
    QuestionTypesSheet(types, onChange = { types = it; app.lessonTypes = it }, onDismiss = { pickingTypes = false })
  }

  detail?.let { char ->
    KanaDetailSheet(
      kana = script[char],
      progress = progress[char] ?: KanaProgress(),
      strokes = app.strokes[char],
      speaker = app.speaker,
      onDismiss = { detail = null },
      onPractice = { detail = null; onStartLesson(listOf(char), options) },
    )
  }
}

@Composable
private fun RowLabel(row: KanaRow, active: Boolean, allSelected: Boolean, onClick: () -> Unit) {
  val bg = when {
    active && allSelected -> Garden.Matcha
    active -> Garden.Sand
    else -> Color.Transparent
  }
  Box(
    Modifier.width(34.dp).height(44.dp).clip(RoundedCornerShape(12.dp)).background(bg)
      .clickable(enabled = active, role = Role.Checkbox, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      row.label,
      style = MaterialTheme.typography.labelMedium,
      color = if (active && allSelected) Color.White else Garden.MossMuted,
    )
  }
}

@Composable
private fun KanaCell(kana: Kana, progress: KanaProgress, isSelected: Boolean, selecting: Boolean, onClick: () -> Unit) {
  val shape = RoundedCornerShape(14.dp)
  // A Box, not a Column: the bar is pinned to the bottom so it always gets its full height. In a
  // Column it came last and was squeezed to a hairline when the text filled the tile (S-015).
  Box(
    Modifier.fillMaxWidth().aspectRatio(if (kana.group == KanaGroup.COMBO) 1.6f else 0.95f).clip(shape)
      .background(if (isSelected) Garden.MatchaSoft else Garden.Card)
      .border(2.dp, if (isSelected) Garden.Matcha else Color.Transparent, shape)
      .clickable(role = if (selecting) Role.Checkbox else Role.Button, onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 6.dp),
  ) {
    Column(
      Modifier.align(Alignment.Center).padding(bottom = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(kana.char, fontSize = 24.sp, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyLarge, lineHeight = 28.sp)
      Text(kana.romaji, style = MaterialTheme.typography.labelSmall, color = Garden.MossMuted)
    }
    ScoreBar(progress.overallFor(kana), Modifier.fillMaxWidth().align(Alignment.BottomCenter), height = 6.dp, track = Garden.Sand)
  }
}

@Composable
private fun Pills(label: String, choices: List<String>, selected: String, onSelect: (String) -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(label, style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted, modifier = Modifier.weight(1f))
    choices.forEach { n ->
      val on = n == selected
      Box(
        Modifier.height(36.dp).widthIn(min = 48.dp).padding(0.dp).clip(RoundedCornerShape(18.dp))
          .background(if (on) Garden.Moss else Garden.Card)
          .clickable(role = Role.RadioButton) { onSelect(n) },
        contentAlignment = Alignment.Center,
      ) {
        Text(n, style = MaterialTheme.typography.labelLarge, color = if (on) Garden.Rice else Garden.Moss, modifier = Modifier.padding(horizontal = 14.dp))
      }
    }
  }
}
