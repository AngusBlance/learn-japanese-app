package io.github.angusblance.learnjapanese.data

/** A word to type. Its kana are found with [KanaScript.split], so combinations like きゃ work too. */
data class Word(val kana: String, val meaning: String)

/** Word lists per script, for "Type words" questions. Lessons only use words whose kana are all in the lesson. */
object Words {
  /** Everyday words written only with the 46 basic hiragana (no dakuten or small kana). */
  val hiragana = listOf(
    Word("あい", "love"), Word("あお", "blue"), Word("いえ", "house"), Word("うえ", "above"),
    Word("いいえ", "no / not at all"), Word("おおい", "many"), Word("あおい", "blue (adj.)"),
    Word("かお", "face"), Word("えき", "station"), Word("いけ", "pond"), Word("こえ", "voice"),
    Word("あき", "autumn"), Word("いく", "to go"), Word("きく", "to listen"), Word("こい", "carp"),
    Word("あさ", "morning"), Word("いす", "chair"), Word("すし", "sushi"), Word("かさ", "umbrella"),
    Word("した", "below"), Word("せき", "seat"), Word("そこ", "there"), Word("たこ", "octopus"),
    Word("ちかい", "near"), Word("つくえ", "desk"), Word("いと", "thread"), Word("そと", "outside"),
    Word("なつ", "summer"), Word("ねこ", "cat"), Word("いぬ", "dog"), Word("あなた", "you"),
    Word("はな", "flower"), Word("ひと", "person"), Word("ふね", "boat"), Word("ほし", "star"),
    Word("はし", "chopsticks"), Word("ひとつ", "one (thing)"), Word("みみ", "ear"), Word("むし", "insect"),
    Word("もの", "thing"), Word("うみ", "sea"), Word("さかな", "fish"), Word("あたま", "head"),
    Word("やま", "mountain"), Word("ゆき", "snow"), Word("よる", "night"), Word("へや", "room"),
    Word("はる", "spring"), Word("ふゆ", "winter"), Word("そら", "sky"), Word("くるま", "car"),
    Word("さくら", "cherry blossom"), Word("わたし", "I / me"), Word("ほん", "book"),
    Word("みかん", "mandarin"), Word("せんせい", "teacher"),
    Word("おかあさん", "mother"),
  )

  /** Loanwords in katakana. None use ー (the long-vowel mark is taught in S-016), so each splits into table items. */
  val katakana = listOf(
    Word("カメラ", "camera"), Word("ホテル", "hotel"), Word("トマト", "tomato"), Word("メロン", "melon"),
    Word("レモン", "lemon"), Word("アニメ", "anime"), Word("ネクタイ", "necktie"), Word("ナイフ", "knife"),
    Word("タオル", "towel"), Word("テニス", "tennis"), Word("アイス", "ice cream"), Word("ミルク", "milk"),
    Word("ワイン", "wine"), Word("アメリカ", "America"), Word("カナダ", "Canada"), Word("イギリス", "the UK"),
    Word("ロシア", "Russia"), Word("ハム", "ham"), Word("トイレ", "toilet"), Word("マスク", "mask"),
    Word("テレビ", "TV"), Word("パン", "bread"), Word("ペン", "pen"), Word("ピアノ", "piano"),
    Word("ラジオ", "radio"), Word("バナナ", "banana"), Word("ドア", "door"), Word("バス", "bus"),
    Word("パソコン", "computer"), Word("ピザ", "pizza"), Word("パスタ", "pasta"), Word("サラダ", "salad"),
    Word("エアコン", "air conditioner"), Word("シャツ", "shirt"), Word("ジャム", "jam"),
  )
}
