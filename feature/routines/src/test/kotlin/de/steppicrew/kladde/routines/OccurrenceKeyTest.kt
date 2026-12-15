package de.steppicrew.kladde.routines

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

class OccurrenceKeyTest {
    private val friday = LocalDate.of(2026, 12, 18)
    private val at = Instant.parse("2026-12-18T17:30:00Z")
    private val key = OccurrenceKey("r", friday, friday, at)

    @Test
    fun `an alarm on time or late reminds`() {
        assertTrue(key.isDueAt(at))
        assertTrue(key.isDueAt(at.plus(Duration.ofHours(3))))
        assertTrue(key.isDueAt(at.minusSeconds(30)))
    }

    @Test
    fun `an alarm that names a reminder days ahead does not remind now`() {
        assertFalse(key.isDueAt(at.minus(Duration.ofDays(3))))
        assertFalse(key.isDueAt(at.minus(Duration.ofMinutes(2))))
    }
}
