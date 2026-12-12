package de.steppicrew.kladde.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.MonthDay
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val tokyo = ZoneId.of("Asia/Tokyo")

    // 2026-11-25 is a Wednesday.
    private val wednesday = LocalDate.of(2026, 11, 25)

    private fun at(
        date: LocalDate,
        hour: Int,
        minute: Int = 0,
        zone: ZoneId = berlin,
    ): Instant = ZonedDateTime.of(date.atTime(hour, minute), zone).toInstant()

    private fun routine(
        title: String = "Sport",
        recurrence: Recurrence = Recurrence.Daily,
        time: LocalTime? = LocalTime.of(18, 0),
        reminders: List<RoutineReminder> = listOf(RoutineReminder()),
        timeZone: ZoneId? = null,
    ) = Routine(
        title.lowercase(),
        title,
        recurrence,
        wednesday.minusWeeks(1),
        time,
        true,
        Instant.EPOCH,
        timeZone = timeZone,
        reminders = reminders,
    )

    private fun next(
        routines: List<Routine>,
        after: Instant,
        here: ZoneId = berlin,
    ) = RoutinePlan(routines, emptyList()).nextReminders(after, here)

    @Test
    fun `the next reminder is today's time, or tomorrow's once it has passed`() {
        val sport = routine()

        assertEquals(at(wednesday, 18), next(listOf(sport), at(wednesday, 9)).single().at)
        assertEquals(at(wednesday.plusDays(1), 18), next(listOf(sport), at(wednesday, 18)).single().at)
    }

    @Test
    fun `an offset comes before the time, routines without a reminder or a time don't remind`() {
        val early = routine("Early", reminders = listOf(RoutineReminder(minutesBefore = 15)))
        val silent = routine("Silent", reminders = emptyList())
        val untimed = routine("Untimed", time = null)

        val reminders = next(listOf(early, silent, untimed), at(wednesday, 9))

        assertEquals(listOf(at(wednesday, 17, 45)), reminders.map { it.at })
    }

    @Test
    fun `done early, cancelled or paused days are passed over, events remind too`() {
        val sport = routine()
        val done = RoutineCompletion(sport.id, wednesday, CompletionStatus.DONE, Instant.EPOCH, berlin)
        val cancelled = OccurrenceOverride(sport.id, wednesday.plusDays(1), null)
        val pause = RoutinePause("p", wednesday.plusDays(2), wednesday.plusDays(3))

        val plan = RoutinePlan(listOf(sport), listOf(done), overrides = listOf(cancelled), pauses = listOf(pause))
        assertEquals(at(wednesday.plusDays(4), 18), plan.nextReminders(at(wednesday, 9), berlin).single().at)

        val event = routine("Rüdersdorf").copy(checkable = false)
        assertEquals(at(wednesday, 18), next(listOf(event), at(wednesday, 9)).single().at)
    }

    @Test
    fun `a moved occurrence reminds at its new day and time`() {
        val sport = routine(recurrence = Recurrence.Weekly(setOf(wednesday.dayOfWeek)))
        val moved = OccurrenceOverride(sport.id, wednesday, wednesday.plusDays(1), LocalTime.of(7, 0))

        val reminder = RoutinePlan(listOf(sport), emptyList(), overrides = listOf(moved)).nextReminders(at(wednesday, 9), berlin).single()

        assertEquals(at(wednesday.plusDays(1), 7), reminder.at)
        assertEquals(wednesday, reminder.occurrence.originalDate)
    }

    @Test
    fun `a floating routine reminds at its time where the phone is, a zone-bound one at its own zone's`() {
        val floating = routine("Floating")
        val call = routine("Call", timeZone = berlin)

        val inTokyo = next(listOf(floating, call), at(wednesday, 0, zone = tokyo), here = tokyo)

        assertEquals(at(wednesday, 18, zone = tokyo), inTokyo.single { it.occurrence.routine == floating }.at)
        assertEquals(at(wednesday, 18), inTokyo.single { it.occurrence.routine == call }.at)
    }

    @Test
    fun `Advent of Code reminds at 6 in Berlin on 1 December, a year ahead if need be`() {
        val dec = { day: Int -> MonthDay.of(Month.DECEMBER, day) }
        val aoc = routine("AoC", Recurrence.Yearly(dec(1), dec(12)), LocalTime.of(6, 0), timeZone = berlin)

        assertEquals(at(LocalDate.of(2026, 12, 1), 6), next(listOf(aoc), at(wednesday, 9)).single().at)
        assertEquals(at(LocalDate.of(2027, 12, 1), 6), next(listOf(aoc), at(LocalDate.of(2026, 12, 12), 7)).single().at)
    }

    @Test
    fun `the clock change keeps the wall-clock time`() {
        // Summer time ends in Berlin on Sunday 2026-10-25.
        val sport = routine().copy(startDate = LocalDate.of(2026, 10, 1))

        val reminder = next(listOf(sport), at(LocalDate.of(2026, 10, 25), 12)).single()

        assertEquals(at(LocalDate.of(2026, 10, 25), 18), reminder.at)
        assertTrue(reminder.at.atZone(berlin).toLocalTime() == LocalTime.of(18, 0))
    }

    @Test
    fun `several reminders per day, also days before at a clock time, the earliest still to come is next`() {
        // On the 10th of every month, without a time: two days and one day before and on the day, at 9:00.
        val nine = LocalTime.of(9, 0)
        val tax =
            routine(
                "Steuer",
                Recurrence.MonthlyByDay(setOf(10)),
                time = null,
                reminders = (2 downTo 0).map { RoutineReminder(daysBefore = it, at = nine) },
            )
        val dec = { day: Int -> LocalDate.of(2026, 12, day) }

        assertEquals(at(dec(8), 9), next(listOf(tax), at(dec(1), 12)).single().at)
        assertEquals(at(dec(9), 9), next(listOf(tax), at(dec(8), 9)).single().at)
        assertEquals(at(dec(10), 9), next(listOf(tax), at(dec(9), 10)).single().at)
        assertEquals(at(LocalDate.of(2027, 1, 8), 9), next(listOf(tax), at(dec(10), 9)).single().at)
        assertEquals(dec(10), next(listOf(tax), at(dec(9), 10)).single().occurrence.date)
    }

    @Test
    fun `done ahead of its day, the reminders before it stop`() {
        val nine = LocalTime.of(9, 0)
        val tax =
            routine(
                "Steuer",
                Recurrence.MonthlyByDay(setOf(10)),
                time = null,
                reminders = (2 downTo 0).map { RoutineReminder(daysBefore = it, at = nine) },
            )
        val done = RoutineCompletion(tax.id, LocalDate.of(2026, 12, 10), CompletionStatus.DONE, Instant.EPOCH, berlin)

        val reminders = RoutinePlan(listOf(tax), listOf(done)).nextReminders(at(LocalDate.of(2026, 12, 8), 10), berlin)

        assertEquals(at(LocalDate.of(2027, 1, 8), 9), reminders.single().at)
    }

    @Test
    fun `a reminder days before a timed routine comes at its time, minus the minutes`() {
        val sport = routine(reminders = listOf(RoutineReminder(daysBefore = 1, minutesBefore = 30)))

        assertEquals(at(wednesday, 17, 30), next(listOf(sport), at(wednesday, 9)).single().at)
        assertEquals(wednesday.plusDays(1), next(listOf(sport), at(wednesday, 9)).single().occurrence.date)
    }

    @Test
    fun `a daily routine reminded a week ahead finds the earliest reminder, not the first day's`() {
        // Each day reminds 7 days before and at the time: tonight's own reminder at 18:00 comes
        // after the one at 8:00 for a day next week.
        val daily =
            routine(reminders = listOf(RoutineReminder(), RoutineReminder(daysBefore = 7, at = LocalTime.of(8, 0))))

        val next = next(listOf(daily), at(wednesday, 7)).single()

        assertEquals(at(wednesday, 8), next.at)
        assertEquals(wednesday.plusDays(7), next.occurrence.date)
    }

    @Test
    fun `only reminders before the time and no time anywhere, nothing to remind`() {
        assertTrue(next(listOf(routine(time = null)), at(wednesday, 9)).isEmpty())
        assertEquals(1, next(listOf(routine(time = null, reminders = listOf(RoutineReminder(at = LocalTime.NOON)))), at(wednesday, 9)).size)
    }
}
