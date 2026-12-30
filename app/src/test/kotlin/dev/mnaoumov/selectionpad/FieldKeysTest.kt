package dev.mnaoumov.selectionpad

import android.view.KeyEvent
import dev.mnaoumov.selectionpad.TextField.Range
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldKeysTest {
  private fun keys(command: PadCommand) = FieldKeys.keyFor(command)
  private fun has(meta: Int, bit: Int) = meta and bit != 0

  @Test
  fun `every step holds Shift, so it extends the selection rather than moving a caret`() {
    for (command in PadCommand.entries) assertTrue("$command", has(keys(command).meta, KeyEvent.META_SHIFT_ON))
  }

  @Test
  fun `a word and the field's ends hold Ctrl, and nothing else does`() {
    val withCtrl = PadCommand.entries.filter { has(keys(it).meta, KeyEvent.META_CTRL_ON) }.toSet()
    assertEquals(
      setOf(PadCommand.WORD_LEFT, PadCommand.WORD_RIGHT, PadCommand.DOC_START, PadCommand.DOC_END),
      withCtrl,
    )
  }

  @Test
  fun `each step is the desktop key in its direction`() {
    assertEquals(KeyEvent.KEYCODE_DPAD_LEFT, keys(PadCommand.CHAR_LEFT).code)
    assertEquals(KeyEvent.KEYCODE_DPAD_RIGHT, keys(PadCommand.CHAR_RIGHT).code)
    assertEquals(KeyEvent.KEYCODE_DPAD_LEFT, keys(PadCommand.WORD_LEFT).code)
    assertEquals(KeyEvent.KEYCODE_DPAD_RIGHT, keys(PadCommand.WORD_RIGHT).code)
    assertEquals(KeyEvent.KEYCODE_DPAD_UP, keys(PadCommand.LINE_UP).code)
    assertEquals(KeyEvent.KEYCODE_DPAD_DOWN, keys(PadCommand.LINE_DOWN).code)
    assertEquals(KeyEvent.KEYCODE_PAGE_UP, keys(PadCommand.PAGE_UP).code)
    assertEquals(KeyEvent.KEYCODE_PAGE_DOWN, keys(PadCommand.PAGE_DOWN).code)
    assertEquals(KeyEvent.KEYCODE_MOVE_HOME, keys(PadCommand.DOC_START).code)
    assertEquals(KeyEvent.KEYCODE_MOVE_END, keys(PadCommand.DOC_END).code)
  }

  @Test
  fun `no step sends a key that changes the text`() {
    val navigation = setOf(
      KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
      KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.KEYCODE_MOVE_END,
    )
    for (command in PadCommand.entries) {
      assertTrue("$command", keys(command).code in navigation)
      for ((code, _) in FieldKeys.modifierKeys(keys(command).meta)) {
        assertTrue("$command", code == KeyEvent.KEYCODE_SHIFT_LEFT || code == KeyEvent.KEYCODE_CTRL_LEFT)
      }
    }
  }

  @Test
  fun `the modifiers go down Shift first, each with its own key`() {
    assertEquals(listOf(KeyEvent.KEYCODE_SHIFT_LEFT), FieldKeys.modifierKeys(keys(PadCommand.CHAR_RIGHT).meta).map { it.first })
    assertEquals(
      listOf(KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_CTRL_LEFT),
      FieldKeys.modifierKeys(keys(PadCommand.WORD_RIGHT).meta).map { it.first },
    )
  }

  @Test
  fun `the edge a step leaves moving is the end that is not the anchor`() {
    assertEquals(Edge.END, FieldKeys.edgeAfter(Range(6, 19), 6, Edge.END, PadCommand.WORD_RIGHT, null))
    assertEquals(Edge.START, FieldKeys.edgeAfter(Range(0, 6), 6, Edge.END, PadCommand.DOC_START, null))
    // Past the anchor: the edge that moved is now on the anchor's other side.
    assertEquals(Edge.END, FieldKeys.edgeAfter(Range(19, 25), 19, Edge.START, PadCommand.WORD_RIGHT, null))
  }

  @Test
  fun `where the field counts from another place, the node's order says which edge moves`() {
    // Obsidian, measured: the anchor at 59 was at 22 after the step, and neither end is 59.
    assertEquals(Edge.END, FieldKeys.edgeAfter(Range(22, 607), 59, Edge.START, PadCommand.DOC_END, Range(22, 591)))
    assertEquals(Edge.START, FieldKeys.edgeAfter(Range(0, 59), 22, Edge.END, PadCommand.DOC_START, Range(58, 0)))
    assertEquals(Edge.START, FieldKeys.edgeAfter(Range(10, 300), 257, Edge.START, PadCommand.PAGE_DOWN, Range(290, 10)))
  }

  @Test
  fun `with no node, only a step to the field's start or end says which edge moves`() {
    val unknown = Range(-1, -1)
    assertEquals(Edge.END, FieldKeys.edgeAfter(Range(22, 607), 59, Edge.START, PadCommand.DOC_END, unknown))
    assertEquals(Edge.START, FieldKeys.edgeAfter(Range(0, 59), 22, Edge.END, PadCommand.DOC_START, null))
    assertEquals(Edge.START, FieldKeys.edgeAfter(Range(10, 300), 257, Edge.START, PadCommand.PAGE_DOWN, null))
  }

  @Test
  fun `a step is counted only where the offsets before and after it count from one place`() {
    assertTrue(FieldKeys.countable(Range(6, 63), 6, 329, 329))
    assertTrue(FieldKeys.countable(Range(6, 63), 6, null, null))
    // The anchor held at 0, and the text between it and the screen was taken out of the page.
    assertTrue(!FieldKeys.countable(Range(0, 683), 0, 767, 666))
    assertTrue(!FieldKeys.countable(Range(22, 607), 59, 1064, 592))
  }
}
