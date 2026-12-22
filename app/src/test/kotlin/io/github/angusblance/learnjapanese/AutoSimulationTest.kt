package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.SkillStat
import io.github.angusblance.learnjapanese.lesson.ChoiceMode
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.LessonOptions
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.ui.lesson.Feedback
import io.github.angusblance.learnjapanese.ui.lesson.LessonViewModel
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * S-028: simulated learners play 20-question Auto lessons through the real view model, one lesson
 * every 12 hours, and we measure how Auto behaves. A learner gets a question right with probability
 * `score + bonus` (at most 95%). The numbers (before and after S-028) are in the story's context log.
 */
class AutoSimulationTest {
  data class Stats(
    val startedAfter10: Int,
    val startedAfter30: Int,
    /** Average distinct kana asked per lesson (from lesson 5 on). */
    val distinctPerLesson: Double,
    /** Median questions between two asks of a weak (< 60%) kana in one lesson. */
    val medianWeakGap: Int,
    /** Share of one-kana questions on kana already ≥ 80% known. */
    val reviewShare: Double,
  )

  private fun Exercise.kana(): List<Kana> = when (this) {
    is Exercise.Choice -> if (intro) emptyList() else listOf(target)
    is Exercise.Pairs -> kana
    is Exercise.TypeSequence -> chars
    is Exercise.Draw -> listOf(target)
    is Exercise.Run -> emptyList()
  }

  private fun ChoiceMode.skill() = when (this) {
    ChoiceMode.KANA_TO_ROMAJI -> Skill.RECOGNIZE
    ChoiceMode.ROMAJI_TO_KANA -> Skill.RECALL
    ChoiceMode.SOUND_TO_KANA -> Skill.LISTEN
  }

  private val start = 1_700_000_000_000L
  private val day = 24 * 3_600_000L

  /** All 46 basic kana started: a third known well, a third half-known, a third weak; last seen 0–20 days ago. */
  private fun established(seed: Int): Map<String, KanaProgress> {
    val r = Random(seed)
    return Hiragana.basic.withIndex().associate { (i, k) ->
      val level = when (i % 3) { 0 -> 0.9f; 1 -> 0.55f; else -> 0.2f }
      k.char to KanaProgress(k.skills.associateWith {
        SkillStat(score = (level + r.nextFloat() * 0.2f - 0.1f).coerceIn(0f, 1f), attempts = 5, correct = 3, lastPracticed = start - r.nextLong(0, 20) * day)
      })
    }
  }

  fun simulate(seed: Int, bonus: Float = 0.2f, lessons: Int = 30, startWith: Map<String, KanaProgress> = emptyMap()): Stats {
    var t = start
    val repo = ProgressRepository(file = null, clock = { t }).apply { replaceAll(startWith) }
    val learner = Random(seed)
    var after10 = 0
    val distinct = mutableListOf<Int>()
    val weakGaps = mutableListOf<Int>()
    var single = 0
    var review = 0
    repeat(lessons) { n ->
      val builder = SessionBuilder(Hiragana, repo::get, listeningAvailable = true, random = Random(seed * 1000 + n), now = { t })
      val vm = LessonViewModel(repo, emptyList(), LessonOptions(20, stages = false), true, builder)
      val startScore = Hiragana.items.associate { it.char to repo.get(it.char).overallFor(it) }
      val seenAt = mutableMapOf<String, Int>()
      val askedThisLesson = mutableSetOf<String>()
      var q = 0
      while (!vm.finished) {
        val ex = vm.current!!
        val kana = ex.kana()
        if (kana.isNotEmpty()) {
          q++
          kana.forEach { k ->
            askedThisLesson += k.char
            val before = seenAt[k.char]
            if (before != null && (startScore[k.char] ?: 0f) < 0.6f) weakGaps += q - before
            seenAt[k.char] = q
          }
          if (kana.size == 1) { single++; if ((startScore[kana[0].char] ?: 0f) >= 0.8f) review++ }
        }
        var allRight = true
        kana.forEach { k ->
          val skill = when (ex) {
            is Exercise.Choice -> ex.mode.skill()
            is Exercise.Pairs -> Skill.RECOGNIZE
            is Exercise.Draw -> if (ex.ghost) Skill.DRAW_GUIDED else Skill.DRAW
            else -> Skill.TYPE
          }
          val right = learner.nextFloat() < (repo.get(k.char).score(skill) + bonus).coerceAtMost(0.95f)
          allRight = allRight && right
          vm.record(k, skill, right)
        }
        t += 10_000
        vm.complete(Feedback(allRight, "")); vm.next()
      }
      if (n >= 4) distinct += askedThisLesson.size
      t += 12 * 3_600_000L
      if (n == 9) after10 = repo.progress.value.count { !it.value.isNew }
    }
    return Stats(
      startedAfter10 = after10,
      startedAfter30 = repo.progress.value.count { !it.value.isNew },
      distinctPerLesson = distinct.average(),
      medianWeakGap = weakGaps.sorted().let { if (it.isEmpty()) 0 else it[it.size / 2] },
      reviewShare = review.toDouble() / single.coerceAtLeast(1),
    )
  }

  private fun average(name: String, runs: List<Stats>): Stats {
    runs.forEach { println("S-028 simulation $name: $it") }
    return Stats(
      runs.sumOf { it.startedAfter10 } / runs.size, runs.sumOf { it.startedAfter30 } / runs.size,
      runs.map { it.distinctPerLesson }.average(), runs.map { it.medianWeakGap }.sorted()[runs.size / 2], runs.map { it.reviewShare }.average(),
    ).also { println("S-028 simulation $name average: $it") }
  }

  @Test fun `from scratch, new kana keep coming in`() {
    // Before S-028 (v0.1.25) this learner was stuck at 8 kana after 10 lessons and still 8 after 30.
    // New kana now keep coming in; with IN_PROGRESS = 5 (owner, 2026-12-22) the pace is tighter: ~8-9 after 30.
    val slow = average("slow learner (score + 0.2)", (1..3).map { simulate(it, bonus = 0.2f) })
    assertTrue("$slow", slow.startedAfter30 >= 7)
    // With IN_PROGRESS = 5: a quick learner reaches ~13-16 started after 30 lessons (was ~18-21 at IN_PROGRESS = 8).
    val quick = average("quick learner (score + 0.4)", (1..3).map { simulate(it, bonus = 0.4f) })
    assertTrue("$quick", quick.startedAfter30 >= 12)
    assertTrue("a weak kana comes back within a few questions: $quick", quick.medianWeakGap <= 4)
  }

  @Test fun `with 46 kana started, lessons spread out and keep some review`() {
    // Before S-028: 8 distinct kana a lesson and no review of known kana.
    val s = average("established learner", (1..3).map { simulate(it, bonus = 0.3f, lessons = 10, startWith = established(it)) })
    assertTrue("touches more kana a lesson: $s", s.distinctPerLesson >= 9.5)
    assertTrue("weak kana come back soon: $s", s.medianWeakGap <= 4)
    assertTrue("some review of known kana: $s", s.reviewShare in 0.05..0.4)
  }
}
