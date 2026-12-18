package io.github.angusblance.learnjapanese.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.angusblance.learnjapanese.R
import io.github.angusblance.learnjapanese.app
import io.github.angusblance.learnjapanese.data.ProgressBackup
import io.github.angusblance.learnjapanese.data.Speaker
import io.github.angusblance.learnjapanese.data.VoiceChoice
import io.github.angusblance.learnjapanese.ui.PrimaryButton
import io.github.angusblance.learnjapanese.ui.SecondaryButton
import io.github.angusblance.learnjapanese.ui.theme.Garden
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Settings, opened from the Profile tab (S-032): the voice (S-030, moved here from the Customise
 * sheet), sound (the same mute as the speaker button on the Kana header and lesson bar, S-022) and
 * Back up / Restore progress (S-017). Lesson settings (style, length, question types) stay in the
 * Customise sheet on the Kana tab.
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, onRestored: () -> Unit) {
  Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 8.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), "Back to profile", tint = Garden.Moss) }
      Text("Settings", style = MaterialTheme.typography.headlineLarge)
    }
    Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      VoiceCard()
      SoundCard()
      BackupCard(onRestored)
    }
  }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
  Column(
    Modifier.fillMaxWidth().background(Garden.Card, RoundedCornerShape(24.dp)).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    content()
  }
}

/** Whose voice says the kana and words. Picking one says a sample unless sound is off; the speaker button always does. */
@Composable
private fun VoiceCard() {
  val speaker = LocalContext.current.app.speaker
  val choice by speaker.choice.collectAsStateWithLifecycle()
  SettingsCard("Voice") {
    Text(
      "Who says the kana and words. Tap the speaker to hear each one.",
      style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted,
    )
    VoicePicker(
      choice,
      onPick = { v -> speaker.setVoice(v); if (!speaker.muted.value) speaker.playSample(v) },
      onSample = speaker::playSample,
    )
  }
}

/** The voices to pick from (S-030), one card each with a speaker button for its sample. */
@Composable
fun VoicePicker(choice: VoiceChoice, onPick: (VoiceChoice) -> Unit, onSample: (VoiceChoice) -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    VoiceChoice.entries.forEach { v -> VoiceRow(v, v == choice, onPick = { onPick(v) }, onSample = { onSample(v) }) }
  }
}

/** One voice to pick (the whole card is the radio button) and a speaker button that plays its sample. */
@Composable
private fun VoiceRow(voice: VoiceChoice, on: Boolean, onPick: () -> Unit, onSample: () -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Column(
      Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).background(if (on) Garden.Moss else Garden.Rice)
        .clickable(role = Role.RadioButton, onClick = onPick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
      Text("${voice.label} · ${voice.speaker}", style = MaterialTheme.typography.labelLarge, color = if (on) Garden.Rice else Garden.Moss)
      Text(voice.about, style = MaterialTheme.typography.bodySmall, color = if (on) Garden.Rice else Garden.MossMuted)
    }
    IconButton(onClick = onSample) {
      Icon(painterResource(R.drawable.ic_volume), "Hear the ${voice.label} voice", tint = Garden.Moss)
    }
  }
}

/** Sound on or off: the same setting as the speaker button on the Kana header and lesson bar, so they always agree. */
@Composable
private fun SoundCard() {
  val speaker = LocalContext.current.app.speaker
  val muted by speaker.muted.collectAsStateWithLifecycle()
  val voice by speaker.voice.collectAsStateWithLifecycle()
  SettingsCard("Sound") {
    Row(
      Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .toggleable(value = !muted, role = Role.Switch, onValueChange = { on -> speaker.setMuted(!on) }),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Sound", style = MaterialTheme.typography.titleSmall)
        Text(
          if (muted) "Off: the app stays quiet and lessons leave out listening questions."
          else "On: kana and words are said after each answer, and lessons ask listening questions.",
          style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted,
        )
      }
      Switch(
        checked = !muted, onCheckedChange = null,
        colors = SwitchDefaults.colors(checkedTrackColor = Garden.Matcha, uncheckedTrackColor = Garden.Track, uncheckedBorderColor = Garden.Sand),
      )
    }
    Text(
      if (voice == Speaker.Voice.MISSING) "No Japanese voice on this device, so there's no sound or listening questions."
      else "Same as the speaker button on the Kana screen and in lessons. Speaker buttons you tap still play while it's off.",
      style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted,
    )
  }
}

/**
 * "Back up progress" / "Restore progress" (S-017): one JSON file with every kana's progress, the
 * day log and the settings, saved wherever the learner picks.
 */
@Composable
private fun BackupCard(onRestored: () -> Unit) {
  val context = LocalContext.current
  val app = context.app
  val scope = rememberCoroutineScope()
  var status by remember { mutableStateOf<String?>(null) }
  var pending by remember { mutableStateOf<ProgressBackup?>(null) }

  val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
    if (uri == null) return@rememberLauncherForActivityResult
    val backup = ProgressBackup(kana = app.progress.progress.value, settings = app.settingsSnapshot(), days = app.progress.days.value)
    scope.launch {
      status = runCatching {
        withContext(Dispatchers.IO) {
          context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(ProgressBackup.encode(backup).toByteArray()) }
        }
      }.fold({ "Saved ${backup.kana.size} kana." }, { "Couldn't save the file." })
    }
  }
  val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri == null) return@rememberLauncherForActivityResult
    scope.launch {
      val text = runCatching {
        withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
      }.getOrNull()
      val backup = text?.let(ProgressBackup::decode)
      if (backup == null) status = "That file isn't a Learn Japanese progress backup." else pending = backup
    }
  }

  SettingsCard("Back up your progress") {
    Text(
      "Save your progress and settings to a file, in Downloads or Google Drive. " +
        "If you ever reinstall the app or change phones, restore it from that file.",
      style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted,
    )
    PrimaryButton("Back up progress", onClick = { save.launch("learn-japanese-progress-${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())}.json") }, Modifier.fillMaxWidth())
    SecondaryButton("Restore from a file", onClick = { open.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth())
    status?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Garden.Matcha) }
    Text("Updating the app never needs a backup: open the new APK and tap Update.", style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted)
  }

  pending?.let { backup ->
    AlertDialog(
      onDismissRequest = { pending = null },
      title = { Text("Restore this backup?") },
      text = { Text("It has progress for ${backup.kana.size} kana. It replaces the progress on this phone.") },
      confirmButton = {
        TextButton(onClick = {
          app.progress.replaceAll(backup.kana, backup.days)
          app.restoreSettings(backup.settings)
          pending = null
          status = "Restored ${backup.kana.size} kana."
          onRestored()
        }) { Text("Restore") }
      },
      dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } },
      containerColor = Garden.Rice,
    )
  }
}
