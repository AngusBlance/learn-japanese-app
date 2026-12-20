package io.github.angusblance.learnjapanese.ui.kana

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.angusblance.learnjapanese.app
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.Speaker
import io.github.angusblance.learnjapanese.lesson.CharItem
import io.github.angusblance.learnjapanese.lesson.KanjiLesson
import io.github.angusblance.learnjapanese.ui.PrimaryButton
import io.github.angusblance.learnjapanese.ui.ScoreBar
import io.github.angusblance.learnjapanese.ui.asPercent
import io.github.angusblance.learnjapanese.ui.lesson.MuteButton
import io.github.angusblance.learnjapanese.ui.theme.Garden

/**
 * The radicals or kanji section of the leftmost tab (S-033): a grid of characters with their meaning
 * and % known, and one "Auto practice" button. Studied in isolation (shape ↔ reading ↔ meaning);
 * words and context are on the Words tab.
 */
@Composable
fun CharacterScreen(section: CharSection, onSectionChange: (CharSection) -> Unit, onPractise: (CharSection) -> Unit) {
  val app = LocalContext.current.app
  val items = if (section == CharSection.KANJI) CharItem.kanji else CharItem.radicals
  val progress by app.progress.progress.collectAsStateWithLifecycle()
  val muted by app.speaker.muted.collectAsStateWithLifecycle()
  val voice by app.speaker.voice.collectAsStateWithLifecycle()
  val known = items.map { KanjiLesson.known(progress[it.key] ?: KanaProgress(), it) }.average().toFloat()

  Column(Modifier.fillMaxSize()) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(section.englishName, style = MaterialTheme.typography.headlineLarge, maxLines = 1)
        SectionPicker(section, onSectionChange)
        Spacer(Modifier.weight(1f))
        Text("${known.asPercent()} known", style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted, maxLines = 1)
        if (voice == Speaker.Voice.READY) MuteButton(muted) { app.speaker.setMuted(!muted) }
      }
      Text(
        if (section == CharSection.KANJI) "See the kanji, know its meaning and reading. Words and context are on the Words tab."
        else "The building-block symbols kanji are made from. Learn their names first.",
        style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted,
      )
      PrimaryButton("Auto practice", { onPractise(section) }, Modifier.fillMaxWidth().heightIn(min = 52.dp))
    }

    Column(
      Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items.chunked(4).forEach { rowItems ->
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          rowItems.forEach { item ->
            Box(Modifier.weight(1f).fillMaxHeight()) {
              CharCell(item, progress[item.key] ?: KanaProgress()) { item.reading?.let { app.speaker.play(it) } }
            }
          }
          repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
        }
      }
      Text(
        "Learn Japanese ${app.versionName}",
        style = MaterialTheme.typography.labelSmall, color = Garden.MossMuted,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp), textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun CharCell(item: CharItem, progress: KanaProgress, onClick: () -> Unit) {
  val shape = RoundedCornerShape(14.dp)
  Column(
    Modifier.fillMaxWidth().fillMaxHeight().heightIn(min = 92.dp).clip(shape).background(Garden.Card)
      .clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Spacer(Modifier.weight(1f))
    Text(item.char, fontSize = 30.sp, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyLarge, lineHeight = 34.sp)
    item.reading?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = Garden.DarkMatcha, maxLines = 1) }
    Text(item.meaning, style = MaterialTheme.typography.labelSmall, color = Garden.MossMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.weight(1f))
    ScoreBar(KanjiLesson.known(progress, item), Modifier.fillMaxWidth().padding(top = 4.dp), height = 6.dp, track = Garden.Sand)
  }
}
