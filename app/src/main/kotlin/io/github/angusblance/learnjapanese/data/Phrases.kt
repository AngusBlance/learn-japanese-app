package io.github.angusblance.learnjapanese.data

/**
 * A word or set phrase from the owner's textbook (S-007). [kana] is written as the book has it,
 * with optional parts in brackets: おやすみ(なさい). [romaji] is the book's spelling (long vowels
 * doubled: Ohayoo), also with the optional parts in brackets.
 */
data class Phrase(val id: String, val kana: String, val romaji: String, val meaning: String, val note: String? = null) {
  /** Its key in saved progress, next to the kana ("あ"): words and kana share one progress file. */
  val key: String get() = "word:$id"

  /** What the voice says: the long form, without 〜 or punctuation. */
  val spoken: String get() = kana.replace("(", "").replace(")", "").replace("〜", "").replace("。", "").trim()

  /** Every romaji answer that counts, normalised with [normalise]: with and without the optional parts. */
  val answers: Set<String> get() = forms(romaji).map(::normalise).toSet()

  /** Whether [typed] is this phrase in romaji: any long-vowel spelling (oo, ou, ō), spaces and punctuation ignored. */
  fun accepts(typed: String): Boolean = normalise(typed) in answers

  companion object {
    /** "Oyasumi (nasai)" → "Oyasumi", "Oyasumi nasai". */
    fun forms(text: String): List<String> {
      val open = text.indexOf('(')
      val close = text.indexOf(')', open + 1)
      if (open < 0 || close < 0) return listOf(text)
      val before = text.substring(0, open)
      val inside = text.substring(open + 1, close)
      return forms(text.substring(close + 1)).flatMap { rest -> listOf(before + rest, "$before$inside$rest") }
    }

    /** Lower case, ō/ū/â… spelled out, only letters kept, "ou" read as "oo" (arigatou = arigatoo) and "ei" as "ee" (sensei = sensee). */
    fun normalise(text: String): String = text.lowercase()
      .replace("ō", "oo").replace("ô", "oo").replace("ū", "uu").replace("û", "uu")
      .replace("ā", "aa").replace("ē", "ee").replace("ī", "ii")
      .filter { it in 'a'..'z' }
      .replace("ou", "oo")
      .replace("ei", "ee")
  }
}

/** A short explanation shown in a section's Read page, written in our own words. */
data class PhraseNote(val title: String, val text: String)

/** One section of the Words tab: phrases to practise and notes to read. */
data class WordSection(val id: String, val number: Int, val title: String, val intro: String, val phrases: List<Phrase>, val notes: List<PhraseNote>)

/**
 * The Words tab's sections, in book order. Only the word lists come from the book; the notes are
 * our own short explanations (no book text in the repo, S-007).
 */
object WordBook {
  val greetings = WordSection(
    id = "greetings",
    number = 1,
    title = "Greetings",
    intro = "Everyday greetings and set phrases: what to say in the morning, when you leave and come home, at meals, and when you meet someone.",
    phrases = listOf(
      Phrase("ohayoo", "おはよう。", "Ohayoo.", "Good morning.", "Casual: friends and family."),
      Phrase("ohayoo-gozaimasu", "おはよう ございます。", "Ohayoo gozaimasu.", "Good morning. (polite)", "To people you'd call Mr. or Ms."),
      Phrase("konnichiwa", "こんにちは。", "Konnichiwa.", "Good afternoon.", "The last kana is は but it's said \"wa\"."),
      Phrase("konbanwa", "こんばんは。", "Konbanwa.", "Good evening.", "Ends in は, said \"wa\", like こんにちは."),
      Phrase("sayoonara", "さようなら。", "Sayoonara.", "Good-bye.", "A big, final good-bye; day to day people say じゃあ、また."),
      Phrase("oyasumi", "おやすみ(なさい)。", "Oyasumi (nasai).", "Good night.", "なさい makes it more polite."),
      Phrase("arigatoo", "ありがとう。", "Arigatoo.", "Thank you.", "Casual: friends and family."),
      Phrase("arigatoo-gozaimasu", "ありがとう ございます。", "Arigatoo gozaimasu.", "Thank you. (polite)", "To people you'd call Mr. or Ms."),
      Phrase("sumimasen", "すみません。", "Sumimasen.", "Excuse me.; I'm sorry.", "Also a way to say thanks when someone went to trouble for you."),
      Phrase("iie", "いいえ。", "Iie.", "No.; Not at all.", "Also the modest reply to thanks: \"don't mention it\"."),
      Phrase("itte-kimasu", "いってきます。", "Itte kimasu.", "I'll go and come back.", "Said by the person leaving home."),
      Phrase("itterasshai", "いってらっしゃい。", "Itterasshai.", "Please go and come back.", "Said back by the people staying at home."),
      Phrase("tadaima", "ただいま。", "Tadaima.", "I'm home.", "Said by the person arriving home."),
      Phrase("okaeri", "おかえり(なさい)。", "Okaeri (nasai).", "Welcome home.", "Said back to them; なさい makes it more polite."),
      Phrase("itadakimasu", "いただきます。", "Itadakimasu.", "Thank you for the meal. (before eating)", "Said just before you start eating."),
      Phrase("gochisoosama", "ごちそうさま(でした)。", "Gochisoosama (deshita).", "Thank you for the meal. (after eating)", "Said when you've finished; でした makes it more polite."),
      Phrase("hajimemashite", "はじめまして。", "Hajimemashite.", "How do you do?", "Only the first time you meet someone."),
      Phrase("desu", "〜です。", "... desu.", "I am ....", "Put your name in front: スミスです = I'm Smith."),
      Phrase("yoroshiku", "よろしく おねがいします。", "Yoroshiku onegai shimasu.", "Nice to meet you.", "Ends an introduction; literally, \"please treat me well\"."),
    ),
    notes = listOf(
      PhraseNote(
        "Short or long?",
        "Many greetings have a short, casual form and a longer, polite one: おはよう / おはようございます, ありがとう / ありがとうございます. " +
          "Use the short one with people you're on first-name terms with (friends, family) and the long one with anyone you'd call Mr. or Ms. " +
          "Parts in brackets, like (なさい) and (でした), work the same way: leave them off with friends.",
      ),
      PhraseNote(
        "Good morning, afternoon, evening",
        "おはよう is for the morning, but friends and coworkers also use it as the first hello of the day, even later on. " +
          "こんにちは is the daytime hello and こんばんは the evening one.",
      ),
      PhraseNote(
        "は said as \"wa\"",
        "こんにちは and こんばんは end with は, but you say \"wa\". It's the same は that marks the topic of a sentence, which is always read \"wa\". " +
          "When typing the romaji, write konnichiwa and konbanwa.",
      ),
      PhraseNote(
        "Long vowels",
        "This list writes long vowels by doubling them: ohayoo, arigatoo, sayoonara. You'll also see them written ohayou or ohayō. " +
          "The app accepts any of these when you type.",
      ),
      PhraseNote(
        "Saying good-bye",
        "さようなら sounds final, as if you won't see the person for a long time, so it's mostly heard at school when pupils leave their teacher. " +
          "Between friends who'll see each other soon, say じゃあ、また (\"see you\"). Leaving an office or a teacher's room, say しつれいします (\"excuse me for leaving\").",
      ),
      PhraseNote(
        "すみません and いいえ",
        "すみません has three uses: \"excuse me\" to get someone's attention, \"I'm sorry\" when you've caused trouble, and \"thank you\" when someone went out of their way for you. " +
          "いいえ means \"no\", and when someone thanks you it's the polite \"not at all\" / \"you're welcome\".",
      ),
      PhraseNote(
        "Leaving and coming home",
        "These come in pairs. The person leaving says いってきます (\"I'll go and come back\") and the family answers いってらっしゃい (\"go and come back\"). " +
          "Coming home, you say ただいま (\"I'm home\") and they answer おかえり(なさい) (\"welcome home\").",
      ),
      PhraseNote(
        "Meals and meeting people",
        "Say いただきます before you eat and ごちそうさま(でした) when you've finished. " +
          "Meeting someone for the first time: はじめまして, then your name + です, then よろしくおねがいします.",
      ),
    ),
  )

  val sections: List<WordSection> = listOf(greetings)

  fun section(id: String): WordSection = sections.first { it.id == id }
}
