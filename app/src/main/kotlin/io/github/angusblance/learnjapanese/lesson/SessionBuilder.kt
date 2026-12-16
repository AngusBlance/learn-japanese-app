package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.KanaScript
import io.github.angusblance.learnjapanese.data.Skill
import kotlin.random.Random

/** Builds lessons from [script]'s items (hiragana today; katakana uses the same code). */
class SessionBuilder(
  private val script: KanaScript,
  private val progressOf: (String) -> KanaProgress,
  private val listeningAvailable: Boolean,
  private val random: Random = Random.Default,
) {
  private fun known(k: Kana): Float = progressOf(k.char).overallFor(k)

  /** Whether Auto practice may introduce [k]: が once か is known well enough, きゃ once き and や are. */
  fun unlocked(k: Kana): Boolean = script.prerequisites(k).all { known(it) >= UNLOCK }

  /**
   * Automatic mode: the characters you're currently learning that you know least, topped up with
   * the next new unlocked characters in table order (basic, then が…ぽ, then きゃ…; at most [MAX_NEW]
   * per session, a few more in long sessions) and weak reviews.
   */
  fun autoPool(size: Int = TARGET_POOL, only: (Kana) -> Boolean = { true }): List<Kana> {
    val items = script.items.filter(only)
    val learning = items
      .filter { !progressOf(it.char).isNew && known(it) < KNOWN }
      .sortedBy(::known)
      .take(size + 1)
    val newCount = (size - learning.size).coerceIn(0, maxOf(MAX_NEW, size / 2))
    val fresh = items.filter { progressOf(it.char).isNew && unlocked(it) }.take(newCount)
    val pool = learning + fresh
    if (pool.size >= size) return pool
    val review = items
      .filter { it !in pool && !progressOf(it.char).isNew }
      .sortedBy(::known)
      .take(size - pool.size)
    return pool + review
  }

  /** Builds [length] questions, after a "New kana!" card for each new kana in [pool]. */
  fun build(pool: List<Kana>, length: Int = DEFAULT_LENGTH): List<Exercise> {
    require(pool.isNotEmpty())
    val out = mutableListOf<Exercise>()
    val introduced = mutableSetOf<String>()

    pool.filter { progressOf(it.char).isNew }.forEach {
      out += Exercise.Choice(it, options(it, pool, byRomaji = true), ChoiceMode.KANA_TO_ROMAJI, intro = true)
      introduced += it.char
    }

    var last: Kana? = null
    var slot = 0
    val drawable = pool.filter { it.drawable }
    // Introductions come on top of the [length] questions, or choosing many new kana left a
    // lesson that was nearly all "New kana!" cards (S-015).
    val total = out.size + length
    while (out.size < total) {
      slot++
      out += when {
        slot % 5 == 0 && pool.size >= 3 -> pairs(pool)
        slot % 7 == 0 -> if (slot % 14 == 0) longRun(pool) else word(pool)
        // Writing gets its own regular slot so it isn't drowned out by quicker
        // exercises (about 1 in 4 overall): tracing with the ghost until that's solid, then drawing from memory.
        slot % 3 == 2 && drawable.isNotEmpty() -> {
          val target = weighted(drawable.filter { it != last }.ifEmpty { drawable }) { 1.1f - drawingScore(it) }
          last = target
          Exercise.Draw(target, ghost = progressOf(target.char).score(Skill.DRAW_GUIDED) < GHOST_UNTIL)
        }
        else -> {
          val target = pickWeak(pool, avoid = last)
          last = target
          single(target, pool, target.char in introduced)
        }
      }
    }
    return out
  }

  /** Introductions (answer shown first) for every kana in [pool] that hasn't been practised yet. */
  fun intros(pool: List<Kana>): List<Exercise> = pool.filter { progressOf(it.char).isNew }
    .map { Exercise.Choice(it, options(it, pool, byRomaji = true), ChoiceMode.KANA_TO_ROMAJI, intro = true) }

  private var lastStageTarget: Kana? = null

  /** The next question for a stage in Stages mode, aimed at the pool kana weakest in that skill. */
  /** The question types [pool] can have here: no listening without a voice, no drawing without strokes, etc. */
  fun possibleTypes(pool: List<Kana>): List<Stage> =
    Stage.forLesson(pool.size, listeningAvailable, drawable = script.hasStrokes && pool.any { it.drawable }, hasWords = script.words.isNotEmpty())

  /**
   * A Mixed lesson with only the question [types] the learner picked (S-020). Each question's type
   * is weighted towards the skill the pool is weakest in. If both Trace and Draw are picked, they
   * share one slot that traces until Tracing is solid, like [build]. New kana are introduced first,
   * on top of the [length] questions.
   */
  fun buildCustom(pool: List<Kana>, length: Int, types: Set<Stage>): List<Exercise> {
    require(pool.isNotEmpty())
    val usable = possibleTypes(pool).filter { it in types }
    require(usable.isNotEmpty()) { "none of $types work for this lesson" }
    val bothWriting = Stage.TRACE in usable && Stage.DRAW in usable
    val kinds = if (bothWriting) usable - Stage.TRACE else usable
    // Intros don't count here: "10 writing questions" means 10 drawings, even with 10 new kana.
    val out = intros(pool).toMutableList()
    val total = out.size + length
    var prev: Stage? = null
    while (out.size < total) {
      val stage = weighted(kinds.filter { it != prev }.ifEmpty { kinds }) { s ->
        1.1f - pool.map { progressOf(it.char).score(s.skill) }.average().toFloat()
      }
      prev = stage
      val ex = stageExercise(stage, pool)
      out += if (bothWriting && ex is Exercise.Draw) ex.copy(ghost = progressOf(ex.target.char).score(Skill.DRAW_GUIDED) < GHOST_UNTIL) else ex
    }
    return out
  }

  fun stageExercise(stage: Stage, pool: List<Kana>): Exercise {
    val skill = stage.skill
    // Combinations like きゃ aren't drawn, so the drawing stages only use single kana.
    val candidates = if (stage == Stage.TRACE || stage == Stage.DRAW) pool.filter { it.drawable }.ifEmpty { pool } else pool
    val target = weighted(candidates.filter { it != lastStageTarget }.ifEmpty { candidates }) { 1.1f - progressOf(it.char).score(skill) }
    lastStageTarget = target
    return when (stage) {
      Stage.KANA_TO_ROMAJI -> Exercise.Choice(target, options(target, pool, byRomaji = true), ChoiceMode.KANA_TO_ROMAJI)
      Stage.ROMAJI_TO_KANA -> Exercise.Choice(target, options(target, pool, byRomaji = false), ChoiceMode.ROMAJI_TO_KANA)
      Stage.LISTEN -> Exercise.Choice(target, options(target, pool, byRomaji = false), ChoiceMode.SOUND_TO_KANA)
      Stage.PAIRS -> pairs(pool)
      Stage.TYPE -> Exercise.TypeSequence(listOf(target))
      Stage.WORDS -> word(pool)
      Stage.LONG_RUN -> longRun(pool)
      Stage.TRACE -> Exercise.Draw(target, ghost = true)
      Stage.DRAW -> Exercise.Draw(target, ghost = false)
    }
  }

  private fun single(target: Kana, pool: List<Kana>, justIntroduced: Boolean): Exercise {
    val p = progressOf(target.char)
    val unlocked = buildList {
      add(Skill.RECOGNIZE)
      if (justIntroduced || p.score(Skill.RECOGNIZE) >= 0.3f) { add(Skill.RECALL); add(Skill.TYPE) }
      if (listeningAvailable && p.score(Skill.RECOGNIZE) >= 0.5f) add(Skill.LISTEN)
    }
    val skill = weighted(unlocked) { (1.05f - p.score(it)) * it.weight }
    return when (skill) {
      Skill.RECOGNIZE -> Exercise.Choice(target, options(target, pool, byRomaji = true), ChoiceMode.KANA_TO_ROMAJI)
      Skill.RECALL -> Exercise.Choice(target, options(target, pool, byRomaji = false), ChoiceMode.ROMAJI_TO_KANA)
      Skill.LISTEN -> Exercise.Choice(target, options(target, pool, byRomaji = false), ChoiceMode.SOUND_TO_KANA)
      Skill.TYPE -> Exercise.TypeSequence(listOf(target))
      Skill.DRAW_GUIDED, Skill.DRAW -> Exercise.Draw(target, ghost = p.score(Skill.DRAW_GUIDED) < GHOST_UNTIL)
    }
  }

  private fun pairs(pool: List<Kana>): Exercise.Pairs {
    // じ and ぢ (and ず/づ) are both read the same, so a pair set never has two with one reading.
    val chosen = pool.shuffled(random).sortedBy(::known).distinctBy { it.romaji }.take(5).shuffled(random)
    return Exercise.Pairs(chosen, chosen.shuffled(random))
  }

  private fun word(pool: List<Kana>): Exercise {
    val words = script.words.mapNotNull { w -> script.split(w.kana)?.takeIf { ks -> ks.all { it in pool } }?.let { w to it } }
    if (words.isEmpty()) return longRun(pool, 3)
    val (w, chars) = words.random(random)
    return Exercise.TypeSequence(chars, meaning = w.meaning)
  }

  private fun longRun(pool: List<Kana>, size: Int = 8): Exercise =
    Exercise.TypeSequence(List(size) { pickWeak(pool, avoid = null) })

  /**
   * 4 options including [target]: pool characters first, then look-alikes from the same table
   * (same row or column, and the plain kana for が-style ones), then the rest of that table.
   * Never two options with the same reading (じ/ぢ, ず/づ), or the question would have two answers.
   */
  private fun options(target: Kana, pool: List<Kana>, byRomaji: Boolean): List<Kana> {
    val others = script.items.filter { it != target && it.romaji != target.romaji }
    val fromPool = pool.filter { it in others }.shuffled(random)
    val nearby = others
      .filter { it !in pool && it.group == target.group && (it.row == target.row || it.column == target.column) }
      .plus(listOfNotNull(script.base(target)))
      .shuffled(random)
    val rest = others.filter { it !in pool && it !in nearby }.sortedBy { it.group != target.group }
    val distractors = (fromPool + nearby + rest)
      .distinctBy { it.romaji }
      .take(3)
    return (distractors + target).shuffled(random)
  }

  private fun drawingScore(k: Kana): Float =
    progressOf(k.char).let { (it.score(Skill.DRAW_GUIDED) + it.score(Skill.DRAW)) / 2 }

  private fun pickWeak(pool: List<Kana>, avoid: Kana?): Kana {
    val candidates = pool.filter { it != avoid }.ifEmpty { pool }
    return weighted(candidates) { 1.1f - known(it) }
  }

  private fun <T> weighted(items: List<T>, weight: (T) -> Float): T {
    val weights = items.map { weight(it).coerceAtLeast(0.01f) }
    var r = random.nextFloat() * weights.sum()
    items.forEachIndexed { i, item -> r -= weights[i]; if (r <= 0f) return item }
    return items.last()
  }

  companion object {
    const val KNOWN = 0.8f
    /** How well the base kana must be known before Auto practice brings in が/きゃ-style ones made from it. */
    const val UNLOCK = 0.6f
    const val MAX_NEW = 3
    const val TARGET_POOL = 5
    const val DEFAULT_LENGTH = 20
    val LENGTHS = listOf(10, 20, 30, 50)
    /** Tracing score at which the ghost guide is dropped and you draw from memory. */
    const val GHOST_UNTIL = 0.5f

    /** Longer sessions spread over a few more kana so they don't get repetitive. */
    fun poolSizeFor(length: Int) = (length / 5).coerceIn(TARGET_POOL, 10)
  }
}
