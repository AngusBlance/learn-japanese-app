package io.github.angusblance.learnjapanese

/**
 * Every number that shapes how the app teaches, in one place. Change a value here and rebuild;
 * nothing else needs editing. Tests with worked examples (MasteryEngineTest, LearningLogicTest,
 * the golden snapshot) show what changed: update them along with the number.
 */
object Tuning {
  // ---- Which kana Auto practice works on (QuestionPicker, S-028; Stages/custom: SessionBuilder.autoPool) ----

  /**
   * Kana "in progress". Mixed Auto brings in new kana only while fewer than this many started kana
   * are under [CHOICE_UNTIL] (S-028); Stages and custom Auto lessons use this many kana under [KNOWN].
   */
  const val IN_PROGRESS = 5
  /**
   * Mixed Auto: a kana also still counts as in progress (holding back new kana) until each of these
   * skills it has reaches its score, so you can recall it and write it a bit before more come in.
   * Writing starts as tracing (with the ghost), so that's the writing skill asked here.
   */
  val NEW_NEEDS = mapOf(
    io.github.angusblance.learnjapanese.data.Skill.RECALL to 0.4f,
    io.github.angusblance.learnjapanese.data.Skill.DRAW_GUIDED to 0.2f,
  )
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
  /** A word question doesn't repeat a word until this many others have come (fewer if there aren't that many). */
  const val WORD_NO_REPEAT = 5

  // ---- Scoring (MasteryEngine, S-024) ----
  // right: s + G(1 − s), G = min(BASE_GAIN × (1 + STREAK_BOOST × rights in a row), MAX_GAIN)
  // wrong: s × (1 − L),  L = min(BASE_LOSS × MISS_MULTIPLIER^(wrongs in a row), MAX_LOSS)

  const val BASE_GAIN = 0.20f
  const val STREAK_BOOST = 0.25f
  const val MAX_GAIN = 0.5f
  const val BASE_LOSS = 0.25f
  const val MISS_MULTIPLIER = 1.6f
  const val MAX_LOSS = 0.7f
  /** Stages mode only: kana not practised for this many days are [STALE_BOOST] times as likely in its typing runs. */
  const val STALE_AFTER_DAYS = 3
  const val STALE_BOOST = 1.5f

  // ---- How likely each card is to be asked (CardWeights, S-028) ----
  // A card is one kana in one skill (か · Writing). s = its score, t = days since that skill was asked.
  // w = (1.1 − s)^WEAKNESS_POWER × focus + OVERDUE_WEIGHT × max(0, t / rest − 1), at most W_MAX
  // rest = REST_BASE^s days: s 0 → 1 day, 0.5 → 3.9, 0.8 → 8.7, 0.9 → 11.4, 1.0 → 15 days.

  /** How long a card can rest before it's overdue: REST_BASE^score days. Higher = known kana come back less often. */
  const val REST_BASE = 15f
  /** How fast an overdue card's weight grows (per "rest period" overdue). */
  const val OVERDUE_WEIGHT = 0.5f
  /** Most weight one card can have, so one long-forgotten card can't take over. */
  const val W_MAX = 2f
  /** Weakness is raised to this power: 2 means 40 known kana don't drown out the ones being learned. */
  const val WEAKNESS_POWER = 2f

  // ---- The working set and learning steps (WorkingSet / QuestionPicker, S-028) ----

  /** Kana a lesson is working on at once; most questions come from these. Settled ones leave and others join. */
  const val WORKING_SET = 5
  /** Right answers in a row (at its learning-step gaps) after which a kana leaves the working set. */
  const val RIGHTS_TO_SETTLE = 2
  /** A new or missed kana comes back after this many questions, then this many, then this many (each ± [STEP_JITTER]). */
  val LEARNING_STEPS = listOf(2, 4, 8)
  const val STEP_JITTER = 1
  /** Share of questions picked from all your kana by weight instead of the working set (review keeps flowing). */
  const val OUTSIDE_SHARE = 0.2f
  /** Share of questions on any started kana, picked evenly, so nothing is ever unreachable. */
  const val LUCKY_DIP = 0.1f
  /** A kana not asked in any skill for this many days gets a quick check-up early in the next lesson. */
  const val CHECKUP_DAYS = 7
  /** Most check-ups (and never-tried skills) in one lesson. */
  const val MAX_CHECKUPS = 2
  /** A kana that slipped (a skill fell from ≥ [KNOWN]) is this much likelier to come up... */
  const val LAPSE_BOOST = 2f
  /** ...for this many days after the slip (the story said "2 lessons"; we don't count lessons, so days). */
  const val LAPSE_DAYS = 2
  /** Two kana mixed up in a choice question (さ for ち) are this much likelier to come up, and offered as each other's options... */
  const val MIXUP_BOOST = 1.5f
  /** ...for this many days after the mix-up. */
  const val MIXUP_DAYS = 7
  /** No new kana while more than this many known (≥ [KNOWN]) cards are overdue, so new ones don't pile on while old ones slip. */
  const val MAX_OVERDUE_FOR_NEW = 10
  /** Drawing comes at least once every this many questions (if any kana can be drawn)... */
  const val DRAW_MIN_EVERY = 5
  /** ...and at most once every this many. */
  const val DRAW_MAX_EVERY = 3

  // ---- Bringing back missed kana in Stages and reading runs (LessonFocus) ----

  /** Right answers that stop a missed kana being pushed. */
  const val RIGHTS_TO_CLEAR = 2
  /** How much likelier a missed kana is to be asked. */
  const val MISSED_BOOST = 4f
  /** Re-asks are at least this many questions apart. */
  const val REASK_SPACING = 3
  /** A missed kana comes back after this many more questions. */
  val REASK_GAP = 2..4

  // ---- Daily review (S-010) ----
  // A card is due once it has rested REST_BASE^score days; "due today" = due before midnight.
  // A review asks the due cards, most overdue first, up to the lesson length chosen in the sheet.

  /** A card missed in a review comes back this many times, [REASK_GAP] questions later. */
  const val REVIEW_RETRIES = 1
  /** A card isn't due today until this many hours after it was last asked (missed at 23:30: not due again at 00:05). */
  const val REVIEW_MIN_GAP_HOURS = 8

  // ---- Stages mode ----

  const val STAGE_TARGET = 100
  const val STAGE_RIGHT = 5
  const val STAGE_WRONG = 15
}
