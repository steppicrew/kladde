package de.steppicrew.kladde.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CatchUpTest {
    private val today = LocalDate.of(2026, 12, 10)
    private val zone = ZoneId.of("Europe/Berlin")
    private val aoc =
        Routine("aoc", "Advent of Code", Recurrence.Daily, LocalDate.of(2026, 12, 1), null, true, Instant.EPOCH, catchUp = true)
    private val gym = Routine("gym", "Rückengymnastik", Recurrence.Daily, LocalDate.of(2026, 12, 1), null, true, Instant.EPOCH)

    private fun answer(
        id: String,
        date: LocalDate,
        status: CompletionStatus,
    ) = RoutineCompletion(id, date, status, Instant.EPOCH, zone)

    @Test
    fun `days not done of a routine that can be caught up stay open, oldest first, today not among them`() {
        val done = (1..6).map { answer("aoc", LocalDate.of(2026, 12, it), CompletionStatus.DONE) }
        val plan = RoutinePlan(listOf(aoc, gym), done + answer("aoc", LocalDate.of(2026, 12, 8), CompletionStatus.SKIPPED))

        assertEquals(
            listOf(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 9)),
            plan.overdue(today).map { it.date },
        )
    }

    @Test
    fun `nothing before the routine began, nothing further back than asked, nothing paused or cancelled`() {
        val plan =
            RoutinePlan(
                listOf(aoc),
                emptyList(),
                overrides = listOf(OccurrenceOverride("aoc", LocalDate.of(2026, 12, 9), null)),
                pauses = listOf(RoutinePause("p", LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 8))),
            )

        assertEquals(listOf(LocalDate.of(2026, 12, 7)), plan.overdue(today, days = 3).map { it.date })
        assertEquals(7, plan.overdue(today).size)
    }

    @Test
    fun `without a routine that can be caught up nothing is open`() {
        assertEquals(emptyList<Occurrence>(), RoutinePlan(listOf(gym), emptyList()).overdue(today))
    }
}
