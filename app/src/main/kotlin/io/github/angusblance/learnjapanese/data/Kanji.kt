package io.github.angusblance.learnjapanese.data

/**
 * The JLPT N5 kanji (S-033), for the character ("leftmost") tab, where they're studied **in
 * isolation by shape ↔ sound** — you see the kanji and know the noise it makes, or hear the noise
 * and pick the kanji. There is **no meaning here** (owner, 2026-12-20: "we are just memorizing the
 * characters and sounds at this point without meaning, meaning and such is in the other section").
 * Meaning, words and context are the Words tab's job.
 *
 * This file is the one place to add a character: add a [Kanji] here and the clip pipeline (its
 * reading joins tools/voice_texts.json via VoiceClipsTest), the data export (tools/kanji_table.json
 * via KanjiTableExportTest) and the checks (KanjiDataTest) all follow. The full curriculum, with
 * meanings for the Words tab, is the source-of-truth reference at
 * agent-notes/reference/n5-kanji-curriculum.md — keep the two in step.
 *
 * "Radicals" here are not separate symbols: they are the subset of N5 kanji that act as building
 * blocks ([radicalChars]), shown as their own section and taught by sound like the rest (owner,
 * 2026-12-20: "Radicals = N5 kanji only"). They share the same progress key as the kanji section.
 */

/**
 * One N5 kanji, studied by its sound. [taughtReading] is the single reading taught and voiced here
 * (hiragana) — must be one of [onYomi] (as hiragana) or [kunYomi] (KanjiDataTest checks this).
 * [onYomi]/[kunYomi] are kept for the data guard and for the Words tab later.
 */
data class Kanji(
  val char: String,
  /** The reading taught and voiced here, in hiragana — what the character "says". */
  val taughtReading: String,
  /** On'yomi (Chinese-derived), katakana by convention. */
  val onYomi: List<String> = emptyList(),
  /** Kun'yomi (native Japanese), hiragana stems (okurigana dropped). */
  val kunYomi: List<String> = emptyList(),
)

/** The N5 kanji set (80), in jlptsensei order (≈ by frequency). Readings from the curriculum MD. */
object Characters {
  val kanji: List<Kanji> = listOf(
    Kanji("日", "ひ", listOf("ニチ", "ジツ"), listOf("ひ", "び", "か")),
    Kanji("一", "いち", listOf("イチ"), listOf("ひと")),
    Kanji("国", "くに", listOf("コク"), listOf("くに")),
    Kanji("人", "ひと", listOf("ジン", "ニン"), listOf("ひと")),
    Kanji("年", "ねん", listOf("ネン"), listOf("とし")),
    Kanji("大", "おお", listOf("ダイ", "タイ"), listOf("おお")),
    Kanji("十", "じゅう", listOf("ジュウ"), listOf("とお", "と")),
    Kanji("二", "に", listOf("ニ", "ジ"), listOf("ふた")),
    Kanji("本", "ほん", listOf("ホン"), listOf("もと")),
    Kanji("中", "なか", listOf("チュウ"), listOf("なか", "うち")),
    Kanji("長", "なが", listOf("チョウ"), listOf("なが", "おさ")),
    Kanji("出", "で", listOf("シュツ", "スイ"), listOf("で", "だ")),
    Kanji("三", "さん", listOf("サン"), listOf("み")),
    Kanji("時", "とき", listOf("ジ"), listOf("とき")),
    Kanji("行", "い", listOf("コウ", "ギョウ", "アン"), listOf("い", "ゆ", "おこな")),
    Kanji("見", "み", listOf("ケン"), listOf("み")),
    Kanji("月", "つき", listOf("ゲツ", "ガツ"), listOf("つき")),
    Kanji("分", "ふん", listOf("ブン", "フン", "ブ"), listOf("わ")),
    Kanji("後", "あと", listOf("ゴ", "コウ"), listOf("のち", "うし", "あと")),
    Kanji("前", "まえ", listOf("ゼン"), listOf("まえ")),
    Kanji("生", "せい", listOf("セイ", "ショウ"), listOf("い", "う", "なま")),
    Kanji("五", "ご", listOf("ゴ"), listOf("いつ")),
    Kanji("間", "あいだ", listOf("カン", "ケン"), listOf("あいだ", "ま", "あい")),
    Kanji("上", "うえ", listOf("ジョウ", "ショウ"), listOf("うえ", "うわ", "かみ", "あ", "のぼ")),
    Kanji("東", "ひがし", listOf("トウ"), listOf("ひがし")),
    Kanji("四", "よん", listOf("シ"), listOf("よ", "よん")),
    Kanji("今", "いま", listOf("コン", "キン"), listOf("いま")),
    Kanji("金", "かね", listOf("キン", "コン", "ゴン"), listOf("かね", "かな")),
    Kanji("九", "きゅう", listOf("キュウ", "ク"), listOf("ここの")),
    Kanji("入", "はい", listOf("ニュウ"), listOf("い", "はい")),
    Kanji("学", "がく", listOf("ガク"), listOf("まな")),
    Kanji("高", "たか", listOf("コウ"), listOf("たか")),
    Kanji("円", "えん", listOf("エン"), listOf("まる")),
    Kanji("子", "こ", listOf("シ", "ス", "ツ"), listOf("こ", "ね")),
    Kanji("外", "そと", listOf("ガイ", "ゲ"), listOf("そと", "ほか", "はず")),
    Kanji("八", "はち", listOf("ハチ"), listOf("や", "よう")),
    Kanji("六", "ろく", listOf("ロク"), listOf("む", "むい")),
    Kanji("下", "した", listOf("カ", "ゲ"), listOf("した", "しも", "もと", "さ", "くだ")),
    Kanji("来", "く", listOf("ライ", "タイ"), listOf("く", "きた")),
    Kanji("気", "き", listOf("キ", "ケ"), listOf("いき")),
    Kanji("小", "ちい", listOf("ショウ"), listOf("ちい", "こ", "お")),
    Kanji("七", "なな", listOf("シチ"), listOf("なな", "なの")),
    Kanji("山", "やま", listOf("サン", "セン"), listOf("やま")),
    Kanji("話", "はなし", listOf("ワ"), listOf("はな", "はなし")),
    Kanji("女", "おんな", listOf("ジョ"), listOf("おんな", "め")),
    Kanji("北", "きた", listOf("ホク"), listOf("きた")),
    Kanji("午", "ご", listOf("ゴ"), listOf("うま")),
    Kanji("百", "ひゃく", listOf("ヒャク", "ビャク"), listOf("もも")),
    Kanji("書", "か", listOf("ショ"), listOf("か")),
    Kanji("先", "さき", listOf("セン"), listOf("さき", "ま")),
    Kanji("名", "な", listOf("メイ", "ミョウ"), listOf("な")),
    Kanji("川", "かわ", listOf("セン"), listOf("かわ")),
    Kanji("千", "せん", listOf("セン"), listOf("ち")),
    Kanji("水", "みず", listOf("スイ"), listOf("みず")),
    Kanji("半", "はん", listOf("ハン"), listOf("なか")),
    Kanji("男", "おとこ", listOf("ダン", "ナン"), listOf("おとこ", "お")),
    Kanji("西", "にし", listOf("セイ", "サイ"), listOf("にし")),
    Kanji("電", "でん", listOf("デン"), emptyList()),
    Kanji("校", "こう", listOf("コウ"), emptyList()),
    Kanji("語", "ご", listOf("ゴ"), listOf("かた")),
    Kanji("土", "つち", listOf("ド", "ト"), listOf("つち")),
    Kanji("木", "き", listOf("ボク", "モク"), listOf("き", "こ")),
    Kanji("聞", "き", listOf("ブン", "モン"), listOf("き")),
    Kanji("食", "た", listOf("ショク", "ジキ"), listOf("く", "た", "は")),
    Kanji("車", "くるま", listOf("シャ"), listOf("くるま")),
    Kanji("何", "なに", listOf("カ"), listOf("なに", "なん")),
    Kanji("南", "みなみ", listOf("ナン", "ナ"), listOf("みなみ")),
    Kanji("万", "まん", listOf("マン", "バン"), emptyList()),
    Kanji("毎", "まい", listOf("マイ"), listOf("ごと")),
    Kanji("白", "しろ", listOf("ハク", "ビャク"), listOf("しろ")),
    Kanji("天", "てん", listOf("テン"), listOf("あまつ")),
    Kanji("母", "はは", listOf("ボ"), listOf("はは", "かあ")),
    Kanji("火", "ひ", listOf("カ"), listOf("ひ", "び", "ほ")),
    Kanji("右", "みぎ", listOf("ウ", "ユウ"), listOf("みぎ")),
    Kanji("読", "よ", listOf("ドク", "トク", "トウ"), listOf("よ")),
    Kanji("友", "とも", listOf("ユウ"), listOf("とも")),
    Kanji("左", "ひだり", listOf("サ", "シャ"), listOf("ひだり")),
    Kanji("休", "やす", listOf("キュウ"), listOf("やす")),
    Kanji("父", "ちち", listOf("フ"), listOf("ちち", "とう")),
    Kanji("雨", "あめ", listOf("ウ"), listOf("あめ", "あま")),
  )

  /**
   * The N5 kanji that act as foundational building blocks (classic radicals), shown as the Radicals
   * section and learnt first. A subset of [kanji]; taught by sound, same progress as the kanji tab.
   */
  val radicalChars: List<String> = listOf(
    "一", "二", "十", "人", "大", "女", "子", "小",
    "日", "月", "木", "水", "火", "土", "山", "川", "金", "雨",
  )

  private val byChar = kanji.associateBy { it.char }

  fun kanji(char: String): Kanji? = byChar[char]

  /** The building-block kanji, in [radicalChars] order. */
  val radicals: List<Kanji> = radicalChars.mapNotNull { byChar[it] }

  /** Every reading the character tab voices (the taught readings; duplicates like 日/火→ひ collapse). */
  val spoken: List<String> = kanji.map { it.taughtReading }.distinct()
}
