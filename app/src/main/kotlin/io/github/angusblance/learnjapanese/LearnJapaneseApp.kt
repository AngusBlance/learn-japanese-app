package io.github.angusblance.learnjapanese

import androidx.core.content.edit
import android.app.Application
import android.content.Context
import io.github.angusblance.learnjapanese.data.Characters
import io.github.angusblance.learnjapanese.data.HandwritingReader
import io.github.angusblance.learnjapanese.data.ProgressRepository
import io.github.angusblance.learnjapanese.data.ScriptId
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.data.Speaker
import io.github.angusblance.learnjapanese.data.Stroke
import io.github.angusblance.learnjapanese.data.StrokeData
import io.github.angusblance.learnjapanese.data.VoiceChoice
import io.github.angusblance.learnjapanese.lesson.CharType
import io.github.angusblance.learnjapanese.lesson.RunLength
import io.github.angusblance.learnjapanese.lesson.SessionBuilder
import io.github.angusblance.learnjapanese.lesson.Stage
import java.io.File

class LearnJapaneseApp : Application() {
  companion object {
    /** In filesDir. Listed in res/xml/backup_rules.xml and data_extraction_rules.xml so Auto Backup keeps it (S-017). */
    const val PROGRESS_FILE = "kana-progress.json"
    /** SharedPreferences name for lesson settings; backed up as "$SETTINGS_PREFS.xml". */
    const val SETTINGS_PREFS = "settings"
  }

  val progress: ProgressRepository by lazy { ProgressRepository(File(filesDir, PROGRESS_FILE)) }
  /** Japanese voice; started at launch so the first lesson already knows whether it can ask listening questions. */
  val speaker: Speaker by lazy {
    val prefs = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE)
    Speaker(
      this, prefs.getBoolean("muted", false), saveMuted = { m -> prefs.edit { putBoolean("muted", m) } },
      // S-030: whose voice the clips are in; 青山龍星 unless the learner picked another.
      voiceAtStart = VoiceChoice.fromId(prefs.getString(VoiceChoice.SETTING, null)), saveVoice = { v -> prefs.edit { putString(VoiceChoice.SETTING, v.id) } },
    )
  }
  /** ML Kit handwriting reader for drawing exercises; its model starts downloading at launch. */
  val handwriting: HandwritingReader by lazy { HandwritingReader() }

  override fun onCreate() {
    super.onCreate()
    handwriting.prepare()
    speaker
  }
  /** How many questions a session has, chosen on the Kana screen. */
  var sessionLength: Int
    get() = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).getInt("sessionLength", SessionBuilder.DEFAULT_LENGTH)
    set(value) = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).edit { putInt("sessionLength", value) }

  /** Whether lessons run as Stages (clear every question type) instead of a fixed mix. */
  var stagesMode: Boolean
    get() = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).getBoolean("stagesMode", false)
    set(value) = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).edit { putBoolean("stagesMode", value) }

  /** Whether lessons are reading runs (S-026). Mixed when neither this nor [stagesMode] is on. */
  var readingRun: Boolean
    get() = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).getBoolean("readingRun", false)
    set(value) = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).edit { putBoolean("readingRun", value) }

  /** How long a reading run is: a number of kana or minutes. */
  var runLength: RunLength
    get() = RunLength.parse(getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).getString("runLength", null)) ?: RunLength.DEFAULT
    set(value) = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).edit { putString("runLength", value.code) }

  /** "v0.1.12" for CI builds, "dev" for local ones. */
  val versionName: String by lazy {
    packageManager.getPackageInfo(packageName, 0).versionName?.let { if (it == "dev") it else "v$it" } ?: "dev"
  }

  /** The question types lessons use (S-020); all of them unless the learner picked some. */
  var lessonTypes: Set<Stage>
    get() = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).getString("lessonTypes", null)
      ?.split(',')?.mapNotNull { name -> Stage.entries.firstOrNull { it.name == name } }?.toSet()?.ifEmpty { null } ?: Stage.entries.toSet()
    set(value) = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).edit { putString("lessonTypes", value.joinToString(",") { it.name }) }

  /** The question types kanji and radicals lessons use (S-037); kept apart from the kana [lessonTypes]. */
  var charTypes: Set<CharType>
    get() = CharType.parse(getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).getString("charTypes", null)) ?: CharType.ALL
    set(value) = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).edit { putString("charTypes", CharType.code(value)) }

  /** Whether kanji and radicals lessons run as Stages (S-037). */
  var charStagesMode: Boolean
    get() = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).getBoolean("charStagesMode", false)
    set(value) = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).edit { putBoolean("charStagesMode", value) }

  /** The script the Kana tab shows (ひらがな or カタカナ). */
  var script: ScriptId
    get() = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).getString("script", null)
      ?.let { name -> ScriptId.entries.firstOrNull { it.name == name } } ?: ScriptId.HIRAGANA
    set(value) = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).edit { putString("script", value.name) }

  /** The lesson settings as strings, for a progress backup file. */
  fun settingsSnapshot(): Map<String, String> = mapOf(
    "sessionLength" to sessionLength.toString(),
    "stagesMode" to stagesMode.toString(),
    "lessonTypes" to lessonTypes.joinToString(",") { it.name },
    "script" to script.name,
    "charTypes" to CharType.code(charTypes),
    "charStagesMode" to charStagesMode.toString(),
    "readingRun" to readingRun.toString(),
    "runLength" to runLength.code,
    "muted" to speaker.muted.value.toString(),
    VoiceChoice.SETTING to speaker.choice.value.id,
  )

  /** Applies settings from a backup; unknown or unreadable values are skipped. */
  fun restoreSettings(settings: Map<String, String>) {
    settings["sessionLength"]?.toIntOrNull()?.takeIf { it in SessionBuilder.LENGTHS }?.let { sessionLength = it }
    settings["stagesMode"]?.toBooleanStrictOrNull()?.let { stagesMode = it }
    settings["lessonTypes"]?.split(',')?.mapNotNull { n -> Stage.entries.firstOrNull { it.name == n } }?.toSet()
      ?.takeIf { it.isNotEmpty() }?.let { lessonTypes = it }
    settings["script"]?.let { n -> ScriptId.entries.firstOrNull { it.name == n } }?.let { script = it }
    CharType.parse(settings["charTypes"])?.let { charTypes = it }
    settings["charStagesMode"]?.toBooleanStrictOrNull()?.let { charStagesMode = it }
    settings["readingRun"]?.toBooleanStrictOrNull()?.let { readingRun = it }
    RunLength.parse(settings["runLength"])?.let { runLength = it }
    settings["muted"]?.toBooleanStrictOrNull()?.let { speaker.setMuted(it) }
    VoiceChoice.fromSettings(settings)?.let { speaker.setVoice(it) }
  }

  /** Correct strokes for every drawable kana of the scripts the app shows and every kanji, keyed by character. */
  val strokes: Map<String, List<Stroke>> by lazy {
    (Scripts.shown.mapNotNull { it.strokeAsset } + Characters.STROKE_ASSET).fold(emptyMap()) { all, asset ->
      all + StrokeData.parse(assets.open(asset).bufferedReader().use { it.readText() })
    }
  }
}

val Context.app: LearnJapaneseApp get() = applicationContext as LearnJapaneseApp
