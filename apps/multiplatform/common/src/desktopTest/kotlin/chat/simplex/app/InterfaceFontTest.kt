package chat.simplex.app

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import chat.simplex.common.model.AppFont
import chat.simplex.common.ui.theme.fontFamily
import chat.simplex.common.ui.theme.typographyFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

// use this command for testing:
// ./gradlew desktopTest
class InterfaceFontTest {
  @Test
  fun testDefaultIsTheBundledInter() {
    assertEquals(AppFont.INTER, AppFont.default)
  }

  // `Inter` is loaded from font files through skiko, which the desktop test JVM cannot initialise
  // (the same limitation that makes the layout tests need a display). The default is therefore
  // asserted as the enum value, and the mapping itself is covered for the system families below.
  @Test
  fun testInterIsTheDefaultOption() {
    assertEquals(AppFont.INTER, AppFont.default)
    assertEquals(AppFont.INTER, AppFont.entries.first())
  }

  @Test
  fun testSystemFamiliesMapToTheirComposeAliases() {
    assertEquals(FontFamily.SansSerif, AppFont.SANS_SERIF.fontFamily())
    assertEquals(FontFamily.Serif, AppFont.SERIF.fontFamily())
    assertEquals(FontFamily.Monospace, AppFont.MONOSPACE.fontFamily())
    assertEquals(FontFamily.Cursive, AppFont.CURSIVE.fontFamily())
  }

  @Test
  fun testTypographyKeepsSizesAndWeightsForEveryFont() {
    val weights = mapOf(
      "h1" to FontWeight.Bold,
      "h2" to FontWeight.Normal,
      "h3" to FontWeight.Normal,
      "h4" to FontWeight.Normal,
      "body1" to FontWeight.Normal,
      "body2" to FontWeight.Normal,
      "button" to FontWeight.Normal,
      "caption" to FontWeight.Normal,
    )
    val sizes = mapOf(
      "h1" to 33.5.sp,
      "h2" to 24.sp,
      "h3" to 18.5.sp,
      "h4" to 17.5.sp,
      "body1" to 16.sp,
      "body2" to 14.sp,
      "button" to 16.sp,
      "caption" to 18.sp,
    )
    // INTER is excluded: constructing its FontFamily needs the skiko native libraries, which the
    // desktop test JVM does not load. Every other family is a plain Compose alias.
    for (font in AppFont.entries.filter { it != AppFont.INTER }) {
      val t = typographyFor(font)
      val actual = mapOf(
        "h1" to t.h1,
        "h2" to t.h2,
        "h3" to t.h3,
        "h4" to t.h4,
        "body1" to t.body1,
        "body2" to t.body2,
        "button" to t.button,
        "caption" to t.caption,
      )
      for ((name, style) in actual) {
        assertEquals(font.fontFamily(), style.fontFamily, "$name family for $font")
        assertEquals(weights[name], style.fontWeight, "$name weight for $font")
        assertEquals(sizes[name], style.fontSize, "$name size for $font")
      }
    }
  }

  @Test
  fun testTypographyOnlyDiffersInTheFamily() {
    val sans = typographyFor(AppFont.SANS_SERIF)
    val serif = typographyFor(AppFont.SERIF)
    assertNotEquals(sans.body1.fontFamily, serif.body1.fontFamily)
    assertEquals(sans.body1.fontSize, serif.body1.fontSize)
    assertEquals(sans.body1.fontWeight, serif.body1.fontWeight)
    assertTrue(sans.h1.fontSize.value > sans.body1.fontSize.value)
  }

  // Labels are resolved through `generalGetString`, which needs the app resources; only the shape of
  // the option list is asserted here.
  @Test
  fun testTheOptionsAreDistinct() {
    assertEquals(5, AppFont.entries.size)
    assertEquals(AppFont.entries.size, AppFont.entries.toSet().size)
    for (font in AppFont.entries) assertTrue(font.name.isNotEmpty())
  }
}