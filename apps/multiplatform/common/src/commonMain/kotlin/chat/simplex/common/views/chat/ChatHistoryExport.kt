package chat.simplex.common.views.chat

import chat.simplex.common.model.*
import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.platform.chatModel
import chat.simplex.common.platform.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.coroutineScope

private const val TAG = "ChatHistoryExport"

/** How many messages one page of the export loader asks the core for; the same size the chat view preloads. */
private const val EXPORT_PAGE_SIZE = ChatPagination.PRELOAD_COUNT

/**
 * Loads the whole history of one chat through the same `apiGetChat` pagination the chat view uses and
 * returns it oldest first. A chat that is short or not open at all is read page by page with
 * [ChatPagination.Before]; the first request is `Initial`, which is what the core expects without a
 * known item id.
 *
 * A missing chat (deleted meanwhile) returns an empty list instead of throwing: an export of several
 * chats should still produce the files of the chats that remain.
 */
internal suspend fun loadFullChatHistory(target: ChatExportTarget): List<ChatItem> = coroutineScope {
  val chatInfo = target.chatInfo
  val rh = target.remoteHostId
  val scope = chatInfo.groupChatScope()
  val pages = mutableListOf<ChatItem>()
  try {
    var page = chatModel.controller.apiGetChat(
      rh, chatInfo.chatType, chatInfo.apiId, scope, null, ChatPagination.Initial(EXPORT_PAGE_SIZE), ""
    ) ?: return@coroutineScope emptyList()
    pages += page.first.chatItems
    var guard = 0
    while (page.first.chatItems.isNotEmpty() && guard++ < 10_000) {
      ensureActive()
      val oldest = page.first.chatItems.first()
      page = chatModel.controller.apiGetChat(
        rh, chatInfo.chatType, chatInfo.apiId, scope, null, ChatPagination.Before(oldest.id, EXPORT_PAGE_SIZE), ""
      ) ?: break
      // `Before` returns the messages that precede the given id; an empty page means the history start.
      if (page.first.chatItems.isEmpty()) break
      pages += page.first.chatItems
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Throwable) {
    Log.e(TAG, "loadFullChatHistory failed for ${chatInfo.chatViewName}: ${e.stackTraceToString()}")
    return@coroutineScope emptyList()
  }
  // Loading arrives in pages newest first within each page, so rebuild oldest first and drop the
  // duplicates a page boundary can repeat.
  pages.reversed().distinctBy { it.id }
}

/**
 * Builds the per-chat export texts for the selection. Each chat is loaded in turn; one failing chat
 * does not stop the rest. Returns `(file name, text)` pairs in the order of [targets].
 */
internal suspend fun buildChatExportFiles(
  targets: List<ChatExportTarget>,
  filter: ChatExportFilter,
  ownName: String?,
  onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
): List<Pair<String, String>> {
  val names = uniqueExportFileNames(targets.map { it.chatInfo })
  val out = mutableListOf<Pair<String, String>>()
  for ((index, target) in targets.withIndex()) {
    val items = loadFullChatHistory(target)
    val text = chatExportText(
      target.chatInfo, items, ownName, filter,
      timeText = exportTimeText(),
    )
    out += names[index] to text
    onProgress(index + 1, targets.size)
  }
  return out
}
