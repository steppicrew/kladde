package de.steppicrew.kladde.diary

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitEmojiTest {
    @Test
    fun `an emoji first is split off`() {
        assertEquals("🤧" to "Angeschlagen", splitEmoji("🤧 Angeschlagen"))
        assertEquals("💪" to "Fit", splitEmoji("💪Fit"))
    }

    @Test
    fun `an emoji of several code points stays whole`() {
        assertEquals("🤦‍♀️" to "Oops", splitEmoji("🤦‍♀️ Oops"))
        assertEquals("👍🏽" to "OK", splitEmoji("👍🏽 OK"))
    }

    @Test
    fun `a name without an emoji first is left as it is`() {
        assertEquals(null to "Kopfschmerz 🤕", splitEmoji("Kopfschmerz 🤕"))
        assertEquals(null to "K.O.", splitEmoji("K.O."))
        assertEquals(null to "", splitEmoji(""))
    }

    @Test
    fun `only an emoji leaves no words`() {
        assertEquals("🌱" to "", splitEmoji("🌱"))
    }
}
