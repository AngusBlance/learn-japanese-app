package io.github.angusblance.learnjapanese.ui.kana

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.angusblance.learnjapanese.R
import io.github.angusblance.learnjapanese.app
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.Speaker
import io.github.angusblance.learnjapanese.data.Stroke
import io.github.angusblance.learnjapanese.lesson.CharExercise
import io.github.angusblance.learnjapanese.lesson.CharItem
import io.github.angusblance.learnjapanese.lesson.CharMode
import io.github.angusblance.learnjapanese.lesson.CharType
import io.github.angusblance.learnjapanese.lesson.DrawingJudge
import io.github.angusblance.learnjapanese.lesson.StrokeMatch
import io.github.angusblance.learnjapanese.lesson.StrokeMatcher
import io.github.angusblance.learnjapanese.ui.ChangeBar
import io.github.angusblance.learnjapanese.ui.ChangeText
import io.github.angusblance.learnjapanese.ui.PrimaryButton
import io.github.angusblance.learnjapanese.ui.ScoreBar
import io.github.angusblance.learnjapanese.ui.SecondaryButton
import io.github.angusblance.learnjapanese.ui.lesson.DrawCard
import io.github.angusblance.learnjapanese.ui.lesson.Feedback
import io.github.angusblance.learnjapanese.ui.lesson.FeedbackBanner
import io.github.angusblance.learnjapanese.ui.lesson.MuteButton
import io.github.angusblance.learnjapanese.ui.lesson.OptionButton
import io.github.angusblance.learnjapanese.ui.lesson.OptionState
import io.github.angusblance.learnjapanese.ui.lesson.PromptHeader
import io.github.angusblance.learnjapanese.ui.lesson.StageHeader
import io.github.angusblance.learnjapanese.ui.theme.Garden

/** A radicals or kanji practice lesson (S-033 Round 2): characters studied by meaning and writing (S-037). */
@Composable
fun KanjiLessonScreen(
  radicals: Boolean,
  length: Int,
  onClose: () -> Unit,
  onRestart: () -> Unit,
  chars: List<String> = emptyList(),
  types: Set<CharType> = CharType.ALL,
  stages: Boolean = false,
) {
  val app = LocalContext.current.app
  val vm = viewModel(key = if (radicals) "radicals" else "kanji") {
    KanjiLessonViewModel(app.progress, radicals, length, chars = chars, types = types, stagesMode = stages)
  }
  val muted by app.speaker.muted.collectAsStateWithLifecycle()
  Column(Modifier.fillMaxSize().background(Garden.Rice).safeDrawingPadding().padding(horizontal = 20.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      IconButton(onClick = onClose) { Icon(painterResource(R.drawable.ic_close), "Close lesson", tint = Garden.MossMuted) }
      ScoreBar(if (vm.finished) 1f else vm.progress, Modifier.weight(1f), height = 8.dp, track = Garden.Sand)
      val at = vm.stages?.let { "Stage ${vm.stageIndex + 1} / ${it.size}" } ?: "${minOf(vm.index + 1, vm.total)} / ${vm.total}"
      Text(at, style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted)
      MuteButton(muted) { app.speaker.setMuted(!muted) }
    }
    vm.stages?.takeIf { !vm.finished }?.let { StageHeader(it[vm.stageIndex].title, vm.stagePoints) }
    if (vm.finished) {
      Summary(vm, onClose, onRestart)
      return@Column
    }
    val ex = vm.current ?: return@Column
    val answered = vm.feedback != null
    Column(Modifier.weight(1f).padding(top = 12.dp).clip(RoundedCornerShape(28.dp)).background(Garden.Card).padding(20.dp)) {
      key(vm.index) {
        when (ex) {
          is CharExercise.Intro -> IntroCard(ex.item, app.speaker)
          is CharExercise.Choice -> ChoiceCard(ex, answered, app.speaker, vm::record, vm::complete)
          is CharExercise.Draw -> KanjiDrawCard(ex, app.strokes.getValue(ex.target.char), answered, app.speaker, vm::recordDrawing, vm::complete)
        }
      }
    }
    Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      AnimatedVisibility(visible = answered) { vm.feedback?.let { FeedbackBanner(it) } }
      if (answered || ex is CharExercise.Intro) PrimaryButton(if (ex is CharExercise.Intro) "Got it" else "Continue", vm::next, Modifier.fillMaxWidth())
    }
  }
}

@Composable
private fun BigChar(text: String) {
  Text(
    text, fontSize = 72.sp, lineHeight = 80.sp, textAlign = TextAlign.Center,
    style = MaterialTheme.typography.bodyLarge, color = Garden.Moss,
    modifier = Modifier.semantics { contentDescription = "character $text" },
  )
}

@Composable
private fun IntroCard(item: CharItem, speaker: Speaker) {
  LaunchedEffect(Unit) { speaker.speak(item.reading) }
  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    PromptHeader("New character!")
    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
      BigChar(item.char)
      Text(item.meaning, style = MaterialTheme.typography.headlineSmall, color = Garden.Moss, textAlign = TextAlign.Center)
      Text(item.reading, style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted)
      PlayButton(item, speaker)
    }
  }
}

@Composable
private fun PlayButton(item: CharItem, speaker: Speaker, big: Boolean = false) {
  FilledTonalIconButton(
    onClick = { speaker.play(item.reading) },
    modifier = Modifier.size(if (big) 96.dp else 56.dp),
    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Garden.MatchaSoft, contentColor = Garden.Moss),
  ) { Icon(painterResource(R.drawable.ic_volume), "Play the reading", Modifier.size(if (big) 44.dp else 28.dp)) }
}

/** Draw a kanji from its meaning (S-037), on the same canvas as kana. */
@Composable
private fun KanjiDrawCard(
  ex: CharExercise.Draw,
  reference: List<Stroke>,
  answered: Boolean,
  speaker: Speaker,
  recordDrawing: (CharItem, Skill, StrokeMatch) -> Unit,
  complete: (Feedback) -> Unit,
) {
  val t = ex.target
  DrawCard(
    reference, ex.ghost, answered, noun = "kanji", answer = "${t.char}  ${t.meaning}", from = "meaning",
    match = { strokes -> StrokeMatcher.match(strokes, reference, kanji = true) },
    judge = { match, read -> DrawingJudge.judgeKanji(match, t.char, read) },
    onJudged = { match -> speaker.speak(t.reading); recordDrawing(t, ex.skill, match) },
    complete = complete,
  ) { hint ->
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Column(Modifier.weight(1f)) {
        Text(t.meaning, style = MaterialTheme.typography.headlineMedium)
        Text(hint, style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted)
      }
      PlayButton(t, speaker)
    }
  }
}

@Composable
private fun ChoiceCard(ex: CharExercise.Choice, answered: Boolean, speaker: Speaker, record: (CharItem, Skill, Boolean) -> Unit, complete: (Feedback) -> Unit) {
  var picked by remember { mutableStateOf<CharItem?>(null) }
  var revealed by remember { mutableStateOf(false) }
  val t = ex.target
  fun title(): String = "${t.char}  ${t.meaning}"
  fun choose(option: CharItem) {
    if (answered) return
    picked = option
    val right = option == t
    record(t, ex.mode.skill, right)
    speaker.speak(t.reading)
    val detail = if (right) t.reading else "${t.meaning} · ${t.reading}\nYou picked: ${if (ex.mode == CharMode.MEANING) option.meaning else option.char}"
    complete(Feedback(right, title(), detail))
  }
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    PromptHeader(
      when (ex.mode) {
        CharMode.MEANING -> "What does it mean?"
        CharMode.RECALL -> "Which character means this?"
      },
      onReveal = if (answered) null else ({
        revealed = true
        record(t, ex.mode.skill, false)
        complete(Feedback(false, title(), "${t.meaning} · ${t.reading}\nShown with the eye, so it counts as a miss"))
      }),
    )
    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
      when (ex.mode) {
        CharMode.MEANING -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
          BigChar(t.char)
          PlayButton(t, speaker)
        }
        CharMode.RECALL -> Text(t.meaning, style = MaterialTheme.typography.displaySmall, color = Garden.Moss, textAlign = TextAlign.Center)
      }
    }
    ex.options.forEach { option ->
      val state = when {
        (answered || revealed) && option == t -> OptionState.RIGHT
        answered && option == picked -> OptionState.WRONG
        else -> OptionState.IDLE
      }
      val byMeaning = ex.mode == CharMode.MEANING
      val label = if (byMeaning) option.meaning else option.char
      OptionButton(label, state, Modifier.fillMaxWidth(), fontSize = if (byMeaning) 20 else 30, height = 64) { choose(option) }
    }
  }
}

@Composable
private fun Summary(vm: KanjiLessonViewModel, onClose: () -> Unit, onRestart: () -> Unit) {
  Column(Modifier.fillMaxSize().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Column(
      Modifier.weight(1f).clip(RoundedCornerShape(28.dp)).background(Garden.Card).padding(24.dp).verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text("Session done", style = MaterialTheme.typography.headlineMedium)
      Text("${vm.correctCount} of ${vm.answeredCount} right", style = MaterialTheme.typography.bodyLarge, color = Garden.MossMuted)
      vm.stages?.let {
        Text("All ${it.size} stages cleared", style = MaterialTheme.typography.titleSmall, color = Garden.DarkMatcha)
      }
      vm.asked.forEach { item ->
        val was = vm.before[item.char] ?: 0f
        val nowKnown = vm.known(item)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${item.char}  ${item.meaning}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            ChangeText(was, nowKnown)
          }
          ChangeBar(was, nowKnown, Modifier.fillMaxWidth())
        }
      }
    }
    Row(Modifier.padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      SecondaryButton("Done", onClose, Modifier.weight(1f))
      PrimaryButton("Keep going", onRestart, Modifier.weight(1f))
    }
  }
}
