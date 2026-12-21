package chat.simplex.common.model

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Chat history export: the same text the multi-select copy produces, written to one TXT file per
 * chat. The text is built by the copy formatters (`ciCopyBody`, `ciQuoteLine`, `ciSenderName`), so an
 * exported message never disagrees with a copied one; this file only adds the per-chat header, the
 * selection filters and the file naming.
 *
 * Spec: spec/services/chat-export.md
 */

/** Which messages an export keeps. Every flag is independent; a message is kept when it matches all. */
data class ChatExportFilter(
  /** Plain messages with text: text, links, files with a caption, media with a caption. */
  val textMessages: Boolean = true,
  /** Media without a caption, exported with the same `[image]` / `[video]` / `[voice message]` placeholders as copy. */
  val mediaMessages: Boolean = true,
  /** Centred event rows: member connected, profile updated, group feature changes, calls, invitations. */
  val events: Boolean = true,
  /** `null` keeps both directions, `true` only messages the user sent, `false` only received ones. */
  val sentOnly: Boolean? = null,
  /** Inclusive lower bound on the send time (`meta.itemTs`), `null` means no bound. */
  val fromDate: LocalDate? = null,
  /** Inclusive upper bound on the send time (`meta.itemTs`), `null` means no bound. */
  val untilDate: LocalDate? = null,
) {
  /** Whether the filter would keep every message, so the caller can note "no filtering". */
  val keepsEverything: Boolean
    get() = textMessages && mediaMessages && events && sentOnly == null && fromDate == null && untilDate == null
}

/** One selected chat together with the chat info the exporter needs after switching away from it. */
data class ChatExportTarget(
  val chatInfo: ChatInfo,
  val remoteHostId: Long?,
)

/**
 * Whether a message is a plain text message as opposed to a media placeholder or an event row.
 * The kind is decided by the content, so an event with text still counts as an event.
 */
internal fun ChatItem.exportKind(): ChatExportKind = when {
  content.isEventItem -> ChatExportKind.EVENT
  // attachments (image, video, voice, file) without a caption are the "media" kind; with a caption
  // they carry the user's own text and belong with the text messages
  content.msgContent?.let { it is MsgContent.MCImage || it is MsgContent.MCVideo || it is MsgContent.MCVoice || it is MsgContent.MCFile } == true -> {
    if (content.text(isChannel = false).isEmpty()) ChatExportKind.MEDIA else ChatExportKind.TEXT
  }
  content.msgContent != null -> ChatExportKind.TEXT
  else -> if (content.text(isChannel = false).isNotEmpty()) ChatExportKind.TEXT else ChatExportKind.MEDIA
}

enum class ChatExportKind { TEXT, MEDIA, EVENT }

/**
 * Whether [ci] passes the filter. Deleted items are dropped: the copy skips them as well, and an
 * export must not contain tombstones the chat no longer shows. The date bounds are inclusive and
 * apply to the send time, the same value the copy header carries.
 */
internal fun chatExportKeeps(ci: ChatItem, filter: ChatExportFilter, zone: TimeZone = TimeZone.currentSystemDefault()): Boolean {
  if (!canCopyChatItem(ci)) return false
  val kind = ci.exportKind()
  val kindAllowed = when (kind) {
    ChatExportKind.TEXT -> filter.textMessages
    ChatExportKind.MEDIA -> filter.mediaMessages
    ChatExportKind.EVENT -> filter.events
  }
  if (!kindAllowed) return false
  val sent = ci.chatDir.sent
  if (filter.sentOnly != null && filter.sentOnly != sent) return false
  if (filter.fromDate != null || filter.untilDate != null) {
    val date = ci.meta.itemTs.toLocalDateTime(zone).date
    val exportDate = LocalDate.of(date.year, date.monthNumber, date.dayOfMonth)
    if (filter.fromDate != null && exportDate < filter.fromDate) return false
    if (filter.untilDate != null && exportDate > filter.untilDate) return false
  }
  return true
}

/**
 * The messages an export writes for one chat, in conversation order (oldest first) — the same
 * order the multi-select copy produces. `chatItems` must already be in that order.
 */
internal fun chatItemsToExport(
  chatItems: List<ChatItem>,
  filter: ChatExportFilter,
  zone: TimeZone = TimeZone.currentSystemDefault(),
): List<ChatItem> = chatItems.filter { chatExportKeeps(it, filter, zone) }

/**
 * The text of one exported chat: a header with what the file is and which chat it belongs to, the
 * group welcome message when there is one, then the messages rendered exactly as copy renders them.
 *
 * The format follows the sample the user provided:
 * ```
 * SimpleX Chat
 * Fork: Jim
 * Ver: 7.1.4(397)
 * User: Jimmy
 * Group: JimBDHub 交流群
 * Introduction: <description or (None)>
 * E2EE: Quantum resistant
 *
 * ---Welcome-Msg---
 *
 * <welcome message or (None)>
 *
 * ---Chat-Log-Export---
 *
 * <sender, time>\n<body>
 * ```
 */
internal fun chatExportText(
  chatInfo: ChatInfo,
  items: List<ChatItem>,
  ownName: String?,
  filter: ChatExportFilter,
  timeText: (Instant) -> String,
  version: String = exportAppVersion(),
  forkName: String = exportForkName(),
  e2ee: String = exportE2EE(chatInfo),
  zone: TimeZone = TimeZone.currentSystemDefault(),
): String {
  val kept = chatItemsToExport(items, filter, zone)
  val header = chatExportHeader(chatInfo, ownName, version, forkName, e2ee)
  val welcome = chatExportWelcome(chatInfo)
  val body = chatItemsToText(kept, chatInfo, ownName, timeText)
  return buildString {
    append(header)
    append("\n\n---Welcome-Msg---\n\n")
    append(welcome)
    append("\n\n---Chat-Log-Export---\n")
    if (body.isNotEmpty()) {
      append('\n')
      append(body)
      append('\n')
    }
  }
}

/** The per-chat metadata block at the top of an exported file. */
internal fun chatExportHeader(
  chatInfo: ChatInfo,
  ownName: String?,
  version: String = exportAppVersion(),
  forkName: String = exportForkName(),
  e2ee: String = exportE2EE(chatInfo),
): String = buildString {
  append("SimpleX Chat\n")
  append("Fork: ").append(forkName).append('\n')
  append("Ver: ").append(version).append('\n')
  append("User: ").append(ownName ?: "(None)").append('\n')
  append(chatKindLabel(chatInfo)).append(": ").append(chatName(chatInfo)).append('\n')
  append("Introduction: ").append(chatIntro(chatInfo) ?: "(None)").append('\n')
  append("E2EE: ").append(e2ee)
}

/**
 * The group welcome message is the group description (that is the field the group info page edits);
 * direct chats and notes have no welcome message.
 */
internal fun chatExportWelcome(chatInfo: ChatInfo): String {
  val welcome = (chatInfo as? ChatInfo.Group)?.groupInfo?.groupProfile?.description
  return if (welcome.isNullOrBlank()) "(None)" else welcome
}

internal fun chatIntro(chatInfo: ChatInfo): String? = when (chatInfo) {
  is ChatInfo.Direct -> chatInfo.contact.profile.description?.ifBlank { null }
  is ChatInfo.Group -> chatInfo.groupInfo.groupProfile.description?.ifBlank { null }
  is ChatInfo.Local -> null
  else -> null
}

/**
 * The chat name alone (local alias first) — not `chatViewName`, which appends " / full name" for the
 * chat list and would put a slash into a file name.
 */
internal fun chatName(chatInfo: ChatInfo): String = chatInfo.localAlias.ifEmpty { chatInfo.displayName }

/** `Group`, `Contact` or `Note` — the label the sample file uses before the chat name. */
internal fun chatKindLabel(chatInfo: ChatInfo): String = when (chatInfo) {
  is ChatInfo.Group -> "Group"
  is ChatInfo.Direct -> "Contact"
  else -> "Note"
}

/**
 * The E2EE claim the sample file carries: Simplex connections are quantum resistant since v5.6.
 * The value is a constant of the protocol, not a translated UI label, so the export stays stable.
 */
internal fun exportE2EE(chatInfo: ChatInfo): String = "Quantum resistant"

internal fun exportForkName(): String = "Jim"

/**
 * `7.1.10(409)` on Android and `7.1.10(181)` on desktop, mirroring the app version the user runs.
 */
internal fun exportAppVersion(): String {
  val (name, code) = chat.simplex.common.platform.appVersionInfo
  return if (code == null) name else "$name($code)"
}

/**
 * The file name of an exported chat: the chat name alone, as chosen for this feature. Path
 * separators and characters Windows rejects are replaced, and blank names fall back to `chat`.
 */
internal fun chatExportFileName(chatInfo: ChatInfo): String {
  val raw = chatName(chatInfo)
  val cleaned = raw.map { c ->
    when {
      c == '/' || c == '\\' || c == ':' || c == '*' || c == '?' || c == '"' || c == '<' || c == '>' || c == '|' -> '_'
      c.code < 32 -> '_'
      else -> c
    }
  }.joinToString("").trim().trimEnd('.')
  return (cleaned.ifBlank { "chat" }) + ".txt"
}

/**
 * Two chats can share a name; the second one gets `name (2).txt`. The first name is kept as is, so a
 * single exported chat always has the plain name.
 */
internal fun uniqueExportFileNames(chatInfos: List<ChatInfo>): List<String> {
  val used = mutableMapOf<String, Int>()
  return chatInfos.map { info ->
    val base = chatExportFileName(info).removeSuffix(".txt")
    val n = (used[base] ?: 0) + 1
    used[base] = n
    if (n == 1) "$base.txt" else "$base ($n).txt"
  }
}

/** Dates the export page offers: the send time follows the same 12/24-hour preference as the copy header. */
internal fun exportTimeText(): (Instant) -> String = { preferredAbsoluteTimestampText(it) }

/** The date input text used by the export page; `null` renders as an empty field. */
internal fun exportDateText(date: LocalDate?): String =
  date?.format(DateTimeFormatter.ofPattern("yyyy/MM/dd")) ?: ""

/**
 * Parses a date typed into the export page. Accepts `yyyy/MM/dd` and `yyyy-MM-dd`; a blank string
 * clears the bound. Returns `null` both for "no bound" and for an unparsable value — the caller
 * distinguishes the two by testing `isBlank` first.
 */
internal fun parseExportDate(text: String): LocalDate? {
  val t = text.trim().replace('-', '/')
  if (t.isEmpty()) return null
  return runCatching { LocalDate.parse(t, DateTimeFormatter.ofPattern("yyyy/MM/dd")) }.getOrNull()
}
