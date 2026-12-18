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
  /** Whether listening questions can be asked right now: the app sets it to follow the mute button. */
  var listeningNow: () -> Boolean = { listeningAvailable }

  private fun known(k: Kana): Float = progressOf(k.char).overallFor(k)

  /** Builds the exercises once the kana and question type are chosen (S-028 §4). */
  private val make = ExerciseFactory(script, progressOf, random, now)
  private val pickKana: KanaPick = { pool, avoid -> pickWeak(pool, avoid) }
  /** Stages keeps its own rule (S-028 leaves it unchanged): weaker overall, missed, or not seen for days. */
  private val pickKanaStages: KanaPick = { pool, avoid -> pickWeak(pool, avoid, ::stagesLikelihood) }

  private fun stagesLikelihood(k: Kana): Float =
    (1.1f - known(k)) * focus.boost(k.char) * MasteryEngine.staleness(progressOf(k.char).lastPracticed, now())

  /** Brings back kana missed in this lesson (S-024). One builder is used per lesson. */
  val focus = LessonFocus()

  /** Questions made so far in this lesson (intros not counted): the focus's clock. */
  private var question = 0

  /** The Mixed lesson being played, if any: its question picker hears about answers too. */
  private var current: Lesson? = null

  /** Tells the lesson how a question on [k] went, so a missed kana comes back a few questions later. */
  fun noteAnswer(k: Kana, correct: Boolean) {
    current?.review?.let { it.onAnswer(correct); return }
    current?.picker?.let { it.onAnswer(k, correct); return }
    val gap = if (!correct || k.char in focus.struggling) Tuning.REASK_GAP.random(random) else 0
    focus.onAnswer(k.char, correct, question, gap)
  }

  /**
   * How likely [k] is to be asked next in a reading run or custom typing run (S-028): its kana
   * weight (the sum of its cards' weights, see [CardWeights]), much more if missed this run.
   */
  fun likelihood(k: Kana): Float =
    CardWeights.kanaWeight(k, progressOf(k.char), now(), listeningNow()) * focus.boost(k.char)

  /** Whether Auto practice may introduce [k]: が once か is known well enough, きゃ once き and や are. */
  fun unlocked(k: Kana): Boolean = script.prerequisites(k).all { known(it) >= UNLOCK }

  /**
   * Automatic mode: the characters you're currently learning that you know least, topped up with
   * the next new unlocked characters in table order (basic, then が…ぽ, then きゃ…; at most [Tuning.MAX_NEW]
   * per session, a few more in long sessions) and weak reviews.
   */
  /**
   * Mixed Auto practice (S-028): every started kana (in [only]) plus the next new unlocked kana in
   * table order it may bring in. The question picker chooses from these as the lesson goes.
   */
  fun autoCandidates(length: Int = DEFAULT_LENGTH, only: (Kana) -> Boolean = { true }): List<Kana> {
    val items = script.items.filter(only)
    val started = items.filter { !progressOf(it.char).isNew }
    val fresh = items.filter { progressOf(it.char).isNew && unlocked(it) }.take(maxNewFor(length))
    return items.filter { it in started || it in fresh }
  }

  /** Stages and custom Auto lessons: a fixed group of kana for the whole lesson. */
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
  inner class Lesson internal constructor(
    private val pool: List<Kana>,
    val length: Int,
    private val types: Set<Stage>?,
    /** Mixed lessons: chooses each card (S-028). Custom lessons pick by type instead. */
    internal val picker: QuestionPicker?,
    /** A daily review (S-010): asks these due cards in order instead. */
    internal val review: ReviewQueue<Kana>? = null,
  ) {
    val intros: List<Exercise>
    private val kinds: List<Stage>
    private val bothWriting: Boolean
    private var made = 0
    private var prevStage: Stage? = null
    /** Questions waiting behind a "New kana!" card for a kana that just joined. */
    private val queue = ArrayDeque<Exercise>()
    private var introsLater = 0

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
      intros = when {
        picker != null -> picker.takeNewcomers().map { make.intro(it, optionsPool()) }
        review != null -> emptyList()
        else -> intros(pool)
      }
    }

    /** The kana this lesson asks about (a review: the kana of its due cards). */
    val kana: List<Kana> get() = pool

    /** Questions plus "New kana!" cards so far (grows when a new kana joins mid-lesson, or a review re-asks a miss). */
    val total: Int get() = review?.total ?: (intros.size + introsLater + length)
    val done: Boolean get() = review?.done ?: (made >= length && queue.isEmpty())

    fun next(): Exercise {
      queue.removeFirstOrNull()?.let { return it }
      made++; question++
      if (review != null) return reviewQuestion(review)
      if (picker == null) return custom()
      val ex = mixed(picker)
      val newcomers = picker.takeNewcomers()
      if (newcomers.isEmpty()) return ex
      // A new kana joined: its "New kana!" card comes before the question.
      introsLater += newcomers.size
      val cards = newcomers.map { make.intro(it, optionsPool()) }
      queue.addAll(cards.drop(1)); queue.add(ex)
      return cards.first()
    }

    /**
     * A due card, asked in its own skill; the other kana in the review give the options. Muted mid-review,
     * a Listening card is asked another way and stays due: Recall (pick the kana) under the choice line,
     * typing past it, where a kana no longer gets choice questions (S-025).
     */
    private fun reviewQuestion(review: ReviewQueue<Kana>): Exercise {
      val card = review.next()
      val silent = if (known(card.item) < CHOICE_UNTIL) Skill.RECALL else Skill.TYPE
      val skill = if (card.skill == Skill.LISTEN && !listeningNow()) silent else card.skill
      return make.forSkill(card.item, skill, (pool + card.item).distinct())
    }

    /** Distractors for choice questions come from the kana being worked on. */
    private fun optionsPool(): List<Kana> = picker?.members?.ifEmpty { null } ?: pool

    private fun mixed(picker: QuestionPicker): Exercise = when (val pick = picker.next()) {
      is Pick.Single -> make.forSkill(pick.card.kana, pick.card.skill, (optionsPool() + pick.card.kana).distinct())
      is Pick.Pairs -> make.pairs(pick.kana)
      is Pick.Word -> make.word(pick.kana, picker::runPick)
      is Pick.LongRun -> make.longRun(pick.kana, pick = picker::runPick)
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
      val ex = stageQuestion(stage, pool, targets = if (limitEasy && stage in EASY_STAGES) easyKana else pool, byCard = true)
      return if (bothWriting && ex is Exercise.Draw) make.draw(ex.target) else ex
    }
  }

  /** A Mixed lesson over the kana the learner chose, made as you go: any of them may join the working set. */
  fun lesson(pool: List<Kana>, length: Int = DEFAULT_LENGTH): Lesson =
    Lesson(pool, length, null, QuestionPicker(pool, progressOf, listeningAvailable, random, now, gateNew = false, maxNew = Int.MAX_VALUE, listeningNow = { listeningNow() }))
      .also { current = it }

  /**
   * A Mixed Auto lesson (S-028) over [candidates] (from [autoCandidates]): new kana come in only
   * while few kana are in progress, at most [Tuning.MAX_NEW] (more in long lessons).
   */
  fun autoLesson(candidates: List<Kana>, length: Int = DEFAULT_LENGTH): Lesson =
    Lesson(candidates, length, null, QuestionPicker(candidates, progressOf, listeningAvailable, random, now, gateNew = true, maxNew = maxNewFor(length), unlocked = ::unlocked, listeningNow = { listeningNow() }))
      .also { current = it }

  /**
   * The daily review (S-010): this script's cards due by [by] (the end of today), most overdue first,
   * at most [length] of them; null if nothing is due. Its kana (the ones with due cards) give the options.
   */
  fun reviewLesson(length: Int, by: Long = Review.endOfDay(now())): Lesson? {
    val cards = dueCards(by)
    if (cards.isEmpty()) return null
    val queue = ReviewQueue(cards, length, random)
    val kana = cards.take(length).map { it.item }.distinct()
    return Lesson(kana, length, null, null, queue).also { current = it }
  }

  /** This script's cards due by [by] (the end of today), most overdue first (S-010). */
  fun dueCards(by: Long = Review.endOfDay(now())): List<ReviewCard<Kana>> =
    Review.kanaCards(script.items, progressOf, listeningNow(), by, now())

  /** A whole review up front, as if every answer were right: for tests. */
  fun buildReview(length: Int, by: Long = Review.endOfDay(now())): List<Exercise> =
    reviewLesson(length, by)?.playAllRight().orEmpty()

  /** A lesson with only the question [types] the learner picked (S-020), made as you go. */
  fun customLesson(pool: List<Kana>, length: Int, types: Set<Stage>): Lesson = Lesson(pool, length, types, null).also { current = null }

  /** A whole Mixed lesson up front, as if every answer were right: for tests and the golden snapshot. */
  fun build(pool: List<Kana>, length: Int = DEFAULT_LENGTH): List<Exercise> = lesson(pool, length).playAllRight()

  /** A whole Mixed Auto lesson up front, as if every answer were right. */
  fun buildAuto(length: Int = DEFAULT_LENGTH): List<Exercise> = autoLesson(autoCandidates(length), length).playAllRight()

  private fun Lesson.playAllRight(): List<Exercise> = intros + buildList {
    while (!done) {
      val ex = next().also(::add)
      if (ex is Exercise.Choice && ex.intro) continue
      ex.kana().forEach { noteAnswer(it, true) }
    }
  }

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
    if (random.nextFloat() < Tuning.LUCKY_DIP) return listOf(pool.filter { it != last }.ifEmpty { pool }.random(random))
    return listOf(pickWeak(pool, avoid = last))
  }

  /** Introductions (answer shown first) for every kana in [pool] that hasn't been practised yet. */
  fun intros(pool: List<Kana>): List<Exercise> = pool.filter { progressOf(it.char).isNew }.map { make.intro(it, pool) }

  private var lastStageTarget: Kana? = null

  /** The question types [pool] can have here: no listening without a voice, no drawing without strokes, etc. */
  fun possibleTypes(pool: List<Kana>): List<Stage> =
    Stage.forLesson(pool.size, listeningNow(), drawable = script.hasStrokes && pool.any { it.drawable }, hasWords = script.words.isNotEmpty())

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
  private fun stageQuestion(stage: Stage, pool: List<Kana>, targets: List<Kana> = pool, byCard: Boolean = false): Exercise {
    val skill = stage.skill
    // Combinations like きゃ aren't drawn, so the drawing stages only use single kana.
    val candidates = if (stage == Stage.TRACE || stage == Stage.DRAW) targets.filter { it.drawable }.ifEmpty { targets } else targets
    val target = focus.due(candidates.map { it.char }, lastStageTarget?.char, question)?.let { c -> candidates.first { it.char == c } }
      ?: weighted(candidates.filter { it != lastStageTarget }.ifEmpty { candidates }) {
        // Custom lessons pick kana by card weight (S-028); Stages keeps its own rule.
        if (byCard) CardWeights.weight(progressOf(it.char).stat(skill), now(), focus.boost(it.char))
        else (1.1f - progressOf(it.char).score(skill)) * focus.boost(it.char)
      }
    lastStageTarget = target
    return make.forStage(stage, target, pool, targets, if (byCard) pickKana else pickKanaStages)
  }

  /** Kana still under the choice line: the ones that get the easy multiple-choice questions (S-025). */
  fun easy(pool: List<Kana>): List<Kana> = pool.filter { known(it) < CHOICE_UNTIL }

  private fun pickWeak(pool: List<Kana>, avoid: Kana?, weight: (Kana) -> Float = ::likelihood): Kana {
    focus.due(pool.map { it.char }, avoid?.char, question)?.let { c -> return pool.first { it.char == c } }
    val candidates = pool.filter { it != avoid }.ifEmpty { pool }
    return weighted(candidates, weight)
  }

  private fun <T> weighted(items: List<T>, weight: (T) -> Float): T = random.weighted(items, weight)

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
    /** Most new kana one lesson of [length] questions brings in. */
    fun maxNewFor(length: Int) = if (length >= 50) Tuning.MAX_NEW_LONG else Tuning.MAX_NEW

    fun poolSizeFor(length: Int) = (length / 5).coerceIn(Tuning.IN_PROGRESS, maxOf(Tuning.IN_PROGRESS, Tuning.MAX_POOL))
  }
}

/** Which kana an exercise asks about (Pairs, words and runs: all of them; a "New kana!" card: none). */
fun Exercise.kana(): List<Kana> = when (this) {
  is Exercise.Choice -> if (intro) emptyList() else listOf(target)
  is Exercise.Pairs -> kana
  is Exercise.TypeSequence -> chars
  is Exercise.Draw -> listOf(target)
  is Exercise.Run -> emptyList()
}
