package io.github.angusblance.learnjapanese.data

/** Which table a kana belongs to, in the order they're learnt. */
enum class KanaGroup(val title: String) {
  BASIC("Basic"),
  VOICED("Dakuten ゛ and handakuten ゜"),
  COMBO("Combinations"),
}

/**
 * One hiragana item: a single kana (あ, が) or a combination written with a small ゃゅょ (きゃ).
 * [alts] are other accepted romanisations (e.g. "si" for し).
 */
data class Kana(
  val char: String,
  val romaji: String,
  val row: KanaRow,
  /** Column in its table: 0=a 1=i 2=u 3=e 4=o; for combinations 0=ya 1=yu 2=yo. */
  val column: Int,
  val alts: List<String> = emptyList(),
) {
  val group: KanaGroup get() = row.group
  val accepted: List<String> get() = listOf(romaji) + alts

  /** Combinations are two characters and have no drawing exercises. */
  val drawable: Boolean get() = group != KanaGroup.COMBO

  /** The skills that make up this item's "% known". */
  val skills: List<Skill> get() = if (drawable) Skill.entries else Skill.entries - setOf(Skill.DRAW_GUIDED, Skill.DRAW)
}

enum class KanaRow(val label: String, val group: KanaGroup = KanaGroup.BASIC) {
  A("a"), KA("ka"), SA("sa"), TA("ta"), NA("na"), HA("ha"), MA("ma"), YA("ya"), RA("ra"), WA("wa"), N("n"),
  GA("g", KanaGroup.VOICED), ZA("z", KanaGroup.VOICED), DA("d", KanaGroup.VOICED), BA("b", KanaGroup.VOICED), PA("p", KanaGroup.VOICED),
  KYA("ky", KanaGroup.COMBO), SHA("sh", KanaGroup.COMBO), CHA("ch", KanaGroup.COMBO), NYA("ny", KanaGroup.COMBO),
  HYA("hy", KanaGroup.COMBO), MYA("my", KanaGroup.COMBO), RYA("ry", KanaGroup.COMBO),
  GYA("gy", KanaGroup.COMBO), JA("j", KanaGroup.COMBO), BYA("by", KanaGroup.COMBO), PYA("py", KanaGroup.COMBO),
}

object Hiragana {
  private fun row(row: KanaRow, chars: String, romaji: String, columns: List<Int> = (0..4).toList()) =
    chars.map { it.toString() }.zip(romaji.split(' ')).zip(columns) { (c, r), col -> Kana(c, r, row, col) }

  /** きゃ-style combinations: [base] + small ゃ, ゅ, ょ. */
  private fun combo(row: KanaRow, base: String, romaji: String) =
    listOf("ゃ", "ゅ", "ょ").zip(romaji.split(' ')).mapIndexed { col, (small, r) -> Kana(base + small, r, row, col) }

  /** Other spellings typing accepts (the book's spelling is the main one). */
  private val alts = mapOf(
    "し" to listOf("si"), "ち" to listOf("ti"), "つ" to listOf("tu"), "ふ" to listOf("hu"), "を" to listOf("o"),
    "じ" to listOf("zi"), "ぢ" to listOf("di"), "づ" to listOf("du"),
    "しゃ" to listOf("sya"), "しゅ" to listOf("syu"), "しょ" to listOf("syo"),
    "ちゃ" to listOf("tya", "cya"), "ちゅ" to listOf("tyu", "cyu"), "ちょ" to listOf("tyo", "cyo"),
    "じゃ" to listOf("zya", "jya"), "じゅ" to listOf("zyu", "jyu"), "じょ" to listOf("zyo", "jyo"),
  )

  val all: List<Kana> = buildList {
    addAll(row(KanaRow.A, "あいうえお", "a i u e o"))
    addAll(row(KanaRow.KA, "かきくけこ", "ka ki ku ke ko"))
    addAll(row(KanaRow.SA, "さしすせそ", "sa shi su se so"))
    addAll(row(KanaRow.TA, "たちつてと", "ta chi tsu te to"))
    addAll(row(KanaRow.NA, "なにぬねの", "na ni nu ne no"))
    addAll(row(KanaRow.HA, "はひふへほ", "ha hi fu he ho"))
    addAll(row(KanaRow.MA, "まみむめも", "ma mi mu me mo"))
    addAll(row(KanaRow.YA, "やゆよ", "ya yu yo", listOf(0, 2, 4)))
    addAll(row(KanaRow.RA, "らりるれろ", "ra ri ru re ro"))
    addAll(row(KanaRow.WA, "わを", "wa wo", listOf(0, 4)))
    addAll(row(KanaRow.N, "ん", "n", listOf(0)))

    addAll(row(KanaRow.GA, "がぎぐげご", "ga gi gu ge go"))
    addAll(row(KanaRow.ZA, "ざじずぜぞ", "za ji zu ze zo"))
    addAll(row(KanaRow.DA, "だぢづでど", "da ji zu de do"))
    addAll(row(KanaRow.BA, "ばびぶべぼ", "ba bi bu be bo"))
    addAll(row(KanaRow.PA, "ぱぴぷぺぽ", "pa pi pu pe po"))

    addAll(combo(KanaRow.KYA, "き", "kya kyu kyo"))
    addAll(combo(KanaRow.SHA, "し", "sha shu sho"))
    addAll(combo(KanaRow.CHA, "ち", "cha chu cho"))
    addAll(combo(KanaRow.NYA, "に", "nya nyu nyo"))
    addAll(combo(KanaRow.HYA, "ひ", "hya hyu hyo"))
    addAll(combo(KanaRow.MYA, "み", "mya myu myo"))
    addAll(combo(KanaRow.RYA, "り", "rya ryu ryo"))
    addAll(combo(KanaRow.GYA, "ぎ", "gya gyu gyo"))
    addAll(combo(KanaRow.JA, "じ", "ja ju jo"))
    addAll(combo(KanaRow.BYA, "び", "bya byu byo"))
    addAll(combo(KanaRow.PYA, "ぴ", "pya pyu pyo"))
  }.map { k -> alts[k.char]?.let { k.copy(alts = it) } ?: k }

  val basic: List<Kana> = all.filter { it.group == KanaGroup.BASIC }

  private val byChar = all.associateBy { it.char }

  operator fun get(char: String): Kana = byChar.getValue(char)

  fun row(row: KanaRow): List<Kana> = all.filter { it.row == row }

  /** The table for [group]: one list per row (5 columns, or 3 for combinations), null where the table has a gap. */
  fun grid(group: KanaGroup): List<Pair<KanaRow, List<Kana?>>> = KanaRow.entries.filter { it.group == group }.map { r ->
    val inRow = row(r)
    r to (0 until if (group == KanaGroup.COMBO) 3 else 5).map { col -> inRow.firstOrNull { it.column == col } }
  }

  /** Basic gojūon grid (kept for callers that only show the 46). */
  val grid: List<List<Kana?>> = grid(KanaGroup.BASIC).map { it.second }

  /** The plain kana a voiced kana is made from: が → か, ぱ → は. */
  fun unvoiced(k: Kana): Kana? = if (k.group != KanaGroup.VOICED) null else
    get(String(Character.toChars(k.char.codePointAt(0) - if (k.row == KanaRow.PA) 2 else 1)))

  /** Items to know (≥ [SessionBuilder.UNLOCK][io.github.angusblance.learnjapanese.lesson.SessionBuilder.UNLOCK]) before Auto practice brings in [k]. */
  fun prerequisites(k: Kana): List<Kana> = when (k.group) {
    KanaGroup.BASIC -> emptyList()
    KanaGroup.VOICED -> listOfNotNull(unvoiced(k))
    KanaGroup.COMBO -> listOf(get(k.char.substring(0, 1)), get(bigY.getValue(k.char.substring(1))))
  }

  private val bigY = mapOf("ゃ" to "や", "ゅ" to "ゆ", "ょ" to "よ")
}
