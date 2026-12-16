package io.github.angusblance.learnjapanese

/**
 * Every number that shapes how the app teaches, in one place. Change a value here and rebuild;
 * nothing else needs editing. Tests with worked examples (MasteryEngineTest, LearningLogicTest,
 * the golden snapshot) show what changed: update them along with the number.
 */
object Tuning {
  // ---- Which kana Auto practice works on (SessionBuilder.autoPool) ----

  /** Kana "in progress" (started, under [KNOWN]) a lesson works on. New kana come in only when fewer than this are in progress. */
  const val IN_PROGRESS = 8
  /** Most new kana one lesson introduces. */
  const val MAX_NEW = 3
  /** Most new kana in a long (50-question) lesson. */
  const val MAX_NEW_LONG = 5
  /** Biggest group of kana a long lesson spreads over. */
  const val MAX_POOL = 10
  /** % known (0..1) at which a kana counts as known and stops being "in progress". */
  const val KNOWN = 0.8f
  /** % known the base kana need before Auto brings in が/きゃ-style kana made from them. */
  const val UNLOCK = 0.6f

  // ---- Lessons ----

  /** Question counts offered for Mixed lessons, and the default. */
  val LESSON_LENGTHS = listOf(10, 20, 30, 50)
  const val DEFAULT_LENGTH = 20
  /** Tracing score at which the ghost guide is dropped and you draw from memory. */
  const val GHOST_UNTIL = 0.5f
  /**
   * % known (0..1) at which a kana stops getting the easy multiple-choice questions (kana → romaji,
   * romaji → kana, Pairs) in Mixed lessons and gets typing/listening/drawing instead (S-025). They
   * come back if it drops below. Stages mode ignores this.
   */
  const val CHOICE_UNTIL = 0.6f
  /** In a reading run, about one piece in this many is a real word. */
  const val RUN_WORD_EVERY = 10

  // ---- Scoring (MasteryEngine, S-024) ----
  // right: s + G(1 − s), G = min(BASE_GAIN × (1 + STREAK_BOOST × rights in a row), MAX_GAIN)
  // wrong: s × (1 − L),  L = min(BASE_LOSS × MISS_MULTIPLIER^(wrongs in a row), MAX_LOSS)

  const val BASE_GAIN = 0.20f
  const val STREAK_BOOST = 0.25f
  const val MAX_GAIN = 0.5f
  const val BASE_LOSS = 0.25f
  const val MISS_MULTIPLIER = 1.6f
  const val MAX_LOSS = 0.7f
  /** Kana not practised for this many days are [STALE_BOOST] times as likely to be asked. */
  const val STALE_AFTER_DAYS = 3
  const val STALE_BOOST = 1.5f

  // ---- Bringing back missed kana within a lesson (LessonFocus) ----

  /** Right answers that stop a missed kana being pushed. */
  const val RIGHTS_TO_CLEAR = 2
  /** How much likelier a missed kana is to be asked. */
  const val MISSED_BOOST = 4f
  /** Re-asks are at least this many questions apart. */
  const val REASK_SPACING = 3
  /** A missed kana comes back after this many more questions. */
  val REASK_GAP = 2..4

  // ---- Stages mode ----

  const val STAGE_TARGET = 100
  const val STAGE_RIGHT = 5
  const val STAGE_WRONG = 15
}
