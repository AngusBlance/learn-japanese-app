package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.Tuning
import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.Skill
import kotlin.random.Random

/** What the [QuestionPicker] wants asked next: one card, or one of the fixed slot kinds. Never UI. */
sealed interface Pick {
  /** One kana in one skill. [checkup] marks a weekly check-up or a never-tried skill (S-028 §3.1–3.2). */
  data class Single(val card: Card, val checkup: Boolean = false) : Pick
  /** Match romaji to kana, from these kana (all under the choice line). */
  data class Pairs(val kana: List<Kana>) : Pick
  /** A real word made from these kana (a short typing run if there's none). */
  data class Word(val kana: List<Kana>) : Pick
  /** A long typing run over these kana. */
  data class LongRun(val kana: List<Kana>) : Pick
}

/**
 * Decides which card comes next in a Mixed lesson (S-028 §2–3). It combines:
 * - the fixed slots: Pairs every 5th, a word every 7th (a long run every 14th), drawing at least
 *   every [Tuning.DRAW_MIN_EVERY] and at most every [Tuning.DRAW_MAX_EVERY] questions;
 * - the [WorkingSet]: a few kana with learning steps, so a weak kana comes back within a few questions;
 * - check-ups for kana not seen for a week and skills never tried, early in the lesson;
 * - [Tuning.OUTSIDE_SHARE] of questions from every kana by card weight, and a [Tuning.LUCKY_DIP];
 * - new kana joining, when few kana are in progress and not too many cards are overdue.
 *
 * [pool] is every kana the lesson may ask, started or new, in table order. With [gateNew] (Auto) new
 * kana come in only under the in-progress and overdue limits, at most [maxNew]; without it (kana
 * chosen by the learner) any of them can join. Takes a [Random] and a clock, so tests repeat.
 */
class QuestionPicker(
  private val pool: List<Kana>,
  private val progressOf: (String) -> KanaProgress,
  private val listening: Boolean,
  private val random: Random,
  private val now: () -> Long,
  private val gateNew: Boolean,
  private val maxNew: Int,
  private val unlocked: (Kana) -> Boolean = { true },
  /** Asked for each question, so muting mid-lesson stops listening questions (S-022, no sound on a Samsung tablet). */
  private val listeningNow: () -> Boolean = { listening },
) {
  val set = WorkingSet(random = random)
  private val byChar = pool.associateBy { it.char }
  private val introduced = mutableSetOf<String>()
  private val newcomers = mutableListOf<Kana>()
  private val wantIn = ArrayDeque<String>()
  private val checkups: ArrayDeque<Card>

  /** Questions picked so far; the number of the latest one. */
  var question = 0
    private set
  private var slot = 0
  private var last: Kana? = null
  /** As if a drawing came just before the lesson: the first can come at question 3, and one comes by question 5. */
  private var lastDrawAt = 0
  private var lastWasCheckup = false
  /** The kana the latest one-kana question was about: only its right answers move its learning steps. */
  private var target: Kana? = null

  init {
    require(pool.isNotEmpty())
    checkups = ArrayDeque(findCheckups())
    fill()
  }

  private fun p(k: Kana) = progressOf(k.char)
  private fun known(k: Kana) = p(k).overallFor(k)

  /** Started, or introduced in this lesson. */
  fun started(k: Kana): Boolean = !p(k).isNew || k.char in introduced
  private val startedPool: List<Kana> get() = pool.filter(::started)
  val members: List<Kana> get() = set.chars.mapNotNull { byChar[it] }

  /** New kana that joined since the last call: each needs its "New kana!" card before its first question. */
  fun takeNewcomers(): List<Kana> = newcomers.toList().also { newcomers.clear() }

  fun kanaWeight(k: Kana): Float =
    CardWeights.kanaWeight(k, p(k), now(), listeningNow(), set.boost(k.char), justIntroduced = k.char in introduced)

  fun next(): Pick {
    question++; slot++
    target = null
    fill()
    val started = startedPool
    // Fixed slots (§3.7). Pairs is an easy reading exercise, so only kana under the choice line (S-025).
    if (slot % 5 == 0 && started.size >= 3) {
      val easy = (members + started.sortedByDescending(::kanaWeight)).distinct().filter { known(it) < Tuning.CHOICE_UNTIL }
      return if (easy.size >= 3) Pick.Pairs(easy.take(7)) else Pick.LongRun(runKana())
    }
    if (slot % 7 == 0) return if (slot % 14 == 0) Pick.LongRun(runKana()) else Pick.Word(runKana())

    val sinceDraw = question - lastDrawAt
    val drawOk = sinceDraw >= Tuning.DRAW_MAX_EVERY
    if (sinceDraw >= Tuning.DRAW_MIN_EVERY) forcedDrawing()?.let { return it }

    // Check-ups come early (from question 2, every other question); a due kana can wait one question.
    if (checkups.isNotEmpty() && question >= 2 && !lastWasCheckup) {
      val c = checkups.first()
      val drawing = c.skill == Skill.DRAW || c.skill == Skill.DRAW_GUIDED
      if (c.kana.char in set || c.kana == last) checkups.removeFirst()
      else if (!drawing || drawOk) { checkups.removeFirst(); return single(c, checkup = true) }
    }

    set.due(question, last?.char)?.let { c -> byChar[c]?.let { return single(cardFor(it, drawOk)) } }

    val r = random.nextFloat()
    val others = started.filter { it != last }.ifEmpty { started }
    val inSet = members.filter { it != last }
    return when {
      r < Tuning.LUCKY_DIP -> single(cardFor(others.random(random), drawOk))
      r < Tuning.LUCKY_DIP + Tuning.OUTSIDE_SHARE || inSet.isEmpty() -> single(outsideCard(others, drawOk))
      else -> single(cardFor(random.weighted(inSet, ::kanaWeight), drawOk))
    }
  }

  /** How a question on [k] went. A kana missed outside the set (or failing its follow-up) joins it. */
  fun onAnswer(k: Kana, correct: Boolean) {
    if (set.onAnswer(k.char, correct, question, counts = k == target) && k.char !in wantIn && k in pool) wantIn += k.char
  }

  /** A kana for a typing run or a word: working set and started kana by weight, never [avoid] twice running. */
  fun runPick(from: List<Kana>, avoid: Kana?): Kana =
    random.weighted(from.filter { it != avoid }.ifEmpty { from }, ::kanaWeight)

  private fun runKana(): List<Kana> = (members + startedPool).distinct()

  /** Joins kana while there's room: kana that want back in first (even past the limit), then new kana, then by weight. */
  private fun fill() {
    var joined = 0
    while (wantIn.isNotEmpty()) {
      val c = wantIn.removeFirst()
      if (c !in set) { set.join(c, question + 1 + 2 * joined++) }
    }
    while (set.hasRoom) {
      val k = newKana()?.also { introduced += it.char; newcomers += it } ?: poolDraw() ?: break
      set.join(k.char, question + 1 + 2 * joined++)
    }
  }

  /**
   * Whether [k] still counts as being learned, holding back new kana: under the choice line overall,
   * or not yet recalled and written well enough ([Tuning.NEW_NEEDS], owner 2026-12-16).
   */
  private fun stillLearning(k: Kana): Boolean {
    if (known(k) < Tuning.CHOICE_UNTIL) return true
    return Tuning.NEW_NEEDS.any { (skill, needs) -> skill in k.skills && p(k).score(skill) < needs }
  }

  /** The next new kana in table order, if one may come in now (§3.6). */
  private fun newKana(): Kana? {
    if (introduced.size >= maxNew) return null
    val next = pool.firstOrNull { p(it).isNew && it.char !in introduced && unlocked(it) } ?: return null
    if (gateNew) {
      val inProgress = startedPool.count(::stillLearning)
      if (inProgress >= Tuning.IN_PROGRESS || overdueCards() > Tuning.MAX_OVERDUE_FOR_NEW) return null
    }
    return next
  }

  /**
   * A started kana for the working set, by weight; kana that settled this lesson only once nothing
   * else is left. Kana waiting for a check-up get that quick question instead.
   */
  private fun poolDraw(): Kana? {
    val waiting = checkups.map { it.kana }
    val outside = startedPool.filter { it.char !in set && it !in waiting }
    val fresh = outside.filter { it.char !in set.settled }
    if (fresh.isNotEmpty()) return random.weighted(fresh, ::kanaWeight)
    // Everything has settled: let one back in only if the set would otherwise be empty.
    return if (set.chars.isEmpty() && outside.isNotEmpty()) random.weighted(outside, ::kanaWeight) else null
  }

  /** Known cards (≥ [Tuning.KNOWN]) that have rested longer than they've earned: old kana slipping. */
  fun overdueCards(): Int = startedPool.sumOf { k ->
    CardWeights.skills(k, p(k), listeningNow()).count { p(k).score(it) >= Tuning.KNOWN && CardWeights.overdue(p(k).stat(it), now()) }
  }

  /** Weekly check-ups first (oldest first), then never-tried skills of kana past the choice line (§3.1–3.2). */
  private fun findCheckups(): List<Card> {
    val t = now()
    val stale = startedPool
      .filter { p(it).lastPracticed > 0 && t - p(it).lastPracticed >= Tuning.CHECKUP_DAYS * CardWeights.DAY_MS }
      .sortedBy { p(it).lastPracticed }
      .map { k -> Card(k, CardWeights.skills(k, p(k), listeningNow()).minBy { p(k).score(it) }) }
    val neverTried = startedPool
      .filter { known(it) >= Tuning.CHOICE_UNTIL }
      .mapNotNull { k -> CardWeights.skills(k, p(k), listeningNow()).firstOrNull { p(k).stat(it).attempts == 0 }?.let { Card(k, it) } }
    return (stale + neverTried).distinctBy { it.kana }.take(Tuning.MAX_CHECKUPS)
  }

  /** A drawing question when it's been [Tuning.DRAW_MIN_EVERY] questions: a due kana if it can be drawn, else by drawing weight. */
  private fun forcedDrawing(): Pick? {
    val due = set.due(question, last?.char)?.let { byChar[it] }?.takeIf { it.drawable }
    val k = due
      ?: members.filter { it.drawable && it != last }.takeIf { it.isNotEmpty() }?.let { random.weighted(it, ::drawWeight) }
      ?: startedPool.filter { it.drawable && it != last }.takeIf { it.isNotEmpty() }?.let { random.weighted(it, ::drawWeight) }
      ?: return null
    return single(Card(k, drawSkill(k)))
  }

  private fun drawSkill(k: Kana): Skill = if (p(k).score(Skill.DRAW_GUIDED) < Tuning.GHOST_UNTIL) Skill.DRAW_GUIDED else Skill.DRAW

  private fun drawWeight(k: Kana): Float = CardWeights.weight(p(k).stat(drawSkill(k)), now(), set.boost(k.char))

  /** Which of [k]'s cards to ask, by card weight; no drawing if one was too recent. */
  private fun cardFor(k: Kana, drawOk: Boolean): Card {
    val all = CardWeights.skills(k, p(k), listeningNow(), justIntroduced = k.char in introduced)
    val skills = if (drawOk) all else all.filter { it != Skill.DRAW && it != Skill.DRAW_GUIDED }.ifEmpty { all }
    return Card(k, random.weighted(skills) { CardWeights.weight(p(k).stat(it), now(), set.boost(k.char)) })
  }

  /** A card from every started kana by card weight (§2 "outside the set"). */
  private fun outsideCard(from: List<Kana>, drawOk: Boolean): Card {
    val cards = from.flatMap { k ->
      CardWeights.skills(k, p(k), listeningNow(), justIntroduced = k.char in introduced)
        .filter { drawOk || (it != Skill.DRAW && it != Skill.DRAW_GUIDED) }
        .map { Card(k, it) }
    }
    if (cards.isEmpty()) return cardFor(from.random(random), drawOk)
    return random.weighted(cards) { c ->
      CardWeights.weight(p(c.kana).stat(c.skill), now(), set.boost(c.kana.char)) * CardWeights.boost(p(c.kana), now())
    }
  }

  private fun single(card: Card, checkup: Boolean = false): Pick.Single {
    last = card.kana; target = card.kana; lastWasCheckup = checkup
    if (card.skill == Skill.DRAW || card.skill == Skill.DRAW_GUIDED) lastDrawAt = question
    return Pick.Single(card, checkup)
  }
}
