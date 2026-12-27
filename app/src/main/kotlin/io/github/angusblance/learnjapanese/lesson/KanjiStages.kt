package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.Tuning
import io.github.angusblance.learnjapanese.data.KanaProgress
import kotlin.random.Random

/**
 * Stages for kanji and radicals (S-037), with the same points as kana ([StagePoints]): one stage per
 * picked question type, each needing [StagePoints.TARGET] points, over one group of characters.
 * [pool] is that group; anything new in it is shown first.
 */
class KanjiStages(
  val pool: List<CharItem>,
  private val progressOf: (String) -> KanaProgress,
  types: Set<CharType>,
  private val optionPool: List<CharItem>,
  private val random: Random = Random.Default,
  private val now: () -> Long = System::currentTimeMillis,
) : CharSession {
  val stages: List<CharType> = CharType.entries.filter { it in types }
  private val points = IntArray(stages.size)
  private val intros = ArrayDeque(pool.filter { progressOf(it.key).isNew }.map { CharExercise.Intro(it) })
  private val missed = mutableSetOf<CharItem>()
  private var last: CharItem? = null
  private var made = 0

  /** The stage the latest question belongs to; it only moves on when the next question is made. */
  var index = 0
    private set

  init { require(pool.isNotEmpty() && stages.isNotEmpty()) }

  val stagePoints: List<Int> get() = points.toList()
  val stageCleared: Boolean get() = points[index] >= StagePoints.TARGET
  val progress: Float get() = points.sum() / (stages.size * StagePoints.TARGET).toFloat()

  /** As many as it's taken so far: stages end by points, not by a number of questions. */
  override val total: Int get() = made
  override val done: Boolean get() = points.all { it >= StagePoints.TARGET }

  override fun next(): CharExercise {
    check(!done)
    made++
    intros.removeFirstOrNull()?.let { return it }
    if (stageCleared) index++
    val type = stages[index]
    val item = random.weighted(pool.filter { it != last }.ifEmpty { pool }) {
      CardWeights.weight(progressOf(it.key).stat(type.skill), now(), if (it in missed) Tuning.MISSED_BOOST else 1f)
    }
    last = item
    return KanjiLesson.exercise(item, type.skill) { KanjiLesson.options(item, pool, optionPool, random) }
  }

  override fun onAnswer(item: CharItem, correct: Boolean) {
    points[index] = StagePoints.apply(points[index], correct)
    if (correct) missed -= item else missed += item
  }

  companion object {
    /** Auto's group: the started characters known least, some new ones, then a review of the rest. */
    fun autoPool(items: List<CharItem>, progressOf: (String) -> KanaProgress): List<CharItem> {
      val (fresh, started) = items.partition { progressOf(it.key).isNew }
      val weakest = started.sortedBy { KanjiLesson.known(progressOf(it.key), it) }
      val learning = weakest.filter { KanjiLesson.meaningKnown(progressOf(it.key)) < Tuning.KNOWN }.take(Tuning.IN_PROGRESS)
      val group = learning + fresh.take((Tuning.IN_PROGRESS - learning.size).coerceAtMost(Tuning.MAX_NEW))
      return group + weakest.filter { it !in group }.take(Tuning.IN_PROGRESS - group.size)
    }
  }
}
