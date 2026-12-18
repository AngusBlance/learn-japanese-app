package io.github.angusblance.learnjapanese.ui.lesson

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.angusblance.learnjapanese.R
import io.github.angusblance.learnjapanese.app
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.LessonOptions
import io.github.angusblance.learnjapanese.lesson.StagePoints
import io.github.angusblance.learnjapanese.ui.PrimaryButton
import io.github.angusblance.learnjapanese.ui.ScoreBar
import io.github.angusblance.learnjapanese.ui.SecondaryButton
import io.github.angusblance.learnjapanese.ui.asPercent
import io.github.angusblance.learnjapanese.ui.theme.Garden

@Composable
fun LessonScreen(chars: List<String>, options: LessonOptions, onClose: () -> Unit, onRestart: () -> Unit) {
  val app = LocalContext.current.app
  val vm = viewModel { LessonViewModel(app.progress, chars, options, app.speaker.listening, listeningNow = { app.speaker.listening }) }
  val muted by app.speaker.muted.collectAsStateWithLifecycle()

  Column(Modifier.fillMaxSize().background(Garden.Rice).safeDrawingPadding().padding(horizontal = 20.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      IconButton(onClick = onClose) { Icon(painterResource(R.drawable.ic_close), "Close lesson", tint = Garden.MossMuted) }
      ScoreBar(vm.progress, Modifier.weight(1f), height = 8.dp, track = Garden.Sand)
      val counter = vm.stages?.let { "Stage ${minOf(vm.stageIndex + 1, it.size)} / ${it.size}" }
        ?: vm.run?.let { if (vm.current is Exercise.Run) vm.runCounter else "Reading run" }
        ?: "${minOf(vm.index + 1, vm.total)} / ${vm.total}"
      Text(counter, style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted)
      MuteButton(muted) { app.speaker.setMuted(!muted) }
    }
    vm.stage?.takeIf { !vm.finished }?.let { StageHeader(it.title, vm.stagePoints[vm.stageIndex]) }

    if (vm.finished) {
      Summary(vm, onClose, onRestart)
      return@Column
    }

    val exercise = vm.current ?: return@Column
    val answered = vm.feedback != null
    Column(
      Modifier.weight(1f).padding(top = 12.dp).clip(RoundedCornerShape(28.dp)).background(Garden.Card).padding(20.dp),
    ) {
      key(vm.index) {
        when (exercise) {
          is Exercise.Choice -> ChoiceExercise(exercise, answered, app.speaker, vm::record, vm::complete, vm::noteMixUp)
          is Exercise.Pairs -> PairsExercise(exercise, app.speaker, vm::record, vm::complete)
          is Exercise.TypeSequence -> TypeExercise(exercise, answered, app.speaker, vm::record, vm::complete)
          is Exercise.Draw -> DrawExercise(exercise, app.strokes.getValue(exercise.target.char), answered, app.speaker, vm::recordDrawing, vm::complete)
          is Exercise.Run -> ReadingRunExercise(exercise, answered, app.speaker, vm::runToken, vm::record, vm::complete) { p, label ->
            vm.runProgress = p; vm.runCounter = label
          }
        }
      }
    }

    Column(Modifier.padding(vertical = 14.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      AnimatedVisibility(visible = answered) {
        vm.feedback?.let { FeedbackBanner(it) }
      }
      if (answered) PrimaryButton("Continue", vm::next, Modifier.fillMaxWidth())
    }
  }
}

/** Mutes the app's own sound (S-022, no sound on a Samsung tablet). While muted, new questions leave out listening. */
@Composable
fun MuteButton(muted: Boolean, onToggle: () -> Unit) {
  IconButton(onClick = onToggle) {
    Icon(
      painterResource(if (muted) R.drawable.ic_volume_off else R.drawable.ic_volume),
      if (muted) "Sound off, tap to turn on" else "Sound on, tap to mute",
      tint = if (muted) Garden.DarkHojicha else Garden.MossMuted,
    )
  }
}

@Composable
internal fun FeedbackBanner(f: Feedback) {
  Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
      .background(if (f.correct) Garden.MatchaSoft else Garden.HojichaSoft)
      .padding(horizontal = 18.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      (if (f.correct) "Nice! " else "Not quite · ") + f.title,
      style = MaterialTheme.typography.titleMedium,
      color = if (f.correct) Garden.DarkMatcha else Garden.DarkHojicha,
    )
    f.detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Garden.Moss) }
  }
}

@Composable
private fun Summary(vm: LessonViewModel, onClose: () -> Unit, onRestart: () -> Unit) {
  Column(Modifier.fillMaxSize().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Column(
      Modifier.weight(1f).clip(RoundedCornerShape(28.dp)).background(Garden.Card).padding(24.dp)
        .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(if (vm.run != null) "Run done" else if (vm.review) "Review done" else "Session done", style = MaterialTheme.typography.headlineMedium)
      Text(
        if (vm.run != null) "${vm.kanaRight} of ${vm.kanaAnswered} kana right" else "${vm.correctCount} of ${vm.total} right",
        style = MaterialTheme.typography.bodyLarge, color = Garden.MossMuted,
      )
      vm.stages?.let {
        Text("All ${it.size} stages cleared", style = MaterialTheme.typography.titleSmall, color = Garden.DarkMatcha)
      }
      // Runs and Auto lessons can use every kana you've started: list only the ones asked.
      vm.pool.filter { !vm.auto || it.char in vm.asked }.forEach { kana ->
        val before = vm.before[kana.char] ?: 0f
        val now = vm.overallNow(kana.char)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
          Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Garden.Rice), contentAlignment = Alignment.Center) {
            Text(kana.char, style = MaterialTheme.typography.titleLarge)
          }
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row {
              Text(kana.romaji, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
              Text("${before.asPercent()} → ${now.asPercent()}", style = MaterialTheme.typography.bodySmall,
                color = if (now >= before) Garden.DarkMatcha else Garden.DarkHojicha)
            }
            ScoreBar(now, Modifier.fillMaxWidth(), height = 6.dp)
          }
        }
      }
    }
    Row(Modifier.padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      SecondaryButton("Done", onClose, Modifier.weight(1f))
      PrimaryButton("Keep going", onRestart, Modifier.weight(1f))
    }
  }
}

@Composable
private fun StageHeader(title: String, points: Int) {
  Column(Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(verticalAlignment = Alignment.Bottom) {
      Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
      Text(
        "$points / ${StagePoints.TARGET} pts · +${StagePoints.RIGHT} right, −${StagePoints.WRONG} wrong",
        style = MaterialTheme.typography.labelSmall,
        color = Garden.MossMuted,
      )
    }
    ScoreBar(points / StagePoints.TARGET.toFloat(), Modifier.fillMaxWidth(), height = 6.dp, color = Garden.Hojicha)
  }
}
