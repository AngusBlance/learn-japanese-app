package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.Tuning
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.Phrase
import io.github.angusblance.learnjapanese.data.Skill
import kotlin.random.Random

/** How a phrase question asks (S-007). */
enum class PhraseMode(val skill: Skill) {
  /** See the phrase in kana, pick its meaning. */
  MEANING(Skill.RECOGNIZE),
  /** See the meaning, pick the phrase. */
  PHRASE(Skill.RECALL),
  /** Hear it, pick the phrase. */
  LISTEN(Skill.LISTEN),
}

/** One question in a Words practice lesson. */
sealed interface PhraseExercise {
  /** "New phrase": shown with its meaning and note before its first question. Not scored. */
  data class Intro(val phrase: Phrase) : PhraseExercise
  data class Choice(val target: Phrase, val options: List<Phrase>, val mode: PhraseMode) : PhraseExercise
  /** See the phrase in kana, type its romaji. */
  data class Type(val target: Phrase) : PhraseExercise
}

/** A Words lesson as its screen sees it: practice ([PhraseLesson]) or review ([PhraseReview]), made a question at a time. */
interface PhraseSession {
  /** Questions (and "New phrase" cards) so far; can grow as the lesson goes. */
  val total: Int
  val done: Boolean
  fun next(): PhraseExercise
  /** How a question on [ph] went. */
  fun onAnswer(ph: Phrase, correct: Boolean)
}

/**
 * The Words review (S-010): the phrase cards due today, across every section, most overdue first
 * (see [Review]); a missed one comes back once a few questions later. Options come from every phrase.
 */
class PhraseReview(
  private val phrases: List<Phrase>,
  progressOf: (String) -> KanaProgress,
  listening: Boolean,
  length: Int,
  private val random: Random = Random.Default,
  now: Long = System.currentTimeMillis(),
  by: Long = Review.endOfDay(now),
  /** Asked for each question: muted mid-review, a Listening card is asked as Recall and stays due. */
  private val listeningNow: () -> Boolean = { listening },
) : PhraseSession {
  private val queue = ReviewQueue(Review.phraseCards(phrases, progressOf, listening, by, now), length, random)
  val isEmpty: Boolean get() = queue.isEmpty
  override val total: Int get() = queue.total
  override val done: Boolean get() = queue.done

  override fun next(): PhraseExercise {
    val card = queue.next()
    val skill = if (card.skill == Skill.LISTEN && !listeningNow()) Skill.RECALL else card.skill
    return PhraseLesson.exercise(card.item, skill) { PhraseLesson.options(card.item, emptyList(), phrases, random) }
  }

  override fun onAnswer(ph: Phrase, correct: Boolean) = queue.onAnswer(correct)
}

/**
 * A Words practice lesson over one section's [phrases], made a question at a time (S-007). It runs
 * on the same engine as the kana: answers are scored by [io.github.angusblance.learnjapanese.data.MasteryEngine],
 * each question is a card (phrase × skill) picked by [CardWeights], weak phrases come back through a
 * [WorkingSet] with learning steps, [Tuning.OUTSIDE_SHARE] of questions come from every started
 * phrase, plus a [Tuning.LUCKY_DIP]; new phrases come in, in book order, while fewer than
 * [Tuning.IN_PROGRESS] are under [Tuning.CHOICE_UNTIL], at most [Tuning.MAX_NEW] a lesson.
 * Phrases unseen for [Tuning.CHECKUP_DAYS] join the working set at the start.
 */
class PhraseLesson(
  private val phrases: List<Phrase>,
  private val progressOf: (String) -> KanaProgress,
  private val listening: Boolean,
  val length: Int,
  private val random: Random = Random.Default,
  private val now: () -> Long = System::currentTimeMillis,
  /** Asked for each question, so the mute button stops listening questions mid-lesson. */
  private val listeningNow: () -> Boolean = { listening },
) : PhraseSession {
  val set = WorkingSet(random = random)
  private val byId = phrases.associateBy { it.id }
  private val introduced = mutableSetOf<String>()
  private val wantIn = ArrayDeque<String>()
  private val queue = ArrayDeque<PhraseExercise>()
  private var made = 0
  private var last: Phrase? = null
  private var target: Phrase? = null
  private var introsShown = 0
  private val maxNew = if (length >= 50) Tuning.MAX_NEW_LONG else Tuning.MAX_NEW

  init {
    require(phrases.isNotEmpty())
    val t = now()
    started.filter { p(it).lastPracticed > 0 && t - p(it).lastPracticed >= Tuning.CHECKUP_DAYS * CardWeights.DAY_MS }
      .sortedBy { p(it).lastPracticed }.take(Tuning.MAX_CHECKUPS).forEach { wantIn += it.id }
  }

  private fun p(ph: Phrase) = progressOf(ph.key)

  /** % known for [ph]: the weighted average of its skills ([PHRASE_SKILLS]). */
  fun known(ph: Phrase): Float = known(p(ph))

  val started: List<Phrase> get() = phrases.filter { !p(it).isNew || it.id in introduced }
  val members: List<Phrase> get() = set.chars.mapNotNull { byId[it] }

  /** Questions plus "New phrase" cards so far. */
  override val total: Int get() = length + introsShown
  override val done: Boolean get() = made >= length && queue.isEmpty()

  override fun next(): PhraseExercise {
    queue.removeFirstOrNull()?.let { return it }
    made++
    val newcomers = fill()
    val ex = question()
    if (newcomers.isEmpty()) return ex
    introsShown += newcomers.size
    queue.addAll(newcomers.drop(1).map { PhraseExercise.Intro(it) }); queue.add(ex)
    return PhraseExercise.Intro(newcomers.first())
  }

  /** How a question on [ph] went: a miss brings it back soon; outside the set it joins. */
  override fun onAnswer(ph: Phrase, correct: Boolean) {
    if (set.onAnswer(ph.id, correct, made, counts = ph == target) && ph.id !in wantIn) wantIn += ph.id
  }

  /** The skills [ph] has cards for now (see the companion's [skills]). */
  fun skills(ph: Phrase): List<Skill> = skills(p(ph), listeningNow())

  fun weight(ph: Phrase): Float =
    skills(ph).sumOf { CardWeights.weight(p(ph).stat(it), now(), set.boost(ph.id)).toDouble() }.toFloat() * CardWeights.boost(p(ph), now())

  /** Joins phrases while there's room; returns the new ones (they need their "New phrase" card). */
  private fun fill(): List<Phrase> {
    var joined = 0
    while (wantIn.isNotEmpty()) wantIn.removeFirst().let { if (it !in set) set.join(it, made + 2 * joined++) }
    val newcomers = mutableListOf<Phrase>()
    while (set.hasRoom) {
      val ph = newPhrase()?.also { introduced += it.id; newcomers += it } ?: poolDraw() ?: break
      set.join(ph.id, made + 2 * joined++)
    }
    return newcomers
  }

  private fun newPhrase(): Phrase? {
    if (introduced.size >= maxNew) return null
    if (started.count { known(it) < Tuning.CHOICE_UNTIL } >= Tuning.IN_PROGRESS) return null
    return phrases.firstOrNull { p(it).isNew && it.id !in introduced }
  }

  private fun poolDraw(): Phrase? {
    val outside = started.filter { it.id !in set }
    val fresh = outside.filter { it.id !in set.settled }
    if (fresh.isNotEmpty()) return random.weighted(fresh, ::weight)
    return if (set.chars.isEmpty() && outside.isNotEmpty()) random.weighted(outside, ::weight) else null
  }

  private fun question(): PhraseExercise {
    val pool = started.ifEmpty { phrases.take(1) }
    val others = pool.filter { it != last }.ifEmpty { pool }
    val due = set.due(made, last?.id)?.let { byId[it] }
    val r = random.nextFloat()
    val inSet = members.filter { it != last }
    val ph = when {
      due != null -> due
      r < Tuning.LUCKY_DIP -> others.random(random)
      r < Tuning.LUCKY_DIP + Tuning.OUTSIDE_SHARE || inSet.isEmpty() -> random.weighted(others, ::weight)
      else -> random.weighted(inSet, ::weight)
    }
    val skill = random.weighted(skills(ph)) { CardWeights.weight(p(ph).stat(it), now(), set.boost(ph.id)) }
    last = ph; target = ph
    return exercise(ph, skill) { options(ph, (members + started).distinct(), phrases, random) }
  }

  companion object {
    /** The skills a phrase with [progress] has cards for now: Reading and Recall first, Typing once Reading is 30%, Listening at 50% (with a voice). */
    fun skills(progress: KanaProgress, listening: Boolean): List<Skill> = buildList {
      add(Skill.RECOGNIZE); add(Skill.RECALL)
      val reading = progress.score(Skill.RECOGNIZE)
      if (reading >= 0.3f) add(Skill.TYPE)
      if (listening && reading >= 0.5f) add(Skill.LISTEN)
    }

    /** The question for [ph] that trains [skill]; [options] makes the choices when it needs them. */
    fun exercise(ph: Phrase, skill: Skill, options: () -> List<Phrase>): PhraseExercise = when (skill) {
      Skill.TYPE -> PhraseExercise.Type(ph)
      Skill.RECALL -> PhraseExercise.Choice(ph, options(), PhraseMode.PHRASE)
      Skill.LISTEN -> PhraseExercise.Choice(ph, options(), PhraseMode.LISTEN)
      else -> PhraseExercise.Choice(ph, options(), PhraseMode.MEANING)
    }

    /** 4 options with [ph]: [near] phrases (being worked on) first, then the rest of [all]; never two with one meaning. */
    fun options(ph: Phrase, near: List<Phrase>, all: List<Phrase>, random: Random): List<Phrase> {
      val first = near.filter { it != ph }.shuffled(random)
      val rest = all.filter { it != ph && it !in first }.shuffled(random)
      return ((first + rest).distinctBy { it.meaning }.filter { it.meaning != ph.meaning }.take(3) + ph).shuffled(random)
    }

    /** The skills a phrase is scored in: no drawing (yet). */
    val PHRASE_SKILLS = listOf(Skill.RECOGNIZE, Skill.RECALL, Skill.TYPE, Skill.LISTEN)

    /** % known for a phrase's progress: like kana, every skill counts (Listening too). */
    fun known(progress: KanaProgress): Float = progress.overall(PHRASE_SKILLS)
  }
}
