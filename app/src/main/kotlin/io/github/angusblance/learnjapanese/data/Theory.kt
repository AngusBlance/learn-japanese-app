package io.github.angusblance.learnjapanese.data

/**
 * An example word in a theory lesson (S-016). [romaji] is spelled as the app spells words (long
 * vowels doubled: sensee, ooi). The voice says [kana] when tapped, unless [pitch] is set: then it's
 * a pitch pair shown with its high (H) and low (L) beats, one letter per kana, with no sound (the
 * voice can only say one pitch for a spelling).
 */
data class TheoryExample(val kana: String, val romaji: String, val meaning: String, val note: String? = null, val pitch: String? = null) {
  val hasSound: Boolean get() = pitch == null
}

/** One rule in a lesson, with the examples that show it (may be none). */
data class TheoryPart(val text: String, val examples: List<TheoryExample> = emptyList())

/**
 * A "Check yourself" question. [show] is kana shown big above the options; [hear] is said by the
 * voice instead (a listening question, skipped while muted). [explain] is shown after answering.
 */
data class TheoryQuestion(
  val id: String,
  val prompt: String,
  val options: List<String>,
  val answer: String,
  val explain: String,
  val show: String? = null,
  val hear: String? = null,
) {
  /** Scored like a kana skill: listening questions in Listening, the rest in Reading. */
  val skill: Skill get() = if (hear != null) Skill.LISTEN else Skill.RECOGNIZE
}

/** One theory lesson: a few short rules with examples, then a few questions. */
data class TheoryLesson(
  val id: String,
  val number: Int,
  val title: String,
  /** One line for the list on the Words tab. */
  val summary: String,
  val parts: List<TheoryPart>,
  val questions: List<TheoryQuestion>,
) {
  /** A question's key in saved progress, next to the kana and words: "theory:small-tsu/katta". */
  fun key(q: TheoryQuestion): String = "theory:$id/${q.id}"

  val examples: List<TheoryExample> get() = parts.flatMap { it.examples }

  /** The questions a quiz can ask: listening ones only with a voice and sound on. */
  fun askable(listening: Boolean): List<TheoryQuestion> = questions.filter { listening || it.hear == null }

  /** % known: the average score of the questions that can be asked now, so muting doesn't cap it. */
  fun known(progress: Map<String, KanaProgress>, listening: Boolean): Float =
    askable(listening).map { (progress[key(it)] ?: KanaProgress()).score(it.skill) }.average().toFloat()
}

/**
 * "How hiragana works" (S-016): the rules behind spelling and sound, from the owner's textbook
 * pp. 22-23. The topics and most example words follow the book; every explanation is our own
 * wording (no book text in the repo).
 */
object Theory {
  val smallTsu = TheoryLesson(
    id = "small-tsu",
    number = 1,
    title = "Small っ",
    summary = "A tiny pause that doubles the next consonant.",
    parts = listOf(
      TheoryPart(
        "A small っ (half the size of つ) isn't said \"tsu\". It's a silent beat: your mouth gets ready for the next consonant, holds it for a moment, then lets go. Romaji writes that consonant twice.",
        listOf(
          TheoryExample("さっか", "sakka", "writer"),
          TheoryExample("はっぱ", "happa", "leaf"),
          TheoryExample("ざっし", "zasshi", "magazine", "Before し, the sh is doubled: ssh."),
          TheoryExample("いってきます", "itte kimasu", "I'll go and come back", "From Greetings."),
        ),
      ),
      TheoryPart(
        "Leave the pause out and you get a different word, so listen for it.",
        listOf(
          TheoryExample("かった", "katta", "won", "A held t."),
          TheoryExample("かた", "kata", "shoulder", "No pause."),
        ),
      ),
      TheoryPart(
        "You'll mostly see っ before k, s, t, ch and p sounds. Before ち, romaji writes tch.",
        listOf(TheoryExample("まっちゃ", "matcha", "matcha (green tea)")),
      ),
      TheoryPart(
        "A double n is written another way: ん followed by な, に, ぬ, ね or の. Small っ never doubles an n.",
        listOf(
          TheoryExample("さんねん", "sannen", "three years"),
          TheoryExample("あんない", "annai", "guide"),
        ),
      ),
    ),
    questions = listOf(
      TheoryQuestion(
        "katta", "How do you write katta (won)?", listOf("かった", "かた", "かつた"), "かった",
        "A small っ before た doubles the t. A full-size つ would be said: katsuta.",
      ),
      TheoryQuestion(
        "zasshi", "How do you read this?", listOf("zasshi", "zashi", "zatsushi"), "zasshi",
        "っ before し doubles the sh: zasshi (magazine).", show = "ざっし",
      ),
      TheoryQuestion(
        "hear-kata", "Which word did you hear?", listOf("かった", "かた"), "かた",
        "No pause before た: kata (shoulder). かった has a held t.", hear = "かた",
      ),
      TheoryQuestion(
        "sannen", "Which one is sannen (three years)?", listOf("さんねん", "さっねん", "さねん"), "さんねん",
        "A double n is ん plus an n-kana, here ね. Small っ never doubles an n.",
      ),
    ),
  )

  val longVowels = TheoryLesson(
    id = "long-vowels",
    number = 2,
    title = "Long vowels",
    summary = "Holding a vowel for two beats can change the word.",
    parts = listOf(
      TheoryPart(
        "Each kana is one beat. A long vowel lasts two beats, and the length matters: it can be the only difference between two words.",
        listOf(
          TheoryExample("おばあさん", "obaasan", "grandmother"),
          TheoryExample("おばさん", "obasan", "aunt"),
          TheoryExample("おじいさん", "ojiisan", "grandfather"),
          TheoryExample("おじさん", "ojisan", "uncle"),
        ),
      ),
      TheoryPart(
        "For a long a, i or u, the vowel is written twice: add あ, い or う.",
        listOf(
          TheoryExample("すうじ", "suuji", "number"),
          TheoryExample("いいえ", "iie", "no", "A long i, then e: one smooth sound, no break."),
        ),
      ),
      TheoryPart(
        "A long e is usually written with い: えい sounds like a long e. A few words, like おねえさん, use え.",
        listOf(
          TheoryExample("えいが", "eega", "film", "Also written eiga."),
          TheoryExample("せんせい", "sensee", "teacher", "Also written sensei."),
          TheoryExample("おねえさん", "oneesan", "older sister"),
        ),
      ),
      TheoryPart(
        "A long o is usually written with う: ありがとう ends in a long o, not \"o-u\". A few words, like おおい, use お.",
        listOf(
          TheoryExample("ありがとう", "arigatoo", "thank you"),
          TheoryExample("おはよう", "ohayoo", "good morning"),
          TheoryExample("おおい", "ooi", "many"),
        ),
      ),
      TheoryPart(
        "Romaji writes a long o as oo, ou or ō (and a long e as ee or ei). Words practice accepts any of them. Katakana words mark a long vowel with a dash instead: ケーキ (keeki, cake)."
      ),
    ),
    questions = listOf(
      TheoryQuestion(
        "grandmother", "Which word means grandmother?", listOf("おばあさん", "おばさん"), "おばあさん",
        "The long aa makes it grandmother: obaasan. With a short a, おばさん is aunt.",
      ),
      TheoryQuestion(
        "hear-ojiisan", "Which word did you hear?", listOf("おじいさん", "おじさん"), "おじいさん",
        "A long ii: ojiisan (grandfather). おじさん, with a short i, is ojisan (uncle).", hear = "おじいさん",
      ),
      TheoryQuestion(
        "long-o", "Which kana usually makes a long o?", listOf("う", "お", "ー"), "う",
        "Usually う, as in ありがとう and おはよう. A few words use お (おおい), and ー is for katakana.",
      ),
      TheoryQuestion(
        "eega", "How is this usually said?", listOf("eega", "ega", "iiga"), "eega",
        "えい is usually a long e: eega (film). You'll also see it written eiga.", show = "えいが",
      ),
    ),
  )

  val n = TheoryLesson(
    id = "n",
    number = 3,
    title = "How ん sounds",
    summary = "A full beat that changes to suit the next sound.",
    parts = listOf(
      TheoryPart(
        "ん is a beat of its own, as long as any other kana: ほん is two beats (ho-n), みかん is three (mi-ka-n).",
        listOf(
          TheoryExample("ほん", "hon", "book"),
          TheoryExample("みかん", "mikan", "mandarin"),
        ),
      ),
      TheoryPart(
        "Its sound shifts to fit the next sound. That happens by itself when you speak naturally, so don't force it. Before n, t or d it's a plain n, with the tongue behind the top teeth.",
        listOf(
          TheoryExample("おんな", "onna", "woman"),
          TheoryExample("あんない", "annai", "guide"),
        ),
      ),
      TheoryPart(
        "Before m, p or b the lips close for the next sound, so it comes out as m. Some romaji writes it m too.",
        listOf(
          TheoryExample("さんぽ", "sanpo", "a walk", "Said sampo."),
          TheoryExample("しんぶん", "shinbun", "newspaper", "Said shimbun."),
        ),
      ),
      TheoryPart(
        "Before k or g the back of the tongue rises, giving the \"ng\" in song.",
        listOf(TheoryExample("まんが", "manga", "comics", "Said mang-ga.")),
      ),
      TheoryPart(
        "At the end of a word, or before a vowel, s, h, y or w, the tongue touches nothing: the sound goes out through the nose, close to a hum.",
        listOf(
          TheoryExample("でんわ", "denwa", "phone"),
          TheoryExample("せんせい", "sensee", "teacher"),
        ),
      ),
      TheoryPart(
        "Before a vowel, romaji adds an apostrophe so ん isn't read with the next kana: ren'ai, not re-nai.",
        listOf(TheoryExample("れんあい", "ren'ai", "romance")),
      ),
    ),
    questions = listOf(
      TheoryQuestion(
        "sanpo", "How does the ん sound here?", listOf("m", "n", "ng"), "m",
        "The lips close for ぽ, so ん comes out as m: sampo.", show = "さんぽ",
      ),
      TheoryQuestion(
        "manga", "How does the ん sound here?", listOf("m", "n", "ng"), "ng",
        "Before が the back of the tongue rises: ng, as in song.", show = "まんが",
      ),
      TheoryQuestion(
        "onna", "How does the ん sound here?", listOf("m", "n", "ng"), "n",
        "Before な the tongue is already behind the teeth: a plain n, held for a beat: on-na.", show = "おんな",
      ),
      TheoryQuestion(
        "beats-hon", "How many beats is this word?", listOf("1", "2", "3"), "2",
        "ん is a full beat: ho-n.", show = "ほん",
      ),
    ),
  )

  val droppedVowels = TheoryLesson(
    id = "dropped-vowels",
    number = 4,
    title = "Dropped vowels",
    summary = "Why です sounds like \"des\".",
    parts = listOf(
      TheoryPart(
        "The vowels i and u often go quiet: whispered, or nearly gone. It happens when they sit between two voiceless sounds (k, s, t, p, h, and sh, ch, ts, f), or come last after one.",
        listOf(
          TheoryExample("ひと", "hito", "person", "Said h'to."),
          TheoryExample("した", "shita", "below", "Said sh'ta."),
          TheoryExample("ちかい", "chikai", "near", "Said ch'kai."),
          TheoryExample("つくえ", "tsukue", "desk", "Said ts'kue."),
        ),
      ),
      TheoryPart(
        "You'll hear it most at the end of です and ます: they sound like \"des\" and \"mas\". That's why おはよう ございます ends in a quiet \"mas\".",
        listOf(
          TheoryExample("です", "desu", "am, is", "Said des."),
          TheoryExample("すきです", "suki desu", "I like it", "Said s'ki des."),
          TheoryExample("いってきます", "itte kimasu", "I'll go and come back", "Said itte kimas."),
        ),
      ),
      TheoryPart(
        "The beat stays: you still take the vowel's time, you just don't voice it. Spelling and romaji always keep the vowel, so type desu, not des.",
      ),
      TheoryPart(
        "How much it drops varies: it's strong in Tokyo speech, weaker in some regions and in slow, careful speech. Either way you'll be understood.",
      ),
    ),
    questions = listOf(
      TheoryQuestion(
        "desu", "How does this usually sound?", listOf("des", "de-su, with a clear u", "dee"), "des",
        "After s at the end, the u goes quiet: des.", show = "です",
      ),
      TheoryQuestion(
        "hito", "Which vowel goes quiet?", listOf("the i in hi", "the o in to", "neither"), "the i in hi",
        "The i sits between h and t, both voiceless, so it's whispered: h'to.", show = "ひと",
      ),
      TheoryQuestion(
        "type-desu", "It sounds like \"des\". How do you type it in romaji?", listOf("desu", "des", "dees"), "desu",
        "Spelling keeps the quiet vowel: です is desu.", show = "です",
      ),
    ),
  )

  val pitch = TheoryLesson(
    id = "pitch",
    number = 5,
    title = "Pitch accent",
    summary = "Words have a tune of high and low beats.",
    parts = listOf(
      TheoryPart(
        "English marks words with stress: one syllable is louder and longer (baNAna). Japanese doesn't. Its beats are all about the same length and loudness, and each one is high or low in pitch.",
      ),
      TheoryPart(
        "Some words differ only in their tune. In Tokyo speech:",
        listOf(
          TheoryExample("はし", "hashi", "chopsticks", "High, then low.", pitch = "HL"),
          TheoryExample("はし", "hashi", "bridge", "Low, then high.", pitch = "LH"),
          TheoryExample("あめ", "ame", "rain", "High, then low.", pitch = "HL"),
          TheoryExample("あめ", "ame", "candy", "Low, then high.", pitch = "LH"),
        ),
      ),
      TheoryPart(
        "In Tokyo speech the first two beats of a word almost always differ: if the first is high, the second is low, and the other way round.",
      ),
      TheoryPart(
        "The tune changes a lot from region to region (Osaka's is quite different from Tokyo's), and context nearly always shows which word is meant. Don't worry about it yet: copy the voice and the tune comes with practice.",
      ),
    ),
    questions = listOf(
      TheoryQuestion(
        "beats", "How are the beats of a Japanese word said?",
        listOf("Even beats, each high or low", "One beat louder and longer"), "Even beats, each high or low",
        "Japanese uses pitch, not stress: the beats stay even and the tune does the work.",
      ),
      TheoryQuestion(
        "hashi", "In Tokyo speech, はし said high-low means…", listOf("chopsticks", "bridge"), "chopsticks",
        "High-low (HA-shi) is chopsticks; low-high (ha-SHI) is bridge.",
      ),
      TheoryQuestion(
        "region", "Is pitch the same all over Japan?", listOf("No, it varies by region", "Yes, everywhere"), "No, it varies by region",
        "Osaka and Tokyo, for one, often put high and low in different places. You'll be understood either way.",
      ),
    ),
  )

  val lessons: List<TheoryLesson> = listOf(smallTsu, longVowels, n, droppedVowels, pitch)

  fun lesson(id: String): TheoryLesson = lessons.first { it.id == id }

  /** Everything the theory lessons say aloud: each example with sound and each listening question. */
  val spoken: List<String>
    get() = lessons.flatMap { l -> l.examples.filter { it.hasSound }.map { it.kana } + l.questions.mapNotNull { it.hear } }.distinct()
}
