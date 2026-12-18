package io.github.angusblance.learnjapanese.ui.theory

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.angusblance.learnjapanese.R
import io.github.angusblance.learnjapanese.app
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Speaker
import io.github.angusblance.learnjapanese.data.Theory
import io.github.angusblance.learnjapanese.data.TheoryExample
import io.github.angusblance.learnjapanese.data.TheoryLesson
import io.github.angusblance.learnjapanese.lesson.TheoryAsk
import io.github.angusblance.learnjapanese.lesson.TheoryQuiz
import io.github.angusblance.learnjapanese.ui.PrimaryButton
import io.github.angusblance.learnjapanese.ui.ScoreBar
import io.github.angusblance.learnjapanese.ui.SecondaryButton
import io.github.angusblance.learnjapanese.ui.asPercent
import io.github.angusblance.learnjapanese.ui.lesson.Feedback
import io.github.angusblance.learnjapanese.ui.lesson.FeedbackBanner
import io.github.angusblance.learnjapanese.ui.lesson.MuteButton
import io.github.angusblance.learnjapanese.ui.lesson.OptionButton
import io.github.angusblance.learnjapanese.ui.lesson.OptionState
import io.github.angusblance.learnjapanese.ui.lesson.PromptHeader
import io.github.angusblance.learnjapanese.ui.theme.Garden
import kotlin.random.Random

/** The "How hiragana works" card on the Words tab (S-016): one row per theory lesson. */
@Composable
fun TheoryCard(progress: Map<String, KanaProgress>, listening: Boolean, onOpen: (String) -> Unit) {
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Garden.Card).padding(vertical = 16.dp)) {
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text("How hiragana works", style = MaterialTheme.typography.titleLarge)
      Text("${Theory.lessons.size} short lessons on the rules behind spelling and sound.", style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted)
    }
    Spacer(Modifier.height(6.dp))
    Theory.lessons.forEach { lesson ->
      val known = lesson.known(progress, listening)
      Row(
        Modifier.fillMaxWidth().clickable { onOpen(lesson.id) }.padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text("${lesson.number} · ${lesson.title}", style = MaterialTheme.typography.titleMedium)
          Text(lesson.summary, style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted)
        }
        Text(known.asPercent(), style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted)
        Text("›", style = MaterialTheme.typography.titleLarge, color = Garden.MossMuted)
      }
    }
  }
}

/** A theory lesson's page: its rules, each with examples to tap and hear, then "Check yourself". */
@Composable
fun TheoryReadScreen(lessonId: String, onClose: () -> Unit, onQuiz: () -> Unit) {
  val app = LocalContext.current.app
  val lesson = Theory.lesson(lessonId)
  val progress by app.progress.progress.collectAsStateWithLifecycle()
  val canSpeak by app.speaker.available.collectAsStateWithLifecycle()
  val muted by app.speaker.muted.collectAsStateWithLifecycle()
  val listening = canSpeak && !muted
  Column(Modifier.fillMaxSize().background(Garden.Rice).safeDrawingPadding().padding(horizontal = 20.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onClose) { Icon(painterResource(R.drawable.ic_close), "Close", tint = Garden.MossMuted) }
      Text("${lesson.number} · ${lesson.title}", style = MaterialTheme.typography.titleLarge)
    }
    Column(
      Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(lesson.summary, style = MaterialTheme.typography.bodyLarge, color = Garden.MossMuted)
      lesson.parts.forEach { part ->
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Garden.Card).padding(vertical = 14.dp)) {
          Text(part.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 18.dp))
          if (part.examples.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(top = 12.dp, bottom = 4.dp), color = Garden.Track)
            part.examples.forEach { ex -> ExampleRow(ex, canSpeak) { app.speaker.play(ex.kana) } }
          }
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val known = lesson.known(progress, listening)
        Text("Check yourself", style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted)
        ScoreBar(known, Modifier.weight(1f), height = 5.dp)
        Text(known.asPercent(), style = MaterialTheme.typography.labelSmall, color = Garden.MossMuted)
      }
    }
    PrimaryButton("Check yourself · ${lesson.askable(listening).size} questions", onQuiz, Modifier.fillMaxWidth().padding(vertical = 14.dp))
  }
}

@Composable
private fun ExampleRow(ex: TheoryExample, canSpeak: Boolean, onSpeak: () -> Unit) {
  Row(Modifier.padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (ex.pitch != null) PitchKana(ex.kana, ex.pitch) else Text(ex.kana, style = MaterialTheme.typography.titleLarge)
        Text(ex.romaji, style = MaterialTheme.typography.bodyLarge, color = Garden.DarkMatcha)
      }
      Text(ex.meaning, style = MaterialTheme.typography.bodyMedium)
      ex.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted) }
    }
    if (canSpeak && ex.hasSound) {
      IconButton(onClick = onSpeak, modifier = Modifier.size(48.dp)) {
        Icon(painterResource(R.drawable.ic_volume), "Hear ${ex.kana}", tint = Garden.Moss)
      }
    }
  }
}

/** Kana with its tune: high beats sit up with a line over them, low beats sit down. */
@Composable
private fun PitchKana(kana: String, pitch: String) {
  Row(
    Modifier.semantics { contentDescription = "$kana, ${pitch.map { if (it == 'H') "high" else "low" }.joinToString(" ")}" },
    verticalAlignment = Alignment.Bottom,
  ) {
    kana.forEachIndexed { i, c ->
      val high = pitch.getOrNull(i) == 'H'
      Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = if (high) 12.dp else 0.dp)) {
        Box(Modifier.width(22.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (high) Garden.Matcha else Garden.Card))
        Text(c.toString(), style = MaterialTheme.typography.titleLarge, color = if (high) Garden.Moss else Garden.MossMuted)
      }
    }
  }
}

/** A theory quiz (S-016): the lesson's questions, scored into the progress file like everything else. */
class TheoryQuizViewModel(private val repo: ProgressRepository, lessonId: String, private val listening: Boolean, random: Random = Random.Default) : ViewModel() {
  val lesson: TheoryLesson = Theory.lesson(lessonId)
  private val quiz = TheoryQuiz(lesson, repo::get, listening, random)
  val before: Float = lesson.known(repo.progress.value, listening)

  var current by mutableStateOf(quiz.next())
    private set
  var picked by mutableStateOf<String?>(null)
    private set
  var feedback by mutableStateOf<Feedback?>(null)
    private set
  var answered by mutableIntStateOf(0)
    private set
  var right by mutableIntStateOf(0)
    private set
  /** Counts questions shown, so a question asked again gets a fresh card. */
  var step by mutableIntStateOf(0)
    private set

  val finished: Boolean get() = current == null
  /** Questions answered plus still to come (a missed one coming back adds one). */
  val total: Int get() = answered + quiz.left + if (current != null && feedback == null) 1 else 0
  val known: Float get() = lesson.known(repo.progress.value, listening)

  fun answer(option: String) {
    val ask = current ?: return
    if (feedback != null) return
    val q = ask.question
    val correct = option == q.answer
    picked = option
    repo.record(lesson.key(q), q.skill, correct)
    quiz.onAnswer(q, correct)
    answered++
    if (correct) right++
    feedback = Feedback(correct, q.answer, if (correct) q.explain else "${q.explain}\nYou picked: $option")
  }

  fun next() {
    feedback = null
    picked = null
    current = quiz.next()
    step++
  }
}

@Composable
fun TheoryQuizScreen(lessonId: String, onClose: () -> Unit, onNextLesson: ((String) -> Unit)?) {
  val app = LocalContext.current.app
  val vm = viewModel { TheoryQuizViewModel(app.progress, lessonId, app.speaker.listening) }
  val muted by app.speaker.muted.collectAsStateWithLifecycle()
  Column(Modifier.fillMaxSize().background(Garden.Rice).safeDrawingPadding().padding(horizontal = 20.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      IconButton(onClick = onClose) { Icon(painterResource(R.drawable.ic_close), "Close quiz", tint = Garden.MossMuted) }
      val total = vm.total.coerceAtLeast(1)
      ScoreBar(if (vm.finished) 1f else vm.answered / total.toFloat(), Modifier.weight(1f), height = 8.dp, track = Garden.Sand)
      Text("${minOf(vm.answered + if (vm.feedback == null) 1 else 0, total)} / $total", style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted)
      MuteButton(muted) { app.speaker.setMuted(!muted) }
    }
    val ask = vm.current
    if (ask == null) {
      QuizSummary(vm, onClose, onNextLesson)
      return@Column
    }
    Column(Modifier.weight(1f).padding(top = 12.dp).clip(RoundedCornerShape(28.dp)).background(Garden.Card).padding(20.dp)) {
      key(vm.step) { QuestionCard(ask, vm.picked, vm.feedback != null, app.speaker, vm::answer) }
    }
    Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      AnimatedVisibility(visible = vm.feedback != null) { vm.feedback?.let { FeedbackBanner(it) } }
      if (vm.feedback != null) PrimaryButton("Continue", vm::next, Modifier.fillMaxWidth())
    }
  }
}

@Composable
private fun QuestionCard(ask: TheoryAsk, picked: String?, answered: Boolean, speaker: Speaker, answer: (String) -> Unit) {
  val q = ask.question
  LaunchedEffect(Unit) { q.hear?.let(speaker::speak) }
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    PromptHeader("Check yourself")
    Text(q.prompt, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 4.dp))
    when {
      q.hear != null -> Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        FilledTonalIconButton(
          onClick = { speaker.play(q.hear) },
          modifier = Modifier.size(96.dp),
          colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Garden.MatchaSoft, contentColor = Garden.Moss),
        ) { Icon(painterResource(R.drawable.ic_volume), "Play the word", Modifier.size(44.dp)) }
      }
      q.show != null -> Text(
        q.show, fontSize = 44.sp, lineHeight = 52.sp, textAlign = TextAlign.Center, color = Garden.Moss,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics { contentDescription = "current word ${q.show}" },
      )
      else -> Spacer(Modifier.height(4.dp))
    }
    ask.options.forEach { option ->
      val state = when {
        answered && option == q.answer -> OptionState.RIGHT
        answered && option == picked -> OptionState.WRONG
        else -> OptionState.IDLE
      }
      val short = option.length <= 8
      OptionButton(
        option, state, Modifier.fillMaxWidth(),
        fontSize = if (short) 22 else 16, height = if (short) 60 else 68,
      ) {
        if (!answered) {
          answer(option)
          (q.hear ?: q.show)?.let(speaker::speak)
        }
      }
    }
  }
}

@Composable
private fun QuizSummary(vm: TheoryQuizViewModel, onClose: () -> Unit, onNextLesson: ((String) -> Unit)?) {
  val next = Theory.lessons.getOrNull(Theory.lessons.indexOf(vm.lesson) + 1)
  Column(Modifier.fillMaxSize().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Column(
      Modifier.weight(1f).clip(RoundedCornerShape(28.dp)).background(Garden.Card).padding(24.dp).verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text("${vm.lesson.title}: done", style = MaterialTheme.typography.headlineMedium)
      Text("${vm.right} of ${vm.answered} right", style = MaterialTheme.typography.bodyLarge, color = Garden.MossMuted)
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Known", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text("${vm.before.asPercent()} → ${vm.known.asPercent()}", style = MaterialTheme.typography.bodyMedium, color = if (vm.known >= vm.before) Garden.DarkMatcha else Garden.DarkHojicha)
      }
      ScoreBar(vm.known, Modifier.fillMaxWidth(), height = 6.dp)
      Text("Missed ones came back once at the end. Come back any time to check yourself again.", style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted)
    }
    Row(Modifier.height(IntrinsicSize.Min).padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      SecondaryButton("Done", onClose, Modifier.weight(1f).fillMaxHeight())
      if (next != null && onNextLesson != null) PrimaryButton("Next: ${next.title}", { onNextLesson(next.id) }, Modifier.weight(1f).fillMaxHeight())
    }
  }
}
