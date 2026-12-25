package chat.simplex.common.ui.theme

import androidx.compose.material.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import chat.simplex.common.views.helpers.mixWith

// Spec: spec/services/theme.md#material-you
data class MaterialYouTonalPalette(
  val neutral1: Map<Int, Color>,
  val neutral2: Map<Int, Color>,
  val accent1: Map<Int, Color>,
  val accent2: Map<Int, Color>,
  val accent3: Map<Int, Color>,
)

data class MaterialYouColors(
  val colors: Colors,
  val appColors: AppColors,
)

// Tones exposed by Android's system_accent* / system_neutral* resources (API 31+).
internal val materialYouTones: List<Int> = listOf(0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000)

expect val materialYouSupported: Boolean

/** The wallpaper-derived scheme of the device, or null when Material You is unavailable. */
expect fun systemMaterialYouColors(dark: Boolean): MaterialYouColors?

/**
 * Builds the Material 3 role colors from the device's tonal palettes, using the same role mapping
 * as Material 3's dynamic scheme for Android 12 (API 31) so missing tones are derived by luminance.
 */
fun materialYouColors(palette: MaterialYouTonalPalette, dark: Boolean): MaterialYouColors {
  fun Map<Int, Color>.tone(tone: Int): Color =
    this[tone] ?: getValue(600).withTone(tone.toFloat())

  val accent1 = palette.accent1
  val accent2 = palette.accent2
  val accent3 = palette.accent3
  // API 31-33 neutral palettes have low chroma; Material 3 uses the neutral variant palette for
  // surfaces there, so use neutral2 for all surface roles as well.
  val neutral = palette.neutral2

  val primary = accent1.tone(if (dark) 80 else 40)
  val onPrimary = accent1.tone(if (dark) 20 else 100)
  val primaryContainer = accent1.tone(if (dark) 30 else 90)
  val onPrimaryContainer = accent1.tone(if (dark) 90 else 10)
  val secondary = accent2.tone(if (dark) 80 else 40)
  val onSecondary = accent2.tone(if (dark) 20 else 100)
  val secondaryContainer = accent2.tone(if (dark) 30 else 90)
  val tertiary = accent3.tone(if (dark) 80 else 40)
  val onBackground = neutral.tone(if (dark) 90 else 10)
  val surfaceVariant = neutral.tone(if (dark) 30 else 90)
  val onSurface = neutral.tone(if (dark) 90 else 10)
  val surface = neutral.tone(if (dark) 6 else 98)
  val surfaceContainer = neutral.tone(if (dark) 12 else 94)
  val background = surface
  val error = if (dark) Color(0xFFF2B8B5) else Color(0xFFB3261E)
  val onError = if (dark) Color(0xFF601410) else Color.White

  val colors = if (dark) {
    darkColors(
      primary = primary,
      primaryVariant = primary,
      secondary = secondary,
      secondaryVariant = surfaceVariant,
      background = background,
      surface = surface,
      error = error,
      onPrimary = onPrimary,
      onSecondary = onSecondary,
      onBackground = onBackground,
      onSurface = onSurface,
      onError = onError,
    )
  } else {
    lightColors(
      primary = primary,
      primaryVariant = primary,
      secondary = secondary,
      secondaryVariant = surfaceVariant,
      background = background,
      surface = surface,
      error = error,
      onPrimary = onPrimary,
      onSecondary = onSecondary,
      onBackground = onBackground,
      onSurface = onSurface,
      onError = onError,
    )
  }

  val appColors = AppColors(
    title = primary,
    primaryVariant2 = primaryContainer,
    sentMessage = primaryContainer,
    sentQuote = primaryContainer.mixWith(primary, 0.85f),
    receivedMessage = surfaceContainer,
    receivedQuote = surfaceContainer.mixWith(onBackground, 0.93f),
  )
  return MaterialYouColors(colors, appColors)
}

private fun Color.withTone(tone: Float): Color {
  val lab = convert(ColorSpaces.CieLab)
  return Color(tone, lab.component2(), lab.component3(), colorSpace = ColorSpaces.CieLab).convert(ColorSpaces.Srgb)
}
