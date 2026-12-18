package io.github.angusblance.learnjapanese.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.angusblance.learnjapanese.ui.theme.Garden

/**
 * The daily review line (S-010) on the Kana and Words tabs: how many cards are due today, and a
 * way in. With nothing due it says so quietly and isn't tappable.
 */
@Composable
fun ReviewRow(due: Int, onStart: () -> Unit, modifier: Modifier = Modifier) {
  val shape = RoundedCornerShape(22.dp)
  Row(
    modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
      .background(if (due > 0) Garden.MatchaSoft else Garden.Card)
      .then(if (due > 0) Modifier.clickable(onClickLabel = "Start the review", onClick = onStart) else Modifier)
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (due > 0) {
      Text("$due to review today", style = MaterialTheme.typography.titleSmall, color = Garden.DarkMatcha, modifier = Modifier.weight(1f))
      Text("Review ›", style = MaterialTheme.typography.labelLarge, color = Garden.Moss, maxLines = 1)
    } else {
      Text("Nothing to review today ✓", style = MaterialTheme.typography.labelLarge, color = Garden.MossMuted, modifier = Modifier.weight(1f))
    }
  }
}

/** The time now, refreshed whenever the screen comes back to the front (so "due today" follows the clock). */
@Composable
fun rememberResumedNow(): Long {
  var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LifecycleResumeEffect(Unit) {
    now = System.currentTimeMillis()
    onPauseOrDispose { }
  }
  return now
}
