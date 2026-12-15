package io.github.angusblance.learnjapanese.ui.lesson

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.angusblance.learnjapanese.ui.theme.Garden
import io.github.angusblance.learnjapanese.ui.theme.ZenKaku

class DrawingState {
  val strokes = mutableStateListOf<List<Offset>>()
  private val current = mutableStateListOf<Offset>()

  val isEmpty: Boolean get() = strokes.isEmpty() && current.isEmpty()
  val live: List<Offset> get() = current

  fun start(p: Offset) { current.clear(); current += p }
  fun extend(p: Offset) { current += p }
  fun end() { if (current.isNotEmpty()) strokes += current.toList(); current.clear() }
  fun clear() { strokes.clear(); current.clear() }
}

/** Square writing grid with dashed guides, an optional faint ghost glyph, and the answer overlay. */
@Composable
fun DrawingCanvas(state: DrawingState, glyph: String, showGhost: Boolean, showAnswer: Boolean, enabled: Boolean, modifier: Modifier = Modifier) {
  val shape = RoundedCornerShape(24.dp)
  BoxWithConstraints(modifier.clip(shape).background(Garden.Rice).border(2.dp, Garden.Sand, shape)) {
    val glyphSize = with(LocalDensity.current) { (maxWidth * 0.72f).toSp() }
    val strokeWidth = with(LocalDensity.current) { (maxWidth / 22f).toPx() }

    Canvas(Modifier.fillMaxSize()) {
      val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 12f))
      drawLine(Garden.Sand, Offset(size.width / 2, 16f), Offset(size.width / 2, size.height - 16f), 3f, pathEffect = dash)
      drawLine(Garden.Sand, Offset(16f, size.height / 2), Offset(size.width - 16f, size.height / 2), 3f, pathEffect = dash)
    }
    if (showGhost) GlyphLayer(glyph, glyphSize, Garden.Sand.copy(alpha = 0.75f))

    Canvas(
      Modifier.fillMaxSize().pointerInput(enabled) {
        if (!enabled) return@pointerInput
        detectDragGestures(
          onDragStart = { state.start(it) },
          onDrag = { change, _ -> state.extend(change.position) },
          onDragEnd = { state.end() },
          onDragCancel = { state.end() },
        )
      },
    ) {
      (state.strokes + listOf(state.live)).forEach { pts ->
        if (pts.size == 1) drawCircle(Garden.Moss, strokeWidth / 2, pts[0])
        pts.zipWithNext { a, b -> drawLine(Garden.Moss, a, b, strokeWidth, cap = StrokeCap.Round) }
      }
    }
    if (showAnswer) GlyphLayer(glyph, glyphSize, Garden.Matcha.copy(alpha = 0.45f))
  }
}

@Composable
private fun GlyphLayer(glyph: String, size: androidx.compose.ui.unit.TextUnit, color: androidx.compose.ui.graphics.Color) {
  Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Text(glyph, fontSize = size, lineHeight = size, fontFamily = ZenKaku, fontWeight = FontWeight.Normal, color = color, textAlign = TextAlign.Center)
  }
}
