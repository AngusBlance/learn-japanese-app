package io.github.angusblance.learnjapanese.data

data class Word(val kana: String, val meaning: String) {
  val chars: List<String> get() = kana.map { it.toString() }
}

/** Everyday words written only with the 46 basic hiragana (no dakuten or small kana). */
object Words {
  val all = listOf(
    Word("あい", "love"), Word("あお", "blue"), Word("いえ", "house"), Word("うえ", "above"),
    Word("いいえ", "no / not at all"), Word("おおい", "many"), Word("あおい", "blue (adj.)"),
    Word("かお", "face"), Word("えき", "station"), Word("いけ", "pond"), Word("こえ", "voice"),
    Word("あき", "autumn"), Word("いく", "to go"), Word("きく", "to listen"), Word("こい", "carp"),
    Word("あさ", "morning"), Word("いす", "chair"), Word("すし", "sushi"), Word("かさ", "umbrella"),
    Word("した", "below"), Word("せき", "seat"), Word("そこ", "there"), Word("たこ", "octopus"),
    Word("ちかい", "near"), Word("つくえ", "desk"), Word("いと", "thread"), Word("そと", "outside"),
    Word("なつ", "summer"), Word("ねこ", "cat"), Word("いぬ", "dog"), Word("あなた", "you"),
    Word("はな", "flower"), Word("ひと", "person"), Word("ふね", "boat"), Word("ほし", "star"),
    Word("はし", "bridge"), Word("ひとつ", "one (thing)"), Word("みみ", "ear"), Word("むし", "insect"),
    Word("もの", "thing"), Word("うみ", "sea"), Word("さかな", "fish"), Word("あたま", "head"),
    Word("やま", "mountain"), Word("ゆき", "snow"), Word("よる", "night"), Word("へや", "room"),
    Word("はる", "spring"), Word("ふゆ", "winter"), Word("そら", "sky"), Word("くるま", "car"),
    Word("さくら", "cherry blossom"), Word("わたし", "I / me"), Word("ほん", "book"),
    Word("みかん", "mandarin"), Word("せんせい", "teacher"),
    Word("おかあさん", "mother"),
  )

  /** Words whose every character is in [pool]. */
  fun usableWith(pool: Set<String>): List<Word> = all.filter { w -> w.chars.all { it in pool } }
}
