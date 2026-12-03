package dev.mnaoumov.selectionpad

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReselectAdviceTest {

  private val advice = ReselectAdvice()

  @Test
  fun theSameSelectionKeepsAsking() {
    assertFalse(advice.askedAbout("app", 1))
    assertTrue(advice.shouldAsk("app", 1))
    assertTrue(advice.askedAbout("app", 1))
    assertTrue(advice.shouldAsk("app", 1))
  }

  @Test
  fun aNewSelectionThatIsNotAnnouncedStopsTheAsking() {
    advice.shouldAsk("app", 1)
    assertFalse(advice.askedAbout("app", 2))
    assertFalse(advice.shouldAsk("app", 2))
    assertFalse(advice.shouldAsk("app", 3))
    assertTrue(advice.askedAbout("app", 3))
  }

  @Test
  fun anotherAppIsAskedAfresh() {
    advice.shouldAsk("app", 1)
    advice.shouldAsk("app", 2)
    assertTrue(advice.shouldAsk("other", 3))
  }

  @Test
  fun aReadableAnnouncementStartsOver() {
    advice.shouldAsk("app", 1)
    advice.shouldAsk("app", 2)
    advice.reset()
    assertTrue(advice.shouldAsk("app", 3))
  }

  @Test
  fun aToolbarThatIsGoneProvesNothing() {
    advice.shouldAsk("app", 1)
    assertTrue(advice.shouldAsk("app", null))
  }
}
