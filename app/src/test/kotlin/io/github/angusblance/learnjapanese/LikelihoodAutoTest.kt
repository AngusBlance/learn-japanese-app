package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.MasteryEngine
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.SkillStat
import io.github.angusblance.learnjapanese.lesson.CardWeights
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.ExerciseFactory
import io.github.angusblance.learnjapanese.lesson.Pick
import io.github.angusblance.learnjapanese.lesson.QuestionPicker
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.lesson.WorkingSet
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-028: card weights, the working set with learning steps, and the rules for what the formula would miss. */
class LikelihoodAutoTest {
  private val day = CardWeights.DAY_MS
  private val now = 100 * day
  private fun k(c: String): Kana = Hiragana[c]

  /** Every skill of [kana] at [score], last asked [daysAgo] days ago. */
  private fun at(score: Float, daysAgo: Int = 0, kana: Kana = k("か")) =
    KanaProgress(kana.skills.associateWith { SkillStat(score, attempts = 5, correct = 4, lastPracticed = now - daysAgo * day) })

  private fun picker(map: Map<String, KanaProgress>, pool: List<Kana>, seed: Int = 1, gateNew: Boolean = true, maxNew: Int = 3) =
    QuestionPicker(pool, { map[it] ?: KanaProgress() }, listening = true, random = Random(seed), now = { now }, gateNew = gateNew, maxNew = maxNew)

  private val Pick.kana: Kana? get() = (this as? Pick.Single)?.card?.kana
  private val Pick.drawing: Boolean get() = (this as? Pick.Single)?.card?.skill.let { it == Skill.DRAW || it == Skill.DRAW_GUIDED }

  // ---- §1 the formula ----

  @Test fun `the worked examples from the story`() {
    // s, days since asked, focus, expected weight
    val table = listOf(
      Triple(0.2f, 0f, 1f) to 0.81f, // new-ish
      Triple(0.5f, 1f, 1f) to 0.36f, // learning
      Triple(0.9f, 1f, 1f) to 0.04f, // known
      Triple(0.9f, 30f, 1f) to 0.85f, // known, left a month: 0.04 + 0.5 × (30 / 11.44 − 1)
      Triple(1.0f, 7f, 1f) to 0.01f, // mastered
      Triple(1.0f, 45f, 1f) to 1.01f, // mastered, left 45 days: 0.01 + 0.5 × 2
      Triple(0.9f, 0f, 4f) to 0.16f, // known, missed this lesson
    )
    table.forEach { (input, expected) ->
      val (s, t, focus) = input
      assertEquals("s=$s t=$t focus=$focus", expected, CardWeights.weight(s, t, focus), 0.006f)
    }
    assertEquals("capped", 2f, CardWeights.weight(0f, 400f), 0f)
  }

  @Test fun `rest grows with the score`() {
    listOf(0f to 1f, 0.5f to 3.87f, 0.8f to 8.73f, 0.9f to 11.44f, 1f to 15f).forEach { (s, days) ->
      assertEquals(days, CardWeights.rest(s), 0.01f)
    }
  }

  @Test fun `a kana's weight is the sum of its cards, and known kana weigh far less`() {
    val weak = CardWeights.kanaWeight(k("か"), at(0.2f), now, listening = true)
    val known = CardWeights.kanaWeight(k("か"), at(0.9f, daysAgo = 1), now, listening = true)
    // Weak: Reading + Tracing at 0.81 each; known: Typing, Listening, Writing at 0.04 each.
    assertEquals(1.62f, weak, 0.01f); assertEquals(0.12f, known, 0.01f)
  }

  // ---- §2 working set and learning steps ----

  @Test fun `a missed kana is back within 2-3 questions, then 4, then 8 after it settles`() {
    repeat(20) { seed ->
      val set = WorkingSet(random = Random(seed))
      set.join("あ", dueAt = 1)
      set.onAnswer("あ", correct = false, question = 1)
      val first = set.dueAt("あ")!! - 1
      assertTrue("first gap $first", first in 2..3)
      set.onAnswer("あ", correct = true, question = 1 + first)
      val second = set.dueAt("あ")!! - (1 + first)
      assertTrue("second gap $second", second in 3..5)
      val q = 1 + first + second
      set.onAnswer("あ", correct = true, question = q)
      assertFalse("settled after two rights", "あ" in set)
      // One follow-up from outside the set about 8 questions later.
      assertNull(set.due(q + 6, avoid = null))
      val back = (q + 7..q + 9).first { set.due(it, avoid = null) == "あ" }
      assertTrue(back - q in 7..9)
    }
  }

  @Test fun `failing the follow-up asks to rejoin, passing it ends it`() {
    val set = WorkingSet(random = Random(1))
    set.join("あ", 1); set.onAnswer("あ", false, 1); set.onAnswer("あ", true, 4); set.onAnswer("あ", true, 8)
    assertTrue(set.onAnswer("あ", correct = false, question = 16))
    val set2 = WorkingSet(random = Random(1))
    set2.join("あ", 1); set2.onAnswer("あ", false, 1); set2.onAnswer("あ", true, 4); set2.onAnswer("あ", true, 8)
    assertFalse(set2.onAnswer("あ", correct = true, question = 16))
    assertNull(set2.due(30, avoid = null))
  }

  @Test fun `a settled kana leaves and another joins, and the same kana never comes twice running`() {
    val pool = Hiragana.basic.take(15)
    val map = pool.associate { it.char to at(0.4f, kana = it) }
    val p = picker(map, pool)
    val firstSet = p.members.toSet()
    assertEquals(5, firstSet.size)
    val asked = mutableListOf<Kana>()
    repeat(40) {
      val pick = p.next()
      pick.kana?.let { kk -> asked += kk; p.onAnswer(kk, correct = true) }
    }
    assertTrue("the set rotated: ${p.members} vs $firstSet", p.members.toSet() != firstSet)
    assertTrue("touched ${asked.toSet().size} kana", asked.toSet().size > 5)
    assertTrue(asked.zipWithNext().none { (a, b) -> a == b })
  }

  @Test fun `a new kana comes back a couple of questions after it's introduced`() {
    val p = picker(emptyMap(), Hiragana.basic.take(10), gateNew = true)
    assertEquals(listOf("あ", "い", "う"), p.takeNewcomers().map { it.char })
    val asked = List(8) { p.next().also { pk -> pk.kana?.let { p.onAnswer(it, true) } }.kana?.char }
    val a = asked.withIndex().filter { it.value == "あ" }.map { it.index }
    assertTrue("あ asked at $a in $asked", a.size >= 2 && a[1] - a[0] <= 3)
  }

  // ---- §3 rules ----

  @Test fun `a kana not asked for 7 days gets a check-up early in the lesson`() {
    val pool = Hiragana.basic.take(12)
    val map = pool.associate { it.char to at(0.9f, daysAgo = 1, kana = it) } + ("か" to at(0.9f, daysAgo = 10))
    val p = picker(map, pool)
    val early = List(4) { p.next() }
    assertTrue("$early", early.any { it is Pick.Single && it.checkup && it.card.kana.char == "か" })
  }

  @Test fun `a never-tried skill on a known kana is asked once`() {
    val pool = Hiragana.basic.take(8)
    val map = pool.associate { it.char to at(0.9f, daysAgo = 1, kana = it) }.toMutableMap()
    map["き"] = KanaProgress(map["き"]!!.skills - Skill.DRAW)
    val p = picker(map, pool)
    val picks = List(10) { p.next() }.filterIsInstance<Pick.Single>().filter { it.checkup }
    assertEquals(1, picks.count { it.card.kana.char == "き" && it.card.skill == Skill.DRAW })
  }

  @Test fun `a slip makes a kana twice as likely for a couple of days`() {
    val slipped = MasteryEngine.update(SkillStat(0.9f, 5, 5), correct = false, now = now)
    assertEquals(now, slipped.lastLapse)
    val p = at(0.5f).let { it.copy(skills = it.skills + (Skill.TYPE to it.stat(Skill.TYPE).copy(lastLapse = now - day))) }
    val plain = at(0.5f)
    assertEquals(2f * CardWeights.kanaWeight(k("か"), plain, now, true), CardWeights.kanaWeight(k("か"), p, now, true), 0.001f)
    assertEquals(CardWeights.kanaWeight(k("か"), plain, now + 3 * day, true), CardWeights.kanaWeight(k("か"), p, now + 3 * day, true), 0.001f)
  }

  @Test fun `mixed-up kana are remembered on both and offered as each other's options`() {
    val repo = ProgressRepository(file = null, clock = { now })
    repo.noteMixUp(target = k("さ"), picked = k("ち"))
    assertEquals(setOf("ち"), repo.get("さ").mixUps.keys)
    assertEquals(setOf("さ"), repo.get("ち").mixUps.keys)
    assertTrue("a mix-up doesn't start a kana", repo.get("ち").isNew)
    repeat(10) { seed ->
      val f = ExerciseFactory(Hiragana, repo::get, Random(seed), now = { now })
      val pool = listOf("あ", "い", "う", "え", "お").map(::k)
      assertTrue(k("ち") in f.options(k("さ"), pool, byRomaji = true))
    }
    assertTrue(CardWeights.boost(repo.get("さ"), now) > 1f)
    assertEquals(1f, CardWeights.boost(repo.get("さ"), now + 8 * day), 0f)
  }

  @Test fun `the lucky dip and the outside share reach known kana`() {
    val pool = Hiragana.basic.take(20)
    val map = pool.associate { it.char to at(0.95f, daysAgo = 1, kana = it) } +
      Hiragana.basic.take(5).associate { it.char to at(0.2f, kana = it) }
    val p = picker(map, pool)
    val asked = List(100) { p.next().also { pk -> pk.kana?.let { p.onAnswer(it, false) } } }.mapNotNull { it.kana }
    val known = asked.count { it !in Hiragana.basic.take(5) }
    assertTrue("known kana asked $known times out of ${asked.size}", known in 3..50)
  }

  @Test fun `new kana come in only while fewer than 8 kana are under 60 percent, and not while known cards are overdue`() {
    val started = Hiragana.basic.take(12)
    val pool = Hiragana.basic.take(16)
    fun mapWith(under: Int, overdueKnown: Int = 0): Map<String, KanaProgress> = started.withIndex().associate { (i, kk) ->
      kk.char to when {
        i < under -> at(0.3f, kana = kk)
        i < under + overdueKnown -> at(0.9f, daysAgo = 20, kana = kk)
        else -> at(0.9f, daysAgo = 1, kana = kk)
      }
    }
    assertTrue(picker(mapWith(8), pool).takeNewcomers().isEmpty())
    assertEquals(listOf("す"), picker(mapWith(7), pool).takeNewcomers().map { it.char })
    // 7 under the line, but 4 known kana left for 20 days: 4 × 3 cards (Typing, Listening, Writing) overdue > 10.
    assertTrue(picker(mapWith(7, overdueKnown = 4), pool).takeNewcomers().isEmpty())
    assertEquals(listOf("す"), picker(mapWith(7, overdueKnown = 3), pool).takeNewcomers().map { it.char })
  }

  @Test fun `a kana past 60 percent still holds back new kana until it's recalled and traced a bit`() {
    val started = Hiragana.basic.take(8)
    val pool = Hiragana.basic.take(12)
    // 7 kana under the line, one (く) at 70% overall but never traced and Recall only 20%.
    val shaky = at(0.9f, kana = k("く")).let { p ->
      p.copy(skills = p.skills + (Skill.RECALL to p.stat(Skill.RECALL).copy(score = 0.2f)) - Skill.DRAW_GUIDED)
    }
    val map = started.associate { it.char to at(0.3f, kana = it) } + ("く" to shaky)
    assertTrue(picker(map, pool).takeNewcomers().isEmpty())
    val solid = shaky.copy(skills = shaky.skills + (Skill.RECALL to SkillStat(0.4f, 3, 3)) + (Skill.DRAW_GUIDED to SkillStat(0.2f, 1, 1)))
    assertEquals(listOf("け"), picker(map + ("く" to solid), pool).takeNewcomers().map { it.char })
  }

  @Test fun `drawing comes at most every 3rd and at least about every 5th question`() {
    repeat(5) { seed ->
      val pool = Hiragana.basic.take(10)
      val p = picker(pool.associate { it.char to at(0.4f, kana = it) }, pool, seed)
      val draws = (1..60).filter { p.next().also { pk -> pk.kana?.let { kk -> p.onAnswer(kk, true) } }.drawing }
      val gaps = draws.zipWithNext { a, b -> b - a }
      // A Pairs or word slot can push a due drawing back by a question or two.
      assertTrue("draws at $draws", gaps.all { it in 3..7 } && draws.first() <= 6)
    }
  }

  // ---- lessons ----

  @Test fun `an Auto lesson from scratch introduces the first kana, each card before its first question`() {
    val b = SessionBuilder(Hiragana, { KanaProgress() }, listeningAvailable = false, random = Random(2))
    val lesson = b.buildAuto(20)
    val introAt = lesson.withIndex().filter { (it.value as? Exercise.Choice)?.intro == true }.associate { (it.value as Exercise.Choice).target.char to it.index }
    assertEquals(setOf("あ", "い", "う"), introAt.keys)
    lesson.withIndex().forEach { (i, ex) ->
      if (ex !is Exercise.Choice || !ex.intro) ex.kanaOf().forEach { kk -> assertTrue("${kk.char} asked before its intro", introAt[kk.char]!! < i) }
    }
    assertEquals(20, lesson.count { !(it is Exercise.Choice && it.intro) })
  }

  private fun Exercise.kanaOf(): List<Kana> = when (this) {
    is Exercise.Choice -> listOf(target)
    is Exercise.Pairs -> kana
    is Exercise.TypeSequence -> chars
    is Exercise.Draw -> listOf(target)
    is Exercise.Run -> emptyList()
  }

  @Test fun `progress saved by v0_1_25 loads, with no slips or mix-ups`() {
    val dir = createTempDirectory().toFile()
    File(dir, "p.json").writeText(
      """{"version":1,"kana":{"あ":{"skills":{"TYPE":{"score":0.7,"attempts":9,"correct":7,"lastPracticed":17,"streak":2,"misses":0,"lapses":1}}}}}""",
    )
    val p = ProgressRepository(File(dir, "p.json")).get("あ")
    assertEquals(0.7f, p.score(Skill.TYPE)); assertEquals(1, p.stat(Skill.TYPE).lapses)
    assertEquals(0L, p.stat(Skill.TYPE).lastLapse)
    assertEquals(emptyMap<String, Long>(), p.mixUps)
    dir.deleteRecursively()
  }
}
