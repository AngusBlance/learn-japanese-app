package io.github.angusblance.learnjapanese.ui.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.angusblance.learnjapanese.R
import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.Speaker
import io.github.angusblance.learnjapanese.lesson.ChoiceMode
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.RomajiInput
import io.github.angusblance.learnjapanese.lesson.TypedResult
import io.github.angusblance.learnjapanese.ui.theme.Garden
import kotlinx.coroutines.delay

typealias Record = (Kana, Skill, Boolean) -> Unit
typealias Complete = (Feedback) -> Unit

private fun Kana.equation() = "$char = $romaji"

@Composable
fun PromptHeader(text: String, onReveal: (() -> Unit)? = null) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(
      text,
      style = MaterialTheme.typography.labelMedium,
      modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Garden.Sand).padding(horizontal = 12.dp, vertical = 6.dp),
    )
    Box(Modifier.weight(1f))
    if (onReveal != null) {
      IconButton(onClick = onReveal) { Icon(painterResource(R.drawable.ic_eye), "Show the answer", tint = Garden.Hojicha) }
    }
  }
}

// ---------- Multiple choice: kana→romaji, romaji→kana, sound→kana ----------

@Composable
fun ChoiceExercise(ex: Exercise.Choice, answered: Boolean, speaker: Speaker, record: Record, complete: Complete) {
  var picked by remember { mutableStateOf<Kana?>(null) }
  var revealed by remember { mutableStateOf(ex.intro) }
  val skill = when (ex.mode) {
    ChoiceMode.KANA_TO_ROMAJI -> Skill.RECOGNIZE
    ChoiceMode.ROMAJI_TO_KANA -> Skill.RECALL
    ChoiceMode.SOUND_TO_KANA -> Skill.LISTEN
  }
  LaunchedEffect(Unit) { if (ex.mode == ChoiceMode.SOUND_TO_KANA) { delay(300); speaker.speak(ex.target.char) } }

  fun choose(option: Kana) {
    if (answered) return
    picked = option
    val right = option == ex.target
    if (!ex.intro) record(ex.target, skill, right)
    speaker.speak(ex.target.char)
    complete(
      Feedback(
        right, ex.target.equation(),
        if (right) null else "You picked ${if (ex.mode == ChoiceMode.KANA_TO_ROMAJI) option.romaji else option.equation()}",
      ),
    )
  }

  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    val prompt = when {
      ex.intro -> "New kana!"
      ex.mode == ChoiceMode.KANA_TO_ROMAJI -> "Which sound is this?"
      ex.mode == ChoiceMode.ROMAJI_TO_KANA -> "Which kana is this?"
      else -> "Which kana did you hear?"
    }
    PromptHeader(prompt, onReveal = if (ex.intro || answered) null else ({
      revealed = true
      record(ex.target, skill, false)
      complete(Feedback(false, ex.target.equation(), "Shown with the eye, so it counts as a miss"))
    }))
    if (ex.intro) {
      Text("${ex.target.equation()} · tap the answer to start learning it", style = MaterialTheme.typography.bodyMedium, color = Garden.DarkMatcha)
    }
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
      when (ex.mode) {
        ChoiceMode.KANA_TO_ROMAJI -> Text(ex.target.char, style = MaterialTheme.typography.displayLarge)
        ChoiceMode.ROMAJI_TO_KANA -> Text(ex.target.romaji, style = MaterialTheme.typography.displayLarge)
        ChoiceMode.SOUND_TO_KANA -> FilledTonalIconButton(
          onClick = { speaker.speak(ex.target.char) },
          modifier = Modifier.size(96.dp),
          colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Garden.MatchaSoft, contentColor = Garden.Moss),
        ) { Icon(painterResource(R.drawable.ic_volume), "Play the sound again", Modifier.size(44.dp)) }
      }
    }
    val labelIsRomaji = ex.mode == ChoiceMode.KANA_TO_ROMAJI
    ex.options.chunked(2).forEach { pair ->
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        pair.forEach { option ->
          val isAnswer = option == ex.target
          val state = when {
            (answered || revealed) && isAnswer -> OptionState.RIGHT
            answered && option == picked -> OptionState.WRONG
            else -> OptionState.IDLE
          }
          OptionButton(
            if (labelIsRomaji) option.romaji else option.char,
            state,
            Modifier.weight(1f),
            fontSize = if (labelIsRomaji) 24 else 32,
          ) { choose(option) }
        }
      }
    }
  }
}

enum class OptionState { IDLE, SELECTED, RIGHT, WRONG, DONE }

@Composable
fun OptionButton(label: String, state: OptionState, modifier: Modifier = Modifier, fontSize: Int = 24, height: Int = 68, onClick: () -> Unit) {
  val shape = RoundedCornerShape(18.dp)
  val (bg, border) = when (state) {
    OptionState.IDLE -> Garden.Rice to Color.Transparent
    OptionState.SELECTED -> Garden.MatchaSoft to Garden.Moss
    OptionState.RIGHT -> Garden.MatchaSoft to Garden.Matcha
    OptionState.WRONG -> Garden.HojichaSoft to Garden.Hojicha
    OptionState.DONE -> Garden.Card to Garden.Track
  }
  Box(
    modifier.height(height.dp).clip(shape).background(bg).border(2.dp, border, shape)
      .clickable(enabled = state != OptionState.DONE, role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      label,
      fontSize = fontSize.sp,
      fontWeight = FontWeight.Bold,
      style = MaterialTheme.typography.bodyLarge,
      color = if (state == OptionState.DONE) Garden.Sand else Garden.Moss,
    )
  }
}

// ---------- Pairs: two columns, romaji on the left, kana on the right ----------

@Composable
fun PairsExercise(ex: Exercise.Pairs, record: Record, complete: Complete) {
  var left by remember { mutableStateOf<Kana?>(null) }
  var right by remember { mutableStateOf<Kana?>(null) }
  var wrongFlash by remember { mutableStateOf<Pair<Kana, Kana>?>(null) }
  val matched = remember { mutableStateListOf<Kana>() }
  val missed = remember { mutableStateListOf<Kana>() }

  fun tryMatch() {
    val l = left ?: return
    val r = right ?: return
    if (l == r) {
      matched += l
      record(l, Skill.RECOGNIZE, l !in missed)
      if (matched.size == ex.kana.size) {
        complete(
          if (missed.isEmpty()) Feedback(true, "All pairs matched")
          else Feedback(false, "Matched with ${missed.size} slip${if (missed.size > 1) "s" else ""}", missed.joinToString("   ") { it.equation() }),
        )
      }
    } else {
      if (l !in missed) missed += l
      if (r !in missed) missed += r
      wrongFlash = l to r
    }
    left = null
    right = null
  }
  LaunchedEffect(wrongFlash) { if (wrongFlash != null) { delay(500); wrongFlash = null } }

  fun stateOf(k: Kana, selected: Kana?, flashSide: Kana?) = when {
    k in matched -> OptionState.DONE
    k == flashSide -> OptionState.WRONG
    k == selected -> OptionState.SELECTED
    else -> OptionState.IDLE
  }

  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    PromptHeader("Match the pairs")
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ex.kana.forEach { k ->
          OptionButton(k.romaji, stateOf(k, left, wrongFlash?.first), Modifier.fillMaxWidth(), fontSize = 22, height = 60) {
            left = if (left == k) null else k; tryMatch()
          }
        }
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ex.rightOrder.forEach { k ->
          OptionButton(k.char, stateOf(k, right, wrongFlash?.second), Modifier.fillMaxWidth(), fontSize = 28, height = 60) {
            right = if (right == k) null else k; tryMatch()
          }
        }
      }
    }
  }
}

// ---------- Typing: one kana, a word, or a long run, checked as you type ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TypeExercise(ex: Exercise.TypeSequence, answered: Boolean, record: Record, complete: Complete) {
  var pos by remember { mutableIntStateOf(0) }
  var text by remember { mutableStateOf("") }
  val results = remember { mutableStateListOf<Boolean>() }
  var lastMiss by remember { mutableStateOf<Kana?>(null) }
  val focus = remember { FocusRequester() }
  LaunchedEffect(Unit) { focus.requestFocus() }

  fun advance(correct: Boolean) {
    val kana = ex.chars[pos]
    record(kana, Skill.TYPE, correct)
    results += correct
    lastMiss = if (correct) null else kana
    text = ""
    pos++
    if (pos == ex.chars.size) {
      val misses = ex.chars.filterIndexed { i, _ -> !results[i] }.distinct()
      val title = if (ex.chars.size == 1) ex.chars[0].equation() else "${results.count { it }} of ${ex.chars.size}"
      val reading = ex.chars.joinToString("") { it.romaji }
      val detail = listOfNotNull(
        ex.meaning?.let { "${ex.chars.joinToString("") { it.char }} ($reading) · $it" },
        misses.takeIf { it.isNotEmpty() && ex.chars.size > 1 }?.joinToString("   ") { it.equation() },
      ).joinToString("\n").ifEmpty { null }
      complete(Feedback(misses.isEmpty(), title, detail))
    }
  }

  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    PromptHeader(
      if (ex.chars.size == 1) "Type the romaji" else "Type each one in order",
      onReveal = if (answered) null else ({ advance(false) }),
    )
    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
      val big = ex.chars.size <= 3
      FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ex.chars.forEachIndexed { i, k ->
          val color = when {
            i < results.size && results[i] -> Garden.Matcha
            i < results.size -> Garden.Hojicha
            else -> Garden.Moss
          }
          Box(
            Modifier.clip(RoundedCornerShape(10.dp)).background(if (i == pos && !answered) Garden.MatchaSoft else Color.Transparent)
              .padding(horizontal = 4.dp),
          ) {
            Text(k.char, fontSize = if (big) 80.sp else 40.sp, fontWeight = FontWeight.Bold, color = color, style = MaterialTheme.typography.bodyLarge, lineHeight = if (big) 96.sp else 52.sp)
          }
        }
      }
      ex.meaning?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Garden.MossMuted, modifier = Modifier.padding(top = 8.dp)) }
      lastMiss?.takeIf { !answered }?.let {
        Text("That one was ${it.equation()}", style = MaterialTheme.typography.bodyMedium, color = Garden.DarkHojicha, modifier = Modifier.padding(top = 8.dp))
      }
    }
    OutlinedTextField(
      value = text,
      onValueChange = { v ->
        if (answered || pos >= ex.chars.size) return@OutlinedTextField
        text = v.filter { it.isLetter() }.lowercase()
        when (RomajiInput.check(text, ex.chars[pos])) {
          TypedResult.CORRECT -> advance(true)
          TypedResult.WRONG -> advance(false)
          TypedResult.INCOMPLETE -> Unit
        }
      },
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

// ---------- Drawing: with a ghost guide, or from memory ----------

@Composable
fun DrawExercise(ex: Exercise.Draw, answered: Boolean, record: Record, complete: Complete) {
  var checking by remember { mutableStateOf(false) }
  val canvas = remember { DrawingState() }
  val skill = if (ex.ghost) Skill.DRAW_GUIDED else Skill.DRAW

  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    PromptHeader(if (ex.ghost) "Trace this kana" else "Draw it from memory")
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(ex.target.romaji, style = MaterialTheme.typography.headlineLarge)
      Text(if (checking) "Compare with the green kana" else "Draw the kana for this sound", style = MaterialTheme.typography.bodySmall,
        color = Garden.MossMuted, modifier = Modifier.padding(bottom = 6.dp))
    }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
      val side = minOf(maxWidth, maxHeight)
      DrawingCanvas(
        state = canvas,
        glyph = ex.target.char,
        showGhost = ex.ghost && !checking,
        showAnswer = checking,
        enabled = !checking,
        modifier = Modifier.size(side),
      )
    }
    if (!checking) {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OptionButton("Clear", OptionState.IDLE, Modifier.weight(1f), fontSize = 16, height = 52) { canvas.clear() }
        OptionButton("Check", if (canvas.isEmpty) OptionState.DONE else OptionState.SELECTED, Modifier.weight(1f), fontSize = 16, height = 52) { checking = true }
      }
    } else if (!answered) {
      Text("Did yours match?", style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OptionButton("Not quite", OptionState.WRONG, Modifier.weight(1f), fontSize = 16, height = 52) {
          record(ex.target, skill, false); complete(Feedback(false, ex.target.equation(), "Try it again next time"))
        }
        OptionButton("Got it", OptionState.RIGHT, Modifier.weight(1f), fontSize = 16, height = 52) {
          record(ex.target, skill, true); complete(Feedback(true, ex.target.equation()))
        }
      }
    }
  }
}
