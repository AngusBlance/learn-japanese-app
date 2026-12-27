package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.Tuning
import io.github.angusblance.learnjapanese.data.Characters
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.Skill
import kotlin.random.Random

/**
 * An N5 kanji studied by meaning on the leftmost tab (S-033 Round 2): character ↔ meaning. The
 * reading is carried for the ▶ play button but is not a question. The Radicals section is the subset
 * of N5 kanji that act as building blocks ([CharItem.radicals]); it teaches the same way and shares
 * the same `kanji:<char>` progress, so practising a character counts once wherever you meet it.
 *
 * A near-copy of [PhraseLesson]: both run the kana mastery engine over a non-kana item. Unifying the
 * two (and the kana picker) is its own research story, S-034.
 */
data class CharItem(
  val char: String,
  /** The reading voiced here (hiragana), playable with ▶ — the character's sound on its own. */
  val reading: String,
  /** The general meaning(s) of the character, joined for display (e.g. "day, sun") — what's taught. */
  val meaning: String,
) {
  /** Progress key: kanji and radicals share it (same character, same meaning). */
  val key: String get() = "kanji:$char"

  /** The skills a character's "% known" is made of: its meaning both ways, and writing it (S-037). */
  val allSkills: List<Skill> get() = CharType.entries.map { it.skill }

  companion object {
    private fun of(k: io.github.angusblance.learnjapanese.data.Kanji) =
      CharItem(k.char, k.taughtReading, k.meanings.joinToString(", "))
    val kanji: List<CharItem> = Characters.kanji.map(::of)
    val radicals: List<CharItem> = Characters.radicals.map(::of)
  }
}

/**
 * The kinds of question a kanji or radicals lesson can use (S-037), picked in the Customise sheet;
 * in Stages, one stage each, in this order. Kana have their own ([Stage]): kanji have no typing or
 * listening, because their readings aren't tested.
 */
enum class CharType(val title: String, val skill: Skill) {
  MEANING("Kanji → meaning", Skill.RECOGNIZE),
  RECALL("Meaning → kanji", Skill.RECALL),
  TRACE("Trace", Skill.DRAW_GUIDED),
  DRAW("Draw from memory", Skill.DRAW);

  val drawing: Boolean get() = this == TRACE || this == DRAW

  companion object {
    val ALL: Set<CharType> = entries.toSet()

    /** For SharedPreferences and backups: "TRACE,DRAW". */
    fun code(types: Set<CharType>): String = types.joinToString(",") { it.name }

    /** Reads [code]; unknown names are skipped, and nothing left is null. */
    fun parse(code: String?): Set<CharType>? =
      code?.split(',')?.mapNotNull { n -> entries.firstOrNull { it.name == n } }?.toSet()?.ifEmpty { null }
  }
}

/** How a character choice question asks (S-033 Round 2), with 4 options. */
enum class CharMode(val skill: Skill) {
  /** See the character, pick what it means. */
  MEANING(Skill.RECOGNIZE),
  /** See the meaning, pick the character. */
  RECALL(Skill.RECALL),
}

/** One question in a character practice lesson. */
sealed interface CharExercise {
  /** "New character": shown with its reading (and spoken) before its first question. Not scored. */
  data class Intro(val item: CharItem) : CharExercise
  data class Choice(val target: CharItem, val options: List<CharItem>, val mode: CharMode) : CharExercise
  /** Draw [target] from its meaning (S-037): traced over a [ghost], or from memory. */
  data class Draw(val target: CharItem, val ghost: Boolean) : CharExercise {
    val skill: Skill get() = if (ghost) Skill.DRAW_GUIDED else Skill.DRAW
  }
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
 *
 * Only the picked [types] are asked (S-037). Mixed with other types, a drawing comes at least every
 * [Tuning.DRAW_MIN_EVERY] and at most every [Tuning.DRAW_MAX_EVERY] questions, like kana. With
 * [chosen], [items] were picked by the learner, so new ones all come in, without waiting. Wrong
 * options come from [optionPool].
 */
class KanjiLesson(
  private val items: List<CharItem>,
  private val progressOf: (String) -> KanaProgress,
  val length: Int,
  private val random: Random = Random.Default,
  private val now: () -> Long = System::currentTimeMillis,
  private val types: Set<CharType> = CharType.ALL,
  private val chosen: Boolean = false,
  private val optionPool: List<CharItem> = items,
) : CharSession {
  /** Whether drawings are spaced out between other questions (not in a writing-only lesson). */
  private val spaceDrawings = types.any { it.drawing } && types.any { !it.drawing }
  /** As if a drawing came just before the lesson, as for kana. */
  private var lastDrawAt = 0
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
    require(items.isNotEmpty() && types.isNotEmpty())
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

  /** The skills [item] has cards for now, of the picked [types]. */
  fun skills(item: CharItem): List<Skill> = skills(p(item), types)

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
    if (!chosen) {
      if (introduced.size >= maxNew) return null
      // By meaning only: counting writing would stop new kanji for anyone who hasn't written theirs yet.
      if (started.count { meaningKnown(p(it)) < Tuning.CHOICE_UNTIL } >= Tuning.IN_PROGRESS) return null
    }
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
    val sinceDraw = made - lastDrawAt
    if (spaceDrawings && sinceDraw >= Tuning.DRAW_MIN_EVERY) {
      val canDraw = { i: CharItem -> skills(i).any(::isDrawing) }
      val item = due?.takeIf(canDraw)
        ?: inSet.filter(canDraw).ifEmpty { others.filter(canDraw) }.takeIf { it.isNotEmpty() }?.let { random.weighted(it, ::weight) }
      if (item != null) return ask(item, skills(item).first(::isDrawing))
    }
    val item = when {
      due != null -> due
      r < Tuning.LUCKY_DIP -> others.random(random)
      r < Tuning.LUCKY_DIP + Tuning.OUTSIDE_SHARE || inSet.isEmpty() -> random.weighted(others, ::weight)
      else -> random.weighted(inSet, ::weight)
    }
    val drawOk = !spaceDrawings || sinceDraw >= Tuning.DRAW_MAX_EVERY
    val cards = skills(item).let { all -> if (drawOk) all else all.filterNot(::isDrawing).ifEmpty { all } }
    return ask(item, random.weighted(cards) { CardWeights.weight(p(item).stat(it), now(), set.boost(item.char)) })
  }

  private fun ask(item: CharItem, skill: Skill): CharExercise {
    last = item; target = item
    if (isDrawing(skill)) lastDrawAt = made
    return exercise(item, skill) { options(item, (members + started).distinct(), optionPool, random) }
  }

  companion object {
    fun isDrawing(skill: Skill): Boolean = skill == Skill.DRAW_GUIDED || skill == Skill.DRAW

    /**
     * The skills a character has cards for, of the picked [types]: its meaning both ways, and one
     * drawing card. With both Trace and Draw picked, that's tracing until [Tuning.GHOST_UNTIL], then
     * from memory; with one of them, always that one. Writing waits for a first meaning question,
     * unless only writing is picked.
     */
    fun skills(progress: KanaProgress, types: Set<CharType> = CharType.ALL): List<Skill> {
      val meaning = types.filter { !it.drawing }.map { it.skill }
      val drawing = when {
        CharType.TRACE in types && CharType.DRAW in types ->
          if (progress.score(Skill.DRAW_GUIDED) < Tuning.GHOST_UNTIL) Skill.DRAW_GUIDED else Skill.DRAW
        CharType.TRACE in types -> Skill.DRAW_GUIDED
        CharType.DRAW in types -> Skill.DRAW
        else -> null
      }
      val met = meaning.isEmpty() || meaning.any { progress.stat(it).attempts > 0 }
      return if (drawing != null && met) meaning + drawing else meaning
    }

    /** % known counting only its meaning, both ways: what decides whether more new characters come in. */
    fun meaningKnown(progress: KanaProgress): Float = progress.overall(listOf(Skill.RECOGNIZE, Skill.RECALL))

    /** The question for [item] that trains [skill]; [options] makes the choices. */
    fun exercise(item: CharItem, skill: Skill, options: () -> List<CharItem>): CharExercise = when (skill) {
      Skill.RECOGNIZE -> CharExercise.Choice(item, options(), CharMode.MEANING)
      Skill.DRAW_GUIDED, Skill.DRAW -> CharExercise.Draw(item, ghost = skill == Skill.DRAW_GUIDED)
      else -> CharExercise.Choice(item, options(), CharMode.RECALL)
    }

    /**
     * 4 options with [item]: [near] items (being worked on) first, then the rest of [all]; never two
     * that share the character or the meaning, so no question is ambiguous whichever facet shows.
     */
    fun options(item: CharItem, near: List<CharItem>, all: List<CharItem>, random: Random): List<CharItem> {
      val first = near.filter { it != item }.shuffled(random)
      val rest = all.filter { it != item && it !in first }.shuffled(random)
      val distractors = (first + rest)
        .distinctBy { it.char }.distinctBy { it.meaning }
        .filter { it.meaning != item.meaning }
        .take(3)
      return (distractors + item).shuffled(random)
    }

    /** % known for a character: the weighted average of its skills ([CharItem.allSkills]). */
    fun known(progress: KanaProgress, item: CharItem): Float = progress.overall(item.allSkills)
  }
}
