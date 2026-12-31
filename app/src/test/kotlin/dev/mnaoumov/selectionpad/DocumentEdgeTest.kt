package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Test

/** [DocumentEdge.fingerX] at the OnePlus 15's 1272 px and the rig's 720 px, with the driver's 24 px inset. */
class DocumentEdgeTest {

  private fun start(grabX: Float, caretAim: Float?, width: Int = 1272) = DocumentEdge.fingerX(false, width, 24, grabX, caretAim)

  private fun end(grabX: Float, caretAim: Float?, width: Int = 1272) = DocumentEdge.fingerX(true, width, 24, grabX, caretAim)

  @Test
  fun anOuterCaretPastTheInsetPullsTheFingerOut() {
    // 560 dpi: the first caret at x 32, and the START grabbed 31.5 px left of its own caret.
    assertEquals(0.5f, start(286.5f, 0.5f), 0f)
    assertEquals(1265f, end(900f, 1265f), 0f)
  }

  @Test
  fun aCaretInsideTheInsetOrNotMeasuredLeavesTheInset() {
    assertEquals(24f, start(286.5f, 300f), 0f)
    assertEquals(24f, start(286.5f, null), 0f)
    assertEquals(1248f, end(900f, null), 0f)
  }

  @Test
  fun theFingerNeverGoesFurtherInThanTheGrab() {
    assertEquals(14f, start(14f, null, width = 720), 0f)
    assertEquals(706f, end(706f, null, width = 720), 0f)
  }

  @Test
  fun theFingerStaysOnTheScreen() {
    assertEquals(0f, start(286.5f, -8f), 0f)
    assertEquals(1271f, end(900f, 1290f), 0f)
  }
}
