package io.github.angusblance.learnjapanese.data

/**
 * The JLPT N5 kanji (S-033; S-033 Round 2, 2026-12-21), for the character ("leftmost") tab, where
 * they're studied **by meaning**: you see the kanji and pick its general meaning, or see a meaning
 * and pick the kanji. Each kanji still carries a taught reading, which you can **hear** with the ▶
 * button (and the grid plays it on tap), but the reading is no longer a question — the tab teaches
 * what each character *means* (owner, 2026-12-21: "change the kanji so that it gives us a general
 * meaning to individual kanji rather than sounds").
 *
 * A kanji's meaning shifts with the words around it; this tab teaches the **general meaning of the
 * single character** as a building block. Words and real context are the Words tab's job.
 *
 * This file is the one place to add a character: add a [Kanji] here and the clip pipeline (its
 * reading joins tools/voice_texts.json via VoiceClipsTest), the data export (tools/kanji_table.json
 * via KanjiTableExportTest) and the checks (KanjiDataTest) all follow. The full curriculum is the
 * source-of-truth reference at agent-notes/reference/n5-kanji-curriculum.md — keep the two in step.
 *
 * "Radicals" here are not separate symbols: they are the subset of N5 kanji that act as building
 * blocks ([radicalChars]), shown as their own section and learnt first. They share the same progress
 * key as the kanji section.
 */

/**
 * One N5 kanji. [meanings] is what the character tab teaches — its general meaning(s) as a single
 * character (all of them, owner 2026-12-21: "If a kanji has a few meaning add them all"), most
 * common first. [taughtReading] is the reading voiced here (hiragana) — must be one of [onYomi] (as
 * hiragana) or [kunYomi] (KanjiDataTest checks this); it's playable but not a question. [onYomi]/
 * [kunYomi] are kept for the data guard and the Words tab.
 */
data class Kanji(
  val char: String,
  /** The reading voiced here (playable), in hiragana — what the character "says" on its own. */
  val taughtReading: String,
  /** On'yomi (Chinese-derived), katakana by convention. */
  val onYomi: List<String> = emptyList(),
  /** Kun'yomi (native Japanese), hiragana stems (okurigana dropped). */
  val kunYomi: List<String> = emptyList(),
  /** The general meaning(s) of the single character, most common first — what the tab teaches. */
  val meanings: List<String> = emptyList(),
)

/** The N5 kanji set (80), in jlptsensei order (≈ by frequency). Readings/meanings from the curriculum MD. */
object Characters {
  val kanji: List<Kanji> = listOf(
    Kanji("日", "ひ", listOf("ニチ", "ジツ"), listOf("ひ", "び", "か"), listOf("day", "sun")),
    Kanji("一", "いち", listOf("イチ"), listOf("ひと"), listOf("one")),
    Kanji("国", "くに", listOf("コク"), listOf("くに"), listOf("country")),
    Kanji("人", "ひと", listOf("ジン", "ニン"), listOf("ひと"), listOf("person")),
    Kanji("年", "ねん", listOf("ネン"), listOf("とし"), listOf("year")),
    Kanji("大", "おお", listOf("ダイ", "タイ"), listOf("おお"), listOf("large", "big")),
    Kanji("十", "じゅう", listOf("ジュウ"), listOf("とお", "と"), listOf("ten")),
    Kanji("二", "に", listOf("ニ", "ジ"), listOf("ふた"), listOf("two")),
    Kanji("本", "ほん", listOf("ホン"), listOf("もと"), listOf("book", "origin")),
    Kanji("中", "なか", listOf("チュウ"), listOf("なか", "うち"), listOf("middle", "inside")),
    Kanji("長", "なが", listOf("チョウ"), listOf("なが", "おさ"), listOf("long", "leader")),
    Kanji("出", "で", listOf("シュツ", "スイ"), listOf("で", "だ"), listOf("exit", "go out")),
    Kanji("三", "さん", listOf("サン"), listOf("み"), listOf("three")),
    Kanji("時", "とき", listOf("ジ"), listOf("とき"), listOf("time", "hour")),
    Kanji("行", "い", listOf("コウ", "ギョウ", "アン"), listOf("い", "ゆ", "おこな"), listOf("go", "carry out")),
    Kanji("見", "み", listOf("ケン"), listOf("み"), listOf("see", "look")),
    Kanji("月", "つき", listOf("ゲツ", "ガツ"), listOf("つき"), listOf("month", "moon")),
    Kanji("分", "ふん", listOf("ブン", "フン", "ブ"), listOf("わ"), listOf("minute", "part", "understand")),
    Kanji("後", "あと", listOf("ゴ", "コウ"), listOf("のち", "うし", "あと"), listOf("behind", "after", "later")),
    Kanji("前", "まえ", listOf("ゼン"), listOf("まえ"), listOf("in front", "before")),
    Kanji("生", "せい", listOf("セイ", "ショウ"), listOf("い", "う", "なま"), listOf("life", "birth")),
    Kanji("五", "ご", listOf("ゴ"), listOf("いつ"), listOf("five")),
    Kanji("間", "あいだ", listOf("カン", "ケン"), listOf("あいだ", "ま", "あい"), listOf("interval", "space")),
    Kanji("上", "うえ", listOf("ジョウ", "ショウ"), listOf("うえ", "うわ", "かみ", "あ", "のぼ"), listOf("above", "up")),
    Kanji("東", "ひがし", listOf("トウ"), listOf("ひがし"), listOf("east")),
    Kanji("四", "よん", listOf("シ"), listOf("よ", "よん"), listOf("four")),
    Kanji("今", "いま", listOf("コン", "キン"), listOf("いま"), listOf("now")),
    Kanji("金", "かね", listOf("キン", "コン", "ゴン"), listOf("かね", "かな"), listOf("gold", "money")),
    Kanji("九", "きゅう", listOf("キュウ", "ク"), listOf("ここの"), listOf("nine")),
    Kanji("入", "はい", listOf("ニュウ"), listOf("い", "はい"), listOf("enter")),
    Kanji("学", "がく", listOf("ガク"), listOf("まな"), listOf("study", "learning")),
    Kanji("高", "たか", listOf("コウ"), listOf("たか"), listOf("tall", "high", "expensive")),
    Kanji("円", "えん", listOf("エン"), listOf("まる"), listOf("circle", "yen")),
    Kanji("子", "こ", listOf("シ", "ス", "ツ"), listOf("こ", "ね"), listOf("child")),
    Kanji("外", "そと", listOf("ガイ", "ゲ"), listOf("そと", "ほか", "はず"), listOf("outside")),
    Kanji("八", "はち", listOf("ハチ"), listOf("や", "よう"), listOf("eight")),
    Kanji("六", "ろく", listOf("ロク"), listOf("む", "むい"), listOf("six")),
    Kanji("下", "した", listOf("カ", "ゲ"), listOf("した", "しも", "もと", "さ", "くだ"), listOf("below", "down")),
    Kanji("来", "く", listOf("ライ", "タイ"), listOf("く", "きた"), listOf("come", "next")),
    Kanji("気", "き", listOf("キ", "ケ"), listOf("いき"), listOf("spirit", "mind", "air")),
    Kanji("小", "ちい", listOf("ショウ"), listOf("ちい", "こ", "お"), listOf("little", "small")),
    Kanji("七", "なな", listOf("シチ"), listOf("なな", "なの"), listOf("seven")),
    Kanji("山", "やま", listOf("サン", "セン"), listOf("やま"), listOf("mountain")),
    Kanji("話", "はなし", listOf("ワ"), listOf("はな", "はなし"), listOf("talk", "story")),
    Kanji("女", "おんな", listOf("ジョ"), listOf("おんな", "め"), listOf("woman")),
    Kanji("北", "きた", listOf("ホク"), listOf("きた"), listOf("north")),
    Kanji("午", "ご", listOf("ゴ"), listOf("うま"), listOf("noon")),
    Kanji("百", "ひゃく", listOf("ヒャク", "ビャク"), listOf("もも"), listOf("hundred")),
    Kanji("書", "か", listOf("ショ"), listOf("か"), listOf("write")),
    Kanji("先", "さき", listOf("セン"), listOf("さき", "ま"), listOf("before", "ahead", "previous")),
    Kanji("名", "な", listOf("メイ", "ミョウ"), listOf("な"), listOf("name")),
    Kanji("川", "かわ", listOf("セン"), listOf("かわ"), listOf("river")),
    Kanji("千", "せん", listOf("セン"), listOf("ち"), listOf("thousand")),
    Kanji("水", "みず", listOf("スイ"), listOf("みず"), listOf("water")),
    Kanji("半", "はん", listOf("ハン"), listOf("なか"), listOf("half")),
    Kanji("男", "おとこ", listOf("ダン", "ナン"), listOf("おとこ", "お"), listOf("man", "male")),
    Kanji("西", "にし", listOf("セイ", "サイ"), listOf("にし"), listOf("west")),
    Kanji("電", "でん", listOf("デン"), emptyList(), listOf("electricity")),
    Kanji("校", "こう", listOf("コウ"), emptyList(), listOf("school")),
    Kanji("語", "ご", listOf("ゴ"), listOf("かた"), listOf("language", "word")),
    Kanji("土", "つち", listOf("ド", "ト"), listOf("つち"), listOf("soil", "earth", "ground")),
    Kanji("木", "き", listOf("ボク", "モク"), listOf("き", "こ"), listOf("tree", "wood")),
    Kanji("聞", "き", listOf("ブン", "モン"), listOf("き"), listOf("hear", "listen", "ask")),
    Kanji("食", "た", listOf("ショク", "ジキ"), listOf("く", "た", "は"), listOf("eat", "food")),
    Kanji("車", "くるま", listOf("シャ"), listOf("くるま"), listOf("car", "wheel")),
    Kanji("何", "なに", listOf("カ"), listOf("なに", "なん"), listOf("what")),
    Kanji("南", "みなみ", listOf("ナン", "ナ"), listOf("みなみ"), listOf("south")),
    Kanji("万", "まん", listOf("マン", "バン"), emptyList(), listOf("ten thousand")),
    Kanji("毎", "まい", listOf("マイ"), listOf("ごと"), listOf("every")),
    Kanji("白", "しろ", listOf("ハク", "ビャク"), listOf("しろ"), listOf("white")),
    Kanji("天", "てん", listOf("テン"), listOf("あまつ"), listOf("heavens", "sky")),
    Kanji("母", "はは", listOf("ボ"), listOf("はは", "かあ"), listOf("mother")),
    Kanji("火", "ひ", listOf("カ"), listOf("ひ", "び", "ほ"), listOf("fire")),
    Kanji("右", "みぎ", listOf("ウ", "ユウ"), listOf("みぎ"), listOf("right")),
    Kanji("読", "よ", listOf("ドク", "トク", "トウ"), listOf("よ"), listOf("read")),
    Kanji("友", "とも", listOf("ユウ"), listOf("とも"), listOf("friend")),
    Kanji("左", "ひだり", listOf("サ", "シャ"), listOf("ひだり"), listOf("left")),
    Kanji("休", "やす", listOf("キュウ"), listOf("やす"), listOf("rest", "day off")),
    Kanji("父", "ちち", listOf("フ"), listOf("ちち", "とう"), listOf("father")),
    Kanji("雨", "あめ", listOf("ウ"), listOf("あめ", "あま"), listOf("rain")),
  )

  /**
   * The N5 kanji that act as foundational building blocks (classic radicals), shown as the Radicals
   * section and learnt first. A subset of [kanji]; taught the same way, same progress as the kanji tab.
   */
  val radicalChars: List<String> = listOf(
    "一", "二", "十", "人", "大", "女", "子", "小",
    "日", "月", "木", "水", "火", "土", "山", "川", "金", "雨",
  )

  private val byChar = kanji.associateBy { it.char }

  fun kanji(char: String): Kanji? = byChar[char]

  /** The building-block kanji, in [radicalChars] order. */
  val radicals: List<Kanji> = radicalChars.mapNotNull { byChar[it] }

  /** Correct strokes for every kanji (KanjiVG), made by tools/kanjivg_to_json.py (S-037). */
  const val STROKE_ASSET = "strokes/kanji.json"

  /** Every reading the character tab voices (the taught readings; duplicates like 日/火→ひ collapse). */
  val spoken: List<String> = kanji.map { it.taughtReading }.distinct()
}
