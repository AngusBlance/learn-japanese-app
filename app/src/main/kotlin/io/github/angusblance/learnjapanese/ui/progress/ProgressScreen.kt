package io.github.angusblance.learnjapanese.ui.progress

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.angusblance.learnjapanese.Tuning
import io.github.angusblance.learnjapanese.app
import io.github.angusblance.learnjapanese.data.Counts
import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.KanaScript
import io.github.angusblance.learnjapanese.data.ProgressBackup
import io.github.angusblance.learnjapanese.data.ProgressSummary
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.lesson.LessonOptions
import io.github.angusblance.learnjapanese.ui.PrimaryButton
import io.github.angusblance.learnjapanese.ui.ScoreBar
import io.github.angusblance.learnjapanese.ui.SecondaryButton
import io.github.angusblance.learnjapanese.ui.asPercent
import io.github.angusblance.learnjapanese.ui.theme.Garden
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Progress tab (S-009): streak and the last week, kana known per script, skill strengths, the
 * weakest kana to work on, Words; then "Back up progress" / "Restore progress" (S-017): one JSON
 * file with every kana's progress, the day log and the lesson settings, saved wherever the learner picks.
 * The sums are in [ProgressSummary].
 */
@Composable
fun ProgressScreen(onRestored: () -> Unit, onStartLesson: (List<String>, LessonOptions) -> Unit = { _, _ -> }) {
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

  val progress by app.progress.progress.collectAsStateWithLifecycle()
  val days by app.progress.days.collectAsStateWithLifecycle()
  var scriptId by rememberSaveable { mutableStateOf(app.script) }
  val script = Scripts[scriptId]

  Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Text("Progress", style = MaterialTheme.typography.headlineLarge)
    StreakCard(progress, days)
    KanaCard(progress)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Scripts.shown.forEach { s ->
        val on = s.id == scriptId
        Text(
          s.nativeTitle,
          style = MaterialTheme.typography.titleMedium,
          color = if (on) Garden.Moss else Garden.MossMuted,
          modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) Garden.MatchaSoft else Garden.Card)
            .clickable(onClickLabel = "Show ${s.id.name.lowercase()}") { scriptId = s.id }
            .heightIn(min = 40.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
    }
    SkillsCard(script, progress)
    WeakestCard(script, progress, onStartLesson)
    WordsCard(progress)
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
      Text("Updating the app never needs a backup: open the new APK and tap Update.", style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted)
    }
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
          scriptId = app.script
          onRestored()
        }) { Text("Restore") }
      },
      dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } },
      containerColor = Garden.Rice,
    )
  }
}

private val KnownColor = Garden.Matcha
private val LearningColor = Garden.Hojicha

@Composable
private fun Card(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  Column(
    modifier.fillMaxWidth().background(Garden.Card, RoundedCornerShape(24.dp)).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    content()
  }
}

@Composable
private fun StreakCard(progress: Map<String, KanaProgress>, days: Map<Long, Int>) {
  // Re-read on resume, so a tab left open past midnight moves on to the new day.
  var today by remember { mutableLongStateOf(ProgressSummary.dayOf(System.currentTimeMillis())) }
  LifecycleResumeEffect(Unit) {
    today = ProgressSummary.dayOf(System.currentTimeMillis())
    onPauseOrDispose { }
  }
  val active = ProgressSummary.activeDays(progress, days)
  val streak = ProgressSummary.streak(active, today)
  val best = ProgressSummary.bestStreak(active)
  Card("Streak") {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("$streak", style = MaterialTheme.typography.displayMedium, color = if (streak > 0) Garden.Matcha else Garden.Sand)
      Column(Modifier.padding(bottom = 10.dp)) {
        Text(if (streak == 1) "day in a row" else "days in a row", style = MaterialTheme.typography.titleMedium)
        Text("Best: $best ${if (best == 1) "day" else "days"}", style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted)
      }
    }
    val weekday = remember { SimpleDateFormat("EEEEE", Locale.UK).apply { timeZone = TimeZone.getTimeZone("UTC") } }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      (today - 6..today).forEach { d ->
        val on = d in active
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Box(
            Modifier.size(32.dp).clip(CircleShape)
              .background(if (on) Garden.Matcha else Garden.Track)
              .then(if (d == today) Modifier.border(2.dp, Garden.Moss, CircleShape) else Modifier)
              .semantics { contentDescription = "${weekday.format(Date(d * ProgressSummary.DAY_MS))}: ${if (on) "practised" else "not practised"}" },
          )
          Text(weekday.format(Date(d * ProgressSummary.DAY_MS)), style = MaterialTheme.typography.labelSmall, color = Garden.MossMuted)
        }
      }
    }
    val answers = days[today] ?: 0
    Text(
      when {
        today in active && answers > 0 -> "$answers ${if (answers == 1) "answer" else "answers"} today. Nice work."
        today in active -> "Practised today."
        streak > 0 -> "Practise today to keep your streak going."
        else -> "Do a lesson to start a streak."
      },
      style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted,
    )
  }
}

@Composable
private fun CountsBar(c: Counts) {
  Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Garden.Track)) {
    if (c.known > 0) Box(Modifier.weight(c.known.toFloat()).fillMaxHeight().background(KnownColor))
    if (c.learning > 0) Box(Modifier.weight(c.learning.toFloat()).fillMaxHeight().background(LearningColor))
    if (c.new > 0) Box(Modifier.weight(c.new.toFloat()).fillMaxHeight())
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend(c: Counts) {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    listOf(Triple(c.known, "known", KnownColor), Triple(c.learning, "learning", LearningColor), Triple(c.new, "new", Garden.Track))
      .forEach { (n, label, color) ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Box(Modifier.size(10.dp).clip(CircleShape).background(color))
          Text("$n $label", style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted)
        }
      }
  }
}

@Composable
private fun KanaCard(progress: Map<String, KanaProgress>) {
  Card("Kana") {
    Scripts.shown.forEach { s ->
      val c = ProgressSummary.kana(s, progress)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(s.nativeTitle, style = MaterialTheme.typography.titleMedium, color = Garden.Matcha, modifier = Modifier.weight(1f))
          Text("${c.averageKnown.asPercent()} known", style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted)
        }
        CountsBar(c)
        Legend(c)
      }
    }
    Text(
      "Known means ${Tuning.KNOWN.asPercent()} or more across a kana's skills.",
      style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted,
    )
  }
}

@Composable
private fun SkillsCard(script: KanaScript, progress: Map<String, KanaProgress>) {
  val strengths = ProgressSummary.skillStrengths(script, progress)
  Card("Skills") {
    if (strengths.values.all { it == null }) {
      Text("Start some ${script.nativeTitle} to see how each skill is going.", style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted)
      return@Card
    }
    Text("Average over the kana you've started.", style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted)
    Skill.entries.forEach { skill ->
      val v = strengths.getValue(skill)
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text(skill.label, style = MaterialTheme.typography.titleSmall)
            Text(skill.description, style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted)
          }
          Text(v?.asPercent() ?: "-", style = MaterialTheme.typography.labelLarge, color = Garden.Moss)
        }
        ScoreBar(v ?: 0f, Modifier.fillMaxWidth(), height = 6.dp)
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeakestCard(script: KanaScript, progress: Map<String, KanaProgress>, onStartLesson: (List<String>, LessonOptions) -> Unit) {
  val app = LocalContext.current.app
  val weak = ProgressSummary.weakest(script, progress, listening = app.speaker.listening)
  Card("Work on these") {
    if (weak.isEmpty()) {
      val started = ProgressSummary.kana(script, progress).let { it.known + it.learning }
      Text(
        if (started == 0) "Nothing yet: start ${script.nativeTitle} on the Kana tab." else "Every ${script.nativeTitle} you've started is known. Lovely.",
        style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted,
      )
      return@Card
    }
    // A Choose-kana lesson with the saved lesson settings (a reading run becomes Mixed), like "Practice あ" on the kana sheet.
    val options = LessonOptions(app.sessionLength, app.stagesMode && !app.readingRun, script.id, app.lessonTypes)
    fun canPractise(k: Kana) = !options.drawingOnly || k.drawable
    Text("Tap one to practise it, or practise them all.", style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      weak.forEach { w ->
        Column(
          Modifier.widthIn(min = 72.dp).clip(RoundedCornerShape(16.dp)).background(Garden.Rice)
            .clickable(enabled = canPractise(w.kana), onClickLabel = "Practise ${w.kana.char}") { onStartLesson(listOf(w.kana.char), options) }
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(w.kana.char, style = MaterialTheme.typography.headlineMedium, color = Garden.Moss)
          Text(w.known.asPercent(), style = MaterialTheme.typography.labelMedium, color = Garden.Hojicha)
          Text(w.weakestSkill.label, style = MaterialTheme.typography.labelSmall, color = Garden.MossMuted)
        }
      }
    }
    val chars = weak.map { it.kana }.filter(::canPractise).map { it.char }
    if (chars.isNotEmpty()) {
      PrimaryButton("Practise these", onClick = { onStartLesson(chars, options) }, Modifier.fillMaxWidth())
    }
  }
}

@Composable
private fun WordsCard(progress: Map<String, KanaProgress>) {
  Card("Words") {
    ProgressSummary.words(progress).forEach { (section, c) ->
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("${section.number}. ${section.title}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
          Text("${c.averageKnown.asPercent()} known", style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted)
        }
        CountsBar(c)
        Legend(c)
      }
    }
  }
}
