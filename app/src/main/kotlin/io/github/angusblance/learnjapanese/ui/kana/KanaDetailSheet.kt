package io.github.angusblance.learnjapanese.ui.kana

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.angusblance.learnjapanese.R
import io.github.angusblance.learnjapanese.data.Kana
import io.github.angusblance.learnjapanese.data.KanaProgress
import io.github.angusblance.learnjapanese.data.Skill
import io.github.angusblance.learnjapanese.data.Speaker
import io.github.angusblance.learnjapanese.data.Stroke
import io.github.angusblance.learnjapanese.data.StrokeData
import io.github.angusblance.learnjapanese.ui.lesson.DrawingCanvas
import io.github.angusblance.learnjapanese.ui.lesson.DrawingState
import io.github.angusblance.learnjapanese.ui.lesson.GuideMode
import io.github.angusblance.learnjapanese.ui.PrimaryButton
import io.github.angusblance.learnjapanese.ui.ScoreBar
import io.github.angusblance.learnjapanese.ui.asPercent
import io.github.angusblance.learnjapanese.ui.theme.Garden

/** Per-character stats: the overall score and how it breaks down by skill. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KanaDetailSheet(
  kana: Kana,
  progress: KanaProgress,
  strokes: List<Stroke>?,
  speaker: Speaker,
  onDismiss: () -> Unit,
  onPractice: () -> Unit,
) {
  val canSpeak by speaker.available.collectAsStateWithLifecycle()
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = Garden.Rice,
  ) {
    Column(
      Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp).navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(kana.char, style = MaterialTheme.typography.displayMedium)
        if (strokes != null) {
          DrawingCanvas(
            state = remember { DrawingState() },
            reference = strokes,
            guide = GuideMode.GHOST,
            enabled = false,
            ghostColor = Garden.Moss.copy(alpha = 0.3f),
            modifier = Modifier.size(96.dp),
          )
        }
        Column(Modifier.weight(1f)) {
          Text(kana.romaji + kana.alts.joinToString("") { " / $it" }, style = MaterialTheme.typography.headlineMedium)
          Text("${progress.overallFor(kana).asPercent()} known", style = MaterialTheme.typography.bodyMedium, color = Garden.MossMuted)
        }
        if (canSpeak) {
          FilledTonalIconButton(
            onClick = { speaker.play(kana.char) },
            modifier = Modifier.size(52.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Garden.MatchaSoft, contentColor = Garden.Moss),
          ) { Icon(painterResource(R.drawable.ic_volume), contentDescription = "Play sound") }
        }
      }
      ScoreBar(progress.overallFor(kana), Modifier.fillMaxWidth(), height = 8.dp)
      kana.skills.forEach { skill ->
        val stat = progress.stat(skill)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(verticalAlignment = Alignment.Bottom) {
            Text(skill.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(
              if (stat.attempts == 0) "not tried" else "${stat.score.asPercent()} · ${stat.correct}/${stat.attempts} right",
              style = MaterialTheme.typography.bodySmall,
              color = Garden.MossMuted,
            )
          }
          Text(skill.description, style = MaterialTheme.typography.bodySmall, color = Garden.MossMuted)
          ScoreBar(stat.score, Modifier.fillMaxWidth(), height = 6.dp)
        }
      }
      PrimaryButton("Practice ${kana.char}", onPractice, Modifier.fillMaxWidth().padding(top = 4.dp))
      Text(StrokeData.CREDIT, style = MaterialTheme.typography.labelSmall, color = Garden.MossMuted)
      Text(io.github.angusblance.learnjapanese.data.VoiceChoice.CREDITS, style = MaterialTheme.typography.labelSmall, color = Garden.MossMuted)
    }
  }
}
