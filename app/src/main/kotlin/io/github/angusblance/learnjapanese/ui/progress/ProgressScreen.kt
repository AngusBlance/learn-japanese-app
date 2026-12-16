package io.github.angusblance.learnjapanese.ui.progress

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.angusblance.learnjapanese.app
import io.github.angusblance.learnjapanese.data.ProgressBackup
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
 * The Progress tab. For now it holds "Back up progress" / "Restore progress" (S-017): one JSON
 * file with every kana's progress and the lesson settings, saved wherever the learner picks.
 */
@Composable
fun ProgressScreen(onRestored: () -> Unit) {
  val context = LocalContext.current
  val app = context.app
  val scope = rememberCoroutineScope()
  var status by remember { mutableStateOf<String?>(null) }
  var pending by remember { mutableStateOf<ProgressBackup?>(null) }

  val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
    if (uri == null) return@rememberLauncherForActivityResult
    val backup = ProgressBackup(kana = app.progress.progress.value, settings = app.settingsSnapshot())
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

  Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Text("Progress", style = MaterialTheme.typography.headlineMedium)
    Column(
      Modifier.fillMaxWidth().background(Garden.Card, RoundedCornerShape(24.dp)).padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Back up your progress", style = MaterialTheme.typography.titleMedium)
      Text(
        "Save your progress and lesson settings to a file, in Downloads or Google Drive. " +
          "If you ever reinstall the app or change phones, restore it from that file.",
        style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted,
      )
      PrimaryButton("Back up progress", onClick = { save.launch("learn-japanese-progress-${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())}.json") }, Modifier.fillMaxWidth())
      SecondaryButton("Restore from a file", onClick = { open.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth())
      status?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Garden.Matcha) }
    }
    Text(
      "Updating the app never needs a backup: open the new APK and tap Update. Streaks and your garden are coming soon.",
      style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted,
    )
  }

  pending?.let { backup ->
    AlertDialog(
      onDismissRequest = { pending = null },
      title = { Text("Restore this backup?") },
      text = { Text("It has progress for ${backup.kana.size} kana. It replaces the progress on this phone.") },
      confirmButton = {
        TextButton(onClick = {
          app.progress.replaceAll(backup.kana)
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
