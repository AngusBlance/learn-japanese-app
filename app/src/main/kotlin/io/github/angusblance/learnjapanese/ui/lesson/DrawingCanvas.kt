package io.github.angusblance.learnjapanese.ui.lesson

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as StrokeStyle
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.angusblance.learnjapanese.data.Pt
import io.github.angusblance.learnjapanese.data.Stroke
import io.github.angusblance.learnjapanese.data.StrokeData
import io.github.angusblance.learnjapanese.ui.theme.Garden
import io.github.angusblance.learnjapanese.ui.theme.ZenKaku
import kotlin.math.hypot

class DrawingState {
  val strokes = mutableStateListOf<List<Offset>>()
  private val current = mutableStateListOf<Offset>()
  /** Touch time (ms) of every point, parallel to [strokes]; handwriting recognition uses the timing. */
  private val times = mutableListOf<List<Long>>()
  private val currentTimes = mutableListOf<Long>()

  val isEmpty: Boolean get() = strokes.isEmpty() && current.isEmpty()
  val live: List<Offset> get() = current

  fun start(p: Offset, t: Long = 0) { current.clear(); currentTimes.clear(); current += p; currentTimes += t }
  fun extend(p: Offset, t: Long = 0) { current += p; currentTimes += t }
  fun end() {
    if (current.isNotEmpty()) { strokes += current.toList(); times += currentTimes.toList() }
    current.clear(); currentTimes.clear()
  }
  fun clear() { strokes.clear(); current.clear(); times.clear(); currentTimes.clear() }

  fun asStrokes(): List<Stroke> = strokes.map { s -> s.map { Pt(it.x, it.y) } }
  fun strokeTimes(): List<List<Long>> = times.toList()
}

/** How the correct strokes are shown behind or over the user's drawing. */
enum class GuideMode { NONE, GHOST, ANSWER }

/**
 * Square writing grid. GHOST shows the correct strokes faintly with numbered start dots and
 * direction arrows; ANSWER overlays them in green after checking. [strokeColors] tints each
 * of the user's strokes (e.g. by how well it matched).
 */
@Composable
fun DrawingCanvas(
  state: DrawingState,
  reference: List<Stroke>,
  guide: GuideMode,
  enabled: Boolean,
  modifier: Modifier = Modifier,
  strokeColors: List<Color>? = null,
  ghostColor: Color = Garden.Sand,
) {
  val shape = RoundedCornerShape(24.dp)
  val measurer = rememberTextMeasurer()
  Box(modifier.clip(shape).background(Garden.Rice).border(2.dp, Garden.Sand, shape).semantics { contentDescription = "Drawing area" }) {
    Canvas(
      Modifier.fillMaxSize().pointerInput(enabled) {
        if (!enabled) return@pointerInput
        // Record from the moment the finger lands (drag detectors skip the first few pixels,
        // which cuts the start off every stroke and loses dots entirely).
        awaitEachGesture {
          val down = awaitFirstDown()
          state.start(down.position, down.uptimeMillis)
          down.consume()
          do {
            val event = awaitPointerEvent()
            event.changes.forEach { if (it.pressed) { state.extend(it.position, it.uptimeMillis); it.consume() } }
          } while (event.changes.any { it.pressed })
          state.end()
        }
      },
    ) {
      val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 12f))
      drawLine(Garden.Sand, Offset(size.width / 2, 16f), Offset(size.width / 2, size.height - 16f), 3f, pathEffect = dash)
      drawLine(Garden.Sand, Offset(16f, size.height / 2), Offset(size.width - 16f, size.height / 2), 3f, pathEffect = dash)

      // Kanji with many strokes get a thinner pen and smaller numbers, so they stay readable (S-037).
      val dense = reference.size > DENSE_STROKES
      val penWidth = size.width / if (dense) 32f else 22f
      if (guide == GuideMode.GHOST) drawGuide(reference, ghostColor, penWidth * 1.1f, measurer, dense)

      val userStrokes = state.strokes + listOf(state.live)
      userStrokes.forEachIndexed { i, pts ->
        val color = strokeColors?.getOrNull(i) ?: Garden.Moss
        if (pts.size == 1) drawCircle(color, penWidth / 2, pts[0])
        if (pts.size > 1) drawPath(polyline(pts), color, style = StrokeStyle(penWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
      }

      if (guide == GuideMode.ANSWER) drawGuide(reference, Garden.Matcha.copy(alpha = 0.45f), penWidth * 0.8f, measurer, dense)
    }
  }
}

/** More strokes than this and the canvas draws finer. No kana has more than 6. */
private const val DENSE_STROKES = 7

private fun DrawScope.drawGuide(reference: List<Stroke>, color: Color, width: Float, measurer: TextMeasurer, dense: Boolean) {
  val scale = size.width / StrokeData.CANVAS
  val strokes = reference.map { s -> s.map { Offset(it.x * scale, it.y * scale) } }
  strokes.forEach { pts ->
    drawPath(polyline(pts), color, style = StrokeStyle(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
  // Direction arrows and numbered start dots go on top of every stroke so none get hidden.
  strokes.forEachIndexed { i, pts ->
    val start = pts.first()
    val dir = unit(pts[minOf(3, pts.lastIndex)] - start)
    val normal = Offset(-dir.y, dir.x)
    drawArrow(pts, width)
    drawCircle(Garden.Hojicha, width * 0.42f, start)
    val label = measurer.measure(
      "${i + 1}",
      TextStyle(fontFamily = ZenKaku, fontWeight = FontWeight.Bold, fontSize = if (dense) 10.sp else 14.sp, color = Garden.DarkHojicha),
    )
    val at = start - dir * (width * 1.1f) + normal * (width * 0.9f)
    drawText(label, topLeft = at - Offset(label.size.width / 2f, label.size.height / 2f))
  }
}

/** A small chevron part-way along the stroke, pointing the way to draw it. */
private fun DrawScope.drawArrow(pts: List<Offset>, width: Float) {
  if (pts.size < 6) return
  val i = (pts.size * 0.45f).toInt().coerceIn(2, pts.size - 3)
  val tip = pts[i]
  val dir = unit(pts[i + 2] - pts[i - 2])
  if (dir == Offset.Zero) return
  val normal = Offset(-dir.y, dir.x)
  val back = tip - dir * (width * 0.9f)
  val arrow = Path().apply {
    moveTo((back + normal * (width * 0.6f)).x, (back + normal * (width * 0.6f)).y)
    lineTo(tip.x, tip.y)
    lineTo((back - normal * (width * 0.6f)).x, (back - normal * (width * 0.6f)).y)
  }
  drawPath(arrow, Garden.Hojicha, style = StrokeStyle(width * 0.28f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun polyline(pts: List<Offset>) = Path().apply {
  moveTo(pts[0].x, pts[0].y)
  pts.drop(1).forEach { lineTo(it.x, it.y) }
}

private fun unit(v: Offset): Offset {
  val len = hypot(v.x, v.y)
  return if (len == 0f) Offset.Zero else v / len
}
