package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Hiragana
import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.KanaSet
import io.github.angusblance.learnjapanese.data.SkillStat
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.lesson.Stage
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Snapshot of what lessons do for fixed seeds and progress: auto pools, whole sessions, Stages
 * questions and the grids. Recorded before the character-set refactor (S-018) so it could prove the
 * refactor changed nothing; kept as a regression test.
 *
 * If a change *should* alter lessons, regenerate with `./gradlew testDebugUnitTest -Pgolden.update=true`
 * (or delete the file) and review the diff in git.
 */
class GoldenBehaviourTest {
  private val file = File("src/test/resources/golden/lessons.txt")

  private fun Kana.s() = char
  private fun describe(e: Exercise): String = when (e) {
    is Exercise.Choice -> "choice ${e.mode} ${e.target.s()} [${e.options.joinToString(",") { it.s() }}]${if (e.intro) " intro" else ""}"
    is Exercise.Pairs -> "pairs [${e.kana.joinToString(",") { it.s() }}] [${e.rightOrder.joinToString(",") { it.s() }}]"
    is Exercise.TypeSequence -> "type [${e.chars.joinToString(",") { it.s() }}]${e.meaning?.let { " $it" } ?: ""}"
    is Exercise.Draw -> "draw ${e.target.s()}${if (e.ghost) " ghost" else ""}"
  }

  /** A made-up but repeatable learner: some kana new, others with mixed skill scores. */
  private fun learner(seed: Int, upTo: Int): (String) -> KanaProgress {
    val r = Random(seed)
    val map = Hiragana.all.take(upTo).associate { k ->
      k.char to if (r.nextFloat() < 0.15f) KanaProgress()
      else KanaProgress(k.skills.associateWith { SkillStat((r.nextFloat() * 100).toInt() / 100f, 3, 2) })
    }
    return { map[it] ?: KanaProgress() }
  }

  private fun snapshot(): String = buildString {
    KanaSet.entries.forEach { g ->
      appendLine("grid $g: " + Hiragana.grid(g).joinToString(" | ") { (row, cells) -> "${row.name}:" + cells.joinToString("") { it?.char ?: "・" } })
    }
    val learners = listOf("new" to { _: String -> KanaProgress() }) +
      listOf(10, 46, 71, 104).flatMap { upTo -> (1..3).map { s -> "learner$s/$upTo" to learner(s * 31 + upTo, upTo) } }
    learners.forEach { (name, p) ->
      val b = SessionBuilder(p, listeningAvailable = true, random = Random(name.hashCode()))
      appendLine("auto $name: " + b.autoPool(5).joinToString(",") { it.char } + " / " + b.autoPool(10).joinToString(",") { it.char })
    }
    val pools = listOf(
      "basic" to "あいうえお", "row" to "かきくけこさ", "voiced" to "がぎじぢずづぱ", "mixed" to "かがきゃしゃじゃ", "combos" to "きゃきゅきょしゃ",
    ).map { (n, s) -> n to splitItems(s) }
    pools.forEach { (name, pool) ->
      listOf(true, false).forEach { listening ->
        (1..3).forEach { seed ->
          listOf(10, 50).forEach { length ->
            val b = SessionBuilder(learner(seed, 104), listening, Random(seed))
            appendLine("session $name l=$listening s=$seed n=$length")
            b.build(pool, length).forEach { appendLine("  " + describe(it)) }
          }
          val b = SessionBuilder(learner(seed, 104), listening, Random(seed + 100))
          Stage.forLesson(pool.size, listening, drawable = pool.any { it.drawable }).forEach { st ->
            appendLine("stage $name l=$listening s=$seed $st: " + (1..4).joinToString(" ; ") { describe(b.stageExercise(st, pool)) })
          }
        }
      }
    }
  }

  /** "かがきゃ" → か, が, きゃ (a small ゃゅょ joins the kana before it). */
  private fun splitItems(s: String): List<Kana> = buildList {
    var i = 0
    while (i < s.length) {
      val two = if (i + 1 < s.length && s[i + 1] in "ゃゅょ") s.substring(i, i + 2) else s.substring(i, i + 1)
      add(Hiragana[two]); i += two.length
    }
  }

  @Test fun `lessons are unchanged for fixed seeds`() {
    val now = snapshot()
    if (!file.exists() || System.getProperty("golden.update") == "true") {
      file.parentFile.mkdirs(); file.writeText(now)
    }
    assertEquals(file.readText(), now)
  }
}
