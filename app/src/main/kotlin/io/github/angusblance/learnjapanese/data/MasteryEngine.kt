package io.github.angusblance.learnjapanese.data

import io.github.angusblance.learnjapanese.Tuning
import kotlin.math.min
import kotlin.math.pow

/** The numbers for [MasteryEngine] (S-024). Defaults come from [Tuning]: change them there. */
data class MasteryParams(
  /** Share of the gap to 100% that a first right answer closes. */
  val baseGain: Float = Tuning.BASE_GAIN,
  /** Each right answer already in a row adds this much of [baseGain] again. */
  val streakBoost: Float = Tuning.STREAK_BOOST,
  val maxGain: Float = Tuning.MAX_GAIN,
  /** Share of the score a first wrong answer takes away. */
  val baseLoss: Float = Tuning.BASE_LOSS,
  /** Each wrong answer already in a row multiplies the loss by this. */
  val missMultiplier: Float = Tuning.MISS_MULTIPLIER,
  val maxLoss: Float = Tuning.MAX_LOSS,
  /** A score this high counts as known: dropping from here is a lapse. */
  val known: Float = Tuning.KNOWN,
  /** Kana not practised for this many days come up more often (never fades the score itself). */
  val staleAfterDays: Int = Tuning.STALE_AFTER_DAYS,
  val staleBoost: Float = Tuning.STALE_BOOST,
)

/**
 * How one answer changes a skill score (S-024). The owner's rule: scores move by percentages, so
 * they never go below 0 or above 100%, and a wrong answer costs little when you barely know it.
 *
 *  - right: `s + G × (1 − s)`, with `G = min(baseGain × (1 + streakBoost × r), maxGain)`
 *  - wrong: `s × (1 − L)`, with `L = min(baseLoss × missMultiplier^m, maxLoss)`
 *
 * where r and m are the right and wrong answers already in a row for that skill. With the default
 * numbers: new kana, right ×5: 0 → 20 → 40 → 58 → 73 → 84%. Known kana, wrong ×3: 100 → 75 → 45 → 16%.
 */
object MasteryEngine {
  val DEFAULT = MasteryParams()

  fun gain(streak: Int, p: MasteryParams = DEFAULT): Float = min(p.baseGain * (1 + p.streakBoost * streak), p.maxGain)

  fun loss(misses: Int, p: MasteryParams = DEFAULT): Float = min(p.baseLoss * p.missMultiplier.pow(misses), p.maxLoss)

  /**
   * The stat after one answer. [quality] (0..1) grades answers like drawings: a right answer gains
   * that share of the usual gain, and a wrong one loses `1 − quality` of the usual loss.
   */
  fun update(old: SkillStat, correct: Boolean, now: Long, quality: Float? = null, p: MasteryParams = DEFAULT): SkillStat =
    if (correct) {
      val q = (quality ?: 1f).coerceIn(0f, 1f)
      old.copy(
        score = (old.score + gain(old.streak, p) * q * (1 - old.score)).coerceIn(0f, 1f),
        attempts = old.attempts + 1, correct = old.correct + 1, lastPracticed = now,
        streak = old.streak + 1, misses = 0,
      )
    } else {
      val severity = 1f - (quality ?: 0f).coerceIn(0f, 1f)
      old.copy(
        score = (old.score * (1 - loss(old.misses, p) * severity)).coerceIn(0f, 1f),
        attempts = old.attempts + 1, lastPracticed = now,
        streak = 0, misses = old.misses + 1,
        lapses = old.lapses + if (old.score >= p.known) 1 else 0,
        lastLapse = if (old.score >= p.known) now else old.lastLapse,
      )
    }

  /**
   * How much more likely a kana is to be asked in Stages mode because it hasn't been practised for a
   * while (Mixed lessons, custom lessons and runs use the card weights' overdue term instead, S-028).
   * Never-practised kana (lastPracticed 0) get no boost: they come in through "new kana" instead.
   */
  fun staleness(lastPracticed: Long, now: Long, p: MasteryParams = DEFAULT): Float {
    if (lastPracticed <= 0L) return 1f
    val days = (now - lastPracticed) / DAY_MS
    return if (days >= p.staleAfterDays) p.staleBoost else 1f
  }

  private const val DAY_MS = 24L * 60 * 60 * 1000
}
