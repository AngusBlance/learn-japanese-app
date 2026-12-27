package io.github.angusblance.learnjapanese.ui.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.Speaker
import io.github.angusblance.learnjapanese.data.Stroke
import io.github.angusblance.learnjapanese.app
import io.github.angusblance.learnjapanese.lesson.DrawingJudge
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.StrokeMatch
import io.github.angusblance.learnjapanese.lesson.StrokeMatcher
import io.github.angusblance.learnjapanese.ui.asPercent
import io.github.angusblance.learnjapanese.ui.theme.Garden
import kotlinx.coroutines.launch

/** Draw a kana from its romaji. */
@Composable
fun DrawExercise(
  ex: Exercise.Draw,
  reference: List<Stroke>,
  answered: Boolean,
  speaker: Speaker,
  recordDrawing: (Kana, Skill, StrokeMatch) -> Unit,
  complete: Complete,
) {
  DrawCard(
    reference, ex.ghost, answered, noun = "kana", answer = ex.target.char, from = "sound",
    match = { strokes -> StrokeMatcher.match(strokes, reference, ex.target.dakutenTicks) },
    judge = { match, read -> DrawingJudge.judge(match, ex.target, read) },
    onJudged = { match ->
      speaker.speak(ex.target.char)
      recordDrawing(ex.target, if (ex.ghost) Skill.DRAW_GUIDED else Skill.DRAW, match)
    },
    complete = complete,
  ) { hint ->
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(ex.target.romaji, style = MaterialTheme.typography.headlineLarge)
      soundAlikeHint(ex.target)?.let {
        Text(it, style = MaterialTheme.typography.titleMedium, color = Garden.MossMuted, modifier = Modifier.padding(bottom = 4.dp))
      }
      Text(hint, style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted, modifier = Modifier.padding(bottom = 6.dp))
    }
  }
}

/**
 * The drawing exercise itself, shared by kana and kanji (S-037): canvas, ghost, Clear and Check.
 * [noun] is what's being drawn ("kana") and [from] what it's drawn from ("sound"). [match]
 * compares the strokes with the correct ones, [judge] decides given that and what ML Kit read (null
 * if it isn't ready), and [onJudged] saves the result.
 * [header] shows what to draw, with a line of help.
 */
@Composable
internal fun DrawCard(
  reference: List<Stroke>,
  ghost: Boolean,
  answered: Boolean,
  noun: String,
  answer: String,
  from: String,
  match: (List<Stroke>) -> StrokeMatch,
  judge: (StrokeMatch, List<String>?) -> StrokeMatch,
  onJudged: (StrokeMatch) -> Unit,
  complete: Complete,
  header: @Composable (hint: String) -> Unit,
) {
  val canvas = remember { DrawingState() }
  var result by remember { mutableStateOf<StrokeMatch?>(null) }
  var checking by remember { mutableStateOf(false) }
  var canvasPx by remember { mutableFloatStateOf(0f) }
  val reader = LocalContext.current.app.handwriting
  val scope = rememberCoroutineScope()
  val strokeCount = "${reference.size} stroke${if (reference.size > 1) "s" else ""}"

  fun check() {
    if (checking) return
    checking = true
    scope.launch {
      val strokes = canvas.asStrokes()
      // StrokeMatcher checks count, order and direction; ML Kit reads it (is it legible?), given
      // the strokes in the right order, so a wrong order can't make it misread (S-037).
      val matched = match(strokes)
      val (ink, times) = StrokeMatcher.inOrder(matched, strokes, canvas.strokeTimes())
      val read = reader.read(ink, times, canvasPx, canvasPx)
      val judged = judge(matched, read)
      result = judged
      checking = false
      onJudged(judged)
      complete(
        Feedback(
          correct = judged.passed,
          title = "${judged.score.asPercent()} match · $answer",
          detail = judged.issues.joinToString("\n").ifEmpty {
            if (judged.passed) "Shape, direction and stroke order all look right" else "The shape is a bit off: compare it with the green"
          },
        ),
      )
    }
  }

  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    PromptHeader(if (ghost) "Trace this $noun" else "Draw it from memory")
    header(
      when {
        result != null -> "Green is the correct $noun"
        ghost -> "$strokeCount · start at 1, follow the arrows"
        else -> "Draw the $noun for this $from"
      },
    )
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
      val side = minOf(maxWidth, maxHeight)
      val r = result
      DrawingCanvas(
        state = canvas,
        reference = reference,
        guide = when {
          r != null -> GuideMode.ANSWER
          ghost -> GuideMode.GHOST
          else -> GuideMode.NONE
        },
        enabled = r == null,
        strokeColors = r?.takeIf { canvas.strokes.size == reference.size }?.strokeScores?.map {
          if ((r.passed && r.strokesOk) || it >= 0.5f) Garden.Moss else Garden.Hojicha
        },
        modifier = Modifier.size(side).onSizeChanged { canvasPx = it.width.toFloat() },
      )
    }
    if (result == null && !answered) {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OptionButton("Clear", OptionState.IDLE, Modifier.weight(1f), fontSize = 16, height = 52) { canvas.clear() }
        OptionButton(if (checking) "Checking…" else "Check", if (canvas.isEmpty || checking) OptionState.DONE else OptionState.SELECTED, Modifier.weight(1f), fontSize = 16, height = 52) { if (!canvas.isEmpty) check() }
      }
    }
  }
}

/**
 * じ and ぢ (ず and づ) are both read "ji" ("zu"), so the romaji alone doesn't say which to draw.
 * For those, show what it's built from: "し + ゛". Null for every other kana.
 */
internal fun soundAlikeHint(target: Kana): String? {
  val script = Scripts[target.script]
  if (script.items.none { it != target && it.drawable && it.romaji == target.romaji }) return null
  return script.base(target)?.let { "(${it.char} + ゛)" }
}
