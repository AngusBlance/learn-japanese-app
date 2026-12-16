package io.github.angusblance.learnjapanese.lesson

import io.github.angusblance.learnjapanese.data.Kana

sealed interface Exercise {
  /** Multiple choice. [intro] shows the answer up front the first time a character appears. */
  data class Choice(val target: Kana, val options: List<Kana>, val mode: ChoiceMode, val intro: Boolean = false) : Exercise

  /** Match romaji (left column) to kana (right column). */
  data class Pairs(val kana: List<Kana>, val rightOrder: List<Kana>) : Exercise

  /** Type the romaji for each character in turn. One char, a word (with [meaning]) or a long run. */
  data class TypeSequence(val chars: List<Kana>, val meaning: String? = null) : Exercise

  /** Draw the character on a grid, with or without the faint ghost guide. */
  data class Draw(val target: Kana, val ghost: Boolean) : Exercise

  /** A reading run (S-026): one continuous stream of kana to type, made as you go, for [length]. */
  data class Run(val length: RunLength) : Exercise
}

enum class ChoiceMode { KANA_TO_ROMAJI, ROMAJI_TO_KANA, SOUND_TO_KANA }
