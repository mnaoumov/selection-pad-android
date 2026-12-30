package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The mask's decision and its shape, without a window manager. The case that matters is the closed pad: with the
 * pad closed and masking still on, a selection change used to put the mask back over the toolbar.
 */
class ToolbarMaskTest {

  private fun action(
    enabled: Boolean = true,
    padShowing: Boolean = true,
    toolbarFound: Boolean = true,
    msSinceToolbarSeen: Long = 0,
  ) = ToolbarMask.action(enabled, padShowing, toolbarFound, msSinceToolbarSeen)

  @Test
  fun coversTheToolbarWhileThePadIsShowingAndMaskingIsOn() {
    assertEquals(MaskAction.COVER, action())
  }

  @Test
  fun aClosedPadNeverCoversTheToolbar() {
    assertEquals(MaskAction.REMOVE, action(padShowing = false))
    assertEquals(MaskAction.REMOVE, action(padShowing = false, toolbarFound = false))
  }

  @Test
  fun maskingOffNeverCoversTheToolbar() {
    assertEquals(MaskAction.REMOVE, action(enabled = false))
  }

  @Test
  fun aBriefBlinkKeepsTheCover() {
    assertEquals(MaskAction.KEEP, action(toolbarFound = false, msSinceToolbarSeen = ToolbarMask.LINGER_MS))
  }

  @Test
  fun aToolbarGoneLongerThanTheLingerTakesTheCoverDown() {
    assertEquals(MaskAction.REMOVE, action(toolbarFound = false, msSinceToolbarSeen = ToolbarMask.LINGER_MS + 1))
  }

  private val toolbar = Box(100, 1000, 1100, 1150)

  @Test
  fun aToolbarClearOfThePadIsCoveredWhole() {
    assertEquals(toolbar, ToolbarMask.labelPiece(toolbar, null))
    assertEquals(toolbar, ToolbarMask.labelPiece(toolbar, Box(0, 1150, 1272, 1700)))
    assertEquals(toolbar, ToolbarMask.labelPiece(toolbar, Box(0, 141, 1272, 1000)))
    assertEquals(toolbar, ToolbarMask.labelPiece(toolbar, Box(1100, 900, 1272, 1300)))
    assertEquals(toolbar, ToolbarMask.labelPiece(toolbar, Box(0, 900, 100, 1300)))
  }

  @Test
  fun aDockedPadCutsTheSideItIsOn() {
    assertEquals(Box(100, 1000, 1100, 1030), ToolbarMask.labelPiece(toolbar, Box(0, 1030, 1272, 1566)))
    assertEquals(Box(100, 1120, 1100, 1150), ToolbarMask.labelPiece(toolbar, Box(0, 584, 1272, 1120)))
  }

  @Test
  fun aFloatingPadLeavesTheLabelTheBiggestPiece() {
    // Over the right end, over the left end, and in the middle but nearer the left.
    assertEquals(Box(100, 1000, 700, 1150), ToolbarMask.labelPiece(toolbar, Box(700, 900, 1200, 1400)))
    assertEquals(Box(400, 1000, 1100, 1150), ToolbarMask.labelPiece(toolbar, Box(0, 900, 400, 1400)))
    assertEquals(Box(500, 1000, 1100, 1150), ToolbarMask.labelPiece(toolbar, Box(300, 900, 500, 1400)))
  }

  @Test
  fun aToolbarWhollyUnderThePadIsNotCovered() {
    assertNull(ToolbarMask.labelPiece(toolbar, Box(0, 900, 1272, 1400)))
    assertNull(ToolbarMask.labelPiece(toolbar, toolbar))
  }

  @Test
  fun aStripTooThinOrTooNarrowForTheLabelGoesWithoutIt() {
    assertFalse(ToolbarMask.labelFits(Box(100, 2150, 1100, 2180), 3.5f))
    assertFalse(ToolbarMask.labelFits(Box(100, 1000, 300, 1150), 3.5f))
    assertTrue(ToolbarMask.labelFits(Box(100, 1000, 1100, 1080), 3.5f))
  }
}
