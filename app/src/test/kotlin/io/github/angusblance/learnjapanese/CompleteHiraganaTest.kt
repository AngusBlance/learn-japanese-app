package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.KanaGroup
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.SkillStat
import io.github.angusblance.learnjapanese.data.StrokeData
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.RomajiInput
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.lesson.Stage
import io.github.angusblance.learnjapanese.lesson.StrokeMatcher
import io.github.angusblance.learnjapanese.lesson.TypedResult
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Dakuten/handakuten (が…ぽ) and combinations (きゃ…ぴょ), as in the owner's textbook (S-006). */
class CompleteHiraganaTest {
  private val ref = StrokeData.parse(File("src/main/assets/${Hiragana.strokeAsset!!}").readText())

  private fun progress(vararg known: Pair<String, Float>): (String) -> KanaProgress {
    val map = known.toMap()
    return { char ->
      map[char]?.let { level -> KanaProgress(Hiragana[char].skills.associateWith { SkillStat(level, 5, 5) }) } ?: KanaProgress()
    }
  }

  @Test fun `the table matches the book - 46 basic, 25 voiced, 33 combinations`() {
    assertEquals(46, Hiragana.items.count { it.group == KanaGroup.BASIC })
    assertEquals(25, Hiragana.items.count { it.group == KanaGroup.VOICED })
    assertEquals(33, Hiragana.items.count { it.group == KanaGroup.COMBO })
    assertTrue(Hiragana.grid(KanaGroup.VOICED).all { it.second.size == 5 && it.second.all { k -> k != null } })
    assertTrue(Hiragana.grid(KanaGroup.COMBO).all { it.second.size == 3 && it.second.all { k -> k != null } })
    // The book's spellings.
    mapOf("ぢ" to "ji", "づ" to "zu", "じ" to "ji", "ぱ" to "pa", "しゃ" to "sha", "ちょ" to "cho", "じゃ" to "ja", "ぎゅ" to "gyu", "ぴょ" to "pyo")
      .forEach { (k, r) -> assertEquals(k, r, Hiragana[k].romaji) }
  }

  @Test fun `typing accepts the book's spelling and the common alternatives`() {
    listOf("ぢ" to "di", "づ" to "du", "じ" to "zi", "しゃ" to "sya", "ちゃ" to "tya", "じゃ" to "jya", "じゅ" to "zyu", "ぢ" to "ji", "きゃ" to "kya")
      .forEach { (k, typed) -> assertEquals("$typed for $k", TypedResult.CORRECT, RomajiInput.check(typed, Hiragana[k])) }
    assertEquals(TypedResult.INCOMPLETE, RomajiInput.check("ky", Hiragana["きゃ"]))
    assertEquals(TypedResult.WRONG, RomajiInput.check("ki", Hiragana["きゃ"]))
  }

  @Test fun `voiced kana are drawn as the plain kana plus the marks`() {
    Hiragana.items.filter { it.group == KanaGroup.VOICED }.forEach { k ->
      val base = Hiragana.base(k)!!
      val marks = if (k.romaji.startsWith("p")) 1 else 2
      assertEquals(k.char, ref.getValue(base.char).size + marks, ref.getValue(k.char).size)
    }
    // Leaving the dakuten off is a wrong stroke count, so it fails.
    val m = StrokeMatcher.match(ref.getValue("か"), ref.getValue("が"))
    assertFalse(m.passed)
    assertFalse(m.countOk)
    assertTrue(StrokeMatcher.match(ref.getValue("が"), ref.getValue("が")).passed)
  }

  @Test fun `combinations have no writing skills, so they can still reach 100 percent`() {
    val kya = Hiragana["きゃ"]
    assertFalse(kya.drawable)
    var p = KanaProgress()
    kya.skills.forEach { s -> repeat(25) { p = p.record(s, true, 0) } }
    assertTrue(p.overallFor(kya) > 0.99f)
    assertTrue("a kana with writing skills would still be missing those", p.overall < 0.8f)
  }

  @Test fun `auto practice only brings in が once か is known, and きゃ once き and や are`() {
    val allBasicStarted = Hiragana.basic.map { it.char to 0.3f }.toTypedArray()
    fun fresh(p: (String) -> KanaProgress) = SessionBuilder(Hiragana, p, listeningAvailable = true, Random(1)).let { b -> Hiragana.items.filter { p(it.char).isNew && b.unlocked(it) } }

    assertTrue(fresh(progress(*allBasicStarted)).isEmpty())
    val kaKnown = progress(*allBasicStarted, "か" to 0.7f)
    assertEquals(listOf("が"), fresh(kaKnown).map { it.char })
    val kiYaKnown = progress(*allBasicStarted, "き" to 0.7f, "や" to 0.7f)
    assertEquals(listOf("ぎ", "きゃ"), fresh(kiYaKnown).map { it.char })
    // A brand-new learner still starts at あ.
    assertEquals("あ", SessionBuilder(Hiragana, { KanaProgress() }, true, Random(1)).autoPool().first().char)
  }

  @Test fun `combinations are never drawn, in mixed sessions or stages`() {
    val combos = Hiragana.items.filter { it.group == KanaGroup.COMBO }.take(5)
    val b = SessionBuilder(Hiragana, progress(*combos.map { it.char to 0.5f }.toTypedArray()), true, Random(3))
    val session = b.build(combos, 50)
    assertEquals(50, session.size)
    assertTrue(session.none { it is Exercise.Draw })
    assertEquals(emptyList<Stage>(), Stage.forLesson(5, true, drawable = false).filter { it == Stage.TRACE || it == Stage.DRAW })

    val mixed = combos + Hiragana["が"]
    val draws = SessionBuilder(Hiragana, progress(), true, Random(4)).build(mixed, 50).filterIsInstance<Exercise.Draw>()
    assertTrue(draws.isNotEmpty() && draws.all { it.target.drawable })
    val stageDraw = SessionBuilder(Hiragana, progress(), true, Random(5)).stageExercise(Stage.DRAW, mixed)
    assertEquals("が", (stageDraw as Exercise.Draw).target.char)
  }

  @Test fun `questions never offer two answers that sound the same (じ ぢ, ず づ)`() {
    val pool = listOf("じ", "ぢ", "ず", "づ", "ざ").map { Hiragana[it] }
    repeat(20) { seed ->
      val session = SessionBuilder(Hiragana, progress(*pool.map { it.char to 0.5f }.toTypedArray()), true, Random(seed)).build(pool, 50)
      session.filterIsInstance<Exercise.Choice>().forEach { ex ->
        assertEquals(ex.options.toString(), ex.options.size, ex.options.map { it.romaji }.toSet().size)
        assertTrue(ex.target in ex.options)
      }
      session.filterIsInstance<Exercise.Pairs>().forEach { ex ->
        assertEquals(ex.kana.toString(), ex.kana.size, ex.kana.map { it.romaji }.toSet().size)
      }
    }
  }

  @Test fun `a lesson of only combinations still builds every question type it can`() {
    val pool = Hiragana.items.filter { it.group == KanaGroup.COMBO }.shuffled(Random(2)).take(6)
    val b = SessionBuilder(Hiragana, { KanaProgress() }, true, Random(2))
    Stage.forLesson(pool.size, true, drawable = false).forEach { stage ->
      val ex = b.stageExercise(stage, pool)
      assertFalse(stage.name, ex is Exercise.Draw)
    }
    assertTrue(pool.all { k -> k.skills.none { it == Skill.DRAW || it == Skill.DRAW_GUIDED } })
  }

  @Test fun `drawing prompts say which kana when two share a reading`() {
    val hint: (io.github.angusblance.learnjapanese.data.Kana) -> String? = { io.github.angusblance.learnjapanese.ui.lesson.soundAlikeHint(it) }
    assertEquals("(し + ゛)", hint(Hiragana["じ"]))
    assertEquals("(ち + ゛)", hint(Hiragana["ぢ"]))
    assertEquals("(す + ゛)", hint(Hiragana["ず"]))
    assertEquals("(つ + ゛)", hint(Hiragana["づ"]))
    assertEquals(null, hint(Hiragana["が"]))
    assertEquals(null, hint(Hiragana["し"]))
  }
}
