package io.github.angusblance.learnjapanese.data

/**
 * Kanji and their radicals (S-033), for the character ("leftmost") tab, where they're studied in
 * isolation — shape ↔ reading ↔ meaning — like a kana's "noise". Words, context and the other
 * readings are taught on the Words tab, not here.
 *
 * This file is the one place to add a character: add a [Radical] or [Kanji] here and the clip
 * pipeline (its reading joins tools/voice_texts.json via VoiceClipsTest), the data export
 * (tools/kanji_table.json via KanjiTableExportTest) and the checks (KanjiDataTest) all follow.
 * The lessons/UI wiring reads [Characters] too (added in a later increment of S-033).
 */

/**
 * A radical / component: a building-block symbol that kanji are made from. Taught before the kanji
 * that use it. A radical is known by its English [name] (like WaniKani's radicals), so it has no
 * voice clip unless it's also read as a word.
 */
data class Radical(
  val char: String,
  /** English name, shown and used as the answer, e.g. "tree", "person". */
  val name: String,
  /** Other accepted names for the name questions. */
  val altNames: List<String> = emptyList(),
) {
  val accepted: List<String> get() = listOf(name) + altNames
}

/**
 * One kanji studied in the character tab. [taughtReading] is the single reading taught and voiced
 * here (hiragana); [onYomi]/[kunYomi] store the rest for the Words tab. [radicals] are the chars of
 * its building blocks (its prerequisites, like a voiced kana needs its plain kana).
 */
data class Kanji(
  val char: String,
  /** English meanings, most common first. */
  val meanings: List<String>,
  /** The reading taught here, in hiragana — what the voice says and what reading questions want. */
  val taughtReading: String,
  /** On'yomi (Chinese-derived), by convention katakana. Stored; taught through words later. */
  val onYomi: List<String> = emptyList(),
  /** Kun'yomi (native Japanese), hiragana. Stored; taught through words later. */
  val kunYomi: List<String> = emptyList(),
  /** Chars of the radicals this kanji is built from (must all exist in [Characters.radicals]). */
  val radicals: List<String> = emptyList(),
) {
  val meaning: String get() = meanings.first()
}

/**
 * The seed batch (S-033, first ~15): the simplest pictographic N5 kanji, which double as the
 * foundational radicals, plus the one extra component they need (丨). Readings/meanings transcribed
 * from jlptsensei/Tofugu, not scanned.
 */
object Characters {
  val radicals: List<Radical> = listOf(
    Radical("一", "one"),
    Radical("二", "two"),
    Radical("人", "person"),
    Radical("日", "sun", listOf("day")),
    Radical("月", "moon", listOf("month")),
    Radical("木", "tree", listOf("wood")),
    Radical("山", "mountain"),
    Radical("川", "river"),
    Radical("口", "mouth"),
    Radical("水", "water"),
    Radical("火", "fire"),
    Radical("大", "big"),
    Radical("女", "woman"),
    Radical("子", "child"),
    Radical("丨", "line", listOf("stick")),
  )

  val kanji: List<Kanji> = listOf(
    Kanji("一", listOf("one"), "いち", onYomi = listOf("イチ", "イツ"), kunYomi = listOf("ひと"), radicals = listOf("一")),
    Kanji("二", listOf("two"), "に", onYomi = listOf("ニ"), kunYomi = listOf("ふた"), radicals = listOf("一", "二")),
    Kanji("三", listOf("three"), "さん", onYomi = listOf("サン"), kunYomi = listOf("み"), radicals = listOf("一")),
    Kanji("人", listOf("person", "people"), "ひと", onYomi = listOf("ジン", "ニン"), kunYomi = listOf("ひと"), radicals = listOf("人")),
    Kanji("日", listOf("sun", "day"), "ひ", onYomi = listOf("ニチ", "ジツ"), kunYomi = listOf("ひ", "か"), radicals = listOf("日")),
    Kanji("月", listOf("moon", "month"), "つき", onYomi = listOf("ゲツ", "ガツ"), kunYomi = listOf("つき"), radicals = listOf("月")),
    Kanji("木", listOf("tree", "wood"), "き", onYomi = listOf("モク", "ボク"), kunYomi = listOf("き"), radicals = listOf("木")),
    Kanji("山", listOf("mountain"), "やま", onYomi = listOf("サン"), kunYomi = listOf("やま"), radicals = listOf("山")),
    Kanji("川", listOf("river"), "かわ", onYomi = listOf("セン"), kunYomi = listOf("かわ"), radicals = listOf("川")),
    Kanji("口", listOf("mouth"), "くち", onYomi = listOf("コウ"), kunYomi = listOf("くち"), radicals = listOf("口")),
    Kanji("水", listOf("water"), "みず", onYomi = listOf("スイ"), kunYomi = listOf("みず"), radicals = listOf("水")),
    Kanji("火", listOf("fire"), "ひ", onYomi = listOf("カ"), kunYomi = listOf("ひ"), radicals = listOf("火")),
    Kanji("大", listOf("big", "large"), "おおきい", onYomi = listOf("ダイ", "タイ"), kunYomi = listOf("おお"), radicals = listOf("大")),
    Kanji("中", listOf("middle", "inside"), "なか", onYomi = listOf("チュウ"), kunYomi = listOf("なか"), radicals = listOf("口", "丨")),
    Kanji("女", listOf("woman"), "おんな", onYomi = listOf("ジョ", "ニョ"), kunYomi = listOf("おんな"), radicals = listOf("女")),
    Kanji("子", listOf("child"), "こ", onYomi = listOf("シ", "ス"), kunYomi = listOf("こ"), radicals = listOf("子")),
  )

  private val radicalByChar = radicals.associateBy { it.char }

  fun radical(char: String): Radical? = radicalByChar[char]

  /** Every reading the character tab voices — kanji taught readings (radicals are name-based). */
  val spoken: List<String> = kanji.map { it.taughtReading }.distinct()
}
