package io.github.angusblance.learnjapanese.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.angusblance.learnjapanese.ui.theme.Garden

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
  Button(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier.height(52.dp),
    shape = RoundedCornerShape(26.dp),
    colors = ButtonDefaults.buttonColors(
      containerColor = Garden.Moss, contentColor = Garden.Rice,
      disabledContainerColor = Garden.Sand, disabledContentColor = Garden.MossMuted,
    ),
  ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Button(
    onClick = onClick,
    modifier = modifier.height(52.dp),
    shape = RoundedCornerShape(26.dp),
    colors = ButtonDefaults.buttonColors(containerColor = Garden.Sand, contentColor = Garden.Moss),
  ) { Text(text, style = MaterialTheme.typography.labelLarge) }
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
