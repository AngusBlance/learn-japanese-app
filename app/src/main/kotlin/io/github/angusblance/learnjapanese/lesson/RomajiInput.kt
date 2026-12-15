package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.data.Kana

/** Result of checking what's been typed so far against one kana. */
enum class TypedResult { CORRECT, WRONG, INCOMPLETE }

object RomajiInput {
  /**
   * Answers are checked as you type, with no submit button: an exact match is correct, a prefix of
   * any accepted spelling keeps waiting ("s" for "shi"), anything else is wrong.
   */
  fun check(typed: String, kana: Kana): TypedResult {
    val t = typed.trim().lowercase()
    if (t.isEmpty()) return TypedResult.INCOMPLETE
    if (kana.accepted.any { it == t }) return TypedResult.CORRECT
    if (kana.accepted.any { it.startsWith(t) }) return TypedResult.INCOMPLETE
    return TypedResult.WRONG
  }
}
