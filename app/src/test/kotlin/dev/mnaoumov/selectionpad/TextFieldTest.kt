package dev.mnaoumov.selectionpad

import dev.mnaoumov.selectionpad.TextField.Range
import dev.mnaoumov.selectionpad.TextField.Target
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextFieldTest {
  private val range = Range(5, 9)

  private fun target(command: PadCommand, edge: Edge, from: Range = range) = TextField.target(from, 20, command, edge)

  @Test
  fun `a character step moves the active edge by one either way`() {
    assertEquals(Target.At(10), target(PadCommand.CHAR_RIGHT, Edge.END))
    assertEquals(Target.At(8), target(PadCommand.CHAR_LEFT, Edge.END))
    assertEquals(Target.At(6), target(PadCommand.CHAR_RIGHT, Edge.START))
    assertEquals(Target.At(4), target(PadCommand.CHAR_LEFT, Edge.START))
  }

  @Test
  fun `a step never empties the selection or leaves the field`() {
    assertEquals(Target.Refused(Outcome.AtFloor), target(PadCommand.CHAR_LEFT, Edge.END, Range(5, 6)))
    assertEquals(Target.Refused(Outcome.AtFloor), target(PadCommand.CHAR_RIGHT, Edge.START, Range(5, 6)))
    assertEquals(Target.Refused(Outcome.AtDocumentEdge), target(PadCommand.CHAR_RIGHT, Edge.END, Range(5, 20)))
    assertEquals(Target.Refused(Outcome.AtDocumentEdge), target(PadCommand.CHAR_LEFT, Edge.START, Range(0, 5)))
  }

  @Test
  fun `only a character step is the field's`() {
    assertTrue(TextField.handles(PadCommand.CHAR_LEFT))
    assertFalse(TextField.handles(PadCommand.DOC_END))
    assertFalse(TextField.handles(PadCommand.WORD_RIGHT))
    assertFalse(TextField.handles(PadCommand.LINE_UP))
    assertFalse(TextField.handles(PadCommand.PAGE_DOWN))
  }

  @Test
  fun `the asked range stands until the field reports another, or the toolbar is back`() {
    val asked = Range(5, 10)
    assertEquals(asked, TextField.believe(range, range, asked, toolbarUp = false, sinceMs = 60_000))
    assertEquals(asked, TextField.believe(range, range, asked, toolbarUp = true, sinceMs = 100))
    assertEquals(range, TextField.believe(range, range, asked, toolbarUp = true, sinceMs = 2_000))
    assertEquals(Range(1, 2), TextField.believe(Range(1, 2), range, asked, toolbarUp = false, sinceMs = 100))
  }
}