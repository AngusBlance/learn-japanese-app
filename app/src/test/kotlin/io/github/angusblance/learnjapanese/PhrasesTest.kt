package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.Phrase
import io.github.angusblance.learnjapanese.data.ProgressBackup
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.WordBook
import io.github.angusblance.learnjapanese.lesson.PhraseExercise
import io.github.angusblance.learnjapanese.lesson.PhraseLesson
import io.github.angusblance.learnjapanese.lesson.PhraseMode
import io.github.angusblance.learnjapanese.ui.lesson.Feedback
import io.github.angusblance.learnjapanese.ui.words.PhraseLessonViewModel
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-007: the Greetings section and its practice lessons. */
class PhrasesTest {
  private val greetings = WordBook.greetings
  private fun ph(id: String) = greetings.phrases.first { it.id == id }

  @Test fun `greetings has the book's 19 phrases in order, each kana in the app`() {
    assertEquals(19, greetings.phrases.size)
    assertEquals("おはよう。", greetings.phrases.first().kana)
    assertEquals("よろしく おねがいします。", greetings.phrases.last().kana)
    assertEquals(greetings.phrases.size, greetings.phrases.map { it.id }.toSet().size)
    // Everything is hiragana the app teaches (plus spaces, brackets, 〜 and 。), except small っ
    // (いってきます), which the theory lessons will teach (S-016).
    greetings.phrases.forEach { p ->
      val kana = p.spoken.replace(" ", "").replace("っ", "")
      assertTrue("${p.kana} -> $kana", Hiragana.split(kana) != null)
    }
  }

  @Test fun `a long e is accepted as ee or ei, as the theory lesson says`() {
    val sensei = Phrase("sensei", "せんせい", "Sensee", "teacher")
    listOf("sensee", "sensei", "Sensē").forEach { assertTrue(it, sensei.accepts(it)) }
    assertTrue(Phrase("eiga", "えいが", "Eiga", "film").accepts("eega"))
    assertFalse(sensei.accepts("sense"))
  }

  @Test fun `romaji answers accept any long-vowel spelling, spaces and the optional parts`() {
    listOf("ohayoo", "Ohayou", "ohayō", "OHAYOO.").forEach { assertTrue(it, ph("ohayoo").accepts(it)) }
    assertFalse(ph("ohayoo").accepts("ohayo gozaimasu"))
    listOf("arigatoo gozaimasu", "arigatougozaimasu", "arigatō gozaimasu").forEach { assertTrue(it, ph("arigatoo-gozaimasu").accepts(it)) }
    listOf("oyasumi", "oyasumi nasai", "oyasuminasai").forEach { assertTrue(it, ph("oyasumi").accepts(it)) }
    listOf("gochisoosama", "gochisousama deshita").forEach { assertTrue(it, ph("gochisoosama").accepts(it)) }
    assertTrue(ph("konnichiwa").accepts("konnichiwa"))
    assertFalse(ph("konnichiwa").accepts("konbanwa"))
    assertTrue(ph("desu").accepts("desu"))
    assertTrue(ph("itte-kimasu").accepts("ittekimasu"))
    assertEquals("おやすみなさい", ph("oyasumi").spoken)
    assertEquals("です", ph("desu").spoken)
  }

  @Test fun `forms expand each bracket`() {
    assertEquals(listOf("Okaeri.", "Okaeri nasai."), Phrase.forms("Okaeri (nasai).").map { it.replace("  ", " ") }.map { it.replace(" .", ".") })
  }

  private fun lesson(map: Map<String, KanaProgress>, seed: Int = 1, length: Int = 20) =
    PhraseLesson(greetings.phrases, { map[it] ?: KanaProgress() }, listening = false, length = length, random = Random(seed), now = { 1_000_000_000L })

  /** Plays a whole lesson, answering every question right except on [wrong]. */
  private fun play(l: PhraseLesson, wrong: Set<String> = emptySet()): List<PhraseExercise> = buildList {
    while (!l.done) {
      val ex = l.next().also(::add)
      val target = when (ex) { is PhraseExercise.Choice -> ex.target; is PhraseExercise.Type -> ex.target; else -> null } ?: continue
      l.onAnswer(target, target.id !in wrong)
    }
  }

  @Test fun `a first lesson introduces the first 3 phrases, each before its first question`() {
    val exercises = play(lesson(emptyMap()))
    val intros = exercises.filterIsInstance<PhraseExercise.Intro>().map { it.phrase.id }
    assertEquals(listOf("ohayoo", "ohayoo-gozaimasu", "konnichiwa"), intros)
    assertEquals(20, exercises.count { it !is PhraseExercise.Intro })
    assertEquals(23, lesson(emptyMap()).also { it.next() }.total)
    exercises.forEachIndexed { i, ex ->
      val target = (ex as? PhraseExercise.Choice)?.target ?: (ex as? PhraseExercise.Type)?.target ?: return@forEachIndexed
      assertTrue("${target.id} asked before its intro", exercises.take(i).any { it is PhraseExercise.Intro && it.phrase == target })
    }
    // New phrases start with choice questions (typing unlocks at 30% Reading).
    assertTrue(exercises.none { it is PhraseExercise.Type })
  }

  @Test fun `choice questions have 4 different options including the answer`() {
    val started = greetings.phrases.associate { it.key to KanaProgress(Skill.entries.associateWith { io.github.angusblance.learnjapanese.data.SkillStat(0.5f, 4, 3) }) }
    val exercises = play(lesson(started, seed = 3, length = 50))
    val choices = exercises.filterIsInstance<PhraseExercise.Choice>()
    assertTrue(choices.isNotEmpty())
    choices.forEach { c ->
      assertEquals(4, c.options.size)
      assertTrue(c.target in c.options)
      assertEquals(4, c.options.map { it.meaning }.toSet().size)
    }
    assertTrue("typing comes once Reading is 30%", exercises.any { it is PhraseExercise.Type })
    assertTrue(choices.any { it.mode == PhraseMode.PHRASE } && choices.any { it.mode == PhraseMode.MEANING })
    assertTrue("no listening without a voice", choices.none { it.mode == PhraseMode.LISTEN })
  }

  @Test fun `a missed phrase comes back within a few questions`() {
    val exercises = play(lesson(emptyMap(), seed = 2), wrong = setOf("ohayoo")).filterNot { it is PhraseExercise.Intro }
    val at = exercises.withIndex().filter { (it.value as? PhraseExercise.Choice)?.target?.id == "ohayoo" || (it.value as? PhraseExercise.Type)?.target?.id == "ohayoo" }.map { it.index }
    assertTrue("asked at $at", at.size >= 4)
    assertTrue("gaps ${at.zipWithNext { a, b -> b - a }}", at.zipWithNext { a, b -> b - a }.all { it in 2..5 })
  }

  @Test fun `answers are saved under word keys, kana progress untouched, and backed up`() {
    val repo = ProgressRepository(file = null)
    repo.record("あ", Skill.RECOGNIZE, true)
    val vm = PhraseLessonViewModel(repo, "greetings", 10, listening = false, random = Random(4))
    var n = 0
    while (!vm.finished && n < 100) {
      when (val ex = vm.current!!) {
        is PhraseExercise.Intro -> Unit
        is PhraseExercise.Choice -> { vm.record(ex.target, ex.mode.skill, true); vm.complete(Feedback(true, "")) }
        is PhraseExercise.Type -> { vm.record(ex.target, Skill.TYPE, true); vm.complete(Feedback(true, "")) }
      }
      vm.next(); n++
    }
    assertTrue(vm.finished)
    assertEquals(10, vm.answeredCount)
    assertTrue(repo.get("word:ohayoo").attempts > 0)
    assertEquals(1, repo.get("あ").attempts)
    assertTrue(vm.known(ph("ohayoo")) > 0f)
    val backup = ProgressBackup(kana = repo.progress.value, settings = emptyMap())
    assertTrue("word:ohayoo" in backup.kana)
  }
}
