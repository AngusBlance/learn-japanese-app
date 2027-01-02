package io.github.angusblance.learnjapanese.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.angusblance.learnjapanese.ui.theme.Garden

// Buttons grow (and their label wraps) rather than cutting words off when the phone's text is large (S-022).
private val ButtonPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
  Button(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier.heightIn(min = 52.dp),
    shape = RoundedCornerShape(26.dp),
    colors = ButtonDefaults.buttonColors(
      containerColor = Garden.Moss, contentColor = Garden.Rice,
      disabledContainerColor = Garden.Sand, disabledContentColor = Garden.MossMuted,
    ),
    contentPadding = ButtonPadding,
  ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Button(
    onClick = onClick,
    modifier = modifier.heightIn(min = 52.dp),
    shape = RoundedCornerShape(26.dp),
    colors = ButtonDefaults.buttonColors(containerColor = Garden.Sand, contentColor = Garden.Moss),
    contentPadding = ButtonPadding,
  ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

@Composable
fun ScoreBar(
  fraction: Float,
  modifier: Modifier = Modifier,
  height: Dp = 4.dp,
  color: Color = Garden.Matcha,
  track: Color = Garden.Track,
) {
  Box(modifier.height(height).clip(RoundedCornerShape(height / 2)).background(track)) {
    if (fraction > 0f) {
      Box(Modifier.fillMaxWidth(fraction.coerceIn(0.03f, 1f)).fillMaxHeight().background(color))
    }
  }
}

fun Float.asPercent(): String = "${(this * 100).toInt()}%"

/** The part of a [ChangeBar] that moved, [start] to [end] (0..1), and whether the score went [up]. */
data class ChangeSpan(val start: Float, val end: Float, val up: Boolean)

/** The least of the bar a change is drawn with, so 74% → 75% can still be seen. */
private const val MIN_CHANGE = 0.02f

/**
 * What to colour when a score goes from [before] to [now] (S-036), or null when both show as the
 * same percent, so the bar never disagrees with the "74% → 74%" beside it.
 */
fun changeSpan(before: Float, now: Float): ChangeSpan? {
  if (before.asPercent() == now.asPercent()) return null
  val end = maxOf(before, now, MIN_CHANGE).coerceAtMost(1f)
  val start = minOf(before, now, end - MIN_CHANGE).coerceAtLeast(0f)
  return ChangeSpan(start, end, up = now > before)
}

/**
 * A [ScoreBar] for the end of a lesson (S-036): the score you kept in matcha, then what you gained
 * in bright green or lost in red. The gap between them is for eyes that can't tell red from green.
 */
@Composable
fun ChangeBar(before: Float, now: Float, modifier: Modifier = Modifier, height: Dp = 6.dp) {
  val span = changeSpan(before, now)
  if (span == null) {
    ScoreBar(now, modifier, height)
    return
  }
  Canvas(modifier.height(height).clip(RoundedCornerShape(height / 2)).background(Garden.Track)) {
    val from = span.start * size.width
    val gap = if (span.start > 0f) 1.5.dp.toPx() else 0f
    drawRect(Garden.Matcha, size = Size((from - gap).coerceAtLeast(0f), size.height))
    drawRect(if (span.up) Garden.Gain else Garden.Loss, Offset(from, 0f), Size(span.end * size.width - from, size.height))
  }
}

/** "19% → 74%", in the colour of the change. */
@Composable
fun ChangeText(before: Float, now: Float, style: TextStyle = MaterialTheme.typography.bodySmall) {
  val color = when (changeSpan(before, now)?.up) {
    true -> Garden.DarkMatcha
    false -> Garden.Loss
    null -> Garden.MossMuted
  }
  Text("${before.asPercent()} → ${now.asPercent()}", style = style, color = color)
}
