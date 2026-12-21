package chat.simplex.app

import chat.simplex.common.model.*
import chat.simplex.common.views.helpers.generalGetString
import chat.simplex.res.*
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// use this command for testing:
// ./gradlew desktopTest
class ChatExportTest {
  private val ts = Instant.parse("2026-12-06T02:14:00Z")
  private val zone = TimeZone.currentSystemDefault()

  private fun localDate(instant: Instant): LocalDate {
    val d = instant.toLocalDateTime(zone).date
    return LocalDate.of(d.year, d.monthNumber, d.dayOfMonth)
  }

  private fun member(name: String, alias: String = ""): GroupMember =
    GroupMember.sampleData.copy(
      memberProfile = GroupMember.sampleData.memberProfile.copy(displayName = name, localAlias = alias)
    )

  private fun directInfo(alias: String = "", displayName: String = "Alice"): ChatInfo.Direct =
    ChatInfo.Direct(
      Contact.sampleData.copy(
        profile = Contact.sampleData.profile.copy(displayName = displayName, localAlias = alias)
      )
    )

  private fun groupInfo(welcome: String? = null): ChatInfo.Group {
    val base = GroupInfo.sampleData
    return ChatInfo.Group(
      base.copy(groupProfile = base.groupProfile.copy(displayName = "Team", description = welcome)),
      groupChatScope = null
    )
  }

  private fun textMsg(id: Long = 1, text: String = "hi", ts: Instant = this.ts, dir: CIDirection = CIDirection.DirectRcv()): ChatItem =
    ChatItem.getSampleData(id = id, dir = dir, ts = ts, text = text)

  private fun imageMsg(id: Long = 2, caption: String = "", ts: Instant = this.ts): ChatItem =
    ChatItem(
      chatDir = CIDirection.DirectRcv(),
      meta = CIMeta.getSample(id, ts, caption, CIStatus.RcvRead()),
      content = CIContent.RcvMsgContent(MsgContent.MCImage(caption, image = "")),
      quotedItem = null,
      reactions = listOf(),
      file = CIFile.getSample(fileName = "image.jpg")
    )

  private fun eventMsg(id: Long = 3, ts: Instant = this.ts): ChatItem =
    ChatItem(
      chatDir = CIDirection.DirectRcv(),
      meta = CIMeta.getSample(id, ts, "connected", CIStatus.RcvRead()),
      content = CIContent.RcvConnEventContent(RcvConnEvent.RatchetSync(RatchetSyncState.Required)),
      quotedItem = null,
      reactions = listOf(),
      file = null
    )

  // --- kind classification ---

  @Test
  fun testTextMessageIsTextKind() {
    assertEquals(ChatExportKind.TEXT, textMsg().exportKind())
  }

  @Test
  fun testImageWithoutCaptionIsMediaKind() {
    assertEquals(ChatExportKind.MEDIA, imageMsg(caption = "").exportKind())
  }

  @Test
  fun testImageWithCaptionIsTextKind() {
    assertEquals(ChatExportKind.TEXT, imageMsg(caption = "look").exportKind())
  }

  @Test
  fun testEventIsEventKind() {
    assertEquals(ChatExportKind.EVENT, eventMsg().exportKind())
  }

  // --- filters ---

  @Test
  fun testDefaultFilterKeepsEverything() {
    val f = ChatExportFilter()
    assertTrue(f.keepsEverything)
    assertTrue(chatExportKeeps(textMsg(), f))
    assertTrue(chatExportKeeps(imageMsg(), f))
    assertTrue(chatExportKeeps(eventMsg(), f))
  }

  @Test
  fun testKindFiltersAreIndependent() {
    val onlyText = ChatExportFilter(mediaMessages = false, events = false)
    assertTrue(chatExportKeeps(textMsg(), onlyText))
    assertFalse(chatExportKeeps(imageMsg(), onlyText))
    assertFalse(chatExportKeeps(eventMsg(), onlyText))

    val onlyMedia = ChatExportFilter(textMessages = false, events = false)
    assertTrue(chatExportKeeps(imageMsg(), onlyMedia))
    assertFalse(chatExportKeeps(textMsg(), onlyMedia))
  }

  @Test
  fun testSentDirectionFilter() {
    val sent = textMsg(dir = CIDirection.DirectSnd())
    val received = textMsg(dir = CIDirection.DirectRcv())
    val onlySent = ChatExportFilter(sentOnly = true)
    val onlyReceived = ChatExportFilter(sentOnly = false)
    assertTrue(chatExportKeeps(sent, onlySent))
    assertFalse(chatExportKeeps(received, onlySent))
    assertTrue(chatExportKeeps(received, onlyReceived))
    assertFalse(chatExportKeeps(sent, onlyReceived))
  }

  @Test
  fun testDateRangeIsInclusiveAndUsesSendTime() {
    val day = localDate(ts)
    assertEquals(day, localDate(ts))
    // bounds are inclusive on both ends
    assertTrue(chatExportKeeps(textMsg(), ChatExportFilter(fromDate = day, untilDate = day)))
    assertFalse(chatExportKeeps(textMsg(), ChatExportFilter(fromDate = day.plusDays(1))))
    assertFalse(chatExportKeeps(textMsg(), ChatExportFilter(untilDate = day.minusDays(1))))
  }

  @Test
  fun testDeletedMessagesAreDropped() {
    val deleted = textMsg().copy(meta = textMsg().meta.copy(itemDeleted = CIDeleted.Deleted(null)))
    assertFalse(chatExportKeeps(deleted, ChatExportFilter()))
  }

  @Test
  fun testFiltersAreCombined() {
    val sentText = textMsg(dir = CIDirection.DirectSnd())
    val f = ChatExportFilter(sentOnly = true, fromDate = localDate(ts))
    assertTrue(chatExportKeeps(sentText, f))
    assertFalse(chatExportKeeps(textMsg(dir = CIDirection.DirectRcv()), f))
  }

  // --- file naming ---

  @Test
  fun testFileNameUsesTheChatName() {
    assertEquals("Alice.txt", chatExportFileName(directInfo()))
    assertEquals("Team.txt", chatExportFileName(groupInfo()))
  }

  @Test
  fun testFileNameReplacesPathSeparatorsAndWindowsChars() {
    val info = directInfo(displayName = "a/b:c*d?e\"f<g>h|i")
    assertEquals("a_b_c_d_e_f_g_h_i.txt", chatExportFileName(info))
  }

  @Test
  fun testBlankNameFallsBackToChat() {
    assertEquals("chat.txt", chatExportFileName(directInfo(displayName = "   ")))
  }

  @Test
  fun testDuplicateNamesGetNumbers() {
    val a = directInfo(displayName = "Same")
    val b = directInfo(displayName = "Same")
    val c = directInfo(displayName = "Other")
    assertEquals(listOf("Same.txt", "Same (2).txt", "Other.txt"), uniqueExportFileNames(listOf(a, b, c)))
  }

  // --- date parsing ---

  @Test
  fun testParseExportDate() {
    assertEquals(LocalDate.of(2026, 12, 6), parseExportDate("2026/12/06"))
    assertEquals(LocalDate.of(2026, 12, 6), parseExportDate("2026-12-06"))
    assertNull(parseExportDate("  "))
    assertNull(parseExportDate("2026/13/40"))
    assertNull(parseExportDate("yesterday"))
  }

  // --- text format ---

  @Test
  fun testHeaderCarriesTheSampleFields() {
    val header = chatExportHeader(directInfo(), "Jimmy", version = "7.1.10(181)", forkName = "Jim")
    val lines = header.lines()
    assertEquals("SimpleX Chat", lines[0])
    assertEquals("Fork: Jim", lines[1])
    assertEquals("Ver: 7.1.10(181)", lines[2])
    assertEquals("User: Jimmy", lines[3])
    assertEquals("Contact: Alice", lines[4])
    assertEquals("Introduction: (None)", lines[5])
    assertEquals("E2EE: Quantum resistant", lines[6])
  }

  @Test
  fun testHeaderUsesKindLabelPerChatType() {
    assertTrue(chatExportHeader(groupInfo(), "Me").contains("Group: Team"))
    assertTrue(chatExportHeader(ChatInfo.Local.sampleData, "Me").contains("Note: "))
  }

  @Test
  fun testWelcomeMessageIsTheGroupDescription() {
    assertEquals("Welcome here", chatExportWelcome(groupInfo(welcome = "Welcome here")))
    assertEquals("(None)", chatExportWelcome(groupInfo(welcome = null)))
    assertEquals("(None)", chatExportWelcome(directInfo()))
  }

  @Test
  fun testExportTextFollowsTheSampleLayout() {
    val text = chatExportText(
      directInfo(displayName = "Alice"), listOf(textMsg(text = "hello")), "Jimmy", ChatExportFilter(),
      timeText = { "2026/12/06 10:14" }, version = "7.1.10(181)", forkName = "Jim",
    )
    // the header, then the welcome section, then the log marker, then the message as copy renders it
    assertTrue(text.startsWith("SimpleX Chat\nFork: Jim\nVer: 7.1.10(181)\nUser: Jimmy\nContact: Alice\n"))
    assertTrue(text.contains("\n\n---Welcome-Msg---\n\n(None)\n\n---Chat-Log-Export---\n\n"))
    assertTrue(text.contains("Alice, 2026/12/06 10:14\nhello"))
  }

  @Test
  fun testExportTextAppliesTheFilter() {
    val items = listOf(textMsg(id = 1, text = "keep"), eventMsg(id = 2))
    val text = chatExportText(
      directInfo(), items, "Jimmy", ChatExportFilter(events = false),
      timeText = { "T" }, version = "v", forkName = "f",
    )
    assertTrue(text.contains("keep"))
    assertFalse(text.contains(generalGetString(MR.strings.conn_event_ratchet_sync_required)))
  }

  @Test
  fun testExportTextOfAnEmptySelectionHasNoTrailingBody() {
    val text = chatExportText(
      directInfo(), emptyList(), "Jimmy", ChatExportFilter(),
      timeText = { "T" }, version = "v", forkName = "f",
    )
    assertTrue(text.endsWith("---Chat-Log-Export---\n"))
  }

  @Test
  fun testExportKeepsConversationOrder() {
    val first = textMsg(id = 1, text = "one")
    val second = textMsg(id = 2, text = "two")
    val kept = chatItemsToExport(listOf(first, second), ChatExportFilter())
    assertEquals(listOf(1L, 2L), kept.map { it.id })
  }
}
