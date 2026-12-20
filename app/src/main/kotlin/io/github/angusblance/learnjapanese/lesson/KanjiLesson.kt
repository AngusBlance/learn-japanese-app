package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.Tuning
import io.github.angusblance.learnjapanese.data.Characters
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.Skill
import kotlin.random.Random

/**
 * A character studied in isolation on the leftmost tab (S-033): a kanji or a radical. This is a thin
 * study view over [Characters] data, built by [kanji] / [radicals] — the same shape the engine wants
 * whether the item is a kanji or a radical, so one lesson loop teaches both.
 *
 * Deliberately a near-copy of [PhraseLesson]: both run the kana mastery engine over a non-kana item.
 * Unifying the two (and the kana picker) is its own research story, S-034.
 */
data class CharItem(
  val char: String,
  /** Progress-key prefix: "kanji" or "radical" (scores live in the same file, S-033). */
  val keyPrefix: String,
  /** English meaning(s) / radical name(s), most common first; the answer for MEANING questions. */
  val meanings: List<String>,
  /** The reading taught and voiced here (hiragana), or null for a radical (known by name only). */
  val reading: String? = null,
) {
  val key: String get() = "$keyPrefix:$char"
  val meaning: String get() = meanings.first()
  val isKanji: Boolean get() = reading != null

  /** The skills that make up this item's "% known": radicals have no reading, so no Reading/Listening. */
  val allSkills: List<Skill> get() =
    if (isKanji) listOf(Skill.RECOGNIZE, Skill.MEANING, Skill.RECALL, Skill.LISTEN)
    else listOf(Skill.MEANING, Skill.RECALL)

  companion object {
    val kanji: List<CharItem> = Characters.kanji.map { CharItem(it.char, "kanji", it.meanings, it.taughtReading) }
    val radicals: List<CharItem> = Characters.radicals.map { CharItem(it.char, "radical", it.accepted) }
  }
}

/** How a character question asks (S-033). All are 4-option choice questions (typing/drawing come later). */
enum class CharMode(val skill: Skill) {
  /** See the character, pick what it means. */
  MEANING(Skill.MEANING),
  /** See the meaning/name, pick the character. */
  RECALL(Skill.RECALL),
  /** See the character, pick its reading in hiragana (kanji only) — "what noise does it make". */
  READING(Skill.RECOGNIZE),
  /** Hear the reading, pick the character (kanji only). */
  LISTEN(Skill.LISTEN),
}

/** One question in a character practice lesson. */
sealed interface CharExercise {
  /** "New character": shown with its meaning (and reading) before its first question. Not scored. */
  data class Intro(val item: CharItem) : CharExercise
  data class Choice(val target: CharItem, val options: List<CharItem>, val mode: CharMode) : CharExercise
}

/** A character lesson as its screen sees it, made a question at a time. */
interface CharSession {
  val total: Int
  val done: Boolean
  fun next(): CharExercise
  fun onAnswer(item: CharItem, correct: Boolean)
}

/**
 * A radicals or kanji practice lesson over [items], made a question at a time (S-033). Runs on the
 * same engine as the kana and the Words tab: answers are scored by the mastery engine, each question
 * is a card (item × skill) picked by [CardWeights], weak items come back through a [WorkingSet] with
 * learning steps, [Tuning.OUTSIDE_SHARE] come from every started item plus a [Tuning.LUCKY_DIP], and
 * new items come in while fewer than [Tuning.IN_PROGRESS] are under [Tuning.CHOICE_UNTIL], at most
 * [Tuning.MAX_NEW] a lesson. Items unseen for [Tuning.CHECKUP_DAYS] join the set at the start.
 */
class KanjiLesson(
  private val items: List<CharItem>,
  private val progressOf: (String) -> KanaProgress,
  private val listening: Boolean,
  val length: Int,
  private val random: Random = Random.Default,
  private val now: () -> Long = System::currentTimeMillis,
  private val listeningNow: () -> Boolean = { listening },
) : CharSession {
  val set = WorkingSet(random = random)
  private val byChar = items.associateBy { it.char }
  private val introduced = mutableSetOf<String>()
  private val wantIn = ArrayDeque<String>()
  private val queue = ArrayDeque<CharExercise>()
  private var made = 0
  private var last: CharItem? = null
  private var target: CharItem? = null
  private var introsShown = 0
  private val maxNew = if (length >= 50) Tuning.MAX_NEW_LONG else Tuning.MAX_NEW

  init {
    require(items.isNotEmpty())
    val t = now()
    started.filter { p(it).lastPracticed > 0 && t - p(it).lastPracticed >= Tuning.CHECKUP_DAYS * CardWeights.DAY_MS }
      .sortedBy { p(it).lastPracticed }.take(Tuning.MAX_CHECKUPS).forEach { wantIn += it.char }
  }

  private fun p(item: CharItem) = progressOf(item.key)

  fun known(item: CharItem): Float = known(p(item), item)

  val started: List<CharItem> get() = items.filter { !p(it).isNew || it.char in introduced }
  val members: List<CharItem> get() = set.chars.mapNotNull { byChar[it] }

  override val total: Int get() = length + introsShown
  override val done: Boolean get() = made >= length && queue.isEmpty()

  override fun next(): CharExercise {
    queue.removeFirstOrNull()?.let { return it }
    made++
    val newcomers = fill()
    val ex = question()
    if (newcomers.isEmpty()) return ex
    introsShown += newcomers.size
    queue.addAll(newcomers.drop(1).map { CharExercise.Intro(it) }); queue.add(ex)
    return CharExercise.Intro(newcomers.first())
  }

  override fun onAnswer(item: CharItem, correct: Boolean) {
    if (set.onAnswer(item.char, correct, made, counts = item == target) && item.char !in wantIn) wantIn += item.char
  }

  /** The skills [item] has cards for now: a radical only ever has Meaning/Recall; a kanji adds Reading, then Listening at 30% reading. */
  fun skills(item: CharItem): List<Skill> = skills(item, p(item), listeningNow())

  fun weight(item: CharItem): Float =
    skills(item).sumOf { CardWeights.weight(p(item).stat(it), now(), set.boost(item.char)).toDouble() }.toFloat() *
      CardWeights.boost(p(item), now())

  private fun fill(): List<CharItem> {
    var joined = 0
    while (wantIn.isNotEmpty()) wantIn.removeFirst().let { if (it !in set) set.join(it, made + 2 * joined++) }
    val newcomers = mutableListOf<CharItem>()
    while (set.hasRoom) {
      val item = newItem()?.also { introduced += it.char; newcomers += it } ?: poolDraw() ?: break
      set.join(item.char, made + 2 * joined++)
    }
    return newcomers
  }

  private fun newItem(): CharItem? {
    if (introduced.size >= maxNew) return null
    if (started.count { known(it) < Tuning.CHOICE_UNTIL } >= Tuning.IN_PROGRESS) return null
    return items.firstOrNull { p(it).isNew && it.char !in introduced }
  }

  private fun poolDraw(): CharItem? {
    val outside = started.filter { it.char !in set }
    val fresh = outside.filter { it.char !in set.settled }
    if (fresh.isNotEmpty()) return random.weighted(fresh, ::weight)
    return if (set.chars.isEmpty() && outside.isNotEmpty()) random.weighted(outside, ::weight) else null
  }

  private fun question(): CharExercise {
    val pool = started.ifEmpty { items.take(1) }
    val others = pool.filter { it != last }.ifEmpty { pool }
    val due = set.due(made, last?.char)?.let { byChar[it] }
    val r = random.nextFloat()
    val inSet = members.filter { it != last }
    val item = when {
      due != null -> due
      r < Tuning.LUCKY_DIP -> others.random(random)
      r < Tuning.LUCKY_DIP + Tuning.OUTSIDE_SHARE || inSet.isEmpty() -> random.weighted(others, ::weight)
      else -> random.weighted(inSet, ::weight)
    }
    val skill = random.weighted(skills(item)) { CardWeights.weight(p(item).stat(it), now(), set.boost(item.char)) }
    last = item; target = item
    return exercise(item, skill) { options(item, (members + started).distinct(), items, random) }
  }

  companion object {
    /** The skills [item] with [progress] has cards for now. */
    fun skills(item: CharItem, progress: KanaProgress, listening: Boolean): List<Skill> =
      if (!item.isKanji) listOf(Skill.MEANING, Skill.RECALL)
      else buildList {
        add(Skill.RECOGNIZE); add(Skill.MEANING); add(Skill.RECALL)
        if (listening && progress.score(Skill.RECOGNIZE) >= 0.3f) add(Skill.LISTEN)
      }

    /** The question for [item] that trains [skill]; [options] makes the choices. */
    fun exercise(item: CharItem, skill: Skill, options: () -> List<CharItem>): CharExercise = when (skill) {
      Skill.RECOGNIZE -> CharExercise.Choice(item, options(), CharMode.READING)
      Skill.RECALL -> CharExercise.Choice(item, options(), CharMode.RECALL)
      Skill.LISTEN -> CharExercise.Choice(item, options(), CharMode.LISTEN)
      else -> CharExercise.Choice(item, options(), CharMode.MEANING)
    }

    /**
     * 4 options with [item]: [near] items (being worked on) first, then the rest of [all]; never two
     * that share the character, meaning or reading, so no question is ambiguous whichever facet shows.
     */
    fun options(item: CharItem, near: List<CharItem>, all: List<CharItem>, random: Random): List<CharItem> {
      val first = near.filter { it != item }.shuffled(random)
      val rest = all.filter { it != item && it !in first }.shuffled(random)
      val distractors = (first + rest)
        .distinctBy { it.char }.distinctBy { it.meaning }
        .filter { it.meaning != item.meaning && (it.reading == null || it.reading != item.reading) }
        .take(3)
      return (distractors + item).shuffled(random)
    }

    /** % known for a character: the weighted average of the skills it has ([CharItem.allSkills]). */
    fun known(progress: KanaProgress, item: CharItem): Float = progress.overall(item.allSkills)
  }
}
