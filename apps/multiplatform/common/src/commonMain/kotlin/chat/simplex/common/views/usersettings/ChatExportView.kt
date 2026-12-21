package chat.simplex.common.views.usersettings

import SectionBottomSpacer
import SectionDividerSpaced
import SectionItemView
import SectionTextFooter
import SectionView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chat.simplex.common.model.*
import chat.simplex.common.platform.*
import chat.simplex.common.ui.theme.*
import chat.simplex.common.views.chat.buildChatExportFiles
import chat.simplex.common.views.helpers.*
import TextIconSpaced
import chat.simplex.res.*
import dev.icerock.moko.resources.compose.painterResource
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * The chat history export page, opened from the settings. It picks the chats to export, the messages
 * to keep (kind, direction, date range) and writes one TXT file per chat into a folder the user
 * chooses. The text of every message is the same the multi-select copy produces, so an export and a
 * copy never disagree.
 *
 * Spec: spec/services/chat-export.md
 */
@Composable
fun ChatExportView(close: () -> Unit) {
  val chatModel = chatModel
  val scope = rememberCoroutineScope()
  // read the snapshot list directly so a chat that appears or disappears while the page is open is
  // reflected; `remember` would freeze the list at first composition
  val chats = chatModel.chatsContext.chats.value.filter { !it.chatInfo.chatDeleted }
  val selected = remember { mutableStateMapOf<String, ChatExportTarget>() }
  var exportText by remember { mutableStateOf(true) }
  var exportMedia by remember { mutableStateOf(true) }
  var exportEvents by remember { mutableStateOf(true) }
  var direction by remember { mutableStateOf<Boolean?>(null) }
  var fromText by remember { mutableStateOf("") }
  var untilText by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf<Pair<Int, Int>?>(null) }

  val filter = ChatExportFilter(
    textMessages = exportText,
    mediaMessages = exportMedia,
    events = exportEvents,
    sentOnly = direction,
    fromDate = parseExportDate(fromText),
    untilDate = parseExportDate(untilText),
  )
  val invalidDate = (fromText.isNotBlank() && filter.fromDate == null) ||
    (untilText.isNotBlank() && filter.untilDate == null)
  val dateRangeInvalid = filter.fromDate != null && filter.untilDate != null && filter.fromDate > filter.untilDate

  val ownName = chatModel.currentUser.value?.profile?.displayName

  val dirLauncher = rememberExportDirLauncher { dir ->
    if (dir != null) {
      val targets = selected.values.toList()
      scope.launch {
        busy = 0 to targets.size
        val files = buildChatExportFiles(targets, filter, ownName) { done, total -> busy = done to total }
        val written = dir.writeAll(files)
        busy = null
        if (written > 0) {
          showToast(String.format(generalGetString(MR.strings.chat_export_done), written))
        } else {
          showToast(generalGetString(MR.strings.chat_export_failed))
        }
      }
    }
  }

  ColumnWithScrollBar {
    AppBarTitle(stringResource(MR.strings.chat_export))

    SectionView(stringResource(MR.strings.chat_export_chats)) {
      if (chats.isEmpty()) {
        SectionItemView {
          Text(stringResource(MR.strings.chat_export_no_chats), color = MaterialTheme.colors.secondary)
        }
      }
      for (chat in chats) {
        val target = ChatExportTarget(chat.chatInfo, chat.remoteHostId)
        val checked = selected.containsKey(chat.id)
        SectionItemView {
          Checkbox(checked, onCheckedChange = { on ->
            if (on) selected[chat.id] = target else selected.remove(chat.id)
          })
          Spacer(Modifier.width(DEFAULT_PADDING_HALF))
          Text(
            chat.chatInfo.chatViewName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(Modifier.weight(1f))
          Text(
            chatKindLabel(chat.chatInfo),
            color = MaterialTheme.colors.secondary,
            style = MaterialTheme.typography.caption,
          )
        }
      }
      SectionTextFooter(stringResource(MR.strings.chat_export_chats_footer))
    }
    SectionDividerSpaced()

    SectionView(stringResource(MR.strings.chat_export_content)) {
      ExportToggle(stringResource(MR.strings.chat_export_text), exportText) { exportText = it }
      ExportToggle(stringResource(MR.strings.chat_export_media), exportMedia) { exportMedia = it }
      ExportToggle(stringResource(MR.strings.chat_export_events), exportEvents) { exportEvents = it }
      SectionTextFooter(stringResource(MR.strings.chat_export_content_footer))
    }
    SectionDividerSpaced()

    SectionView(stringResource(MR.strings.chat_export_direction)) {
      ExportDirectionRow(stringResource(MR.strings.chat_export_direction_all), direction == null) { direction = null }
      ExportDirectionRow(stringResource(MR.strings.chat_export_direction_sent), direction == true) { direction = true }
      ExportDirectionRow(stringResource(MR.strings.chat_export_direction_received), direction == false) { direction = false }
    }
    SectionDividerSpaced()

    SectionView(stringResource(MR.strings.chat_export_date_range)) {
      ExportDateField(stringResource(MR.strings.chat_export_from), fromText, invalidDate) { fromText = it }
      ExportDateField(stringResource(MR.strings.chat_export_until), untilText, invalidDate) { untilText = it }
      if (dateRangeInvalid) {
        Text(
          stringResource(MR.strings.chat_export_date_range_invalid),
          color = MaterialTheme.colors.error,
        )
      }
      SectionTextFooter(stringResource(MR.strings.chat_export_date_range_footer))
    }
    SectionDividerSpaced()

    val canExport = selected.isNotEmpty() && !invalidDate && !dateRangeInvalid && busy == null &&
      (exportText || exportMedia || exportEvents)
    SectionView {
      SectionItemView(click = if (canExport) {
        { withLongRunningApi { dirLauncher.launch("") } }
      } else null) {
        Icon(painterResource(MR.images.ic_download), null, tint = if (canExport) MaterialTheme.colors.primary else MaterialTheme.colors.secondary)
        TextIconSpaced()
        Text(
          if (busy != null) String.format(generalGetString(MR.strings.chat_export_progress), busy?.first ?: 0, busy?.second ?: 0)
          else stringResource(MR.strings.chat_export_start),
          color = if (canExport) MaterialTheme.colors.primary else MaterialTheme.colors.secondary,
        )
      }
      SectionTextFooter(stringResource(MR.strings.chat_export_start_footer))
    }

    SectionBottomSpacer()
  }
}

@Composable
private fun ExportToggle(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  SectionItemView {
    Checkbox(checked, onCheckedChange = onChange)
    Spacer(Modifier.width(DEFAULT_PADDING_HALF))
    Text(text)
  }
}

@Composable
private fun ExportDirectionRow(text: String, selected: Boolean, onClick: () -> Unit) {
  SectionItemView(click = onClick) {
    RadioButton(selected, onClick = onClick, colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colors.primary))
    Spacer(Modifier.width(DEFAULT_PADDING_HALF))
    Text(text)
  }
}

@Composable
private fun ExportDateField(label: String, value: String, invalid: Boolean, onChange: (String) -> Unit) {
  val state = remember { mutableStateOf(TextFieldValue(value)) }
  SectionItemView {
    Text(label, Modifier.width(120.dp))
    DefaultBasicTextField(
      modifier = Modifier.weight(1f),
      state = state,
      placeholder = { Text(stringResource(MR.strings.chat_export_date_placeholder), color = if (invalid) MaterialTheme.colors.error else MaterialTheme.colors.secondary) },
      onValueChange = { v ->
        state.value = v
        onChange(v.text)
      },
    )
  }
}
