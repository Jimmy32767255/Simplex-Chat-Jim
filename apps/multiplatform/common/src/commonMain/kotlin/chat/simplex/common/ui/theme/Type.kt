package chat.simplex.common.ui.theme

import androidx.compose.material.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.sp
import chat.simplex.common.model.AppFont
import chat.simplex.common.model.ChatController.appPrefs

// Family the interface is rendered in. `INTER` is the bundled face, the rest are Compose's generic
// system families; both keep every weight and size below untouched, only the family changes.
// Spec: spec/services/theme.md#typography
fun AppFont.fontFamily(): FontFamily = when (this) {
  AppFont.INTER -> Inter
  AppFont.SANS_SERIF -> FontFamily.SansSerif
  AppFont.SERIF -> FontFamily.Serif
  AppFont.MONOSPACE -> FontFamily.Monospace
  AppFont.CURSIVE -> FontFamily.Cursive
}

// Spec: spec/services/theme.md#typography
fun typographyFor(font: AppFont): Typography {
  val family = font.fontFamily()
  return Typography(
    h1 = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Bold,
      fontSize = 33.5.sp,
    ),
    h2 = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Normal,
      fontSize = 24.sp
    ),
    h3 = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Normal,
      fontSize = 18.5.sp
    ),
    h4 = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Normal,
      fontSize = 17.5.sp
    ),
    body1 = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Normal,
      fontSize = 16.sp
    ),
    body2 = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Normal,
      fontSize = 14.sp
    ),
    button = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Normal,
      fontSize = 16.sp,
    ),
    caption = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Normal,
      fontSize = 18.sp
    )
  )
}

// The typography of the active interface font. Reading the preference state is what makes a change in
// the settings take effect immediately, without restarting the app.
@Composable
fun appTypography(): Typography {
  val font = remember { appPrefs.interfaceFont.state }.value
  return remember(font) { typographyFor(font) }
}
