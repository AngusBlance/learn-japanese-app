package io.github.angusblance.learnjapanese.ui.words

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.angusblance.learnjapanese.R
import io.github.angusblance.learnjapanese.app
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.Phrase
import io.github.angusblance.learnjapanese.data.WordBook
import io.github.angusblance.learnjapanese.data.WordSection
import io.github.angusblance.learnjapanese.lesson.PhraseLesson
import io.github.angusblance.learnjapanese.lesson.Review
import io.github.angusblance.learnjapanese.ui.ReviewRow
import io.github.angusblance.learnjapanese.ui.rememberResumedNow
import androidx.compose.runtime.remember
import io.github.angusblance.learnjapanese.ui.PrimaryButton
import io.github.angusblance.learnjapanese.ui.ScoreBar
import io.github.angusblance.learnjapanese.ui.SecondaryButton
import io.github.angusblance.learnjapanese.ui.asPercent
import io.github.angusblance.learnjapanese.ui.theory.TheoryCard
import io.github.angusblance.learnjapanese.ui.theme.Garden

/** % known for a whole section: the average of its phrases. */
fun WordSection.known(progress: Map<String, KanaProgress>): Float =
  phrases.map { PhraseLesson.known(progress[it.key] ?: KanaProgress()) }.average().toFloat()

/** The Words tab (S-007): the book's sections, each with Read and Practise. */
@Composable
fun WordsScreen(onRead: (String) -> Unit, onPractise: (String) -> Unit, onReview: () -> Unit = {}, onTheory: (String) -> Unit = {}) {
  val app = LocalContext.current.app
  val progress by app.progress.progress.collectAsStateWithLifecycle()
  val now = rememberResumedNow()
  val available by app.speaker.available.collectAsStateWithLifecycle()
  val muted by app.speaker.muted.collectAsStateWithLifecycle()
  val phrases = WordBook.sections.flatMap { it.phrases }
  val started = phrases.any { progress[it.key]?.isNew == false }
  val due = remember(progress, now, available, muted) {
    Review.phraseCards(phrases, { progress[it] ?: KanaProgress() }, available && !muted, Review.endOfDay(now), now).size
  }
  Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Text("Words", style = MaterialTheme.typography.headlineLarge)
    // S-010: the phrases due today across every section; hidden until a phrase is started.
    if (started) ReviewRow(due, onReview)
    WordBook.sections.forEach { section ->
      val known = section.known(progress)
      Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Garden.Card).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("${section.number} · ${section.title}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
          Text("${known.asPercent()} known", style = MaterialTheme.typography.labelMedium, color = Garden.MossMuted)
        }
        Text("${section.phrases.size} phrases · ${section.intro}", style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted)
        ScoreBar(known, Modifier.fillMaxWidth(), height = 6.dp)
        Row(Modifier.height(IntrinsicSize.Min).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          SecondaryButton("Read", { onRead(section.id) }, Modifier.weight(1f).fillMaxHeight())
          PrimaryButton("Practise", { onPractise(section.id) }, Modifier.weight(1f).fillMaxHeight())
        }
      }
    }
    val canSpeak by app.speaker.available.collectAsStateWithLifecycle()
    val muted by app.speaker.muted.collectAsStateWithLifecycle()
    TheoryCard(progress, canSpeak && !muted, onTheory)
    Text("More sections come as you send pages from your book.", style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted)
  }
}

/** A section's Read page: every phrase (tap to hear it) with its % known, then the notes. */
@Composable
fun SectionReadScreen(sectionId: String, onClose: () -> Unit, onPractise: () -> Unit) {
  val app = LocalContext.current.app
  val section = WordBook.section(sectionId)
  val progress by app.progress.progress.collectAsStateWithLifecycle()
  val canSpeak by app.speaker.available.collectAsStateWithLifecycle()
  Column(Modifier.fillMaxSize().background(Garden.Rice).safeDrawingPadding().padding(horizontal = 20.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onClose) { Icon(painterResource(R.drawable.ic_close), "Close", tint = Garden.MossMuted) }
      Text("${section.number} · ${section.title}", style = MaterialTheme.typography.titleLarge)
    }
    Column(
      Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(section.intro, style = MaterialTheme.typography.bodyLarge, color = Garden.MossMuted)
      Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Garden.Card).padding(vertical = 8.dp),
      ) {
        section.phrases.forEach { ph ->
          PhraseRow(ph, PhraseLesson.known(progress[ph.key] ?: KanaProgress()), canSpeak) { app.speaker.play(ph.spoken) }
        }
      }
      section.notes.forEach { note ->
        Column(
          Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Garden.Card).padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(note.title, style = MaterialTheme.typography.titleMedium, color = Garden.DarkMatcha)
          Text(note.text, style = MaterialTheme.typography.bodyMedium)
        }
      }
      Spacer(Modifier.height(4.dp))
    }
    PrimaryButton("Practise these", onPractise, Modifier.fillMaxWidth().padding(vertical = 14.dp))
  }
}

@Composable
private fun PhraseRow(ph: Phrase, known: Float, canSpeak: Boolean, onSpeak: () -> Unit) {
  Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(ph.kana, style = MaterialTheme.typography.titleLarge)
      Text(ph.romaji, style = MaterialTheme.typography.bodyMedium, color = Garden.DarkMatcha)
      Text(ph.meaning, style = MaterialTheme.typography.bodyMedium)
      ph.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted) }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
        ScoreBar(known, Modifier.weight(1f), height = 5.dp)
        Text(known.asPercent(), style = MaterialTheme.typography.labelSmall, color = Garden.MossMuted)
      }
    }
    if (canSpeak) {
      IconButton(onClick = onSpeak, modifier = Modifier.size(48.dp)) {
        Icon(painterResource(R.drawable.ic_volume), "Hear ${ph.kana}", tint = Garden.Moss)
      }
    }
  }
}
