package io.github.angusblance.learnjapanese.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.angusblance.learnjapanese.app
import io.github.angusblance.learnjapanese.data.Scripts
import io.github.angusblance.learnjapanese.lesson.LessonOptions
import io.github.angusblance.learnjapanese.ui.kana.CharSection
import io.github.angusblance.learnjapanese.ui.kana.CharacterScreen
import io.github.angusblance.learnjapanese.ui.kana.KanaScreen
import io.github.angusblance.learnjapanese.ui.profile.ProfileScreen
import io.github.angusblance.learnjapanese.ui.theme.Garden
import io.github.angusblance.learnjapanese.ui.words.WordsScreen

enum class Tab(val glyph: String, val label: String) {
  KANA("あ", "Kana"), WORDS("言", "Words"), SPEAKING("話", "Speaking"), PROFILE("私", "Profile"),
}

@Composable
fun HomeScreen(onStartLesson: (List<String>, LessonOptions) -> Unit, onReadWords: (String) -> Unit = {}, onPractiseWords: (String) -> Unit = {}, onReviewWords: () -> Unit = {}, onOpenTheory: (String) -> Unit = {}, onPractiseChars: (CharSection, List<String>) -> Unit = { _, _ -> }) {
  var tab by rememberSaveable { mutableStateOf(Tab.KANA) }
  val app = LocalContext.current.app
  var section by rememberSaveable { mutableStateOf(CharSection.of(app.script)) }
  // The leftmost tab's section picker drives both the kana screen and the radicals/kanji screen;
  // choosing a kana section remembers it as the app's script so a restart lands back there.
  val onSectionChange: (CharSection) -> Unit = { s -> section = s; s.scriptId?.let { app.script = it } }
  Scaffold(
    containerColor = Garden.Rice,
    bottomBar = {
      NavigationBar(containerColor = Garden.Card, tonalElevation = 0.dp) {
        Tab.entries.forEach { t ->
          NavigationBarItem(
            selected = tab == t,
            onClick = { tab = t },
            icon = { Text(t.glyph, fontSize = 20.sp) },
            label = { Text(t.label, style = MaterialTheme.typography.labelMedium) },
            colors = NavigationBarItemDefaults.colors(
              selectedIconColor = Garden.Moss, selectedTextColor = Garden.Moss,
              indicatorColor = Garden.MatchaSoft,
              unselectedIconColor = Garden.MossMuted, unselectedTextColor = Garden.MossMuted,
            ),
          )
        }
      }
    },
  ) { padding ->
    Box(Modifier.padding(padding)) {
      when (tab) {
        Tab.KANA -> key(section) {
          val scriptId = section.scriptId
          if (scriptId != null) {
            KanaScreen(Scripts[scriptId], section, onSectionChange, onStartLesson = onStartLesson)
          } else {
            CharacterScreen(section, onSectionChange, onPractise = onPractiseChars)
          }
        }
        Tab.WORDS -> WordsScreen(onRead = onReadWords, onPractise = onPractiseWords, onReview = onReviewWords, onTheory = onOpenTheory)
        Tab.SPEAKING -> Placeholder("話す", "Speaking", "Listen and repeat, with pronunciation feedback.")
        Tab.PROFILE -> ProfileScreen(onRestored = { section = CharSection.of(app.script) }, onStartLesson = onStartLesson)
      }
    }
  }
}


@Composable
private fun Placeholder(glyph: String, title: String, line: String) {
  Column(
    Modifier.fillMaxSize().padding(32.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(glyph, style = MaterialTheme.typography.displayMedium, color = Garden.Matcha)
    Text(title, style = MaterialTheme.typography.headlineMedium)
    Text("$line\nComing soon.", style = MaterialTheme.typography.bodyLarge, color = Garden.MossMuted, textAlign = TextAlign.Center)
  }
}
