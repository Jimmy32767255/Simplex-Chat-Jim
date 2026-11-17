package chat.simplex.app

import chat.simplex.common.views.chat.textEndPadding
import androidx.compose.ui.unit.dp
import kotlin.test.*

class ComposeTextEndPaddingTest {
  @Test
  fun singleButtonKeepsTheOriginalInset() {
    // One 36 dp action button used to be covered by the 50 dp constant; that must not regress
    assertEquals(50.dp, textEndPadding(36.dp))
  }

  @Test
  fun insetGrowsWithTheNumberOfButtons() {
    // Preview + translate + send: three 36 dp buttons side by side must all stay clear of the text
    val threeButtons = textEndPadding(108.dp)
    assertTrue(threeButtons > 108.dp, "text must end before the button row starts")
    assertTrue(threeButtons > textEndPadding(72.dp), "a wider row needs more room")
  }

  @Test
  fun narrowAreaFallsBackToTheMinimum() {
    // A single button in a row narrower than the field still needs the original minimum
    assertTrue(textEndPadding(0.dp) >= 50.dp)
    assertEquals(textEndPadding(0.dp), textEndPadding(10.dp))
  }

  @Test
  fun insetIsStable() {
    assertEquals(textEndPadding(108.dp), textEndPadding(108.dp))
  }
}
