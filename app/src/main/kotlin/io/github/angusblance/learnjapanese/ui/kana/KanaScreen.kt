package io.github.angusblance.learnjapanese.ui.kana

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.angusblance.learnjapanese.data.Speaker
import io.github.angusblance.learnjapanese.ui.lesson.MuteButton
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import io.github.angusblance.learnjapanese.lesson.Review
import io.github.angusblance.learnjapanese.ui.ReviewRow
import io.github.angusblance.learnjapanese.ui.rememberResumedNow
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
  var style by rememberSaveable {
    mutableStateOf(if (app.readingRun) LessonStyle.RUN else if (app.stagesMode) LessonStyle.STAGES else LessonStyle.MIXED)
  }
  var runLength by remember { mutableStateOf(app.runLength) }
  var types by remember { mutableStateOf(app.lessonTypes) }
  var editingSettings by rememberSaveable { mutableStateOf(false) }
  val options = LessonOptions(length, style == LessonStyle.STAGES, script.id, types, run = runLength.takeIf { style == LessonStyle.RUN })
  val progress by app.progress.progress.collectAsStateWithLifecycle()
  var selecting by rememberSaveable { mutableStateOf(false) }
  var selected by rememberSaveable { mutableStateOf(listOf<String>()) }
  var detail by rememberSaveable { mutableStateOf<String?>(null) }
  val known = script.items.map { (progress[it.char] ?: KanaProgress()).overallFor(it) }.average().toFloat()
  val muted by app.speaker.muted.collectAsStateWithLifecycle()
  val voice by app.speaker.voice.collectAsStateWithLifecycle()
  val voiceChoice by app.speaker.choice.collectAsStateWithLifecycle()
  // Back from the voice settings: look for a Japanese voice again.
  LifecycleResumeEffect(Unit) {
    if (app.speaker.voice.value == Speaker.Voice.MISSING) app.speaker.retry()
    onPauseOrDispose { }
  }

  fun toggle(chars: List<String>) {
    val allIn = chars.all { it in selected }
    selected = if (allIn) selected - chars.toSet() else (selected + chars).distinct()
  }

  Column(Modifier.fillMaxSize()) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Kana", style = MaterialTheme.typography.headlineLarge)
        ScriptPicker(script, onScriptChange)
        Spacer(Modifier.weight(1f))
        Text("${known.asPercent()} known", style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted, maxLines = 1)
        if (voice == Speaker.Voice.READY) MuteButton(muted) { app.speaker.setMuted(!muted) }
      }
      if (voice == Speaker.Voice.MISSING) NoVoiceNote()
      if (!selecting) KanaReview(script, progress) { onStartLesson(emptyList(), LessonOptions(length, false, script.id, review = true)) }
      Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (selecting) {
          SecondaryButton("Cancel", { selecting = false; selected = emptyList() }, Modifier.weight(1f).fillMaxHeight())
          // Writing-only lessons need something drawable: きゃ-style combinations aren't drawn.
          val nothingToDraw = options.drawingOnly && selected.isNotEmpty() && selected.none { script[it].drawable }
          PrimaryButton(
            when {
              selected.isEmpty() -> "Pick kana"
              nothingToDraw -> "Can't draw these"
              else -> "Study ${selected.size}"
            },
            { onStartLesson(script.items.map { it.char }.filter { it in selected }, options); selecting = false; selected = emptyList() },
            Modifier.weight(1f).fillMaxHeight(),
            enabled = selected.isNotEmpty() && !nothingToDraw,
          )
        } else {
          PrimaryButton("Auto practice", { onStartLesson(emptyList(), options) }, Modifier.weight(1f).fillMaxHeight())
          SecondaryButton("Choose kana", { selecting = true }, Modifier.weight(1f).fillMaxHeight())
        }
      }
      if (selecting) {
        Text("Tap kana, or a row letter to take the whole row", style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted)
      } else {
        // S-023: one line instead of a row of buttons per setting; they all live in the sheet.
        SettingsLine(describeSettings(style, length, types, runLength)) { editingSettings = true }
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
          Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            RowLabel(row, active = selecting, allSelected = rowChars.all { it in selected }) { toggle(rowChars) }
            cells.forEach { kana ->
              Box(Modifier.weight(1f).fillMaxHeight()) {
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

  if (editingSettings) {
    LessonSettingsSheet(
      style = style,
      onStyleChange = { style = it; app.stagesMode = it == LessonStyle.STAGES; app.readingRun = it == LessonStyle.RUN },
      runLength = runLength, onRunLengthChange = { runLength = it; app.runLength = it },
      length = length, onLengthChange = { length = it; app.sessionLength = it },
      types = types, onTypesChange = { types = it; app.lessonTypes = it },
      voice = voiceChoice, onVoiceChange = { app.speaker.setVoice(it); app.speaker.speakSample(it) }, onSample = app.speaker::playSample,
      onDismiss = { editingSettings = false },
    )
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
  // The tile grows with its text, so a bigger font or display size on the phone can't push the
  // romaji under the bar (S-022). Its row gives every tile the height of the tallest one.
  Column(
    Modifier.fillMaxWidth().fillMaxHeight().heightIn(min = 68.dp).clip(shape)
      .background(if (isSelected) Garden.MatchaSoft else Garden.Card)
      .border(2.dp, if (isSelected) Garden.Matcha else Color.Transparent, shape)
      .clickable(role = if (selecting) Role.Checkbox else Role.Button, onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Spacer(Modifier.weight(1f))
    Text(kana.char, fontSize = 24.sp, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyLarge, lineHeight = 28.sp)
    Text(kana.romaji, style = MaterialTheme.typography.labelSmall, color = Garden.MossMuted)
    Spacer(Modifier.weight(1f))
    ScoreBar(progress.overallFor(kana), Modifier.fillMaxWidth().padding(top = 4.dp), height = 6.dp, track = Garden.Sand)
  }
}

@Composable
private fun SettingsLine(summary: String, onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(Garden.Card)
      .clickable(onClickLabel = "Customise lessons", onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // The current settings, then the action: a label like "Custom lesson" read as if one were switched on.
    Text(summary, style = MaterialTheme.typography.labelLarge, color = Garden.Moss, modifier = Modifier.weight(1f))
    Text("Customise ›", style = MaterialTheme.typography.labelLarge, color = Garden.Matcha, maxLines = 1)
  }
}

/** Which script the grid shows, as a clear button with a menu (S-023: the two coloured words didn't look tappable). */
@Composable
private fun ScriptPicker(script: KanaScript, onScriptChange: (ScriptId) -> Unit) {
  var open by remember { mutableStateOf(false) }
  Box {
    Row(
      Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(Garden.Card)
        .clickable(onClickLabel = "Change script") { open = true }
        .padding(horizontal = 14.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(script.nativeTitle, style = MaterialTheme.typography.titleMedium, color = Garden.Matcha, maxLines = 1)
      Text("▾", style = MaterialTheme.typography.labelLarge, color = Garden.Moss)
    }
    DropdownMenu(open, onDismissRequest = { open = false }, containerColor = Garden.Rice) {
      Scripts.shown.forEach { s ->
        DropdownMenuItem(
          text = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(s.nativeTitle, style = MaterialTheme.typography.titleMedium, color = if (s == script) Garden.Matcha else Garden.Moss)
              Text(s.id.englishName, style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted)
              if (s == script) Text("✓", style = MaterialTheme.typography.labelLarge, color = Garden.Matcha)
            }
          },
          onClick = { open = false; if (s != script) onScriptChange(s.id) },
        )
      }
    }
  }
}

private val ScriptId.englishName get() = name.lowercase().replaceFirstChar { it.uppercase() }

/** No engine on the phone speaks Japanese (S-022, no sound on a Samsung tablet): say so, and open the voice settings. */
@Composable
private fun NoVoiceNote() {
  val context = LocalContext.current
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Garden.HojichaSoft).padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      "No Japanese voice on this device, so there's no sound or listening questions.",
      style = MaterialTheme.typography.bodySmall, color = Garden.Moss, modifier = Modifier.weight(1f),
    )
    Text(
      "Get a voice ›", style = MaterialTheme.typography.labelLarge, color = Garden.DarkHojicha,
      modifier = Modifier.clickable { openVoiceSettings(context) },
    )
  }
}

/** The phone's text-to-speech settings, where an engine and its Japanese voice can be installed. */
private fun openVoiceSettings(context: Context) {
  val tries = listOf(
    Intent("com.android.settings.TTS_SETTINGS"),
    Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA),
    Intent(Settings.ACTION_SETTINGS),
  )
  for (intent in tries) {
    try { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: ActivityNotFoundException) { }
  }
}

/** The daily review line (S-010): this script's cards due today; hidden until a kana is started. */
@Composable
private fun KanaReview(script: KanaScript, progress: Map<String, KanaProgress>, onStart: () -> Unit) {
  if (script.items.all { progress[it.char]?.isNew != false }) return
  val app = LocalContext.current.app
  val now = rememberResumedNow()
  val available by app.speaker.available.collectAsStateWithLifecycle()
  val muted by app.speaker.muted.collectAsStateWithLifecycle()
  val listening = available && !muted
  val due = remember(script, progress, now, listening) {
    Review.kanaCards(script.items, { progress[it] ?: KanaProgress() }, listening, Review.endOfDay(now), now).size
  }
  ReviewRow(due, onStart)
}
