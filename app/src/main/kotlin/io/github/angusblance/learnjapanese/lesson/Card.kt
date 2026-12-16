package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.Tuning
import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.SkillStat
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** One kana in one skill, e.g. か · Writing (S-028). Auto picks cards, and the card's skill is the question type. */
data class Card(val kana: Kana, val skill: Skill)

/**
 * How likely each card is to be asked (S-028 §1). Pure functions, no state; the numbers live in [Tuning].
 *
 * `w = (1.1 − s)^WEAKNESS_POWER × focus + OVERDUE_WEIGHT × max(0, t / rest(s) − 1)`, capped at `W_MAX`,
 * with `rest(s) = REST_BASE^s` days. Weak cards come up a lot; known ones hardly at all until they've
 * rested longer than their score earns, then more and more.
 */
object CardWeights {
  const val DAY_MS = 24L * 60 * 60 * 1000

  /** Days a card with score [s] can rest before it's overdue. */
  fun rest(s: Float): Float = Tuning.REST_BASE.pow(s)

  /** The weight of a card with score [s], last asked [days] ago, with in-lesson [focus] (×4 after a miss). */
  fun weight(s: Float, days: Float, focus: Float = 1f): Float {
    val weakness = (1.1f - s).coerceAtLeast(0f).pow(Tuning.WEAKNESS_POWER) * focus
    val overdue = Tuning.OVERDUE_WEIGHT * max(0f, days / rest(s) - 1f)
    return min(weakness + overdue, Tuning.W_MAX)
  }

  /** Days since [stat] was last asked; 0 if never (a never-asked card isn't overdue, it's new). */
  fun daysSince(stat: SkillStat, now: Long): Float =
    if (stat.lastPracticed <= 0L) 0f else (now - stat.lastPracticed).coerceAtLeast(0L) / DAY_MS.toFloat()

  fun weight(stat: SkillStat, now: Long, focus: Float = 1f): Float = weight(stat.score, daysSince(stat, now), focus)

  /** Whether the card has rested longer than its score earns. */
  fun overdue(stat: SkillStat, now: Long): Boolean = stat.attempts > 0 && daysSince(stat, now) > rest(stat.score)

  /**
   * The skills [kana] has cards for now, in the order lessons unlock them: Reading, then Recall and
   * Typing once Reading is 30% (or just introduced), Listening once Reading is 50% (and there's a
   * voice), and one drawing card: Tracing until it's solid, then Writing. Past
   * [Tuning.CHOICE_UNTIL] there are no Reading/Recall cards; typing and drawing credit them (S-025).
   */
  fun skills(kana: Kana, p: KanaProgress, listening: Boolean, justIntroduced: Boolean = false): List<Skill> = buildList {
    val easyOk = p.overallFor(kana) < Tuning.CHOICE_UNTIL
    val reading = p.score(Skill.RECOGNIZE)
    if (easyOk) add(Skill.RECOGNIZE)
    if (justIntroduced || !easyOk || reading >= 0.3f) { if (easyOk) add(Skill.RECALL); add(Skill.TYPE) }
    if (listening && Skill.LISTEN in kana.skills && reading >= 0.5f) add(Skill.LISTEN)
    if (kana.drawable) add(if (p.score(Skill.DRAW_GUIDED) < Tuning.GHOST_UNTIL) Skill.DRAW_GUIDED else Skill.DRAW)
  }

  /**
   * A kana's weight: the sum of its cards' weights, ×[Tuning.LAPSE_BOOST] for a couple of days after a
   * skill slipped from known, ×[Tuning.MIXUP_BOOST] for a week after it was mixed up with another kana.
   */
  fun kanaWeight(kana: Kana, p: KanaProgress, now: Long, listening: Boolean, focus: Float = 1f, justIntroduced: Boolean = false): Float {
    val cards = skills(kana, p, listening, justIntroduced).sumOf { weight(p.stat(it), now, focus).toDouble() }.toFloat()
    return cards * boost(p, now)
  }

  /** The slip and mix-up boosts for a kana (1 if neither applies). */
  fun boost(p: KanaProgress, now: Long): Float {
    val slipped = p.skills.values.any { it.lastLapse > 0 && now - it.lastLapse < Tuning.LAPSE_DAYS * DAY_MS }
    return (if (slipped) Tuning.LAPSE_BOOST else 1f) * (if (recentMixUps(p, now).isNotEmpty()) Tuning.MIXUP_BOOST else 1f)
  }

  /** Kana this one was mixed up with in the last [Tuning.MIXUP_DAYS] days. */
  fun recentMixUps(p: KanaProgress, now: Long): List<String> =
    p.mixUps.filterValues { now - it < Tuning.MIXUP_DAYS * DAY_MS }.keys.toList()
}
