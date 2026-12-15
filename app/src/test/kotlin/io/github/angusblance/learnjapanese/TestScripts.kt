package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.data.KanaGroup
import io.github.angusblance.learnjapanese.data.KanaScript
import io.github.angusblance.learnjapanese.data.Scripts

/** Test shorthand. The app itself passes a [KanaScript] around instead of using a global. */
val Hiragana: KanaScript = Scripts.hiragana

val KanaScript.basic get() = items.filter { it.group == KanaGroup.BASIC }

fun KanaScript.row(row: io.github.angusblance.learnjapanese.data.KanaRow) = items.filter { it.row == row }
