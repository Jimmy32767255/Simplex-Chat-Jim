package chat.simplex.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import chat.simplex.common.platform.Log
import chat.simplex.common.views.helpers.destroyAllDataFromPanicSignal
import chat.simplex.common.views.helpers.panicTriggerAllowed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * PanicKit (Ripple) responder. CONNECT/DISCONNECT remember the trigger app the user connected, and
 * TRIGGER from that connected app wipes all local data immediately without a confirmation, using
 * the same destruction path as the home toolbar button.
 * Spec: spec/services/panic-responder.md
 */
class PanicResponderActivity : Activity() {
  companion object {
    const val ACTION_CONNECT = "info.guardianproject.panic.action.CONNECT"
    const val ACTION_DISCONNECT = "info.guardianproject.panic.action.DISCONNECT"
    const val ACTION_TRIGGER = "info.guardianproject.panic.action.TRIGGER"
    private const val PREFS = "panic_responder"
    private const val KEY_TRIGGER_PACKAGE = "trigger_package"
    private const val TAG = "PanicResponder"
  }

  private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (savedInstanceState != null) {
      finish()
      return
    }
    when (intent?.action) {
      ACTION_CONNECT -> handleConnect()
      ACTION_DISCONNECT -> handleDisconnect()
      ACTION_TRIGGER -> handleTrigger()
      else -> finish()
    }
  }

  private fun handleConnect() {
    val callingPackage = callingActivity?.packageName
    if (callingPackage.isNullOrEmpty()) {
      Log.w(TAG, "Ignoring CONNECT without a calling trigger package")
      finish()
      return
    }
    val previous = connectedTriggerPackage()
    if (previous != callingPackage) {
      sendToTrigger(previous, ACTION_DISCONNECT)
      prefs.edit().putString(KEY_TRIGGER_PACKAGE, callingPackage).apply()
      sendToTrigger(callingPackage, ACTION_CONNECT)
    }
    setResult(RESULT_OK)
    finish()
  }

  private fun handleDisconnect() {
    val callingPackage = callingActivity?.packageName
    if (!callingPackage.isNullOrEmpty() && callingPackage == connectedTriggerPackage()) {
      prefs.edit().remove(KEY_TRIGGER_PACKAGE).apply()
    }
    setResult(RESULT_OK)
    finish()
  }

  private fun handleTrigger() {
    val callingPackage = callingActivity?.packageName
    val connected = connectedTriggerPackage()
    if (!panicTriggerAllowed(callingPackage, connected)) {
      Log.w(TAG, "Ignoring TRIGGER from ${callingPackage ?: "unknown"}; connected trigger is ${connected ?: "none"}")
      finish()
      return
    }
    Log.i(TAG, "Received TRIGGER from connected app $callingPackage, destroying all data")
    setResult(RESULT_OK)
    CoroutineScope(Dispatchers.Default).launch {
      try {
        destroyAllDataFromPanicSignal()
      } catch (e: Exception) {
        Log.e(TAG, "Panic response failed: ${e.stackTraceToString()}")
      } finally {
        runOnUiThread { finish() }
      }
    }
  }

  private fun connectedTriggerPackage(): String? = prefs.getString(KEY_TRIGGER_PACKAGE, null)

  private fun sendToTrigger(packageName: String?, action: String) {
    if (packageName.isNullOrEmpty()) return
    val intent = Intent(action).setPackage(packageName)
    if (packageManager.queryIntentActivities(intent, 0).isNotEmpty()) {
      try {
        startActivityForResult(intent, 0)
      } catch (e: Exception) {
        Log.w(TAG, "Unable to send $action to $packageName: ${e.stackTraceToString()}")
      }
    }
  }
}
