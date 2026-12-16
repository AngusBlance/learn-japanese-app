package io.github.angusblance.learnjapanese

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element

/**
 * Auto Backup keeps progress across an uninstall (S-017). Only the paths the rules list are
 * backed up, so they must name the real progress file and settings prefs.
 */
class BackupRulesTest {
  private val expected = setOf(
    "file" to LearnJapaneseApp.PROGRESS_FILE,
    "sharedpref" to "${LearnJapaneseApp.SETTINGS_PREFS}.xml",
  )

  private fun includes(file: String, parent: String): Set<Pair<String, String>> {
    val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/xml/$file"))
    val section = doc.getElementsByTagName(parent).item(0) as Element
    val nodes = section.getElementsByTagName("include")
    return (0 until nodes.length).map { nodes.item(it) as Element }.map { it.getAttribute("domain") to it.getAttribute("path") }.toSet()
  }

  @Test fun legacyRulesBackUpProgressAndSettings() =
    assertEquals(expected, includes("backup_rules.xml", "full-backup-content"))

  @Test fun cloudBackupKeepsProgressAndSettings() =
    assertEquals(expected, includes("data_extraction_rules.xml", "cloud-backup"))

  @Test fun deviceTransferKeepsProgressAndSettings() =
    assertEquals(expected, includes("data_extraction_rules.xml", "device-transfer"))

  @Test fun manifestUsesTheRules() {
    val manifest = File("src/main/AndroidManifest.xml").readText()
    listOf(
      """android:allowBackup="true"""",
      """android:fullBackupContent="@xml/backup_rules"""",
      """android:dataExtractionRules="@xml/data_extraction_rules"""",
    ).forEach { check(it in manifest) { "manifest is missing $it" } }
  }
}
