package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.ProgressBackup
import io.github.angusblance.learnjapanese.data.VoiceChoice
import io.github.angusblance.learnjapanese.ui.Tab
import org.junit.Assert.assertEquals
import org.junit.Test

/** S-032: the voice and sound settings moved to the Profile tab, but are saved and backed up as before. */
class ProfileSettingsTest {
  @Test fun `the voice keeps its setting key`() {
    assertEquals("voice", VoiceChoice.SETTING)
  }

  @Test fun `the fourth tab is Profile`() {
    assertEquals(listOf("Kana", "Words", "Speaking", "Profile"), Tab.entries.map { it.label })
  }

  @Test fun `a backup made before the move still restores the voice and mute`() {
    // Written by the S-030 build, when the voice was picked in the Customise sheet.
    val text = """{"app": "learn-japanese", "version": 1, "kana": {}, "settings": {"muted": "true", "voice": "sora", "sessionLength": "20"}}"""
    val settings = ProgressBackup.decode(text)!!.settings
    assertEquals("true", settings["muted"])
    assertEquals(VoiceChoice.SORA, VoiceChoice.fromSettings(settings))
  }

  @Test fun `every voice survives a backup under the same key`() {
    VoiceChoice.entries.forEach { v ->
      val backup = ProgressBackup(settings = mapOf(VoiceChoice.SETTING to v.id, "muted" to "false"))
      val back = ProgressBackup.decode(ProgressBackup.encode(backup))!!.settings
      assertEquals(v, VoiceChoice.fromSettings(back))
      assertEquals("false", back["muted"])
    }
  }
}
