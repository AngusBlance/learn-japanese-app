package io.github.angusblance.learnjapanese.ui.kana

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.angusblance.learnjapanese.app
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.Speaker
import io.github.angusblance.learnjapanese.lesson.CharItem
import io.github.angusblance.learnjapanese.lesson.KanjiLesson
import io.github.angusblance.learnjapanese.ui.PrimaryButton
import io.github.angusblance.learnjapanese.ui.ScoreBar
import io.github.angusblance.learnjapanese.ui.SecondaryButton
import io.github.angusblance.learnjapanese.ui.asPercent
import io.github.angusblance.learnjapanese.ui.lesson.MuteButton
import io.github.angusblance.learnjapanese.ui.theme.Garden

/**
 * The radicals or kanji section of the leftmost tab (S-033 Round 2): a grid of characters with their
 * general meaning and % known, Auto practice, and Choose (S-037), with the same settings line as
 * kana. Studied by meaning and by writing; tap a cell to hear its reading. Words and real context
 * are on the Words tab.
 */
@Composable
fun CharacterScreen(section: CharSection, onSectionChange: (CharSection) -> Unit, onPractise: (CharSection, List<String>) -> Unit) {
  val app = LocalContext.current.app
  val items = if (section == CharSection.KANJI) CharItem.kanji else CharItem.radicals
  val progress by app.progress.progress.collectAsStateWithLifecycle()
  val muted by app.speaker.muted.collectAsStateWithLifecycle()
  val voice by app.speaker.voice.collectAsStateWithLifecycle()
  val known = items.map { KanjiLesson.known(progress[it.key] ?: KanaProgress(), it) }.average().toFloat()

  /** What this section calls its characters, on the buttons and in the sheet. */
  val noun = if (section == CharSection.KANJI) "kanji" else "radicals"
  var selecting by rememberSaveable { mutableStateOf(false) }
  var selected by rememberSaveable { mutableStateOf(listOf<String>()) }
  var editingSettings by rememberSaveable { mutableStateOf(false) }
  var length by remember { mutableIntStateOf(app.sessionLength) }
  var stages by remember { mutableStateOf(app.charStagesMode) }
  var types by remember { mutableStateOf(app.charTypes) }
  val stopSelecting = { selecting = false; selected = emptyList() }

  Column(Modifier.fillMaxSize()) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(section.englishName, style = MaterialTheme.typography.headlineLarge, maxLines = 1)
        SectionPicker(section, onSectionChange)
        Spacer(Modifier.weight(1f))
        Text("${known.asPercent()} known", style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted, maxLines = 1)
        if (voice == Speaker.Voice.READY) MuteButton(muted) { app.speaker.setMuted(!muted) }
      }
      Text(
        if (selecting) "Tap the ones to study"
        else if (section == CharSection.KANJI) "Know what each kanji means, and write it. Tap one to hear its reading; words are on the Words tab."
        else "The foundational kanji that build the others — learn what each one means, and write it, first.",
        style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted,
      )
      Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (selecting) {
          SecondaryButton("Cancel", stopSelecting, Modifier.weight(1f).fillMaxHeight())
          PrimaryButton(
            if (selected.isEmpty()) "Pick $noun" else "Study ${selected.size}",
            { onPractise(section, items.map { it.char }.filter { it in selected }); stopSelecting() },
            Modifier.weight(1f).fillMaxHeight(), enabled = selected.isNotEmpty(),
          )
        } else {
          PrimaryButton("Auto practice", { onPractise(section, emptyList()) }, Modifier.weight(1f).fillMaxHeight())
          SecondaryButton("Choose $noun", { selecting = true }, Modifier.weight(1f).fillMaxHeight())
        }
      }
      if (!selecting) SettingsLine(describeCharSettings(stages, length, types)) { editingSettings = true }
    }

    Column(
      Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items.chunked(4).forEach { rowItems ->
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          rowItems.forEach { item ->
            Box(Modifier.weight(1f).fillMaxHeight()) {
              CharCell(item, progress[item.key] ?: KanaProgress(), isSelected = item.char in selected, selecting = selecting) {
                if (!selecting) app.speaker.play(item.reading)
                else selected = if (item.char in selected) selected - item.char else selected + item.char
              }
            }
          }
          repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
        }
      }
      Text(
        "Learn Japanese ${app.versionName}",
        style = MaterialTheme.typography.labelSmall, color = Garden.MossMuted,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp), textAlign = TextAlign.Center,
      )
    }
  }

  if (editingSettings) {
    CharSettingsSheet(
      noun = noun,
      stages = stages, onStagesChange = { stages = it; app.charStagesMode = it },
      length = length, onLengthChange = { length = it; app.sessionLength = it },
      types = types, onTypesChange = { types = it; app.charTypes = it },
      onDismiss = { editingSettings = false },
    )
  }
}

@Composable
private fun CharCell(item: CharItem, progress: KanaProgress, isSelected: Boolean, selecting: Boolean, onClick: () -> Unit) {
  val shape = RoundedCornerShape(14.dp)
  Column(
    Modifier.fillMaxWidth().fillMaxHeight().heightIn(min = 92.dp).clip(shape)
      .background(if (isSelected) Garden.MatchaSoft else Garden.Card)
      .border(2.dp, if (isSelected) Garden.Matcha else Color.Transparent, shape)
      .clickable(role = if (selecting) Role.Checkbox else Role.Button, onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Spacer(Modifier.weight(1f))
    Text(item.char, fontSize = 32.sp, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyLarge, lineHeight = 36.sp)
    Text(item.meaning, style = MaterialTheme.typography.labelMedium, color = Garden.DarkMatcha, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    Spacer(Modifier.weight(1f))
    ScoreBar(KanjiLesson.known(progress, item), Modifier.fillMaxWidth().padding(top = 4.dp), height = 6.dp, track = Garden.Sand)
  }
}
