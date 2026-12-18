package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.ProgressBackup
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.ProgressSummary
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.SkillStat
import io.github.angusblance.learnjapanese.data.WordBook
import java.io.File
import java.nio.file.Files
import java.util.TimeZone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Progress tab's sums (S-009). */
class ProgressSummaryTest {
  private val day = ProgressSummary.DAY_MS
  private val utc: TimeZone = TimeZone.getTimeZone("UTC")

  /** Every skill of [char] at [score], practised at [at]. */
  private fun all(char: String, score: Float, at: Long = 1L) =
    char to KanaProgress(Hiragana[char].skills.associateWith { SkillStat(score = score, attempts = 1, lastPracticed = at) })

  @Test fun `kana are known, learning or new by the known line`() {
    val progress = mapOf(all("あ", 1f), all("い", 0.85f), all("う", 0.5f), all("え", 0f))
    val c = ProgressSummary.kana(Hiragana, progress)
    assertEquals(2, c.known)
    assertEquals(2, c.learning)  // う at 50%, and え practised but at 0%
    assertEquals(Hiragana.items.size - 4, c.new)
    assertEquals(Hiragana.items.size, c.total)
    // The same "% known" as the Kana tab header.
    val header = Hiragana.items.map { (progress[it.char] ?: KanaProgress()).overallFor(it) }.average().toFloat()
    assertEquals(header, c.averageKnown, 1e-6f)
  }

  @Test fun `other keys in the progress file are never counted as kana or words`() {
    val odd = KanaProgress(mapOf(Skill.RECOGNIZE to SkillStat(1f, 1, 1, 1L)))
    val progress = mapOf(all("あ", 1f), "theory:dakuten" to odd, "word:nope" to odd, "zzz" to odd, "ア" to odd)
    val c = ProgressSummary.kana(Hiragana, progress)
    assertEquals(1, c.known + c.learning)
    assertEquals(0, ProgressSummary.words(progress).sumOf { it.counts.known + it.counts.learning })
    // ア belongs to katakana only.
    assertEquals(1, ProgressSummary.kana(Scripts.katakana, progress).learning)
  }

  @Test fun `skill strength is the average over started kana that have the skill`() {
    val progress = mapOf(
      "あ" to KanaProgress(mapOf(Skill.RECOGNIZE to SkillStat(1f, 1), Skill.DRAW to SkillStat(0.4f, 1))),
      "い" to KanaProgress(mapOf(Skill.RECOGNIZE to SkillStat(0.5f, 1))),
      "きゃ" to KanaProgress(mapOf(Skill.RECOGNIZE to SkillStat(0f, 1))),  // no drawing skills
    )
    val s = ProgressSummary.skillStrengths(Hiragana, progress)
    assertEquals(0.5f, s.getValue(Skill.RECOGNIZE)!!, 1e-6f)  // (1 + 0.5 + 0) / 3
    assertEquals(0.2f, s.getValue(Skill.DRAW)!!, 1e-6f)  // (0.4 + 0) / 2: きゃ isn't drawn
    assertEquals(0f, s.getValue(Skill.LISTEN)!!, 1e-6f)  // started, never listened
    assertTrue(ProgressSummary.skillStrengths(Hiragana, emptyMap()).values.all { it == null })
  }

  @Test fun `weakest kana are the started ones under known, lowest first, in table order on ties`() {
    val progress = mapOf(all("あ", 1f), all("い", 0.3f), all("う", 0.1f), all("え", 0.3f), all("お", 0.7f))
    val weak = ProgressSummary.weakest(Hiragana, progress)
    assertEquals(listOf("う", "い", "え", "お"), weak.map { it.kana.char })
    assertEquals(2, ProgressSummary.weakest(Hiragana, progress, n = 2).size)
    assertTrue(ProgressSummary.weakest(Hiragana, emptyMap()).isEmpty())
  }

  @Test fun `a weak kana names its weakest skill`() {
    val progress = mapOf("か" to KanaProgress(Skill.entries.associateWith { SkillStat(0.6f, 1) } + (Skill.LISTEN to SkillStat(0.1f, 1))))
    val w = ProgressSummary.weakest(Hiragana, progress).single()
    assertEquals(Skill.LISTEN, w.weakestSkill)
    assertEquals(0.1f, w.weakestScore, 1e-6f)
  }

  @Test fun `a weak kana's weakest skill is one lessons can ask now`() {
    // Reading 40%: Listening (needs Reading 50%) isn't unlocked; Tracing 45% is still under the ghost line, so Writing isn't asked.
    val stats = mapOf(
      Skill.RECOGNIZE to 0.4f, Skill.RECALL to 0.3f, Skill.TYPE to 0.4f,
      Skill.LISTEN to 0f, Skill.DRAW_GUIDED to 0.45f, Skill.DRAW to 0f,
    ).mapValues { SkillStat(it.value, 1) }
    assertEquals(Skill.RECALL, ProgressSummary.weakest(Hiragana, mapOf("か" to KanaProgress(stats))).single().weakestSkill)
    // Reading 60% unlocks Listening, but not without a voice (or while muted).
    val later = KanaProgress(stats + (Skill.RECOGNIZE to SkillStat(0.6f, 1)))
    assertEquals(Skill.LISTEN, ProgressSummary.weakest(Hiragana, mapOf("か" to later)).single().weakestSkill)
    assertEquals(Skill.RECALL, ProgressSummary.weakest(Hiragana, mapOf("か" to later), listening = false).single().weakestSkill)
  }

  @Test fun `words count each section's phrases`() {
    val phrases = WordBook.greetings.phrases
    val progress = mapOf(
      phrases[0].key to KanaProgress(Skill.entries.associateWith { SkillStat(1f, 1) }),
      phrases[1].key to KanaProgress(mapOf(Skill.RECOGNIZE to SkillStat(0.5f, 1))),
    )
    val c = ProgressSummary.words(progress).single { it.section == WordBook.greetings }.counts
    assertEquals(1, c.known)
    assertEquals(1, c.learning)
    assertEquals(phrases.size - 2, c.new)
  }

  @Test fun `streak counts back from today, or from yesterday until today is done`() {
    assertEquals(3, ProgressSummary.streak(setOf(16, 17, 18), today = 18))
    assertEquals(2, ProgressSummary.streak(setOf(16, 17), today = 18))
    assertEquals(1, ProgressSummary.streak(setOf(15, 17), today = 18))
    assertEquals(0, ProgressSummary.streak(setOf(15), today = 18))
    assertEquals(0, ProgressSummary.streak(emptySet(), today = 18))
    assertEquals(3, ProgressSummary.bestStreak(setOf(1, 2, 3, 7, 8)))
    assertEquals(0, ProgressSummary.bestStreak(emptySet()))
  }

  @Test fun `active days come from the day log, and from last-practised times before it`() {
    val progress = mapOf(all("あ", 0.5f, at = 10 * day + 5), "word:ohayoo" to KanaProgress(mapOf(Skill.RECALL to SkillStat(0.2f, 1, 1, 12 * day))))
    // Day 10 is before the log starts (practice from before the update); day 12 is after, and the log has no answers then.
    assertEquals(setOf(10L, 11L), ProgressSummary.activeDays(progress, days = mapOf(11L to 4, 13L to 0), zone = utc))
    // With no log at all (just updated), every last-practised day counts.
    assertEquals(setOf(10L, 12L), ProgressSummary.activeDays(progress, days = emptyMap(), zone = utc))
  }

  @Test fun `travelling doesn't mark a day that wasn't practised`() {
    // Practised at 20:00 UTC on day 100 and logged as day 100 at home (UTC). Now in Tokyo that time is day 101.
    val at = 100 * day + 20 * 60 * 60 * 1000L
    val progress = mapOf(all("あ", 0.5f, at = at))
    val tokyo = TimeZone.getTimeZone("Asia/Tokyo")
    assertEquals(setOf(100L), ProgressSummary.activeDays(progress, days = mapOf(100L to 20), zone = tokyo))
    assertEquals(0, ProgressSummary.streak(setOf(100L), today = 102))
  }

  @Test fun `days follow the local clock`() {
    val tokyo = TimeZone.getTimeZone("Asia/Tokyo")  // UTC+9
    val lateUtc = 100 * day + 20 * 60 * 60 * 1000L  // 20:00 UTC = 05:00 next day in Tokyo
    assertEquals(100L, ProgressSummary.dayOf(lateUtc, utc))
    assertEquals(101L, ProgressSummary.dayOf(lateUtc, tokyo))
  }

  @Test fun `every answer counts towards today, and the log is saved`() = runBlocking {
    val dir = Files.createTempDirectory("progress").toFile()
    val file = File(dir, "kana-progress.json")
    var now = 50 * day + 1000
    val repo = ProgressRepository(file, CoroutineScope(Dispatchers.Unconfined), clock = { now })
    repo.record("あ", Skill.RECOGNIZE, correct = true)
    repo.record(Hiragana["い"], Skill.RECALL, correct = false)
    now += day
    repo.record("word:ohayoo", Skill.RECOGNIZE, correct = true)
    val today = ProgressSummary.dayOf(now)
    assertEquals(mapOf(today - 1 to 2, today to 1), repo.days.value)
    assertEquals(repo.days.value, ProgressRepository(file).days.value)
    dir.deleteRecursively()
    Unit
  }

  @Test fun `an old progress file without a day log still loads`() {
    val dir = Files.createTempDirectory("progress").toFile()
    val file = File(dir, "kana-progress.json")
    file.writeText("""{"version":1,"kana":{"あ":{"skills":{"RECOGNIZE":{"score":0.5,"attempts":2,"correct":1,"lastPracticed":7}}}}}""")
    val repo = ProgressRepository(file)
    assertEquals(0.5f, repo.get("あ").score(Skill.RECOGNIZE), 1e-6f)
    assertTrue(repo.days.value.isEmpty())
    dir.deleteRecursively()
  }

  @Test fun `backups carry the day log, old ones load without it, and restoring replaces it`() {
    val old = ProgressBackup.decode("""{"app": "learn-japanese", "version": 1, "kana": {}, "settings": {}}""")!!
    assertTrue(old.days.isEmpty())
    val backup = ProgressBackup(days = mapOf(1L to 5, 2L to 3))
    assertEquals(backup, ProgressBackup.decode(ProgressBackup.encode(backup)))

    val now = 2 * day + 1
    val repo = ProgressRepository(file = null, clock = { now })
    repo.record("あ", Skill.RECOGNIZE, correct = true)
    val mine = ProgressSummary.dayOf(now)
    assertEquals(mapOf(mine to 1), repo.days.value)
    repo.replaceAll(emptyMap(), backup.days)
    assertEquals(backup.days, repo.days.value)
    assertNull(repo.progress.value["あ"])
    // An old backup has no log: restoring it clears the phone's; the streak then uses last-practised days.
    repo.replaceAll(emptyMap(), old.days)
    assertTrue(repo.days.value.isEmpty())
  }
}
