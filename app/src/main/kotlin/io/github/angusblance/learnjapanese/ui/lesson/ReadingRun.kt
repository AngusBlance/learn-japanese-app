package io.github.angusblance.learnjapanese.ui.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.Speaker
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.RomajiInput
import io.github.angusblance.learnjapanese.lesson.TypedResult
import io.github.angusblance.learnjapanese.ui.theme.Garden
import kotlinx.coroutines.delay

/** One kana in a reading run; [word] numbers the real word it belongs to (0 for a lone kana). */
private data class Cell(val kana: Kana, val word: Int)

/** Kana per line: wide enough for large text on a phone. */
private const val LINE = 6
private val LINE_HEIGHT = 64.dp
/** How far ahead of the current kana the run is made. */
private const val AHEAD = 3 * LINE

/**
 * A reading run (S-026): kana after kana to type, no stop in between, until [Exercise.Run.length]
 * kana are done or the time is up. Shows the current line, the one before and two after, like a
 * page of text; a missed kana turns brown and says what it was, then the run moves on.
 */
@Composable
fun ReadingRunExercise(
  ex: Exercise.Run,
  answered: Boolean,
  speaker: Speaker,
  nextToken: (Kana?) -> List<Kana>,
  record: Record,
  complete: Complete,
  onProgress: (Float, String) -> Unit,
) {
  val cells = remember { mutableStateListOf<Cell>() }
  val results = remember { mutableStateListOf<Boolean>() }
  var words by remember { mutableIntStateOf(0) }
  var pos by remember { mutableIntStateOf(0) }
  var field by remember { mutableStateOf(TextFieldValue("")) }
  var consumed by remember { mutableIntStateOf(0) }
  var lastMiss by remember { mutableStateOf<Kana?>(null) }
  var startedAt by remember { mutableLongStateOf(0L) }
  var timeUp by remember { mutableStateOf(false) }
  val focus = remember { FocusRequester() }
  val length = ex.length

  fun fill() {
    while (cells.size < pos + AHEAD && (length.timed || cells.size < length.kana)) {
      val token = nextToken(cells.lastOrNull()?.kana)
      val word = if (token.size > 1) ++words else 0
      token.forEach { cells += Cell(it, word) }
    }
  }
  if (cells.isEmpty()) fill()

  fun finish() {
    val misses = cells.take(results.size).filterIndexed { i, _ -> !results[i] }.map { it.kana }.distinct()
    complete(
      Feedback(
        correct = misses.isEmpty(),
        title = "${results.count { it }} of ${results.size} right",
        detail = misses.takeIf { it.isNotEmpty() }?.joinToString("   ") { it.equation() },
      ),
    )
  }

  fun report() {
    val progress = if (length.timed) 0f else pos / length.kana.toFloat()
    onProgress(progress, if (length.timed) "" else "$pos / ${length.kana}")
  }

  fun advance(correct: Boolean) {
    if (startedAt == 0L) startedAt = System.currentTimeMillis()
    val kana = cells[pos].kana
    record(kana, Skill.TYPE, correct)
    speaker.speak(kana.char)
    results += correct
    lastMiss = if (correct) null else kana
    consumed = field.text.length
    pos++
    fill()
    report()
    if (timeUp || pos >= cells.size) finish()
  }

  LaunchedEffect(Unit) { focus.requestFocus(); report() }
  // The clock starts with the first kana typed; when it runs out the run ends there.
  if (length.timed) {
    LaunchedEffect(startedAt) {
      if (startedAt == 0L) { onProgress(0f, "${length.minutes}:00"); return@LaunchedEffect }
      val total = length.minutes * 60_000L
      while (true) {
        val left = total - (System.currentTimeMillis() - startedAt)
        if (left <= 0) { timeUp = true; if (!answered) finish(); break }
        val s = (left + 999) / 1000
        onProgress(1f - left / total.toFloat(), "%d:%02d".format(s / 60, s % 60))
        delay(250)
      }
    }
  }

  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    PromptHeader("Read and type each one", onReveal = if (answered) null else ({ advance(false) }))
    // As many lines as fit (large text and the keyboard leave little room), keeping one line for
    // "That one was …": the line before (dimmed) only when there's room for it.
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
      val fit = ((maxHeight - 28.dp) / LINE_HEIGHT).toInt().coerceIn(1, 4)
      val line = pos / LINE
      val first = if (fit >= 3) line - 1 else line
      Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        (first until first + fit).forEach { l ->
          if (l < 0) { Box(Modifier.height(LINE_HEIGHT)); return@forEach }
          Row(Modifier.fillMaxWidth().height(LINE_HEIGHT).alpha(if (l < line) 0.45f else 1f), verticalAlignment = Alignment.CenterVertically) {
            (0 until LINE).forEach { c ->
              val i = l * LINE + c
              val cell = cells.getOrNull(i)
              Box(Modifier.weight(1f).fillMaxSize().padding(2.dp), contentAlignment = Alignment.Center) {
                if (cell != null) RunCell(cell, i, pos, results, answered)
              }
            }
          }
        }
        Text(
          lastMiss?.takeIf { !answered }?.let { "That one was ${it.equation()}" } ?: "",
          style = MaterialTheme.typography.bodyMedium, color = Garden.DarkHojicha, maxLines = 1,
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp), textAlign = TextAlign.Center,
        )
      }
    }
    OutlinedTextField(
      value = field,
      onValueChange = { v ->
        if (answered || pos >= cells.size) return@OutlinedTextField
        field = v.copy(selection = TextRange(v.text.length))
        if (v.text.length < consumed) consumed = v.text.length
        val typed = v.text.substring(consumed).filter { it.isLetter() }.lowercase()
        if (typed.isEmpty()) return@OutlinedTextField
        when (RomajiInput.check(typed, cells[pos].kana)) {
          TypedResult.CORRECT -> advance(true)
          TypedResult.WRONG -> advance(false)
          TypedResult.INCOMPLETE -> Unit
        }
      },
      visualTransformation = { text -> hideChecked(text, consumed) },
      enabled = !answered,
      singleLine = true,
      placeholder = { Text("romaji…", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
      textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
      keyboardOptions = KeyboardOptions(
        capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false,
        keyboardType = KeyboardType.Password, imeAction = ImeAction.None,
      ),
      shape = RoundedCornerShape(18.dp),
      colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Garden.Matcha, unfocusedBorderColor = Garden.Sand),
      modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
  }
}

@Composable
private fun RunCell(cell: Cell, i: Int, pos: Int, results: List<Boolean>, answered: Boolean) {
  val current = i == pos && !answered
  val color = when {
    i < results.size && results[i] -> Garden.Matcha
    i < results.size -> Garden.Hojicha
    else -> Garden.Moss
  }
  val background = when {
    current -> Garden.MatchaSoft
    cell.word > 0 -> Garden.Rice // words sit on a light band so they read as one
    else -> Color.Transparent
  }
  Box(
    Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(background)
      .then(if (current) Modifier.semantics { contentDescription = "current kana ${cell.kana.char}" } else Modifier),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      cell.kana.char, color = color, fontWeight = FontWeight.Bold, maxLines = 1,
      fontSize = if (cell.kana.char.length > 1) 22.sp else 32.sp, style = MaterialTheme.typography.bodyLarge,
    )
  }
}
