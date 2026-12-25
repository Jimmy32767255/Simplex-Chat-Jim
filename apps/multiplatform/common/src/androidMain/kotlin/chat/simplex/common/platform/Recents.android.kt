package chat.simplex.common.platform

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.os.Build

/**
 * Applies the "Don't show in task switcher" privacy setting to this activity's task: the task is
 * removed from the Recents list, and on Android 13+ its Recents screenshot is disabled as well.
 * Spec: spec/client/privacy.md#hide-from-recents
 */
fun applyHideFromRecents(activity: Activity, hide: Boolean) {
  val activityManager = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
  val task = activityManager.appTasks.firstOrNull { it.taskInfo.taskId == activity.taskId }
  task?.setExcludeFromRecents(hide)
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    activity.setRecentsScreenshotEnabled(!hide)
  }
}
