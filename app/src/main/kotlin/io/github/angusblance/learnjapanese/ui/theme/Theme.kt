package io.github.angusblance.learnjapanese.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.angusblance.learnjapanese.R

/** "Matcha Garden" palette — see agent-notes/README.md. */
object Garden {
  val Rice = Color(0xFFF6F4EC)
  val Matcha = Color(0xFF6E8B3D)
  val Moss = Color(0xFF2F3B24)
  val Sand = Color(0xFFDCD3BF)
  val Hojicha = Color(0xFF9A6B43)
  val Card = Color(0xFFFFFFFF)
  val Track = Color(0xFFE8E3D6)
  val MatchaSoft = Color(0xFFE7EEDC)
  val HojichaSoft = Color(0xFFF3E6D8)
  val MossMuted = Color(0xFF5E6656)
  val DarkMatcha = Color(0xFF4F6A2A)
  val DarkHojicha = Color(0xFF7A4F2C)
  /** What a score gained in a lesson (S-036). For bars only: too light to read as text. */
  val Gain = Color(0xFF4CC338)
  /** What a score lost in a lesson (S-036): bars and text. */
  val Loss = Color(0xFFC8372D)
}

val ZenKaku = FontFamily(
  Font(R.font.zen_kaku_gothic_new_regular, FontWeight.Normal),
  Font(R.font.zen_kaku_gothic_new_medium, FontWeight.Medium),
  Font(R.font.zen_kaku_gothic_new_bold, FontWeight.Bold),
)

private val colors = lightColorScheme(
  primary = Garden.Moss,
  onPrimary = Garden.Rice,
  secondary = Garden.Matcha,
  onSecondary = Color.White,
  secondaryContainer = Garden.MatchaSoft,
  onSecondaryContainer = Garden.Moss,
  tertiary = Garden.Hojicha,
  background = Garden.Rice,
  onBackground = Garden.Moss,
  surface = Garden.Rice,
  onSurface = Garden.Moss,
  surfaceContainerLow = Garden.Card,
  surfaceContainer = Garden.Card,
  surfaceContainerHigh = Garden.Card,
  surfaceVariant = Garden.Sand,
  onSurfaceVariant = Garden.MossMuted,
  outline = Garden.Sand,
)

private fun style(size: Int, weight: FontWeight = FontWeight.Normal, line: Int = (size * 1.4).toInt()) =
  TextStyle(fontFamily = ZenKaku, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private val typography = Typography(
  displayLarge = style(120, FontWeight.Bold, 140),
  displayMedium = style(64, FontWeight.Bold, 76),
  headlineLarge = style(30, FontWeight.Bold),
  headlineMedium = style(24, FontWeight.Bold),
  titleLarge = style(20, FontWeight.Bold),
  titleMedium = style(16, FontWeight.Bold),
  titleSmall = style(14, FontWeight.Bold),
  bodyLarge = style(16),
  bodyMedium = style(14),
  bodySmall = style(13),
  labelLarge = style(15, FontWeight.Bold),
  labelMedium = style(13, FontWeight.Medium),
  labelSmall = style(11, FontWeight.Medium),
)

@Composable
fun LearnJapaneseTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = colors, typography = typography) {
    // Text without an explicit colour or style should be moss + Zen Kaku, not black + system font.
    CompositionLocalProvider(
      LocalContentColor provides Garden.Moss,
      LocalTextStyle provides typography.bodyLarge,
      content = content,
    )
  }
}
