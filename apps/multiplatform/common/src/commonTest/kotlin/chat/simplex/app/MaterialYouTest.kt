package chat.simplex.app

import androidx.compose.ui.graphics.Color
import chat.simplex.common.ui.theme.MaterialYouTonalPalette
import chat.simplex.common.ui.theme.materialYouColors
import chat.simplex.common.ui.theme.materialYouTones
import kotlin.test.*

class MaterialYouTest {
  private fun palette(base: Float): MaterialYouTonalPalette {
    fun map(offset: Float) = ((0..100).toList() + materialYouTones).associateWith { tone ->
      val v = (base + offset + tone / 2000f).coerceIn(0f, 1f)
      Color(v, v, v)
    }
    return MaterialYouTonalPalette(map(0f), map(0.02f), map(0.04f), map(0.06f), map(0.08f))
  }

  @Test
  fun lightAndDarkPickTheirRoles() {
    val p = palette(0.2f)
    val light = materialYouColors(p, dark = false)
    val dark = materialYouColors(p, dark = true)
    assertEquals(p.accent1.getValue(40), light.colors.primary)
    assertEquals(p.accent1.getValue(80), dark.colors.primary)
    assertEquals(p.accent1.getValue(90), light.appColors.sentMessage)
    assertEquals(p.accent1.getValue(30), dark.appColors.sentMessage)
    assertTrue(light.colors.isLight)
    assertFalse(dark.colors.isLight)
  }

  @Test
  fun surfacesComeFromTheNeutralVariantPalette() {
    val p = palette(0.2f)
    val light = materialYouColors(p, dark = false)
    assertEquals(p.neutral2.getValue(98), light.colors.background)
    assertEquals(p.neutral2.getValue(6), materialYouColors(p, dark = true).colors.background)
  }

  @Test
  fun quotesAreDerivedFromTheBubblesButStayDistinct() {
    val p = palette(0.2f)
    val light = materialYouColors(p, dark = false)
    assertNotEquals(light.appColors.sentMessage, light.appColors.sentQuote)
    assertNotEquals(light.appColors.receivedMessage, light.appColors.receivedQuote)
    val dark = materialYouColors(p, dark = true)
    assertNotEquals(dark.appColors.sentMessage, dark.appColors.sentQuote)
    assertNotEquals(dark.appColors.receivedMessage, dark.appColors.receivedQuote)
  }
}
