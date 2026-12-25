package chat.simplex.app

import chat.simplex.common.views.helpers.panicTriggerAllowed
import kotlin.test.*

class PanicResponderTest {
  @Test
  fun acceptsTriggerFromConnectedPackage() {
    assertTrue(panicTriggerAllowed("info.guardianproject.ripple", "info.guardianproject.ripple"))
  }

  @Test
  fun rejectsTriggerFromOtherPackage() {
    assertFalse(panicTriggerAllowed("com.example.other", "info.guardianproject.ripple"))
  }

  @Test
  fun rejectsTriggerWhenNoTriggerIsConnected() {
    assertFalse(panicTriggerAllowed("info.guardianproject.ripple", null))
    assertFalse(panicTriggerAllowed("info.guardianproject.ripple", ""))
  }

  @Test
  fun rejectsTriggerWithoutCallingPackage() {
    assertFalse(panicTriggerAllowed(null, "info.guardianproject.ripple"))
    assertFalse(panicTriggerAllowed("", "info.guardianproject.ripple"))
    assertFalse(panicTriggerAllowed(null, null))
  }
}
