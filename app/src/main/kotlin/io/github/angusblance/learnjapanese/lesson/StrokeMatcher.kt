package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.data.Pt
import io.github.angusblance.learnjapanese.data.Stroke
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class StrokeMatch(
  /** 0..1 how closely the drawing matches the correct character. */
  val score: Float,
  /** Shape score of each stroke, in the order drawn (if the count is wrong: of each correct stroke). */
  val strokeScores: List<Float>,
  /** Plain-language problems, e.g. "Stroke 2 is drawn backwards". */
  val issues: List<String>,
  val countOk: Boolean = true,
  val orderOk: Boolean = true,
  val directionOk: Boolean = true,
  /** Which correct stroke each drawn one was meant to be, by index; empty if the count is wrong. */
  val meant: List<Int> = emptyList(),
) {
  val passed: Boolean get() = score >= StrokeMatcher.PASS
  /** Right number of strokes, in the right direction. A wrong order is only a warning (S-037). */
  val structureOk: Boolean get() = countOk && directionOk
}

/**
 * Scores a drawn character against the correct (KanjiVG) strokes, without ML. Version 2.
 *
 * Real handwriting differs from KanjiVG mostly in proportions and layout (a compact き, a long
 * tail on い), not in what each stroke looks like. So each stroke's **shape** is compared on its
 * own scale (centred and scaled by its own size, matched with dynamic time warping so speed and
 * point spacing don't matter), and the **layout** (where stroke centres sit relative to each other)
 * is checked separately and leniently. Score = 65% shape + 35% layout.
 *
 * Stroke order and direction are only flagged when they're clearly wrong: another order must fit
 * clearly better (in shape, or in shape and layout together, so swapped look-alike strokes like ニ's
 * two lines are caught), or a stroke must match clearly better reversed. A wrong count or direction caps
 * the score just under a pass. A wrong order is only a warning (S-037): each drawn stroke is then
 * scored against the one it was meant to be, so the score is the same in any order.
 *
 * Weakness (measured in tools/handwriting_bench): it's lenient on look-alike kana (ね/れ/わ, る/ろ,
 * し/く), because a stroke's own-scale shape hides small endings like a loop. In the app,
 * [DrawingJudge] pairs it with ML Kit, which reads the character, to close that gap.
 * The Python twin used by the bench is `ours_v2` in tools/handwriting_bench/markers.py; keep them in step.
 */
object StrokeMatcher {
  const val PASS = 0.6f
  /** Highest score for a wrong stroke count or direction: always just under a pass. */
  const val STRUCTURE_CAP = 0.55f
  private const val POINTS = 32
  private const val BAND = 6
  /** Smallest stroke radius (fraction of character size) used for scaling, so dots don't blow up. */
  private const val RADIUS_FLOOR = 0.06f
  /** Mean DTW distance (in stroke radii) at which a stroke's shape scores 0. */
  private const val SHAPE_ZERO = 0.55f
  /** Mean stroke-centre error (fraction of character size) at which layout scores 0. */
  private const val LAYOUT_ZERO = 0.3f
  /**
   * How much better another stroke order must fit before the drawing is called out of order: in
   * shape alone, or in shape + [ORDER_LAYOUT_WEIGHT] × layout (for look-alike strokes, S-031).
   * Correct drawings on the bench (natural and messy, 1,880) fit another order at most 0.097 better
   * (all voiced kana), and wrong-order look-alike swaps at least 0.095, mostly over 0.15.
   */
  private const val ORDER_MARGIN = 0.12f
  /** Weight of layout against shape when comparing stroke orders. */
  private const val ORDER_LAYOUT_WEIGHT = 0.5f
  /** Stroke order is checked for up to this many strokes (5,040 orders); ぎ, ぶ and ぼ have 6. */
  private const val MAX_ORDER_STROKES = 7
  /**
   * Kanji (S-037): how much better the drawn strokes must fit in another order, summed over the
   * strokes, not averaged, so two swapped strokes count the same in 二 (2 strokes) and 語 (14).
   * On simulated kanji (all 80), correct natural drawings fit another order at most 0.26 better
   * (0.3% over this mark), and neighbouring strokes swapped in a perfect one at least 0.40.
   */
  private const val KANJI_ORDER_MARGIN = 0.25f
  /** Shown for a drawing in the wrong order, right or wrong otherwise. */
  const val ORDER_WARNING = "Watch the stroke order: follow the numbers. It didn't change your score."
  /** Pause put between strokes by [inOrder]. */
  private const val STROKE_GAP_MS = 200L
  private const val BACKWARDS_MARGIN = 0.25f
  private const val MIN_STROKE_FOR_DIRECTION = 0.07f
  private const val OFF_BELOW = 0.45f

  /**
   * [ticks]: how many strokes at the end are dakuten ticks ([io.github.angusblance.learnjapanese.data.Kana.dakutenTicks]).
   * Their order isn't marked: the two ticks drawn right one first count as the right order.
   * [kanji]: check the order the way that works for any number of strokes ([kanjiPairs]).
   */
  fun match(user: List<Stroke>, reference: List<Stroke>, ticks: Int = 0, kanji: Boolean = false): StrokeMatch {
    val u = charNorm(user.filter { it.isNotEmpty() })
    val r = charNorm(reference)
    if (u.isEmpty()) return StrokeMatch(0f, List(r.size) { 0f }, listOf("Nothing drawn yet"), countOk = false)

    if (u.size != r.size) {
      val sims = r.map { ref -> u.maxOf { s -> shape(s, ref).let { max(it.first, it.second) } } }
      return StrokeMatch(
        score = min(0.5f, 0.8f * sims.sum() / max(u.size, r.size)),
        strokeScores = sims,
        issues = listOf("This ${if (kanji) "kanji" else "kana"} has ${r.size} stroke${if (r.size == 1) "" else "s"}, you drew ${u.size}"),
        countOk = false,
      )
    }

    val n = r.size
    val fwd = Array(n) { FloatArray(n) }
    val bwd = Array(n) { FloatArray(n) }
    for (i in 0 until n) for (j in 0 until n) shape(u[i], r[j]).let { fwd[i][j] = it.first; bwd[i][j] = it.second }

    val inOrderPairs = (0 until n).toList()
    // Which correct stroke each drawn one is marked against: as drawn, unless the order is wrong.
    var pairs = inOrderPairs
    var orderOk = true
    if (kanji) {
      pairs = kanjiPairs(fwd, bwd, centres(u), centres(r))
      orderOk = pairs == inOrderPairs
    } else if (n in 2..MAX_ORDER_STROKES) {
      val inOrder = (0 until n).map { fwd[it][it] }.average().toFloat()
      val uc = centres(u)
      val rc = centres(r)
      fun fit(p: List<Int>) = (0 until n).map { fwd[it][p[it]] }.average().toFloat() + ORDER_LAYOUT_WEIGHT * layoutOf(uc, p.map { rc[it] })
      val inOrderList = (0 until n).toList()
      // Right orders: as written, and with the two dakuten ticks either way round.
      val rightOrders = if (ticks == 2 && n >= 3) listOf(inOrderList, inOrderList.dropLast(2) + listOf(n - 1, n - 2)) else listOf(inOrderList)
      val best = permutations(n).maxBy { fit(it) }
      val permShape = (0 until n).map { fwd[it][best[it]] }.average().toFloat()
      // Look-alike strokes (ニ's two lines, ミ, き's two across strokes) fit each other's shape equally
      // well, so shape alone can't see them swapped; where they sit (layout) can.
      if (best !in rightOrders && (permShape > inOrder + ORDER_MARGIN || fit(best) > rightOrders.maxOf { fit(it) } + ORDER_MARGIN)) {
        // Pair strokes whichever way they were drawn, so a backwards one is caught as backwards.
        val meant = permutations(n).maxBy { p ->
          (0 until n).map { max(fwd[it][p[it]], bwd[it][p[it]]) }.average().toFloat() + ORDER_LAYOUT_WEIGHT * layoutOf(uc, p.map { rc[it] })
        }
        pairs = meant
        orderOk = meant in rightOrders
      }
    }

    val issues = mutableListOf<String>()
    var directionOk = true
    for (i in 0 until n) {
      val j = pairs[i]
      if (bwd[i][j] > fwd[i][j] + BACKWARDS_MARGIN && length(u[i]) > MIN_STROKE_FOR_DIRECTION) {
        directionOk = false
        issues += "Stroke ${j + 1} is drawn backwards"
      }
    }

    val perStroke = (0 until n).map { fwd[it][pairs[it]] }
    if (directionOk) perStroke.forEachIndexed { i, s -> if (s < OFF_BELOW) issues += "Stroke ${pairs[i] + 1} is off" }
    if (!orderOk) issues += ORDER_WARNING
    val rc = centres(r)
    val raw = 0.65f * perStroke.average().toFloat() + 0.35f * layoutOf(centres(u), pairs.map { rc[it] })
    return StrokeMatch(
      score = if (directionOk) raw else min(raw, STRUCTURE_CAP),
      strokeScores = perStroke,
      issues = issues,
      orderOk = orderOk,
      directionOk = directionOk,
      meant = pairs,
    )
  }

  /**
   * The drawing as if its strokes had been drawn in the right order, with [times] to match, for ML
   * Kit: it reads stroke order too, and misread 28% of the bench's good kana drawn out of order.
   * Unchanged if the order was right.
   */
  fun inOrder(match: StrokeMatch, strokes: List<Stroke>, times: List<List<Long>>): Pair<List<Stroke>, List<List<Long>>> {
    if (match.orderOk || match.meant.size != strokes.size || times.size != strokes.size) return strokes to times
    val order = match.meant.indices.sortedBy { match.meant[it] }
    var start = times.first().firstOrNull() ?: 0L
    val retimed = order.map { i ->
      val from = times[i].firstOrNull() ?: 0L
      times[i].map { it - from + start }.also { start = (it.lastOrNull() ?: start) + STROKE_GAP_MS }
    }
    return order.map { strokes[it] } to retimed
  }

  /**
   * Which correct stroke each drawn one is: the order drawn, unless another fits clearly better. Trying every order, as for kana, is
   * impossible for kanji (語's 14 strokes have 87 billion), so this finds the best pairing of drawn
   * and correct strokes directly and asks if it fits clearly better than the order drawn. Same
   * measure as kana: each stroke's shape + [ORDER_LAYOUT_WEIGHT] × where it sits. A stroke
   * drawn backwards still pairs with its own correct stroke, so it's caught as backwards.
   */
  private fun kanjiPairs(fwd: Array<FloatArray>, bwd: Array<FloatArray>, uc: List<Pt>, rc: List<Pt>): List<Int> {
    val um = centre(uc); val rm = centre(rc)
    val cost = Array(uc.size) { i ->
      FloatArray(rc.size) { j ->
        val off = hypot((uc[i].x - um.x) - (rc[j].x - rm.x), (uc[i].y - um.y) - (rc[j].y - rm.y))
        ORDER_LAYOUT_WEIGHT * off / LAYOUT_ZERO - max(fwd[i][j], bwd[i][j])
      }
    }
    val best = assign(cost)
    val gain = uc.indices.map { cost[it][it] - cost[it][best[it]] }.sum()
    return if (gain > KANJI_ORDER_MARGIN) best.toList() else uc.indices.toList()
  }

  /** The Hungarian algorithm: which column each row takes so the total [cost] (square) is least. */
  internal fun assign(cost: Array<FloatArray>): IntArray {
    val n = cost.size
    val u = FloatArray(n + 1); val v = FloatArray(n + 1)
    val rowOf = IntArray(n + 1); val way = IntArray(n + 1)
    for (i in 1..n) {
      rowOf[0] = i
      var j0 = 0
      val least = FloatArray(n + 1) { Float.POSITIVE_INFINITY }
      val used = BooleanArray(n + 1)
      do {
        used[j0] = true
        val i0 = rowOf[j0]
        var delta = Float.POSITIVE_INFINITY
        var j1 = 0
        for (j in 1..n) if (!used[j]) {
          val c = cost[i0 - 1][j - 1] - u[i0] - v[j]
          if (c < least[j]) { least[j] = c; way[j] = j0 }
          if (least[j] < delta) { delta = least[j]; j1 = j }
        }
        for (j in 0..n) if (used[j]) { u[rowOf[j]] += delta; v[j] -= delta } else least[j] -= delta
        j0 = j1
      } while (rowOf[j0] != 0)
      do { val j1 = way[j0]; rowOf[j0] = rowOf[j1]; j0 = j1 } while (j0 != 0)
    }
    return IntArray(n).also { for (j in 1..n) it[rowOf[j] - 1] = j - 1 }
  }

  /** Centre the whole character on its bounding box and scale its longer side to 1. */
  private fun charNorm(strokes: List<Stroke>): List<Stroke> {
    val all = strokes.flatten()
    if (all.isEmpty()) return emptyList()
    val minX = all.minOf { it.x }; val maxX = all.maxOf { it.x }
    val minY = all.minOf { it.y }; val maxY = all.maxOf { it.y }
    val size = max(max(maxX - minX, maxY - minY), 1e-6f)
    val cx = (minX + maxX) / 2; val cy = (minY + maxY) / 2
    return strokes.map { s -> s.map { Pt((it.x - cx) / size, (it.y - cy) / size) } }
  }

  /** Forward and backward shape similarity (0..1) of one drawn stroke against one correct stroke. */
  private fun shape(user: Stroke, ref: Stroke): Pair<Float, Float> {
    val a = strokeNorm(user)
    val b = strokeNorm(ref)
    val f = max(0f, 1 - dtw(a, b) / SHAPE_ZERO)
    val back = max(0f, 1 - dtw(a.asReversed(), b) / SHAPE_ZERO)
    return f to back
  }

  private fun strokeNorm(s: Stroke): List<Pt> {
    val p = resample(s, POINTS)
    val cx = p.map { it.x }.average().toFloat()
    val cy = p.map { it.y }.average().toFloat()
    val r = max(sqrt(p.map { (it.x - cx) * (it.x - cx) + (it.y - cy) * (it.y - cy) }.average()).toFloat(), RADIUS_FLOOR)
    return p.map { Pt((it.x - cx) / r, (it.y - cy) / r) }
  }

  private fun dtw(a: List<Pt>, b: List<Pt>): Float {
    val n = a.size; val m = b.size
    val d = Array(n + 1) { FloatArray(m + 1) { Float.POSITIVE_INFINITY } }
    d[0][0] = 0f
    for (i in 1..n) {
      for (j in max(1, i - BAND)..min(m, i + BAND)) {
        val c = hypot(a[i - 1].x - b[j - 1].x, a[i - 1].y - b[j - 1].y)
        d[i][j] = c + min(d[i - 1][j], min(d[i][j - 1], d[i - 1][j - 1]))
      }
    }
    return d[n][m] / (n + m)
  }

  private fun centres(strokes: List<Stroke>) = strokes.map { centre(resample(it, POINTS)) }

  /** 0..1: do the stroke centres sit in the same places relative to each other? */
  private fun layoutOf(uc: List<Pt>, rc: List<Pt>): Float {
    if (uc.size <= 1) return 1f
    val um = centre(uc); val rm = centre(rc)
    val err = uc.indices.map { i -> hypot((uc[i].x - um.x) - (rc[i].x - rm.x), (uc[i].y - um.y) - (rc[i].y - rm.y)) }.average().toFloat()
    return max(0f, 1 - err / LAYOUT_ZERO)
  }

  private fun centre(p: List<Pt>) = Pt(p.map { it.x }.average().toFloat(), p.map { it.y }.average().toFloat())

  private fun length(s: Stroke) = s.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum()

  fun resample(s: Stroke, n: Int): List<Pt> {
    if (s.size < 2) return List(n) { s.firstOrNull() ?: Pt(0f, 0f) }
    val cum = FloatArray(s.size)
    for (i in 1 until s.size) cum[i] = cum[i - 1] + hypot(s[i].x - s[i - 1].x, s[i].y - s[i - 1].y)
    val total = cum.last()
    if (total == 0f) return List(n) { s[0] }
    var k = 1
    return List(n) { idx ->
      val t = total * idx / (n - 1)
      while (k < s.size - 1 && cum[k] < t) k++
      val seg = cum[k] - cum[k - 1]
      val f = if (seg == 0f) 0f else ((t - cum[k - 1]) / seg).coerceIn(0f, 1f)
      Pt(s[k - 1].x + f * (s[k].x - s[k - 1].x), s[k - 1].y + f * (s[k].y - s[k - 1].y))
    }
  }

  private fun permutations(n: Int): List<List<Int>> {
    if (n == 1) return listOf(listOf(0))
    return permutations(n - 1).flatMap { p -> (0..p.size).map { i -> p.toMutableList().apply { add(i, n - 1) } } }
  }
}
