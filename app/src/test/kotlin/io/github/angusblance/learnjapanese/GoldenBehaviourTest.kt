package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.KanaGroup
import io.github.angusblance.learnjapanese.data.SkillStat
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.lesson.ChoiceMode
import io.github.angusblance.learnjapanese.lesson.DrawingJudge
import io.github.angusblance.learnjapanese.lesson.Exercise
import io.github.angusblance.learnjapanese.lesson.LessonOptions
import io.github.angusblance.learnjapanese.ui.lesson.Feedback
import io.github.angusblance.learnjapanese.ui.lesson.LessonViewModel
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
    is Exercise.Run -> "run ${e.length.code}"
  }

  /** A made-up but repeatable learner: some kana new, others with mixed skill scores. */
  private fun learner(seed: Int, upTo: Int): (String) -> KanaProgress {
    val r = Random(seed)
    val map = Hiragana.items.take(upTo).associate { k ->
      k.char to if (r.nextFloat() < 0.15f) KanaProgress()
      else KanaProgress(k.skills.associateWith { SkillStat((r.nextFloat() * 100).toInt() / 100f, 3, 2) })
    }
    return { map[it] ?: KanaProgress() }
  }

  private fun snapshot(): String = buildString {
    KanaGroup.entries.forEach { g ->
      appendLine("grid $g: " + Hiragana.grid(g).joinToString(" | ") { (row, cells) -> "${row.name}:" + cells.joinToString("") { it?.char ?: "・" } })
    }
    Hiragana.items.forEach { k ->
      appendLine("item ${k.char} ${k.romaji} alts=${k.alts} ${k.row.name}/${k.column} drawable=${k.drawable} skills=${k.skills.size} needs=${Hiragana.prerequisites(k).joinToString(",") { it.char }} base=${Hiragana.base(k)?.char}")
    }
    listOf(listOf("H", "け"), listOf("s", "5"), listOf("ね", "れ"), listOf("ヘ", "へ"), listOf("口", "ろ"), listOf("ぱ"), listOf("きゃ", "き")).forEach {
      appendLine("topKana $it -> ${DrawingJudge.topKana(it, Hiragana)}")
    }
    val learners = listOf("new" to { _: String -> KanaProgress() }) +
      listOf(10, 46, 71, 104).flatMap { upTo -> (1..3).map { s -> "learner$s/$upTo" to learner(s * 31 + upTo, upTo) } }
    learners.forEach { (name, p) ->
      val b = SessionBuilder(Hiragana, p, listeningAvailable = true, random = Random(name.hashCode()))
      appendLine("auto $name: " + b.autoPool(5).joinToString(",") { it.char } + " / " + b.autoPool(10).joinToString(",") { it.char })
    }
    // Mixed Auto lessons (S-028): the question picker over every started kana, all answers right.
    learners.forEach { (name, p) ->
      val b = SessionBuilder(Hiragana, p, listeningAvailable = true, random = Random(name.hashCode()), now = { 1_700_000_000_000L })
      appendLine("autolesson $name")
      b.buildAuto(20).forEach { appendLine("  " + describe(it)) }
    }
    val pools = listOf(
      "basic" to "あいうえお", "row" to "かきくけこさ", "voiced" to "がぎじぢずづぱ", "mixed" to "かがきゃしゃじゃ", "combos" to "きゃきゅきょしゃ",
    ).map { (n, s) -> n to splitItems(s) }
    pools.forEach { (name, pool) ->
      listOf(true, false).forEach { listening ->
        (1..3).forEach { seed ->
          listOf(10, 50).forEach { length ->
            val b = SessionBuilder(Hiragana, learner(seed, 104), listening, Random(seed))
            appendLine("session $name l=$listening s=$seed n=$length")
            b.build(pool, length).forEach { appendLine("  " + describe(it)) }
          }
          val b = SessionBuilder(Hiragana, learner(seed, 104), listening, Random(seed + 100))
          Stage.forLesson(pool.size, listening, drawable = pool.any { it.drawable }).forEach { st ->
            appendLine("stage $name l=$listening s=$seed $st: " + (1..4).joinToString(" ; ") { describe(b.stageExercise(st, pool)) })
          }
        }
      }
    }
    listOf("auto" to emptyList(), "mixed" to listOf("か", "が", "きゃ", "し", "じゃ")).forEach { (name, chars) ->
      appendLine("stages $name"); append(stagesRun(chars, listening = true))
    }
  }

  /** A whole Stages lesson through the view model, answering right/wrong in a fixed pattern. */
  private fun stagesRun(chars: List<String>, listening: Boolean): String = buildString {
    val repo = ProgressRepository(file = null)
    val vm = LessonViewModel(repo, chars, LessonOptions(20, stages = true), listening, SessionBuilder(Hiragana, repo::get, listening, Random(9)))
    var n = 0
    while (!vm.finished && n < 400) {
      val ex = vm.current!!
      val right = n % 7 != 3
      when (ex) {
        is Exercise.Choice -> if (!ex.intro) vm.record(ex.target, ex.mode.skill(), right)
        is Exercise.Pairs -> ex.kana.forEach { vm.record(it, Skill.RECOGNIZE, right) }
        is Exercise.TypeSequence -> ex.chars.forEach { vm.record(it, Skill.TYPE, right) }
        is Exercise.Draw -> vm.record(ex.target, if (ex.ghost) Skill.DRAW_GUIDED else Skill.DRAW, right)
        is Exercise.Run -> Unit
      }
      appendLine("  ${vm.stage} ${describe(ex)} ${vm.stagePoints.toList()}")
      vm.complete(Feedback(right, "")); vm.next(); n++
    }
  }

  private fun ChoiceMode.skill() = when (this) {
    ChoiceMode.KANA_TO_ROMAJI -> Skill.RECOGNIZE
    ChoiceMode.ROMAJI_TO_KANA -> Skill.RECALL
    ChoiceMode.SOUND_TO_KANA -> Skill.LISTEN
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
