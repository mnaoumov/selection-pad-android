package dev.mnaoumov.selectionpad

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RememberedSelectionTest {

  private fun gone(vararg windows: Pair<Int, String?>, readable: Boolean = false) =
    RememberedSelection.gone("browser", 7, windows.toList()) { readable }

  @Test
  fun anAppNoLongerOnScreenIsGone() {
    assertTrue(gone(3 to "reader", 4 to "pad"))
  }

  @Test
  fun anotherScreenOfTheSameAppIsGone() {
    assertTrue(gone(9 to "browser"))
  }

  @Test
  fun aNodeThatStillAnswersIsNotGone() {
    // An embedded view's window may be missing from the list.
    assertFalse(gone(9 to "browser", readable = true))
  }

  @Test
  fun itsOwnWindowUnderAnotherIsNotGone() {
    assertFalse(gone(3 to "notification", 7 to "browser"))
  }

  @Test
  fun nothingIsConcludedFromAnUnreadableList() {
    assertFalse(gone())
    assertFalse(gone(3 to "reader", 4 to null))
    assertFalse(RememberedSelection.gone(null, 7, listOf(3 to "reader")) { false })
  }
}
