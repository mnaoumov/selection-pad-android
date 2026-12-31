package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GlyphTest {

  private fun glyph(left: Int, right: Int, bottom: Int = 997) = Glyph(left.toFloat(), right.toFloat(), bottom.toFloat())

  private fun startOf(piece: List<Glyph?>, whole: List<Glyph?>) = Glyph.startOf(piece, whole, 2f)

  /** `[4]` as measured on the rig on 2026-12-31. */
  private val citation = listOf(glyph(468, 480), glyph(478, 498), glyph(496, 508))

  @Test
  fun eachPieceOfACitationIsFoundWhereItIs() {
    assertEquals(0, startOf(listOf(glyph(468, 480)), citation))
    assertEquals(1, startOf(listOf(glyph(478, 498)), citation))
    assertEquals(2, startOf(listOf(glyph(496, 508)), citation))
  }

  @Test
  fun roundingOfAPixelOrTwoIsTheSamePlace() {
    assertEquals(1, startOf(listOf(glyph(477, 499, 998)), citation))
  }

  /** The same columns on another line are another character. */
  @Test
  fun aGlyphOnAnotherRowIsNotThere() {
    assertNull(startOf(listOf(glyph(478, 498, 1045)), citation))
  }

  /** A piece that opens with the space its line wraps at, which has no box in either answer. */
  @Test
  fun aPieceIsFoundByItsFirstCharacterWithABox() {
    val whole = listOf(glyph(600, 620), null, glyph(40, 60, 1045), glyph(60, 80, 1045))
    assertEquals(1, startOf(listOf(null, glyph(40, 60, 1045)), whole))
  }

  @Test
  fun aPieceWithNoBoxesOrLongerThanTheNodeIsNotFound() {
    assertNull(startOf(listOf(null, null), citation))
    assertNull(startOf(citation + glyph(508, 520), citation))
  }

  /** `;` and a line break at the end of a code block: the piece's box is the glyph's, and the break has none. */
  @Test
  fun aGlyphAndABreakAreFoundByTheirBox() {
    val code = listOf(glyph(40, 64), glyph(64, 88), glyph(88, 114), null)
    assertEquals(2, Glyph.aloneIn(glyph(88, 114), code, 2, 2f))
  }

  /** A line break and `}`, the end of a block that no line break follows. */
  @Test
  fun aBreakAndAGlyphAreFoundByTheirBox() {
    val code = listOf(glyph(40, 64), glyph(64, 88), null, glyph(88, 114))
    assertEquals(2, Glyph.aloneIn(glyph(88, 114), code, 2, 2f))
  }

  /** `;` before a blank line, and `}` with a break before it and one or two after it. */
  @Test
  fun aGlyphAndSeveralBreaksAreFoundByTheirBox() {
    val semicolon = listOf(glyph(40, 64), glyph(88, 114), null, null, glyph(40, 64, 1091))
    assertEquals(1, Glyph.aloneIn(glyph(88, 114), semicolon, 3, 2f))
    val brace = listOf(glyph(40, 64), null, glyph(88, 114), null, null, glyph(40, 64, 1091))
    assertEquals(1, Glyph.aloneIn(glyph(88, 114), brace, 4, 2f))
    assertEquals(1, Glyph.aloneIn(glyph(88, 114), brace.take(4), 3, 2f))
    assertNull(Glyph.aloneIn(glyph(88, 114), brace, 5, 2f))
  }

  /** Two characters that Chrome has not measured fill a box no single glyph has. */
  @Test
  fun twoGlyphsOrOneWithTextAfterItAreNotAGlyphAndABreak() {
    val code = listOf(glyph(40, 64), glyph(64, 88), glyph(88, 114), null)
    assertNull(Glyph.aloneIn(glyph(64, 114), code, 2, 2f))
    assertNull(Glyph.aloneIn(glyph(64, 88), code, 2, 2f))
    assertNull(Glyph.aloneIn(glyph(88, 114), code.take(3), 2, 2f))
  }

  /** The three pieces of `Plain words and marked ones here.`, 16, 6 and 11 of 33 characters. */
  @Test
  fun theStartIsEstimatedFromTheGapBeforeThePiece() {
    assertEquals(0, Glyph.estimatedStart(0, 18f, 16, 33))
    assertEquals(13, Glyph.estimatedStart(292, 23f, 6, 33))
    assertEquals(22, Glyph.estimatedStart(430, 17.6f, 11, 33))
  }

  /** `4` starts 10 px into `[4]`, half of its own width, and one character is before it. */
  @Test
  fun aGapIsAtLeastOneCharacter() {
    assertEquals(1, Glyph.estimatedStart(10, 20f, 1, 3))
    assertEquals(1, Glyph.estimatedStart(4, 20f, 1, 3))
  }
}
