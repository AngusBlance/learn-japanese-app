package io.github.angusblance.learnjapanese

import io.github.angusblance.learnjapanese.ui.changeSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The coloured part of the bars on "Session done" (S-036). */
class ChangeSpanTest {
  private fun check(before: Float, now: Float, start: Float, end: Float, up: Boolean) {
    val span = changeSpan(before, now) ?: error("$before → $now has no coloured part")
    assertEquals("start of $before → $now", start, span.start, 0.001f)
    assertEquals("end of $before → $now", end, span.end, 0.001f)
    assertEquals("$before → $now went up", up, span.up)
  }

  @Test fun `a gain is coloured from the old score to the new one`() = check(0.19f, 0.74f, 0.19f, 0.74f, up = true)

  @Test fun `a loss is coloured from the new score to the old one`() = check(0.80f, 0.60f, 0.60f, 0.80f, up = false)

  @Test fun `a new kana is all gain`() = check(0f, 0.2f, 0f, 0.2f, up = true)

  @Test fun `falling to nothing is all loss`() = check(0.2f, 0f, 0f, 0.2f, up = false)

  @Test fun `a one percent change is still wide enough to see`() {
    check(0.741f, 0.751f, 0.731f, 0.751f, up = true)
    check(0f, 0.012f, 0f, 0.02f, up = true)
  }

  @Test fun `no coloured part when both scores show the same percent`() {
    assertNull(changeSpan(0.504f, 0.508f))
    assertNull(changeSpan(1f, 1f))
    assertNull(changeSpan(0f, 0f))
  }
}
