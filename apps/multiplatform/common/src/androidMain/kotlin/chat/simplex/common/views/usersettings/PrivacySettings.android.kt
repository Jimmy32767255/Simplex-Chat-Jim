package chat.simplex.common.views.usersettings

import SectionView
import SectionTextFooter
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import chat.simplex.common.model.ChatModel
import chat.simplex.common.platform.applyHideFromRecents
import chat.simplex.res.*
import dev.icerock.moko.resources.compose.painterResource
import dev.icerock.moko.resources.compose.stringResource

@Composable
actual fun PrivacyDeviceSection(
  showSettingsModal: (@Composable (ChatModel) -> Unit) -> (() -> Unit),
  setPerformLA: (Boolean) -> Unit,
) {
  Column {
    SectionView(stringResource(MR.strings.settings_section_title_device)) {
      ChatLockItem(showSettingsModal, setPerformLA)
      val context = LocalContext.current
      SettingsPreferenceItem(painterResource(MR.images.ic_visibility_off), stringResource(MR.strings.protect_app_screen), ChatModel.controller.appPrefs.privacyProtectScreen) { on ->
        if (on) {
          (context as? FragmentActivity)?.window?.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
          )
        } else {
          (context as? FragmentActivity)?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
      }
      SettingsPreferenceItem(painterResource(MR.images.ic_task), stringResource(MR.strings.hide_from_recents), ChatModel.controller.appPrefs.privacyHideFromRecents) { on ->
        (context as? FragmentActivity)?.let { applyHideFromRecents(it, on) }
      }
    }
    SectionTextFooter(stringResource(MR.strings.hide_from_recents_footer))
  }
}
