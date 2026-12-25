package chat.simplex.common.views.helpers

import chat.simplex.common.model.*
import chat.simplex.common.platform.*
import chat.simplex.common.views.database.deleteChatAsync
import chat.simplex.common.views.database.deleteChatDatabaseFilesAndState
import chat.simplex.common.views.localauth.reinitChatController
import chat.simplex.common.views.onboarding.OnboardingStage
import chat.simplex.res.*
import kotlinx.coroutines.delay

/** The action needs a running chat engine and a profile to destroy. */
fun canDestroyData(chatRunning: Boolean?, profileCreated: Boolean?): Boolean =
  chatRunning == true && profileCreated == true

fun destroyDataAvailable(m: ChatModel): Boolean =
  canDestroyData(m.chatRunning.value, m.localUserCreated.value)

/**
 * A destructive PanicKit response is only allowed for the trigger app the user connected to this
 * responder; any other app sending a TRIGGER intent is ignored.
 * Spec: spec/services/panic-responder.md#triggerCheck
 */
fun panicTriggerAllowed(callingPackage: String?, connectedPackage: String?): Boolean =
  !callingPackage.isNullOrEmpty() && callingPackage == connectedPackage

fun showDestroyAllDataAlert() {
  AlertManager.shared.showAlertDialog(
    title = generalGetString(MR.strings.destroy_all_data_question),
    text = generalGetString(MR.strings.destroy_all_data_desc),
    confirmText = generalGetString(MR.strings.destroy_all_data_confirm),
    onConfirm = { destroyAllData() },
    destructive = true,
  )
}

/**
 * Deletes the databases and all locally stored files through the core, then returns the app to
 * onboarding. Unlike the self-destruct passcode flow, nothing is carried over: the app passcode and
 * the self-destruct passcode are both removed, so the new profile and the new passcode are created
 * from scratch.
 */
fun destroyAllData() {
  withLongRunningApi { destroyAllDataSuspend() }
}

/**
 * PanicKit response: wipe the same data as the toolbar button without a confirmation, also when the
 * trigger started the process from scratch (wait for or start the chat controller first).
 * Spec: spec/services/panic-responder.md#destruction
 */
suspend fun destroyAllDataFromPanicSignal() {
  val m = chatModel
  while (m.ctrlInitInProgress.value) {
    delay(50)
  }
  if (m.controller.getChatCtrl() == -1L || m.chatDbStatus.value == null) {
    try {
      initChatController()
    } catch (e: Exception) {
      Log.e(TAG, "Unable to initialize chat controller for panic response: ${e.stackTraceToString()}")
    }
  }
  destroyAllDataSuspend()
}

private suspend fun destroyAllDataSuspend() {
  val m = chatModel
  try {
    while (m.ctrlInitInProgress.value) {
      delay(50)
    }
    if (m.chatRunning.value == true) {
      try {
        m.controller.apiStopChat()
      } catch (e: Exception) {
        Log.e(TAG, "Unable to stop chat before destroying data: ${e.stackTraceToString()}")
      }
      m.chatRunning.value = false
    }
    try {
      deleteChatAsync(m)
    } catch (e: Exception) {
      Log.e(TAG, "Unable to delete storage through the core, deleting local files: ${e.stackTraceToString()}")
      DatabaseUtils.ksDatabasePassword.remove()
      m.controller.appPrefs.storeDBPassphrase.set(true)
      deleteChatDatabaseFilesAndState()
    }
    DatabaseUtils.ksAppPassword.remove()
    DatabaseUtils.ksSelfDestructPassword.remove()
    m.controller.appPrefs.selfDestruct.set(false)
    m.controller.appPrefs.selfDestructDisplayName.set(null)
    m.controller.appPrefs.performLA.set(false)
    m.controller.appPrefs.chatStopped.set(false)
    m.currentUser.value = null
    m.localUserCreated.value = false
    m.users.clear()
    // set before the reinit: with no user, reinit keeps this stage instead of restoring the old one
    m.controller.appPrefs.onboardingStage.set(OnboardingStage.Step1_SimpleXInfo)
    ModalManager.closeAllModalsEverywhere()
    AlertManager.shared.hideAllAlerts()
    AlertManager.privacySensitive.hideAllAlerts()
    reinitChatController()
  } catch (e: Exception) {
    Log.e(TAG, "Unable to destroy data: ${e.stackTraceToString()}")
    AlertManager.shared.showAlertMsg(generalGetString(MR.strings.error_destroying_data), e.stackTraceToString())
  }
}
