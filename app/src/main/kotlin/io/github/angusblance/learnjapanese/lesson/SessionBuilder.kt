package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.Tuning
import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.KanaScript
import io.github.angusblance.learnjapanese.data.MasteryEngine
import io.github.angusblance.learnjapanese.data.Skill
import kotlin.random.Random

/** Builds lessons from [script]'s items (hiragana today; katakana uses the same code). */
class SessionBuilder(
  private val script: KanaScript,
  private val progressOf: (String) -> KanaProgress,
  private val listeningAvailable: Boolean,
  private val random: Random = Random.Default,
  private val now: () -> Long = System::currentTimeMillis,
) {
  private fun known(k: Kana): Float = progressOf(k.char).overallFor(k)

  /** Brings back kana missed in this lesson (S-024). One builder is used per lesson. */
  val focus = LessonFocus()

  /** Questions made so far in this lesson (intros not counted): the focus's clock. */
  private var question = 0

  /** Tells the focus how a question on [k] went, so a missed kana comes back a few questions later. */
  fun noteAnswer(k: Kana, correct: Boolean) {
    val gap = if (!correct || k.char in focus.struggling) Tuning.REASK_GAP.random(random) else 0
    focus.onAnswer(k.char, correct, question, gap)
  }

  /**
   * How likely [k] is to be asked next (S-024): weaker kana more, kana missed in this lesson much
   * more, and kana you haven't practised for a few days a bit more. Every kana keeps some chance.
   */
  fun likelihood(k: Kana): Float =
    (1.1f - known(k)) * focus.boost(k.char) * MasteryEngine.staleness(progressOf(k.char).lastPracticed, now())

  /** Whether Auto practice may introduce [k]: が once か is known well enough, きゃ once き and や are. */
  fun unlocked(k: Kana): Boolean = script.prerequisites(k).all { known(it) >= UNLOCK }

  /**
   * Automatic mode: the characters you're currently learning that you know least, topped up with
   * the next new unlocked characters in table order (basic, then が…ぽ, then きゃ…; at most [Tuning.MAX_NEW]
   * per session, a few more in long sessions) and weak reviews.
   */
  fun autoPool(size: Int = TARGET_POOL, only: (Kana) -> Boolean = { true }): List<Kana> {
    val items = script.items.filter(only)
    val learning = items
      .filter { !progressOf(it.char).isNew && known(it) < KNOWN }
      .sortedBy(::known)
      .take(size + 1)
    val newCount = (size - learning.size).coerceIn(0, if (size > Tuning.IN_PROGRESS) Tuning.MAX_NEW_LONG else Tuning.MAX_NEW)
    val fresh = items.filter { progressOf(it.char).isNew && unlocked(it) }.take(newCount)
    val pool = learning + fresh
    if (pool.size >= size) return pool
    val review = items
      .filter { it !in pool && !progressOf(it.char).isNew }
      .sortedBy(::known)
      .take(size - pool.size)
    return pool + review
  }

  /**
   * One lesson, made a question at a time so it can react to answers (S-024): Mixed when [types] is
   * null, else a custom lesson with only those question types (S-020). [intros] ("New kana!" cards)
   * come first, on top of the [length] questions.
   */
  inner class Lesson internal constructor(private val pool: List<Kana>, val length: Int, private val types: Set<Stage>?) {
    val intros: List<Exercise>
    private val introduced: Set<String>
    private val kinds: List<Stage>
    private val bothWriting: Boolean
    private val drawable = pool.filter { it.drawable }
    private var made = 0
    private var slot = 0
    private var last: Kana? = null
    private var prevStage: Stage? = null

    init {
      require(pool.isNotEmpty())
      if (types == null) {
        kinds = emptyList(); bothWriting = false
      } else {
        val usable = possibleTypes(pool).filter { it in types }
        require(usable.isNotEmpty()) { "none of $types work for this lesson" }
        bothWriting = Stage.TRACE in usable && Stage.DRAW in usable
        kinds = if (bothWriting) usable - Stage.TRACE else usable
      }
      intros = intros(pool)
      introduced = pool.filter { progressOf(it.char).isNew }.map { it.char }.toSet()
    }

    val total: Int get() = intros.size + length
    val done: Boolean get() = made >= length

    fun next(): Exercise {
      made++; question++
      return if (types == null) mixed() else custom()
    }

    private fun mixed(): Exercise {
      slot++
      return when {
        // Pairs is an easy reading exercise, so it only uses kana under the choice line (S-025).
        slot % 5 == 0 && pool.size >= 3 -> easy(pool).let { if (it.size >= 3) pairs(it) else longRun(pool) }
        slot % 7 == 0 -> if (slot % 14 == 0) longRun(pool) else word(pool)
        // Writing gets its own regular slot so it isn't drowned out by quicker
        // exercises (about 1 in 4 overall): tracing with the ghost until that's solid, then drawing from memory.
        slot % 3 == 2 && drawable.isNotEmpty() -> {
          val target = focus.due(drawable.map { it.char }, last?.char, question)?.let { c -> drawable.first { it.char == c } }
            ?: weighted(drawable.filter { it != last }.ifEmpty { drawable }) { (1.1f - drawingScore(it)) * focus.boost(it.char) }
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

    private fun custom(): Exercise {
      // With harder types picked too, the easy choice types only ask kana under the line (S-025).
      // If only easy types were picked, the learner's choice wins and every kana gets them.
      val easyKana = easy(pool)
      val limitEasy = kinds.any { it !in EASY_STAGES }
      val usable = if (!limitEasy) kinds else kinds.filter { it !in EASY_STAGES || easyKana.size >= (if (it == Stage.PAIRS) 3 else 1) }
      val stage = weighted(usable.filter { it != prevStage }.ifEmpty { usable }) { s ->
        1.1f - pool.map { progressOf(it.char).score(s.skill) }.average().toFloat()
      }
      prevStage = stage
      val ex = stageQuestion(stage, pool, targets = if (limitEasy && stage in EASY_STAGES) easyKana else pool)
      return if (bothWriting && ex is Exercise.Draw) ex.copy(ghost = progressOf(ex.target.char).score(Skill.DRAW_GUIDED) < GHOST_UNTIL) else ex
    }
  }

  /** A Mixed lesson over [pool], made as you go. */
  fun lesson(pool: List<Kana>, length: Int = DEFAULT_LENGTH): Lesson = Lesson(pool, length, null)

  /** A lesson with only the question [types] the learner picked (S-020), made as you go. */
  fun customLesson(pool: List<Kana>, length: Int, types: Set<Stage>): Lesson = Lesson(pool, length, types)

  /** A whole Mixed lesson up front (as if every answer were right): for tests and the golden snapshot. */
  fun build(pool: List<Kana>, length: Int = DEFAULT_LENGTH): List<Exercise> =
    lesson(pool, length).let { l -> l.intros + List(length) { l.next() } }

  /**
   * The kana a reading run uses (S-026): every kana you've started (in [only]), with the next new
   * ones added if there are fewer than [TARGET_POOL].
   */
  fun runPool(only: (Kana) -> Boolean = { true }): List<Kana> {
    val started = script.items.filter { only(it) && !progressOf(it.char).isNew }
    if (started.size >= TARGET_POOL) return started
    return (started + autoPool(TARGET_POOL, only)).distinct()
  }

  private var runTokens = 0

  /**
   * The next piece of a reading run: one kana picked by [likelihood] (weak ones more often, but a
   * bit of everything; a kana missed in this run comes back soon), never [last] again straight
   * away. About every [RUN_WORD_EVERY]th piece is a real word made only from [pool] kana.
   */
  fun runToken(pool: List<Kana>, last: Kana?): List<Kana> {
    question++
    if (++runTokens % RUN_WORD_EVERY == 0) {
      val words = script.words.mapNotNull { w -> script.split(w.kana)?.takeIf { ks -> ks.size > 1 && ks.all { it in pool } } }
      if (words.isNotEmpty()) return words.random(random)
    }
    return listOf(pickWeak(pool, avoid = last))
  }

  /** Introductions (answer shown first) for every kana in [pool] that hasn't been practised yet. */
  fun intros(pool: List<Kana>): List<Exercise> = pool.filter { progressOf(it.char).isNew }
    .map { Exercise.Choice(it, options(it, pool, byRomaji = true), ChoiceMode.KANA_TO_ROMAJI, intro = true) }

  private var lastStageTarget: Kana? = null

  /** The question types [pool] can have here: no listening without a voice, no drawing without strokes, etc. */
  fun possibleTypes(pool: List<Kana>): List<Stage> =
    Stage.forLesson(pool.size, listeningAvailable, drawable = script.hasStrokes && pool.any { it.drawable }, hasWords = script.words.isNotEmpty())

  /**
   * A whole custom lesson up front (S-020): each question's type is weighted towards the skill the
   * pool is weakest in; Trace and Draw share one slot that traces until Tracing is solid.
   */
  fun buildCustom(pool: List<Kana>, length: Int, types: Set<Stage>): List<Exercise> =
    customLesson(pool, length, types).let { l -> l.intros + List(length) { l.next() } }

  /** The next question for a stage in Stages mode, aimed at the pool kana weakest in that skill. */
  fun stageExercise(stage: Stage, pool: List<Kana>): Exercise {
    question++
    return stageQuestion(stage, pool)
  }

  /** [pool] gives the options and words; the question is about one of [targets]. */
  private fun stageQuestion(stage: Stage, pool: List<Kana>, targets: List<Kana> = pool): Exercise {
    val skill = stage.skill
    // Combinations like きゃ aren't drawn, so the drawing stages only use single kana.
    val candidates = if (stage == Stage.TRACE || stage == Stage.DRAW) targets.filter { it.drawable }.ifEmpty { targets } else targets
    val target = focus.due(candidates.map { it.char }, lastStageTarget?.char, question)?.let { c -> candidates.first { it.char == c } }
      ?: weighted(candidates.filter { it != lastStageTarget }.ifEmpty { candidates }) { (1.1f - progressOf(it.char).score(skill)) * focus.boost(it.char) }
    lastStageTarget = target
    return when (stage) {
      Stage.KANA_TO_ROMAJI -> Exercise.Choice(target, options(target, pool, byRomaji = true), ChoiceMode.KANA_TO_ROMAJI)
      Stage.ROMAJI_TO_KANA -> Exercise.Choice(target, options(target, pool, byRomaji = false), ChoiceMode.ROMAJI_TO_KANA)
      Stage.LISTEN -> Exercise.Choice(target, options(target, pool, byRomaji = false), ChoiceMode.SOUND_TO_KANA)
      Stage.PAIRS -> pairs(targets.takeIf { it.size >= 3 } ?: pool)
      Stage.TYPE -> Exercise.TypeSequence(listOf(target))
      Stage.WORDS -> word(pool)
      Stage.LONG_RUN -> longRun(pool)
      Stage.TRACE -> Exercise.Draw(target, ghost = true)
      Stage.DRAW -> Exercise.Draw(target, ghost = false)
    }
  }

  private fun single(target: Kana, pool: List<Kana>, justIntroduced: Boolean): Exercise {
    val p = progressOf(target.char)
    // Past the choice line a kana skips the easy kana → romaji / romaji → kana questions (S-025).
    val easyOk = known(target) < CHOICE_UNTIL
    val unlocked = buildList {
      if (easyOk) add(Skill.RECOGNIZE)
      if (justIntroduced || !easyOk || p.score(Skill.RECOGNIZE) >= 0.3f) { if (easyOk) add(Skill.RECALL); add(Skill.TYPE) }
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

  /** Kana still under the choice line: the ones that get the easy multiple-choice questions (S-025). */
  fun easy(pool: List<Kana>): List<Kana> = pool.filter { known(it) < CHOICE_UNTIL }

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

  /** Kana to type in a row, never the same one twice running (a missed kana is boosted, so it would pile up). */
  private fun longRun(pool: List<Kana>, size: Int = 8): Exercise {
    var last: Kana? = null
    return Exercise.TypeSequence(List(size) { pickWeak(pool, avoid = last).also { last = it } })
  }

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
    focus.due(pool.map { it.char }, avoid?.char, question)?.let { c -> return pool.first { it.char == c } }
    val candidates = pool.filter { it != avoid }.ifEmpty { pool }
    return weighted(candidates, ::likelihood)
  }

  private fun <T> weighted(items: List<T>, weight: (T) -> Float): T {
    val weights = items.map { weight(it).coerceAtLeast(0.01f) }
    var r = random.nextFloat() * weights.sum()
    items.forEachIndexed { i, item -> r -= weights[i]; if (r <= 0f) return item }
    return items.last()
  }

  /** The numbers live in [Tuning]; these names are kept for the code that uses them. */
  companion object {
    const val KNOWN = Tuning.KNOWN
    const val UNLOCK = Tuning.UNLOCK
    const val TARGET_POOL = Tuning.IN_PROGRESS
    const val RUN_WORD_EVERY = Tuning.RUN_WORD_EVERY
    const val DEFAULT_LENGTH = Tuning.DEFAULT_LENGTH
    val LENGTHS = Tuning.LESSON_LENGTHS
    const val GHOST_UNTIL = Tuning.GHOST_UNTIL
    const val CHOICE_UNTIL = Tuning.CHOICE_UNTIL

    /** The easy multiple-choice question types a kana stops getting past [CHOICE_UNTIL]. Listening isn't one: it trains hearing. */
    val EASY_STAGES = setOf(Stage.KANA_TO_ROMAJI, Stage.ROMAJI_TO_KANA, Stage.PAIRS)

    /** Longer sessions spread over a few more kana so they don't get repetitive. */
    fun poolSizeFor(length: Int) = (length / 5).coerceIn(Tuning.IN_PROGRESS, maxOf(Tuning.IN_PROGRESS, Tuning.MAX_POOL))
  }
}
