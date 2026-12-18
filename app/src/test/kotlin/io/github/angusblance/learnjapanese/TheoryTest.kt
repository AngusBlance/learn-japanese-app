package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.ProgressBackup
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.Theory
import io.github.angusblance.learnjapanese.data.TheoryQuestion
import io.github.angusblance.learnjapanese.lesson.TheoryQuiz
import io.github.angusblance.learnjapanese.ui.theory.TheoryQuizViewModel
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-016: the hiragana theory lessons' content and their "Check yourself" quizzes. */
class TheoryTest {
  /** Hepburn romaji for hiragana the app teaches, with small っ doubling the next consonant (っち → tch). */
  private fun romanise(kana: String): String {
    val out = StringBuilder()
    var i = 0
    var double = false
    while (i < kana.length) {
      if (kana[i] == 'っ') { double = true; i++; continue }
      val k = (minOf(2, kana.length - i) downTo 1).firstNotNullOf { n -> Hiragana.items.firstOrNull { it.char == kana.substring(i, i + n) } }
      out.append(if (double) (if (k.romaji.startsWith("ch")) "t" else k.romaji.take(1)) + k.romaji else k.romaji)
      double = false
      i += k.char.length
    }
    return out.toString()
  }

  /** Spellings that say the same: long e/o written ei/ee and ou/oo, apostrophes and spaces dropped. */
  private fun same(romaji: String) = romaji.lowercase().filter { it in 'a'..'z' }.replace("ei", "ee").replace("ou", "oo")

  @Test fun `five lessons in order, each with three to five questions`() {
    assertEquals(listOf("small-tsu", "long-vowels", "n", "dropped-vowels", "pitch"), Theory.lessons.map { it.id })
    assertEquals((1..5).toList(), Theory.lessons.map { it.number })
    Theory.lessons.forEach { l ->
      assertTrue(l.id, l.questions.size in 3..5)
      assertEquals(l.id, l.questions.size, l.questions.map { it.id }.toSet().size)
      assertTrue(l.id, l.parts.isNotEmpty() && l.parts.all { it.text.isNotBlank() })
      assertTrue(l.id, l.examples.isNotEmpty())
    }
  }

  @Test fun `every example is hiragana the app teaches, with a meaning and the right romaji`() {
    Theory.lessons.flatMap { it.examples }.forEach { ex ->
      assertTrue(ex.kana, ex.meaning.isNotBlank())
      assertTrue(ex.kana, Hiragana.split(ex.kana.replace("っ", "")) != null)
      assertEquals(ex.kana, same(romanise(ex.kana)), same(ex.romaji))
    }
  }

  @Test fun `the romaji check itself handles small tsu, long vowels and apostrophes`() {
    assertEquals("matcha", romanise("まっちゃ"))
    assertEquals("zasshi", romanise("ざっし"))
    assertEquals(same("sensee"), same(romanise("せんせい")))
    assertEquals(same("ren'ai"), same(romanise("れんあい")))
  }

  @Test fun `pitch pairs mark every beat high or low, the first two different`() {
    val pairs = Theory.lessons.flatMap { it.examples }.filter { it.pitch != null }
    assertEquals(4, pairs.size)
    pairs.forEach { ex ->
      val p = ex.pitch!!
      assertEquals(ex.kana, ex.kana.length, p.length)
      assertTrue(ex.kana, p.all { it == 'H' || it == 'L' } && p[0] != p[1])
      assertTrue("pitch pairs have no sound: one spelling, one clip", !ex.hasSound)
    }
    // Same spelling, opposite tune, different meaning.
    pairs.groupBy { it.kana }.values.forEach { (a, b) -> assertTrue(a.pitch != b.pitch && a.meaning != b.meaning) }
  }

  @Test fun `every question has its answer among distinct options, and anything it shows or says has sound`() {
    Theory.lessons.forEach { l ->
      l.questions.forEach { q ->
        assertTrue("${q.id}: ${q.answer}", q.answer in q.options)
        assertEquals(q.id, q.options.size, q.options.toSet().size)
        assertTrue(q.id, q.options.size in 2..4 && q.prompt.isNotBlank() && q.explain.isNotBlank())
        listOfNotNull(q.show, q.hear).forEach { assertTrue("${q.id}: $it has no example with sound", it in Theory.spoken) }
      }
    }
    assertEquals(Skill.LISTEN, Theory.smallTsu.questions.first { it.hear != null }.skill)
    assertEquals(Skill.RECOGNIZE, Theory.smallTsu.questions.first { it.hear == null }.skill)
  }

  private fun quizOrder(quiz: TheoryQuiz): List<TheoryQuestion> = generateSequence { quiz.next()?.question }.toList()

  @Test fun `the quiz asks every question, weakest first, and leaves out listening while muted`() {
    val l = Theory.smallTsu
    val strong = l.questions.first { it.id == "katta" }
    val progress = mapOf(l.key(strong) to (1..6).fold(KanaProgress()) { p, i -> p.record(Skill.RECOGNIZE, true, i * 1000L) })
    val order = quizOrder(TheoryQuiz(l, { progress[it] ?: KanaProgress() }, listening = true, random = Random(1)))
    assertEquals(l.questions.toSet(), order.toSet())
    assertEquals(strong, order.last())
    val muted = quizOrder(TheoryQuiz(l, { KanaProgress() }, listening = false, random = Random(1)))
    assertTrue(muted.none { it.hear != null })
    assertEquals(l.questions.size - 1, muted.size)
  }

  @Test fun `a missed question comes back once at the end`() {
    val quiz = TheoryQuiz(Theory.n, { KanaProgress() }, listening = true, random = Random(2))
    val first = quiz.next()!!.question
    quiz.onAnswer(first, false)
    // The others, answered right, then the missed one again; missing it twice doesn't loop.
    val rest = generateSequence { quiz.next()?.question?.also { quiz.onAnswer(it, it != first) } }.toList()
    assertEquals(Theory.n.questions.size, rest.size)
    assertEquals(first, rest.last())
    assertNull(quiz.next())
  }

  @Test fun `answers are saved under theory keys, raise the lesson's known, and are backed up`() {
    val repo = ProgressRepository(file = null)
    val vm = TheoryQuizViewModel(repo, "pitch", listening = false, random = Random(3))
    assertEquals(0f, vm.before, 0f)
    var asked = 0
    while (!vm.finished) {
      val q = vm.current!!.question
      vm.answer(q.answer)
      assertTrue(vm.feedback!!.correct)
      vm.next()
      asked++
    }
    assertEquals(Theory.pitch.questions.size, asked)
    assertEquals(asked, vm.right)
    assertTrue(vm.known > 0f)
    val keys = repo.progress.value.keys
    assertEquals(Theory.pitch.questions.map { Theory.pitch.key(it) }.toSet(), keys)
    assertTrue(keys.all { it.startsWith("theory:pitch/") })
    // The backup carries them like any other progress.
    val restored = ProgressBackup.decode(ProgressBackup.encode(ProgressBackup(kana = repo.progress.value)))
    assertNotNull(restored)
    assertEquals(keys, restored!!.kana.keys)
  }

  @Test fun `muted, the listening question isn't counted or asked, so known can still reach the top`() {
    val l = Theory.smallTsu
    assertEquals(l.questions.size - 1, l.askable(listening = false).size)
    assertEquals(l.questions.size, l.askable(listening = true).size)
    val progress = l.askable(listening = false).associate { q ->
      l.key(q) to (1..8).fold(KanaProgress()) { p, i -> p.record(q.skill, true, i * 1000L) }
    }
    val mutedKnown = l.known(progress, listening = false)
    assertTrue("muted known $mutedKnown", mutedKnown >= 0.75f)
    assertTrue(l.known(progress, listening = true) < mutedKnown)
    // The quiz's own known uses the same set.
    val repo = ProgressRepository(file = null)
    val vm = TheoryQuizViewModel(repo, l.id, listening = false, random = Random(7))
    while (!vm.finished) { vm.answer(vm.current!!.question.answer); vm.next() }
    assertEquals(l.known(repo.progress.value, listening = false), vm.known, 0f)
  }

  @Test fun `a wrong answer shows what was picked and comes back`() {
    val repo = ProgressRepository(file = null)
    val vm = TheoryQuizViewModel(repo, "n", listening = true, random = Random(5))
    val total = vm.total
    val q = vm.current!!.question
    vm.answer(q.options.first { it != q.answer })
    assertTrue(!vm.feedback!!.correct && vm.feedback!!.detail!!.contains("You picked"))
    assertEquals(total + 1, vm.total)
  }
}
