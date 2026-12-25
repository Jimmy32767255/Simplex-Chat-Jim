package chat.simplex.common.ui.theme

import android.os.Build
import androidx.compose.ui.graphics.Color
import chat.simplex.common.platform.Log
import chat.simplex.common.platform.TAG
import chat.simplex.common.platform.androidAppContext

actual val materialYouSupported: Boolean
  get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

actual fun systemMaterialYouColors(dark: Boolean): MaterialYouColors? {
  if (!materialYouSupported) return null
  return try {
    val resources = androidAppContext.resources
    val theme = androidAppContext.theme
    fun palette(ids: IntArray): Map<Int, Color> =
      materialYouTones.zip(ids.toList()).associate { (tone, colorRes) ->
        tone to Color(resources.getColor(colorRes, theme))
      }
    val palette = MaterialYouTonalPalette(
      neutral1 = palette(intArrayOf(
        android.R.color.system_neutral1_0, android.R.color.system_neutral1_10,
        android.R.color.system_neutral1_50, android.R.color.system_neutral1_100,
        android.R.color.system_neutral1_200, android.R.color.system_neutral1_300,
        android.R.color.system_neutral1_400, android.R.color.system_neutral1_500,
        android.R.color.system_neutral1_600, android.R.color.system_neutral1_700,
        android.R.color.system_neutral1_800, android.R.color.system_neutral1_900,
        android.R.color.system_neutral1_1000,
      )),
      neutral2 = palette(intArrayOf(
        android.R.color.system_neutral2_0, android.R.color.system_neutral2_10,
        android.R.color.system_neutral2_50, android.R.color.system_neutral2_100,
        android.R.color.system_neutral2_200, android.R.color.system_neutral2_300,
        android.R.color.system_neutral2_400, android.R.color.system_neutral2_500,
        android.R.color.system_neutral2_600, android.R.color.system_neutral2_700,
        android.R.color.system_neutral2_800, android.R.color.system_neutral2_900,
        android.R.color.system_neutral2_1000,
      )),
      accent1 = palette(intArrayOf(
        android.R.color.system_accent1_0, android.R.color.system_accent1_10,
        android.R.color.system_accent1_50, android.R.color.system_accent1_100,
        android.R.color.system_accent1_200, android.R.color.system_accent1_300,
        android.R.color.system_accent1_400, android.R.color.system_accent1_500,
        android.R.color.system_accent1_600, android.R.color.system_accent1_700,
        android.R.color.system_accent1_800, android.R.color.system_accent1_900,
        android.R.color.system_accent1_1000,
      )),
      accent2 = palette(intArrayOf(
        android.R.color.system_accent2_0, android.R.color.system_accent2_10,
        android.R.color.system_accent2_50, android.R.color.system_accent2_100,
        android.R.color.system_accent2_200, android.R.color.system_accent2_300,
        android.R.color.system_accent2_400, android.R.color.system_accent2_500,
        android.R.color.system_accent2_600, android.R.color.system_accent2_700,
        android.R.color.system_accent2_800, android.R.color.system_accent2_900,
        android.R.color.system_accent2_1000,
      )),
      accent3 = palette(intArrayOf(
        android.R.color.system_accent3_0, android.R.color.system_accent3_10,
        android.R.color.system_accent3_50, android.R.color.system_accent3_100,
        android.R.color.system_accent3_200, android.R.color.system_accent3_300,
        android.R.color.system_accent3_400, android.R.color.system_accent3_500,
        android.R.color.system_accent3_600, android.R.color.system_accent3_700,
        android.R.color.system_accent3_800, android.R.color.system_accent3_900,
        android.R.color.system_accent3_1000,
      )),
    )
    materialYouColors(palette, dark)
  } catch (e: Exception) {
    Log.e(TAG, "Unable to read Material You colors: ${e.stackTraceToString()}")
    null
  }
}
