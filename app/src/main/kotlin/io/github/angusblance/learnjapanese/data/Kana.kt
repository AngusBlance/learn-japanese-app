package io.github.angusblance.learnjapanese.data

/** One kana character. [alts] are other accepted romanisations (e.g. "si" for し). */
data class Kana(
  val char: String,
  val romaji: String,
  val row: KanaRow,
  /** Column in the gojūon grid: 0=a 1=i 2=u 3=e 4=o. */
  val column: Int,
  val alts: List<String> = emptyList(),
) {
  val accepted: List<String> get() = listOf(romaji) + alts
}

enum class KanaRow(val label: String) {
  A("a"), KA("ka"), SA("sa"), TA("ta"), NA("na"), HA("ha"), MA("ma"), YA("ya"), RA("ra"), WA("wa"), N("n"),
}

object Hiragana {
  private fun row(row: KanaRow, chars: String, romaji: String, columns: List<Int> = (0..4).toList()) =
    chars.map { it.toString() }.zip(romaji.split(' ')).zip(columns) { (c, r), col -> Kana(c, r, row, col) }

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
  }.map {
    when (it.char) {
      "し" -> it.copy(alts = listOf("si"))
      "ち" -> it.copy(alts = listOf("ti"))
      "つ" -> it.copy(alts = listOf("tu"))
      "ふ" -> it.copy(alts = listOf("hu"))
      "を" -> it.copy(alts = listOf("o"))
      else -> it
    }
  }

  private val byChar = all.associateBy { it.char }

  operator fun get(char: String): Kana = byChar.getValue(char)

  fun row(row: KanaRow): List<Kana> = all.filter { it.row == row }

  /** Gojūon grid: one list of 5 per row, null where the table has a gap. */
  val grid: List<List<Kana?>> = KanaRow.entries.map { r ->
    val inRow = row(r)
    (0..4).map { col -> inRow.firstOrNull { it.column == col } }
  }
}
