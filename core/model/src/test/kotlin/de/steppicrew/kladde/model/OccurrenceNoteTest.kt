package de.steppicrew.kladde.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class OccurrenceNoteTest {
    private val monday = LocalDate.of(2026, 12, 7)
    private val sport = Routine("s", "Sport", Recurrence.Daily, monday, LocalTime.of(18, 0), true, Instant.EPOCH)

    @Test
    fun `a comment is on the occurrence of its planned day only`() {
        val plan = RoutinePlan(listOf(sport), emptyList(), notes = listOf(OccurrenceNote("s", monday, "Knie zwickt")))
        assertEquals("Knie zwickt", plan.day(monday, monday).single().note)
        assertNull(plan.day(monday.plusDays(1), monday).single().note)
    }

    @Test
    fun `a moved occurrence keeps its comment on the new day`() {
        val plan =
            RoutinePlan(
                listOf(sport),
                emptyList(),
                overrides = listOf(OccurrenceOverride("s", monday, monday.plusDays(2))),
                notes = listOf(OccurrenceNote("s", monday, "verschoben wegen Regen")),
            )
        val moved = plan.day(monday.plusDays(2), monday).first { it.originalDate == monday }
        assertEquals("verschoben wegen Regen", moved.note)
    }
}
