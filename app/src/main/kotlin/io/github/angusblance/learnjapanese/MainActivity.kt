package io.github.angusblance.learnjapanese

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import io.github.angusblance.learnjapanese.ui.theme.Garden
import io.github.angusblance.learnjapanese.ui.theme.LearnJapaneseTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // The app is always light ("Matcha Garden"), so keep dark status/nav bar icons.
    val bars = SystemBarStyle.light(Garden.Rice.toArgb(), Garden.Moss.toArgb())
    enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
    setContent { LearnJapaneseTheme { MainNavigation() } }
  }
}
