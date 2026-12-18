package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.SkillStat
import io.github.angusblance.learnjapanese.data.WordBook
import io.github.angusblance.learnjapanese.lesson.CardWeights
import io.github.angusblance.learnjapanese.lesson.ChoiceMode
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.LessonOptions
import io.github.angusblance.learnjapanese.lesson.PhraseExercise
import io.github.angusblance.learnjapanese.lesson.PhraseReview
import io.github.angusblance.learnjapanese.lesson.Review
import io.github.angusblance.learnjapanese.lesson.ReviewCard
import io.github.angusblance.learnjapanese.lesson.ReviewQueue
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.lesson.kana
import io.github.angusblance.learnjapanese.ui.lesson.LessonViewModel
import io.github.angusblance.learnjapanese.ui.words.PhraseLessonViewModel
import java.util.TimeZone
import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-010: what's due today (on the S-028 schedule), the order a review asks it in, and the review lessons. */
class DailyReviewTest {
  private val day = CardWeights.DAY_MS
  private val hour = day / 24
  /** Day 100, noon UTC. */
  private val now = 100 * day + 12 * hour
  private val endOfToday = 101 * day

  private fun stat(score: Float, lastAsked: Long, attempts: Int = 3) = SkillStat(score, attempts = attempts, correct = 1, lastPracticed = lastAsked)

  private fun progress(vararg skills: Pair<Skill, SkillStat>) = KanaProgress(skills.toMap())

  // ---- what's due ----

  @Test fun `the worked examples from the story`() {
    val map = mapOf(
      "か" to progress(Skill.RECOGNIZE to stat(0f, 99 * day + 12 * hour)),
      "き" to progress(Skill.TYPE to stat(0.5f, 97 * day), Skill.RECOGNIZE to stat(0.5f, now)),
      "く" to progress(Skill.DRAW to stat(0.9f, 90 * day), Skill.DRAW_GUIDED to stat(0.9f, now)),
      "け" to progress(Skill.RECOGNIZE to stat(0.9f, 80 * day)),
      "こ" to progress(Skill.RECOGNIZE to stat(0.6f, now)),
    )
    val cards = Review.dueCards(listOf("か", "き", "く", "け", "こ"), { map.getValue(it).skills.keys.toList() + Skill.LISTEN }, { c, s -> map.getValue(c).stat(s) }, endOfToday, now)
    // け is 1.79 rests late, か exactly 1, き 0.90 (due at about 9 pm); く isn't due until tomorrow; こ's Listening was never tried.
    assertEquals(listOf(ReviewCard("け", Skill.RECOGNIZE), ReviewCard("か", Skill.RECOGNIZE), ReviewCard("き", Skill.TYPE)), cards)
    assertEquals(1.79f, Review.lateness(map.getValue("け").stat(Skill.RECOGNIZE), now), 0.01f)
    assertEquals((97 + 3.873) * day, Review.dueAt(map.getValue("き").stat(Skill.TYPE)).toDouble(), hour / 60.0)
  }

  @Test fun `a never-tried card is new, not due`() {
    assertEquals(Long.MAX_VALUE, Review.dueAt(SkillStat()))
    assertFalse(Review.isDue(SkillStat(), Long.MAX_VALUE - 1, now))
  }

  @Test fun `due today means due before the next local midnight`() {
    val utc = TimeZone.getTimeZone("UTC")
    assertEquals(endOfToday, Review.endOfDay(now, utc))
    assertEquals(endOfToday, Review.endOfDay(100 * day, utc))
    assertEquals(endOfToday, Review.endOfDay(endOfToday - 1, utc))
    // In Tokyo (UTC+9) noon UTC is 9 pm, so the day ends three hours later.
    assertEquals(now + 3 * hour, Review.endOfDay(now, TimeZone.getTimeZone("Asia/Tokyo")))
  }

  @Test fun `kana cards are the ones each started kana has now, so listening drops out without a voice`() {
    val asked = 90 * day
    val map = mapOf("あ" to KanaProgress(Hiragana["あ"].skills.associateWith { stat(0.55f, asked) }))
    val withVoice = Review.kanaCards(Hiragana.items, { map[it] ?: KanaProgress() }, listening = true, by = endOfToday, now = now)
    val silent = Review.kanaCards(Hiragana.items, { map[it] ?: KanaProgress() }, listening = false, by = endOfToday, now = now)
    // Under the choice line: Reading, Recall, Typing, Listening, and the drawing card (Writing: Tracing is past the ghost line).
    assertEquals(listOf(Skill.RECOGNIZE, Skill.RECALL, Skill.TYPE, Skill.LISTEN, Skill.DRAW), withVoice.map { it.skill }.sortedBy { it.ordinal })
    assertEquals(withVoice.map { it.skill } - Skill.LISTEN, silent.map { it.skill })
    assertTrue(withVoice.all { it.item == Hiragana["あ"] })
  }

  // ---- the queue ----

  @Test fun `the queue never asks the same item twice running if another can go first`() {
    val cards = listOf("a", "a", "a", "b", "c").mapIndexed { i, c -> ReviewCard(c, Skill.entries[i]) }
    val q = ReviewQueue(cards, 20, Random(1))
    val asked = buildList { while (!q.done) add(q.next().also { q.onAnswer(true) }) }
    assertEquals(cards.toSet(), asked.toSet())
    assertEquals(5, asked.size)
    assertEquals(listOf("a", "b", "a", "c", "a"), asked.map { it.item })
  }

  @Test fun `a review asks at most the lesson length`() {
    val cards = (1..30).map { ReviewCard(it, Skill.RECOGNIZE) }
    val q = ReviewQueue(cards, 20, Random(1))
    assertEquals(20, q.total)
    assertEquals((1..20).toList(), buildList { while (!q.done) add(q.next().item.also { q.onAnswer(true) }) })
  }

  @Test fun `a missed card comes back once, a few questions later`() {
    for (seed in 1..20) {
      val cards = (1..10).map { ReviewCard(it, Skill.RECOGNIZE) }
      val q = ReviewQueue(cards, 20, Random(seed))
      val asked = mutableListOf<Int>()
      while (!q.done) {
        val c = q.next(); asked += c.item
        q.onAnswer(c.item != 3) // 3 is always wrong
        q.onAnswer(true) // a second report of the same question is ignored
      }
      val at = asked.withIndex().filter { it.value == 3 }.map { it.index }
      assertEquals("seed $seed: $asked", 2, at.size)
      assertTrue("seed $seed: $asked", at[1] - at[0] - 1 in Tuning.REASK_GAP.first - 1..Tuning.REASK_GAP.last - 1)
      assertEquals(11, q.total)
      assertEquals(11, asked.size)
    }
  }

  // ---- kana review lessons ----

  /** あ–こ started 20 days ago at 50% (all due), さ–そ asked just now (not due). */
  private fun started(): MutableMap<String, KanaProgress> {
    val map = mutableMapOf<String, KanaProgress>()
    "あいうえおかきくけこ".forEach { c -> map["$c"] = KanaProgress(Hiragana["$c"].skills.associateWith { stat(0.5f, now - 20 * day) }) }
    "さしすせそ".forEach { c -> map["$c"] = KanaProgress(Hiragana["$c"].skills.associateWith { stat(0.5f, now) }) }
    return map
  }

  @Test fun `a kana review asks only due cards, each in its own skill, and none twice`() {
    val map = started()
    val builder = SessionBuilder(Hiragana, { map[it] ?: KanaProgress() }, listeningAvailable = false, random = Random(4), now = { now })
    val due = builder.dueCards(endOfToday)
    assertEquals(40, due.size) // 10 kana × Reading, Recall, Typing, Writing (no voice)
    val lesson = builder.reviewLesson(20, endOfToday)!!
    assertTrue(lesson.intros.isEmpty())
    val asked = mutableListOf<Pair<String, Skill>>()
    while (!lesson.done) {
      val ex = lesson.next()
      val k = ex.kana().single()
      val skill = when (ex) {
        is Exercise.Choice -> if (ex.mode == ChoiceMode.KANA_TO_ROMAJI) Skill.RECOGNIZE else Skill.RECALL
        is Exercise.TypeSequence -> Skill.TYPE
        is Exercise.Draw -> if (ex.ghost) Skill.DRAW_GUIDED else Skill.DRAW
        else -> error("unexpected $ex")
      }
      asked += k.char to skill
      builder.noteAnswer(k, true)
    }
    assertEquals(20, asked.size)
    assertEquals(asked.size, asked.distinct().size)
    assertEquals(due.take(20).map { it.item.char to it.skill }.toSet(), asked.toSet())
    assertTrue(asked.none { it.first in "さしすせそ" })
    assertTrue(asked.zipWithNext().none { (a, b) -> a.first == b.first })
  }

  /** Plays [vm] to the end, answering every question right in the skill its exercise trains. */
  private fun playRight(vm: LessonViewModel): List<Exercise> = buildList {
    var steps = 0
    while (!vm.finished && steps++ < 200) {
      val ex = vm.current!!.also(::add)
      when (ex) {
        is Exercise.Draw -> vm.record(ex.target, if (ex.ghost) Skill.DRAW_GUIDED else Skill.DRAW, true)
        is Exercise.TypeSequence -> vm.record(ex.chars.single(), Skill.TYPE, true)
        is Exercise.Choice -> vm.record(ex.target, when (ex.mode) {
          ChoiceMode.KANA_TO_ROMAJI -> Skill.RECOGNIZE
          ChoiceMode.ROMAJI_TO_KANA -> Skill.RECALL
          ChoiceMode.SOUND_TO_KANA -> Skill.LISTEN
        }, true)
        else -> error("unexpected $ex")
      }
      vm.complete(io.github.angusblance.learnjapanese.ui.lesson.Feedback(true, ""))
      vm.next()
    }
  }

  /** A review of [kana]'s cards (all at [score], asked 20 days ago), muted once it has started. */
  private fun mutedReview(kana: String, score: Float): Triple<List<Exercise>, SessionBuilder, ProgressRepository> {
    val repo = ProgressRepository(file = null, clock = { now })
      .apply { replaceAll(mapOf(kana to KanaProgress(Hiragana[kana].skills.associateWith { stat(score, now - 20 * day) }))) }
    var listening = true
    val builder = SessionBuilder(Hiragana, repo::get, listeningAvailable = true, random = Random(1), now = { now })
    val vm = LessonViewModel(repo, emptyList(), LessonOptions(20, stages = false, review = true), true, builder, listeningNow = { listening })
    assertTrue(vm.review)
    listening = false // muted after the first question was made
    return Triple(playRight(vm), builder, repo)
  }

  @Test fun `muted mid-review, a listening card is asked as recall instead, and is still due after unmuting`() {
    val (asked, builder, _) = mutedReview("あ", 0.55f)
    // Reading, Recall, Typing, Listening, Writing; the first question was made while sound was on.
    assertEquals(5, asked.size)
    assertTrue(asked.none { it is Exercise.Choice && it.mode == ChoiceMode.SOUND_TO_KANA })
    assertEquals(ChoiceMode.KANA_TO_ROMAJI, (asked.first() as Exercise.Choice).mode)
    // Under the choice line the stand-in is Recall (pick the kana); right answers along the way may lift
    // あ past the line, and then it's typed instead (see the next test).
    assertTrue(asked.drop(1).all { it is Exercise.Draw || it is Exercise.TypeSequence || (it as Exercise.Choice).mode != ChoiceMode.SOUND_TO_KANA })
    // Unmuted, Listening is the one card still due: the others were just asked.
    builder.listeningNow = { true }
    assertEquals(listOf(ReviewCard(Hiragana["あ"], Skill.LISTEN)), builder.dueCards(endOfToday))
  }

  @Test fun `muted, a known kana's listening card is typed instead of a choice question`() {
    val (asked, builder, repo) = mutedReview("か", 0.7f) // past the choice line: Typing, Listening, Writing
    assertEquals(3, asked.size)
    assertTrue(asked.none { it is Exercise.Choice })
    assertEquals(2, asked.count { it is Exercise.TypeSequence })
    builder.listeningNow = { true }
    assertEquals(now - 20 * day, repo.get("か").stat(Skill.LISTEN).lastPracticed)
    assertEquals(listOf(Skill.LISTEN), builder.dueCards(endOfToday).map { it.skill })
  }

  @Test fun `a card missed late at night isn't due again just after midnight`() {
    val missed = 100 * day + 23 * hour + 30 * 60_000L // 23:30
    val card = stat(0f, missed)
    val utc = TimeZone.getTimeZone("UTC")
    val justAfter = 101 * day + 5 * 60_000L // 00:05
    val morning = 101 * day + 8 * hour // 08:00
    assertFalse(Review.isDue(card, Review.endOfDay(justAfter, utc), justAfter))
    assertTrue(Review.isDue(card, Review.endOfDay(morning, utc), morning))
    assertEquals(8, Tuning.REVIEW_MIN_GAP_HOURS)
  }

  @Test fun `muted, a kana under the choice line gets recall for its listening card`() {
    val map = mapOf("あ" to KanaProgress(Hiragana["あ"].skills.associateWith { stat(0.55f, now - 20 * day) }))
    val builder = SessionBuilder(Hiragana, { map[it] ?: KanaProgress() }, listeningAvailable = true, random = Random(1), now = { now })
    val lesson = builder.reviewLesson(20, endOfToday)!!
    builder.listeningNow = { false }
    val asked = buildList { while (!lesson.done) add(lesson.next().also { builder.noteAnswer(Hiragana["あ"], true) }) }
    assertEquals(5, asked.size)
    assertEquals(2, asked.count { it is Exercise.Choice && it.mode == ChoiceMode.ROMAJI_TO_KANA }) // Recall, and Listening asked as Recall
  }

  @Test fun `nothing due means no review`() {
    val map = mapOf("あ" to KanaProgress(Hiragana["あ"].skills.associateWith { stat(0.9f, now) }))
    val builder = SessionBuilder(Hiragana, { map[it] ?: KanaProgress() }, listeningAvailable = true, random = Random(1), now = { now })
    assertNull(builder.reviewLesson(20, endOfToday))
    assertTrue(builder.buildReview(20, endOfToday).isEmpty())
  }

  @Test fun `reviewing a card takes it off today's list`() {
    val repo = ProgressRepository(file = null, clock = { now }).apply { replaceAll(started()) }
    val builder = SessionBuilder(Hiragana, repo::get, listeningAvailable = false, random = Random(2), now = { now })
    val vm = LessonViewModel(repo, emptyList(), LessonOptions(10, stages = false, review = true), false, builder)
    assertTrue(vm.review)
    val before = builder.dueCards().size
    var steps = 0
    while (!vm.finished && steps++ < 100) {
      when (val ex = vm.current!!) {
        is Exercise.Draw -> vm.record(ex.target, if (ex.ghost) Skill.DRAW_GUIDED else Skill.DRAW, true)
        is Exercise.TypeSequence -> vm.record(ex.chars.single(), Skill.TYPE, true)
        is Exercise.Choice -> vm.record(ex.target, if (ex.mode == ChoiceMode.KANA_TO_ROMAJI) Skill.RECOGNIZE else Skill.RECALL, true)
        else -> error("unexpected $ex")
      }
      vm.complete(io.github.angusblance.learnjapanese.ui.lesson.Feedback(true, ""))
      vm.next()
    }
    assertEquals(10, vm.total)
    assertEquals(before - 10, builder.dueCards().size)
  }

  @Test fun `a review with nothing due is an Auto practice lesson instead`() {
    val repo = ProgressRepository(file = null, clock = { now })
    val builder = SessionBuilder(Hiragana, repo::get, listeningAvailable = true, random = Random(2), now = { now })
    val vm = LessonViewModel(repo, emptyList(), LessonOptions(20, stages = false, review = true), true, builder)
    assertFalse(vm.review)
    assertEquals(Hiragana["あ"], (vm.current as Exercise.Choice).target) // the first "New kana!" card
  }

  @Test fun `lesson options saved before reviews existed still load`() {
    val old = Json.decodeFromString<LessonOptions>("""{"length":20,"stages":false,"script":"KATAKANA"}""")
    assertFalse(old.review)
    assertEquals(Scripts.katakana.id, old.script)
  }

  // ---- Words review ----

  @Test fun `a Words review asks the phrase cards due today, across sections`() {
    val phrases = WordBook.sections.flatMap { it.phrases }
    val (a, b, c) = phrases
    val map = mapOf(
      a.key to progress(Skill.RECOGNIZE to stat(0.6f, now - 10 * day), Skill.RECALL to stat(0.6f, now)),
      b.key to progress(Skill.RECOGNIZE to stat(0.2f, now - 3 * day)),
      c.key to progress(Skill.RECOGNIZE to stat(0.9f, now)),
    )
    val review = PhraseReview(phrases, { map[it] ?: KanaProgress() }, listening = false, length = 20, random = Random(1), now = now, by = endOfToday)
    val asked = buildList { while (!review.done) add(review.next().also { review.onAnswer(a, true) }) }
    // a's Reading is 2.0 rests late (10 days / 5.08), b's 1.7 (3 / 1.72); a's Recall was asked today, its Typing never; b has no Typing card yet (Reading under 30%).
    assertEquals(listOf(a to Skill.RECOGNIZE, b to Skill.RECOGNIZE), asked.map { (it as PhraseExercise.Choice).let { ch -> ch.target to ch.mode.skill } })
    asked.forEach { ex -> (ex as PhraseExercise.Choice).let { assertEquals(4, it.options.size); assertTrue(it.target in it.options) } }
    assertTrue(PhraseReview(phrases, { KanaProgress() }, false, 20, Random(1), now, endOfToday).isEmpty)
  }

  @Test fun `muted mid-review, a Words listening card is asked as recall and stays due`() {
    val phrases = WordBook.sections.flatMap { it.phrases }
    val a = phrases.first()
    val map = mapOf(a.key to progress(Skill.RECOGNIZE to stat(0.6f, now), Skill.LISTEN to stat(0.6f, now - 10 * day)))
    var listening = true
    val review = PhraseReview(phrases, { map[it] ?: KanaProgress() }, listening = true, length = 20, random = Random(1), now = now, by = endOfToday, listeningNow = { listening })
    assertEquals(1, review.total)
    listening = false
    val ex = review.next() as PhraseExercise.Choice
    assertEquals(Skill.RECALL, ex.mode.skill)
    review.onAnswer(a, false) // a miss re-asks it once, still not by sound
    val again = review.next() as PhraseExercise.Choice
    assertEquals(Skill.RECALL, again.mode.skill)
    assertTrue(review.done)
  }

  @Test fun `a Words review with nothing due practises every section instead`() {
    val vm = PhraseLessonViewModel(ProgressRepository(file = null), "", 10, listening = false, random = Random(1), now = { now }, review = true)
    assertFalse(vm.reviewing)
    assertTrue(vm.current is PhraseExercise.Intro)
  }
}
