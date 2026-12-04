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
  fun `the focus after a step is the end that is not the anchor`() {
    assertEquals(19, FieldKeys.focusOf(Range(6, 19), anchor = 6))
    assertEquals(0, FieldKeys.focusOf(Range(0, 6), anchor = 6))
    // Past the anchor: the edge that moved is now on the anchor's other side.
    assertEquals(25, FieldKeys.focusOf(Range(19, 25), anchor = 19))
  }
}
