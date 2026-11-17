package chat.simplex.app

import chat.simplex.common.views.helpers.canDestroyData
import kotlin.test.*

// use this command for testing:
// ./gradlew desktopTest
class DestroyDataTest {
  @Test
  fun testNeedsRunningChatAndProfile() {
    assertTrue(canDestroyData(chatRunning = true, profileCreated = true))
  }

  @Test
  fun testUnavailableWhileChatIsStopped() {
    assertFalse(canDestroyData(chatRunning = false, profileCreated = true))
  }

  @Test
  fun testUnavailableBeforeProfileIsCreated() {
    assertFalse(canDestroyData(chatRunning = true, profileCreated = false))
  }

  @Test
  fun testUnavailableWhileStateIsLoading() {
    assertFalse(canDestroyData(chatRunning = null, profileCreated = null))
    assertFalse(canDestroyData(chatRunning = null, profileCreated = true))
    assertFalse(canDestroyData(chatRunning = true, profileCreated = null))
  }
}
