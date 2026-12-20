package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.Tuning
import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.KanaScript
import io.github.angusblance.learnjapanese.data.Skill
import kotlin.random.Random

/** Picks one kana from a pool, never [avoid] if it can help it. Used for typing runs. */
typealias KanaPick = (pool: List<Kana>, avoid: Kana?) -> Kana

/**
 * Turns a chosen kana and question type into an [Exercise] (S-028 §4): the options for choice
 * questions, Pairs, words, typing runs and the ghost rule. It never decides *which* kana or type
 * comes next: that's the question picker's job.
 */
class ExerciseFactory(
  private val script: KanaScript,
  private val progressOf: (String) -> KanaProgress,
  private val random: Random,
  private val now: () -> Long = System::currentTimeMillis,
) {
  private fun known(k: Kana): Float = progressOf(k.char).overallFor(k)

  /** Traced with the ghost until Tracing is solid, then drawn from memory. */
  fun needsGhost(k: Kana): Boolean = progressOf(k.char).score(Skill.DRAW_GUIDED) < Tuning.GHOST_UNTIL

  fun draw(target: Kana): Exercise.Draw = Exercise.Draw(target, ghost = needsGhost(target))

  /** The "New kana!" card: the answer is shown first. */
  fun intro(k: Kana, pool: List<Kana>): Exercise =
    Exercise.Choice(k, options(k, pool, byRomaji = true), ChoiceMode.KANA_TO_ROMAJI, intro = true)

  /** A one-kana question that trains [skill]. */
  fun forSkill(target: Kana, skill: Skill, pool: List<Kana>): Exercise = when (skill) {
    Skill.RECOGNIZE -> Exercise.Choice(target, options(target, pool, byRomaji = true), ChoiceMode.KANA_TO_ROMAJI)
    Skill.RECALL -> Exercise.Choice(target, options(target, pool, byRomaji = false), ChoiceMode.ROMAJI_TO_KANA)
    Skill.LISTEN -> Exercise.Choice(target, options(target, pool, byRomaji = false), ChoiceMode.SOUND_TO_KANA)
    Skill.TYPE -> Exercise.TypeSequence(listOf(target))
    Skill.DRAW_GUIDED, Skill.DRAW -> draw(target)
    // Kana have no Meaning skill (S-033: it's kanji-only, excluded from Kana.skills), so this never happens.
    Skill.MEANING -> error("kana have no Meaning skill")
  }

  /** A question for [stage] about [target]; [pool] gives the options and words, [targets] the Pairs. */
  fun forStage(stage: Stage, target: Kana, pool: List<Kana>, targets: List<Kana>, pick: KanaPick): Exercise = when (stage) {
    Stage.KANA_TO_ROMAJI -> Exercise.Choice(target, options(target, pool, byRomaji = true), ChoiceMode.KANA_TO_ROMAJI)
    Stage.ROMAJI_TO_KANA -> Exercise.Choice(target, options(target, pool, byRomaji = false), ChoiceMode.ROMAJI_TO_KANA)
    Stage.LISTEN -> Exercise.Choice(target, options(target, pool, byRomaji = false), ChoiceMode.SOUND_TO_KANA)
    Stage.PAIRS -> pairs(targets.takeIf { it.size >= 3 } ?: pool)
    Stage.TYPE -> Exercise.TypeSequence(listOf(target))
    Stage.WORDS -> word(pool, pick)
    Stage.LONG_RUN -> longRun(pool, pick = pick)
    Stage.TRACE -> Exercise.Draw(target, ghost = true)
    Stage.DRAW -> Exercise.Draw(target, ghost = false)
  }

  fun pairs(pool: List<Kana>): Exercise.Pairs {
    // じ and ぢ (ず/づ, お/を) sound the same, so a pair set never has two with one reading.
    val chosen = pool.shuffled(random).sortedBy(::known).distinctSounds().take(5).shuffled(random)
    return Exercise.Pairs(chosen, chosen.shuffled(random))
  }

  /** Words asked lately (a blank is a typing run that stood in for one), so the same word doesn't keep coming back. */
  private val recentWords = ArrayDeque<String>()

  /**
   * A real word using at least one [pool] kana and otherwise only kana you've started, or a short
   * typing run if there isn't one. A word isn't asked again until up to [Tuning.WORD_NO_REPEAT]
   * others have been; with only one word to choose from it takes turns with a typing run.
   */
  fun word(pool: List<Kana>, pick: KanaPick): Exercise {
    val allowed = pool.toSet() + script.items.filter { !progressOf(it.char).isNew }
    val words = script.words
      .mapNotNull { w -> script.split(w.kana)?.takeIf { ks -> ks.all { it in allowed } && ks.any { it in pool } }?.let { w to it } }
    val window = minOf(Tuning.WORD_NO_REPEAT, maxOf(1, words.size - 1))
    val fresh = words.filter { it.first.kana !in recentWords.takeLast(window) }
    if (fresh.isEmpty()) {
      if (words.isNotEmpty()) remember("")
      return longRun(pool, 3, pick)
    }
    val (w, chars) = fresh.random(random)
    remember(w.kana)
    return Exercise.TypeSequence(chars, meaning = w.meaning)
  }

  private fun remember(word: String) {
    recentWords.addLast(word)
    while (recentWords.size > Tuning.WORD_NO_REPEAT) recentWords.removeFirst()
  }

  /** Kana to type in a row, never the same one twice running (a missed kana is boosted, so it would pile up). */
  fun longRun(pool: List<Kana>, size: Int = 8, pick: KanaPick): Exercise {
    var last: Kana? = null
    return Exercise.TypeSequence(List(size) { pick(pool, last).also { last = it } })
  }

  /**
   * 4 options including [target]: pool characters first, then look-alikes from the same table
   * (same row or column, and the plain kana for が-style ones), then the rest of that table.
   * Never two options with the same reading (じ/ぢ, ず/づ, お/を), or the question would have two answers.
   * Kana recently mixed up with [target] come before all of those (S-028 §3.4).
   */
  fun options(target: Kana, pool: List<Kana>, byRomaji: Boolean): List<Kana> {
    val others = script.items.filter { it != target && !it.soundsLike(target) }
    val mixed = CardWeights.recentMixUps(progressOf(target.char), now()).mapNotNull { c -> others.firstOrNull { it.char == c } }
    val fromPool = pool.filter { it in others && it !in mixed }.shuffled(random)
    val nearby = others
      .filter { it !in pool && it.group == target.group && (it.row == target.row || it.column == target.column) }
      .plus(listOfNotNull(script.base(target)))
      .shuffled(random)
    val rest = others.filter { it !in pool && it !in nearby }.sortedBy { it.group != target.group }
    val distractors = (mixed + fromPool + nearby + rest)
      .distinctSounds()
      .take(3)
    return (distractors + target).shuffled(random)
  }
}

/** Keeps the first of any kana that sound the same ([Kana.soundsLike]). */
fun List<Kana>.distinctSounds(): List<Kana> = fold(emptyList()) { kept, k -> if (kept.any { it.soundsLike(k) }) kept else kept + k }

/** Picks one of [items] at random, each as likely as its [weight] (at least a sliver, so nothing is ever impossible). */
fun <T> Random.weighted(items: List<T>, weight: (T) -> Float): T {
  val weights = items.map { weight(it).coerceAtLeast(0.01f) }
  var r = nextFloat() * weights.sum()
  items.forEachIndexed { i, item -> r -= weights[i]; if (r <= 0f) return item }
  return items.last()
}
