package io.github.angusblance.learnjapanese.ui.kana

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.angusblance.learnjapanese.data.ScriptId
import io.github.angusblance.learnjapanese.ui.theme.Garden

/**
 * A section of the leftmost ("Kana") tab (S-033): the two kana scripts, plus radicals and kanji,
 * studied in isolation. Picked by the one [SectionPicker] dropdown by the title.
 */
enum class CharSection(val nativeTitle: String, val englishName: String) {
  HIRAGANA("ひらがな", "Hiragana"),
  KATAKANA("カタカナ", "Katakana"),
  RADICALS("部首", "Radicals"),
  KANJI("漢字", "Kanji");

  /** The kana script this section shows, or null for radicals/kanji. */
  val scriptId: ScriptId? get() = when (this) {
    HIRAGANA -> ScriptId.HIRAGANA
    KATAKANA -> ScriptId.KATAKANA
    else -> null
  }

  val isKana: Boolean get() = scriptId != null

  companion object {
    fun of(id: ScriptId): CharSection = if (id == ScriptId.KATAKANA) KATAKANA else HIRAGANA
  }
}

/** The section dropdown by the tab title (S-033 extends S-023's script picker to four sections). */
@Composable
fun SectionPicker(section: CharSection, onChange: (CharSection) -> Unit) {
  var open by remember { mutableStateOf(false) }
  Box {
    Row(
      Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(Garden.Card)
        .clickable(onClickLabel = "Change section") { open = true }
        .padding(horizontal = 14.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(section.nativeTitle, style = MaterialTheme.typography.titleMedium, color = Garden.Matcha, maxLines = 1)
      Text("▾", style = MaterialTheme.typography.labelLarge, color = Garden.Moss)
    }
    DropdownMenu(open, onDismissRequest = { open = false }, containerColor = Garden.Rice) {
      CharSection.entries.forEach { s ->
        DropdownMenuItem(
          text = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(s.nativeTitle, style = MaterialTheme.typography.titleMedium, color = if (s == section) Garden.Matcha else Garden.Moss)
              Text(s.englishName, style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted)
              if (s == section) Text("✓", style = MaterialTheme.typography.labelLarge, color = Garden.Matcha)
            }
          },
          onClick = { open = false; if (s != section) onChange(s) },
        )
      }
    }
  }
}
