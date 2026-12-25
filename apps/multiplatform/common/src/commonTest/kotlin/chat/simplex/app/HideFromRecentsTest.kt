package chat.simplex.app

import chat.simplex.common.model.AppSettings
import kotlin.test.*

class HideFromRecentsTest {
  @Test
  fun offByDefault() {
    assertFalse(AppSettings.defaults.privacyHideFromRecents ?: false)
  }

  @Test
  fun exportedOnlyWhenChanged() {
    assertEquals(true, AppSettings.defaults.copy(privacyHideFromRecents = true).prepareForExport().privacyHideFromRecents)
    assertNull(AppSettings.defaults.copy(privacyHideFromRecents = false).prepareForExport().privacyHideFromRecents)
  }
}
