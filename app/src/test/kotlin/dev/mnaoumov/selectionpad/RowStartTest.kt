package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Where the row of a caret begins, by the places of the characters before it. */
class RowStartTest {

  /** A row of [count] characters, 10 px each, whose bottom is [bottom]. */
  private fun row(bottom: Float, count: Int): List<Glyph?> = List(count) { Glyph(it * 10f, it * 10f + 10, bottom) }

  private val blank = listOf<Glyph?>(null)

  private fun start(glyphs: List<Glyph?>) = RowStart.afterBlank(glyphs, lineHeight = 40f)

  /** `such as `, wrapped, `Notepad`, and the caret before its last letter. */
  @Test
  fun theRowBeginsAfterTheSpaceTheLineWrapsAt() {
    assertEquals(8, start(row(100f, 7) + blank + row(146f, 7)))
  }

  @Test
  fun aCaretOnTheRowsFirstCharacterIsItsStart() {
    assertEquals(8, start(row(100f, 7) + blank + row(146f, 1)))
  }

  @Test
  fun lineBreaksAreBlanksToo() {
    assertEquals(9, start(row(100f, 7) + blank + blank + row(192f, 3)))
  }

  /** The caret before a wrap space is still on the row above it. */
  @Test
  fun aCaretBeforeABlankIsOnTheRowBefore() {
    assertEquals(4, start(row(100f, 3) + blank + row(146f, 5) + blank))
  }

  @Test
  fun aRowThatBeginsOutOfSightIsNotFound() {
    assertNull(start(row(146f, 7)))
    assertNull(start(blank + row(146f, 7)))
  }

  /** A long word can be broken with no space: the same text goes on, and its handle is drawn. */
  @Test
  fun aRowWithNoBlankBeforeItIsNotFound() {
    assertNull(start(row(100f, 7) + row(146f, 7)))
  }

  @Test
  fun aSuperscriptIsOnItsLinesRow() {
    assertEquals(4, start(row(100f, 3) + blank + row(146f, 2) + row(130f, 1) + row(146f, 1)))
  }

  @Test
  fun nothingMeasuredIsNoAnswer() {
    assertNull(start(listOf(null, null)))
  }
}
