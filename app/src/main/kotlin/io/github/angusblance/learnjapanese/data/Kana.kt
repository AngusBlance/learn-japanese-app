package io.github.angusblance.learnjapanese.data

/** Which table an item belongs to, in the order they're learnt. */
enum class KanaGroup(val title: String) {
  BASIC("Basic"),
  VOICED("Dakuten and handakuten (が, ぱ)"),
  COMBO("Combinations"),
}

enum class ScriptId { HIRAGANA, KATAKANA }

/**
 * One study item: a single kana (あ, が) or a combination with a small ゃゅょ (きゃ).
 * [alts] are other accepted romanisations (e.g. "si" for し).
 */
data class Kana(
  val char: String,
  val romaji: String,
  val row: KanaRow,
  /** Column in its row: 0=a 1=i 2=u 3=e 4=o; for combinations 0=ya 1=yu 2=yo. */
  val column: Int,
  val alts: List<String> = emptyList(),
  val script: ScriptId = ScriptId.HIRAGANA,
) {
  val group: KanaGroup get() = row.group
  val accepted: List<String> get() = listOf(romaji) + alts

  /**
   * Same sound, so they can't both be options in one question: じ/ぢ ("ji"), ず/づ ("zu"), and を/お
   * (を is "wo" in the book, but "o" is accepted and the voice says お). Any shared spelling counts.
   */
  fun soundsLike(other: Kana): Boolean = accepted.any { it in other.accepted }

  /**
   * Strokes at the end that are the two dakuten ticks (が…ぼ; 0 for ぱ's circle and plain kana).
   * Their order isn't marked ([io.github.angusblance.learnjapanese.lesson.StrokeMatcher.match]).
   */
  val dakutenTicks: Int get() = if (row.voicedFrom != null && row != KanaRow.PA) 2 else 0

  /** Combinations are two characters and have no drawing exercises. */
  val drawable: Boolean get() = group != KanaGroup.COMBO

  /** The skills that make up this item's "% known". [Skill.MEANING] is kanji-only, never a kana's. */
  val skills: List<Skill> get() =
    (if (drawable) Skill.entries else Skill.entries - setOf(Skill.DRAW_GUIDED, Skill.DRAW)) - Skill.MEANING
}

internal class Cell(val char: String, val romaji: String, val alts: List<String>)

/**
 * The kana tables, one row per line, shared by every kana script: a script turns each cell's
 * hiragana into its own characters (katakana: the same sound, 0x60 further on in Unicode).
 *
 * Cells are "<hiragana> <romaji>[|<other spelling>...]", or "・" for a gap. Rows read like the
 * textbook: the book's spelling first. [voicedFrom] links a voiced row to its plain row (が → か),
 * so relationships come from table positions, not character arithmetic.
 */
enum class KanaRow(val label: String, val group: KanaGroup, cells: String, val voicedFrom: KanaRow? = null) {
  A("a", KanaGroup.BASIC, "あ a, い i, う u, え e, お o"),
  KA("ka", KanaGroup.BASIC, "か ka, き ki, く ku, け ke, こ ko"),
  SA("sa", KanaGroup.BASIC, "さ sa, し shi|si, す su, せ se, そ so"),
  TA("ta", KanaGroup.BASIC, "た ta, ち chi|ti, つ tsu|tu, て te, と to"),
  NA("na", KanaGroup.BASIC, "な na, に ni, ぬ nu, ね ne, の no"),
  HA("ha", KanaGroup.BASIC, "は ha, ひ hi, ふ fu|hu, へ he, ほ ho"),
  MA("ma", KanaGroup.BASIC, "ま ma, み mi, む mu, め me, も mo"),
  YA("ya", KanaGroup.BASIC, "や ya, ・, ゆ yu, ・, よ yo"),
  RA("ra", KanaGroup.BASIC, "ら ra, り ri, る ru, れ re, ろ ro"),
  WA("wa", KanaGroup.BASIC, "わ wa, ・, ・, ・, を wo|o"),
  N("n", KanaGroup.BASIC, "ん n, ・, ・, ・, ・"),

  GA("g", KanaGroup.VOICED, "が ga, ぎ gi, ぐ gu, げ ge, ご go", KA),
  ZA("z", KanaGroup.VOICED, "ざ za, じ ji|zi, ず zu, ぜ ze, ぞ zo", SA),
  DA("d", KanaGroup.VOICED, "だ da, ぢ ji|di, づ zu|du, で de, ど do", TA),
  BA("b", KanaGroup.VOICED, "ば ba, び bi, ぶ bu, べ be, ぼ bo", HA),
  PA("p", KanaGroup.VOICED, "ぱ pa, ぴ pi, ぷ pu, ぺ pe, ぽ po", HA),

  KYA("ky", KanaGroup.COMBO, "きゃ kya, きゅ kyu, きょ kyo"),
  SHA("sh", KanaGroup.COMBO, "しゃ sha|sya, しゅ shu|syu, しょ sho|syo"),
  CHA("ch", KanaGroup.COMBO, "ちゃ cha|tya|cya, ちゅ chu|tyu|cyu, ちょ cho|tyo|cyo"),
  NYA("ny", KanaGroup.COMBO, "にゃ nya, にゅ nyu, にょ nyo"),
  HYA("hy", KanaGroup.COMBO, "ひゃ hya, ひゅ hyu, ひょ hyo"),
  MYA("my", KanaGroup.COMBO, "みゃ mya, みゅ myu, みょ myo"),
  RYA("ry", KanaGroup.COMBO, "りゃ rya, りゅ ryu, りょ ryo"),
  GYA("gy", KanaGroup.COMBO, "ぎゃ gya, ぎゅ gyu, ぎょ gyo"),
  JA("j", KanaGroup.COMBO, "じゃ ja|zya|jya, じゅ ju|zyu|jyu, じょ jo|zyo|jyo"),
  BYA("by", KanaGroup.COMBO, "びゃ bya, びゅ byu, びょ byo"),
  PYA("py", KanaGroup.COMBO, "ぴゃ pya, ぴゅ pyu, ぴょ pyo");

  internal val cells: List<Cell?> = cells.split(", ").map { c ->
    if (c == "・") null else c.split(' ').let { (ch, spellings) -> spellings.split('|').let { Cell(ch, it.first(), it.drop(1)) } }
  }
}

/**
 * A kana script: every item of the shared [KanaRow] tables, written with this script's characters.
 * Lessons, the grid and marking take a script, so adding one is a few lines here plus its data.
 */
class KanaScript(
  val id: ScriptId,
  /** The script's name in Japanese, shown on the Kana screen. */
  val nativeTitle: String,
  /** KanjiVG stroke data (see tools/kanjivg_to_json.py), or null if this script has none yet. */
  val strokeAsset: String?,
  /** Words that can be typed with this script ("Type words" questions). */
  val words: List<Word>,
  private val convert: (String) -> String,
) {
  val items: List<Kana> = KanaRow.entries.flatMap { row ->
    row.cells.mapIndexedNotNull { col, cell -> cell?.let { Kana(convert(it.char), it.romaji, row, col, it.alts, id) } }
  }

  val hasStrokes: Boolean get() = strokeAsset != null

  private val byChar = items.associateBy { it.char }
  private val byCell = items.associateBy { it.row to it.column }
  private val bigOf = SMALL_TO_BIG.chunked(2).associate { convert(it.substring(0, 1)) to convert(it.substring(1)) }

  operator fun get(char: String): Kana = byChar.getValue(char)

  /** The table for [group]: one entry per row, null where the table has a gap. */
  fun grid(group: KanaGroup): List<Pair<KanaRow, List<Kana?>>> =
    KanaRow.entries.filter { it.group == group }.map { r -> r to r.cells.indices.map { byCell[r to it] } }

  /** The plain kana a voiced one is made from: が → か, ぱ → は. */
  fun base(k: Kana): Kana? = k.row.voicedFrom?.let { byCell[it to k.column] }

  /** Items to know before Auto practice brings in [k]: か for が; き and や for きゃ. */
  fun prerequisites(k: Kana): List<Kana> = when (k.group) {
    KanaGroup.BASIC -> emptyList()
    KanaGroup.VOICED -> listOfNotNull(base(k))
    KanaGroup.COMBO -> listOf(get(k.char.dropLast(1)), get(bigOf.getValue(k.char.takeLast(1))))
  }

  /** Splits [text] into this script's items, longest first (きゃく → きゃ, く), or null if it can't. */
  fun split(text: String): List<Kana>? {
    val out = mutableListOf<Kana>()
    var i = 0
    while (i < text.length) {
      val k = (minOf(2, text.length - i) downTo 1).firstNotNullOfOrNull { byChar[text.substring(i, i + it)] } ?: return null
      out += k; i += k.char.length
    }
    return out
  }

  private companion object {
    /** Small kana and the full-size kana they come from. */
    const val SMALL_TO_BIG = "ぁあぃいぅうぇえぉおっつゃやゅゆょよゎわ"
  }
}

object Scripts {
  val hiragana = KanaScript(ScriptId.HIRAGANA, "ひらがな", "strokes/hiragana.json", Words.hiragana) { it }

  /** The same table in katakana (S-005): its own strokes and words, everything else shared. */
  val katakana = KanaScript(ScriptId.KATAKANA, "カタカナ", "strokes/katakana.json", Words.katakana, ::toKatakana)

  val all = listOf(hiragana, katakana)

  /** The scripts the app shows, in the order of the Kana tab's switch. */
  val shown = listOf(hiragana, katakana)

  operator fun get(id: ScriptId): KanaScript = all.first { it.id == id }

  /** あ (U+3042) → ア (U+30A2): every hiragana has its katakana 0x60 further on. */
  fun toKatakana(s: String): String = s.map { if (it in 'ぁ'..'ゖ') it + 0x60 else it }.joinToString("")

  /** ア → あ: the other way, for finding a katakana kana's recording. */
  fun toHiragana(s: String): String = s.map { if (it in 'ァ'..'ヶ') it - 0x60 else it }.joinToString("")
}
