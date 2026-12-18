package io.github.angusblance.learnjapanese.ui.words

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.angusblance.learnjapanese.R
import io.github.angusblance.learnjapanese.app
import io.github.angusblance.learnjapanese.data.Phrase
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.Speaker
import io.github.angusblance.learnjapanese.lesson.PhraseExercise
import io.github.angusblance.learnjapanese.lesson.PhraseMode
import io.github.angusblance.learnjapanese.ui.PrimaryButton
import io.github.angusblance.learnjapanese.ui.ScoreBar
import io.github.angusblance.learnjapanese.ui.SecondaryButton
import io.github.angusblance.learnjapanese.ui.asPercent
import io.github.angusblance.learnjapanese.ui.lesson.Feedback
import io.github.angusblance.learnjapanese.ui.lesson.FeedbackBanner
import io.github.angusblance.learnjapanese.ui.lesson.MuteButton
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.angusblance.learnjapanese.ui.lesson.OptionButton
import io.github.angusblance.learnjapanese.ui.lesson.OptionState
import io.github.angusblance.learnjapanese.ui.lesson.PromptHeader
import io.github.angusblance.learnjapanese.ui.theme.Garden

/** A Words practice lesson (S-007), or with [review] the Words review of every section (S-010). */
@Composable
fun PhraseLessonScreen(sectionId: String, length: Int, onClose: () -> Unit, onRestart: () -> Unit, review: Boolean = false) {
  val app = LocalContext.current.app
  val vm = viewModel { PhraseLessonViewModel(app.progress, sectionId, length, app.speaker.listening, listeningNow = { app.speaker.listening }, review = review) }
  val muted by app.speaker.muted.collectAsStateWithLifecycle()
  Column(Modifier.fillMaxSize().background(Garden.Rice).safeDrawingPadding().padding(horizontal = 20.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      IconButton(onClick = onClose) { Icon(painterResource(R.drawable.ic_close), "Close lesson", tint = Garden.MossMuted) }
      ScoreBar(if (vm.finished) 1f else vm.progress, Modifier.weight(1f), height = 8.dp, track = Garden.Sand)
      Text("${minOf(vm.index + 1, vm.total)} / ${vm.total}", style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted)
      MuteButton(muted) { app.speaker.setMuted(!muted) }
    }
    if (vm.finished) {
      Summary(vm, onClose, onRestart)
      return@Column
    }
    val ex = vm.current ?: return@Column
    val answered = vm.feedback != null
    Column(Modifier.weight(1f).padding(top = 12.dp).clip(RoundedCornerShape(28.dp)).background(Garden.Card).padding(20.dp)) {
      key(vm.index) {
        when (ex) {
          is PhraseExercise.Intro -> IntroCard(ex.phrase, app.speaker)
          is PhraseExercise.Choice -> ChoiceCard(ex, answered, app.speaker, vm::record, vm::complete)
          is PhraseExercise.Type -> TypeCard(ex.target, answered, app.speaker, vm::record, vm::complete)
        }
      }
    }
    Column(Modifier.padding(vertical = 14.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      AnimatedVisibility(visible = answered) { vm.feedback?.let { FeedbackBanner(it) } }
      if (answered || ex is PhraseExercise.Intro) PrimaryButton(if (ex is PhraseExercise.Intro) "Got it" else "Continue", vm::next, Modifier.fillMaxWidth())
    }
  }
}

private fun Phrase.full() = "$kana  $romaji"

@Composable
private fun BigPhrase(text: String) {
  Text(
    text, fontSize = if (text.length <= 8) 40.sp else 30.sp, lineHeight = 46.sp, textAlign = TextAlign.Center,
    style = MaterialTheme.typography.bodyLarge, color = Garden.Moss,
    modifier = Modifier.semantics { contentDescription = "current phrase $text" },
  )
}

@Composable
private fun IntroCard(ph: Phrase, speaker: Speaker) {
  LaunchedEffect(Unit) { speaker.speak(ph.spoken) }
  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    PromptHeader("New phrase!")
    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
      BigPhrase(ph.kana)
      Text(ph.romaji, style = MaterialTheme.typography.titleLarge, color = Garden.DarkMatcha)
      Text(ph.meaning, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
      ph.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted, textAlign = TextAlign.Center) }
      SpeakButton(ph, speaker)
    }
  }
}

@Composable
private fun SpeakButton(ph: Phrase, speaker: Speaker, big: Boolean = false) {
  FilledTonalIconButton(
    onClick = { speaker.play(ph.spoken) },
    modifier = Modifier.size(if (big) 96.dp else 56.dp),
    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Garden.MatchaSoft, contentColor = Garden.Moss),
  ) { Icon(painterResource(R.drawable.ic_volume), "Play the phrase", Modifier.size(if (big) 44.dp else 28.dp)) }
}

@Composable
private fun ChoiceCard(ex: PhraseExercise.Choice, answered: Boolean, speaker: Speaker, record: (Phrase, Skill, Boolean) -> Unit, complete: (Feedback) -> Unit) {
  var picked by remember { mutableStateOf<Phrase?>(null) }
  var revealed by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { if (ex.mode == PhraseMode.LISTEN) speaker.speak(ex.target.spoken) }
  fun choose(option: Phrase) {
    if (answered) return
    picked = option
    val right = option == ex.target
    record(ex.target, ex.mode.skill, right)
    speaker.speak(ex.target.spoken)
    complete(Feedback(right, ex.target.full(), if (right) ex.target.meaning else "${ex.target.meaning}\nYou picked: ${if (ex.mode == PhraseMode.MEANING) option.meaning else option.kana}"))
  }
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    PromptHeader(
      when (ex.mode) {
        PhraseMode.MEANING -> "What does this mean?"
        PhraseMode.PHRASE -> "Which phrase is this?"
        PhraseMode.LISTEN -> "Which phrase did you hear?"
      },
      onReveal = if (answered) null else ({
        revealed = true
        record(ex.target, ex.mode.skill, false)
        complete(Feedback(false, ex.target.full(), "${ex.target.meaning}\nShown with the eye, so it counts as a miss"))
      }),
    )
    Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
      when (ex.mode) {
        PhraseMode.MEANING -> BigPhrase(ex.target.kana)
        PhraseMode.PHRASE -> Text(ex.target.meaning, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        PhraseMode.LISTEN -> SpeakButton(ex.target, speaker, big = true)
      }
    }
    ex.options.forEach { option ->
      val state = when {
        (answered || revealed) && option == ex.target -> OptionState.RIGHT
        answered && option == picked -> OptionState.WRONG
        else -> OptionState.IDLE
      }
      val byMeaning = ex.mode == PhraseMode.MEANING
      OptionButton(if (byMeaning) option.meaning else option.kana, state, Modifier.fillMaxWidth(), fontSize = if (byMeaning) 17 else 22, height = 60) { choose(option) }
    }
  }
}

@Composable
private fun TypeCard(ph: Phrase, answered: Boolean, speaker: Speaker, record: (Phrase, Skill, Boolean) -> Unit, complete: (Feedback) -> Unit) {
  var text by remember { mutableStateOf("") }
  val focus = remember { FocusRequester() }
  LaunchedEffect(Unit) { focus.requestFocus() }
  fun finish(right: Boolean, detail: String?) {
    if (answered) return
    record(ph, Skill.TYPE, right)
    speaker.speak(ph.spoken)
    complete(Feedback(right, ph.full(), detail))
  }
  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    PromptHeader("Type it in romaji", onReveal = if (answered) null else ({ finish(false, "Shown with the eye, so it counts as a miss") }))
    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
      BigPhrase(ph.kana)
      Text(ph.meaning, style = MaterialTheme.typography.bodyLarge, color = Garden.MossMuted, textAlign = TextAlign.Center)
    }
    OutlinedTextField(
      value = text,
      onValueChange = { v ->
        if (answered) return@OutlinedTextField
        text = v
        // Right as soon as it matches, so there's no need to press anything.
        if (ph.accepts(v)) finish(true, ph.meaning)
      },
      enabled = !answered,
      singleLine = true,
      placeholder = { Text("romaji…", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
      textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
      keyboardOptions = KeyboardOptions(
        capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false,
        keyboardType = KeyboardType.Password, imeAction = ImeAction.Done,
      ),
      keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) finish(ph.accepts(text), "You typed \"${text.trim()}\" · ${ph.meaning}") }),
      shape = RoundedCornerShape(18.dp),
      colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Garden.Matcha, unfocusedBorderColor = Garden.Sand),
      modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
    if (!answered) {
      SecondaryButton("Check", { if (text.isNotBlank()) finish(ph.accepts(text), "You typed \"${text.trim()}\" · ${ph.meaning}") }, Modifier.fillMaxWidth())
    }
  }
}

@Composable
private fun Summary(vm: PhraseLessonViewModel, onClose: () -> Unit, onRestart: () -> Unit) {
  Column(Modifier.fillMaxSize().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Column(
      Modifier.weight(1f).clip(RoundedCornerShape(28.dp)).background(Garden.Card).padding(24.dp).verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(if (vm.reviewing) "Review done" else "Session done", style = MaterialTheme.typography.headlineMedium)
      Text("${vm.correctCount} of ${vm.answeredCount} right", style = MaterialTheme.typography.bodyLarge, color = Garden.MossMuted)
      vm.asked.forEach { ph ->
        val before = vm.before[ph.id] ?: 0f
        val now = vm.known(ph)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ph.kana, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("${before.asPercent()} → ${now.asPercent()}", style = MaterialTheme.typography.bodySmall, color = if (now >= before) Garden.DarkMatcha else Garden.DarkHojicha)
          }
          Text(ph.meaning, style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted)
          ScoreBar(now, Modifier.fillMaxWidth(), height = 6.dp)
        }
      }
    }
    Row(Modifier.padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      SecondaryButton("Done", onClose, Modifier.weight(1f))
      PrimaryButton("Keep going", onRestart, Modifier.weight(1f))
    }
  }
}
