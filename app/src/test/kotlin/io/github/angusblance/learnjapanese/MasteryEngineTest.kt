package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.MasteryEngine
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.SkillStat
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.LessonFocus
import io.github.angusblance.learnjapanese.lesson.LessonOptions
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.ui.lesson.Feedback
import io.github.angusblance.learnjapanese.ui.lesson.LessonViewModel
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-024: the owner's scoring rule (percentages, streaks, multiplying penalties) and re-asking missed kana. */
class MasteryEngineTest {
  /** Scores (as whole %) after answering [answers] in order, starting from [start]. */
  private fun run(start: Float, answers: String): List<Int> {
    var stat = SkillStat(score = start)
    return answers.map { a ->
      stat = MasteryEngine.update(stat, correct = a == 'R', now = 1)
      Math.round(stat.score * 1000) / 10.0
    }.map { Math.round(it).toInt() }
  }

  @Test fun `worked examples from the story`() {
    // Equations: right s + G(1 − s), G = min(0.2(1 + 0.25r), 0.5); wrong s(1 − L), L = min(0.25 × 1.6^m, 0.7).
    assertEquals("new kana, right ×5: each right in a row adds more", listOf(20, 40, 58, 73, 84), run(0f, "RRRRR"))
    assertEquals("known kana, wrong ×4: each wrong in a row costs more", listOf(75, 45, 16, 5), run(1f, "WWWW"))
    assertEquals("one slip then right ×3 recovers", listOf(75, 80, 85, 90), run(1f, "WRRR"))
    assertEquals("a barely-known kana loses little", listOf(15, 9, 3), run(0.2f, "WWW"))
  }

  @Test fun `scores stay between 0 and 100 percent`() {
    run(0f, "W".repeat(30)).forEach { assertTrue(it >= 0) }
    run(0f, "R".repeat(60)).forEach { assertTrue(it <= 100) }
    assertEquals(0.5f, MasteryEngine.gain(streak = 100))
    assertEquals(0.7f, MasteryEngine.loss(misses = 100))
  }

  @Test fun `streaks, misses and lapses are counted`() {
    var s = SkillStat(score = 0.9f)
    s = MasteryEngine.update(s, true, 1); s = MasteryEngine.update(s, true, 2)
    assertEquals(2, s.streak); assertEquals(0, s.misses)
    s = MasteryEngine.update(s, false, 3)
    assertEquals(0, s.streak); assertEquals(1, s.misses); assertEquals(1, s.lapses)
    s = MasteryEngine.update(s, false, 4)
    assertEquals("only a drop from known is a lapse", 1, s.lapses)
    assertEquals(4, s.attempts); assertEquals(2, s.correct)
  }

  @Test fun `graded drawings scale the gain and the loss`() {
    val half = MasteryEngine.update(SkillStat(0.5f), correct = true, now = 1, quality = 0.5f)
    assertEquals(0.55f, half.score, 0.001f) // 0.5 + 0.2 × 0.5 × 0.5
    val nearMiss = MasteryEngine.update(SkillStat(0.8f), correct = false, now = 1, quality = 0.8f)
    assertEquals(0.76f, nearMiss.score, 0.001f) // 0.8 × (1 − 0.25 × 0.2)
  }

  @Test fun `progress saved before S-024 loads with its scores`() {
    val dir = createTempDirectory().toFile()
    File(dir, "p.json").writeText(
      """{"version":1,"kana":{"あ":{"skills":{"RECOGNIZE":{"score":0.83,"attempts":5,"correct":5,"lastPracticed":17}}}}}""",
    )
    val repo = ProgressRepository(File(dir, "p.json"))
    val stat = repo.get("あ").stat(Skill.RECOGNIZE)
    assertEquals(0.83f, stat.score); assertEquals(5, stat.attempts); assertEquals(0, stat.streak); assertEquals(0, stat.misses)
  }

  @Test fun `kana not practised for a long time are more likely, the score never fades`() {
    val day = 24L * 60 * 60 * 1000
    val p = KanaProgress().record(Skill.RECOGNIZE, true, now = 1 * day)
    val b = { now: Long -> SessionBuilder(Hiragana, { p }, false, Random(1), now = { now }) }
    val a = Hiragana["あ"]
    // Reading at 20% rests 15^0.2 ≈ 1.7 days; after that its card is overdue and weighs more (S-028).
    assertEquals(b(2 * day).likelihood(a), b(1 * day).likelihood(a), 0.0001f)
    assertTrue(b(10 * day).likelihood(a) > b(2 * day).likelihood(a))
    assertEquals(0.2f, p.score(Skill.RECOGNIZE))
  }

  @Test fun `focus brings a missed kana back a few questions later until it's right twice`() {
    val f = LessonFocus()
    val all = listOf("あ", "い", "う")
    f.onAnswer("あ", correct = false, question = 3, gap = 3)
    assertEquals(null, f.due(all, avoid = null, question = 5))
    assertEquals("あ", f.due(all, avoid = null, question = 6))
    f.onAnswer("あ", correct = true, question = 6, gap = 2)
    assertEquals("re-asks are spaced", null, f.due(all, avoid = null, question = 8))
    assertEquals("あ", f.due(all, avoid = null, question = 9))
    f.onAnswer("あ", correct = true, question = 9, gap = 2)
    assertEquals("cleared after two rights", emptySet<String>(), f.struggling)
    assertEquals(1f, f.boost("あ"))
  }

  @Test fun `in a Mixed lesson a kana you keep missing keeps coming back`() {
    val repo = ProgressRepository(file = null)
    val chars = listOf("あ", "い", "う", "え", "お")
    chars.forEach { c -> repeat(3) { Skill.entries.forEach { s -> repo.record(c, s, true) } } }
    val builder = SessionBuilder(Hiragana, repo::get, listeningAvailable = false, Random(5))
    val vm = LessonViewModel(repo, chars, LessonOptions(30, stages = false), false, builder)
    val asked = mutableListOf<String>()
    var firstMiss = -1
    while (!vm.finished) {
      val ex = vm.current!!
      val targets = when (ex) {
        is Exercise.Choice -> listOf(ex.target)
        is Exercise.Pairs -> ex.kana
        is Exercise.TypeSequence -> ex.chars
        is Exercise.Draw -> listOf(ex.target)
        is Exercise.Run -> emptyList()
      }
      asked += targets.joinToString("") { it.char }
      targets.forEach { k ->
        val right = k.char != "え" // always wrong on え
        if (!right && firstMiss < 0) firstMiss = vm.index
        vm.record(k, Skill.RECOGNIZE, right)
      }
      vm.complete(Feedback(true, "")); vm.next()
    }
    assertEquals(30, asked.size)
    val after = asked.drop(firstMiss + 1)
    val withE = after.count { "え" in it }
    // Without the focus え would be about 1 in 5; missed, it's asked roughly every 3rd question.
    assertTrue("え came back $withE times in ${after.size}: $asked", withE >= after.size / 4)
    assertTrue("え is never asked twice in a row on its own: $asked", asked.zipWithNext().none { (a, b) -> a == "え" && b == "え" })
  }
}
