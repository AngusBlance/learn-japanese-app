package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.ProgressBackup
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.Skill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The "Back up progress" file on the Progress tab (S-017). */
class ProgressBackupTest {
  @Test fun roundTripsProgressAndSettings() {
    val repo = ProgressRepository(file = null, clock = { 1_000L })
    repo.record("あ", Skill.entries.first(), correct = true)
    repo.record("い", Skill.entries.first(), correct = false)
    val backup = ProgressBackup(kana = repo.progress.value, settings = mapOf("script" to "KATAKANA", "sessionLength" to "30"))

    val text = ProgressBackup.encode(backup)
    assert("\"app\": \"learn-japanese\"" in text) { text }
    val decoded = ProgressBackup.decode(text)
    assertEquals(backup, decoded)

    val restored = ProgressRepository(file = null)
    restored.replaceAll(decoded!!.kana)
    assertEquals(repo.progress.value, restored.progress.value)
  }

  @Test fun rejectsFilesThatArentBackups() {
    assertNull(ProgressBackup.decode("not json"))
    assertNull(ProgressBackup.decode("""{"app": "something-else", "kana": {}}"""))
    assertNull(ProgressBackup.decode("""[1, 2, 3]"""))
    assertNull(ProgressBackup.decode("""{}"""))
    assertNull(ProgressBackup.decode("""{"version": 1, "kana": {}}"""))  // e.g. the app's own kana-progress.json
  }

  @Test fun readsNewerFilesWithExtraFields() {
    val text = """{"app": "learn-japanese", "version": 2, "kana": {}, "settings": {}, "streaks": [1]}"""
    assertEquals(0, ProgressBackup.decode(text)!!.kana.size)
  }
}
